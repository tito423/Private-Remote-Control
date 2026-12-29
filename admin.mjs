import http from 'node:http'
import fs from 'node:fs/promises'
import { createReadStream } from 'node:fs'
import path from 'node:path'
import { createHash, randomBytes, randomUUID, timingSafeEqual } from 'node:crypto'
import { execFile } from 'node:child_process'
import { promisify } from 'node:util'
import { failure } from './files.mjs'
import { cleanLaptopName } from './config.mjs'
import { protectPath, whileHeld } from './audit.mjs'
import { installedTailscaleBinary } from './tailnet-lock.mjs'

const execute = promisify(execFile)

function constantEqual(a, b) {
  if (typeof a !== 'string' || typeof b !== 'string') return false
  const ba = Buffer.from(a, 'utf8')
  const bb = Buffer.from(b, 'utf8')
  return ba.length === bb.length && timingSafeEqual(ba, bb)
}

function json(response, data, status = 200) {
  response.writeHead(status, {
    'Content-Type': 'application/json; charset=utf-8',
    'Cache-Control': 'no-store',
  })
  response.end(JSON.stringify(data))
}

async function readJson(request, limit = 65536) {
  const chunks = []
  let total = 0
  for await (const chunk of request) {
    total += chunk.length
    if (total > limit) throw failure(413, 'حجم الطلب كبير.')
    chunks.push(chunk)
  }
  if (!total) return {}
  try {
    const parsed = JSON.parse(Buffer.concat(chunks).toString('utf8'))
    if (!parsed || typeof parsed !== 'object' || Array.isArray(parsed)) throw new Error('bad')
    return parsed
  } catch {
    throw failure(400, 'الطلب غير صالح.')
  }
}

async function sha256File(filePath) {
  const hash = createHash('sha256')
  for await (const chunk of createReadStream(filePath)) hash.update(chunk)
  return hash.digest('hex')
}

async function queryTailscaleStatus(systemService) {
  const tailscale = systemService ? installedTailscaleBinary() : 'tailscale'
  const result = {
    available: false,
    backendState: 'Unknown',
    online: false,
    dnsName: '',
    ips: [],
    loginHint: '',
    tailnetLockEnabled: false,
    serveConfigured: false,
    serveTargets: [],
    peersCount: 0,
    error: null,
  }
  try {
    const { stdout } = await execute(tailscale, ['status', '--json'], { windowsHide: true, timeout: 4000, maxBuffer: 512 * 1024 })
    const status = JSON.parse(stdout)
    result.available = true
    result.backendState = status.BackendState ?? 'Unknown'
    result.online = status.Self?.Online === true
    result.dnsName = (status.Self?.DNSName ?? '').replace(/\.$/, '')
    result.ips = Array.isArray(status.Self?.TailscaleIPs) ? status.Self.TailscaleIPs.filter((ip) => ip.startsWith('100.')) : []
    result.peersCount = status.Peer ? Object.keys(status.Peer).length : 0
    const userId = String(status.Self?.UserID ?? '')
    const login = status.User?.[userId]?.LoginName ?? ''
    if (login) {
      // Mask login slightly in status? Keep domain or short mask? Show masked or handle safely (never log it)
      const [localPart, domainPart] = login.split('@')
      result.loginHint = domainPart ? `${localPart.slice(0, 2)}***@${domainPart}` : '***'
    }
    try {
      const { stdout: lockOut } = await execute(tailscale, ['lock', 'status', '--json'], { windowsHide: true, timeout: 3000, maxBuffer: 128 * 1024 })
      const lock = JSON.parse(lockOut)
      result.tailnetLockEnabled = lock.Enabled === true
    } catch {}
    try {
      const { stdout: serveOut } = await execute(tailscale, ['serve', 'status', '--json'], { windowsHide: true, timeout: 3000, maxBuffer: 128 * 1024 })
      const serve = JSON.parse(serveOut)
      const webKeys = serve.Web ? Object.keys(serve.Web) : []
      result.serveConfigured = webKeys.length > 0
      result.serveTargets = webKeys
    } catch {}
  } catch {
    result.error = 'unavailable'
  }
  return result
}

export async function startAdminChannel({
  config,
  configPath,
  projectDir,
  files,
  drive,
  media,
  desktop,
  auth,
  audit,
  authPolicy,
  production,
  tailnetLock,
  startedAt,
  serviceAdmin,
}) {
  const runtimeDir = path.resolve(config.runtime)
  await fs.mkdir(runtimeDir, { recursive: true })
  const secret = randomBytes(32).toString('base64url')
  const pipeId = serviceAdmin?.backend ?? config.adminPipeId ?? `ps-${config.port}-${process.pid}-${randomUUID().slice(0, 8)}`
  const pipePath = process.platform === 'win32'
    ? `\\\\.\\pipe\\PrivateRemoteControl-Admin-${pipeId}`
    : path.join(runtimeDir, `${pipeId}.sock`)
  const channelFile = config.adminChannelFile ?? path.join(runtimeDir, 'admin-channel.json')

  const sseClients = new Set()
  let tsCache = { ts: 0, value: null }
  let apkCache = { mtimeMs: 0, name: '', value: null }

  async function getTailscaleCached() {
    if (config.skipTailscaleProbe) {
      return {
        available: Boolean(config.tailscale?.host),
        backendState: config.tailscale?.host ? 'Running' : 'Stopped',
        online: Boolean(config.tailscale?.host),
        dnsName: config.tailscale?.host ?? '',
        ips: [],
        loginHint: config.tailscale?.login ? config.tailscale.login.slice(0, 2) + '***' : '',
        tailnetLockEnabled: false,
        serveConfigured: Boolean(config.tailscale?.host),
        serveTargets: config.tailscale?.host ? [`${config.tailscale.host}:${config.tailscale.port ?? 443}`] : [],
        peersCount: 0,
        error: null,
      }
    }
    if (tsCache.value && Date.now() - tsCache.ts < 5000) return tsCache.value
    const value = await queryTailscaleStatus(Boolean(serviceAdmin))
    tsCache = { ts: Date.now(), value }
    return value
  }

  async function getApkReleaseInfo() {
    const distDir = path.join(projectDir, 'dist')
    let releaseName = 'Private-Remote-Control.apk'
    try {
      const txt = (await fs.readFile(path.join(distDir, 'release-name.txt'), 'utf8')).trim()
      if (/^Private Remote Control [0-9]+\.[0-9]+\.[0-9]+\.apk$/.test(txt)) releaseName = txt
    } catch {}
    const apkPath = path.join(distDir, releaseName)
    const stat = await fs.stat(apkPath).catch(() => null)
    if (!stat?.isFile()) {
      return { available: false, name: releaseName, version: '', size: 0, sha256: '', installUrl: '' }
    }
    if (apkCache.name === releaseName && apkCache.mtimeMs === stat.mtimeMs && apkCache.value) {
      return apkCache.value
    }
    const sha256 = await sha256File(apkPath)
    const versionMatch = /([0-9]+\.[0-9]+\.[0-9]+)/.exec(releaseName)
    const host = config.tailscale?.host ?? ''
    const port = config.tailscale?.port ?? 443
    const installUrl = host ? `https://${host}${port === 443 ? '' : ':' + port}/install` : ''
    const info = {
      available: true,
      name: releaseName,
      version: versionMatch ? versionMatch[1] : '',
      size: stat.size,
      sha256,
      installUrl,
    }
    apkCache = { mtimeMs: stat.mtimeMs, name: releaseName, value: info }
    return info
  }

  let configWrites = Promise.resolve()

  function persistConfigMutation(mutator, apply = () => {}) {
    const write = configWrites.then(async () => {
      if (configPath) {
        const raw = JSON.parse(await fs.readFile(configPath, 'utf8'))
        mutator(raw)
        const next = configPath + '.' + randomUUID() + '.next'
        try {
          await fs.writeFile(next, JSON.stringify(raw, null, 2), { flag: 'wx', mode: 0o600 })
          if (serviceAdmin) await serviceAdmin.protectConfig(next)
          else await protectPath(next, { strict: true })
          await whileHeld(() => fs.rename(next, configPath))
        } finally {
          await fs.unlink(next).catch(() => {})
        }
      }
      apply()
    })
    configWrites = write.catch(() => {})
    return write
  }

  // The laptop owns its display name; paired phones read it from /api/info. `allowed` re-checks the caller at write time.
  async function setLaptopName(value, { by = 'Windows (local admin)', allowed = async () => {} } = {}) {
    const name = cleanLaptopName(value)
    if (!name) throw failure(400, 'اكتب اسم من حرف لـ 60 حرف في سطر واحد.')
    await allowed()
    await persistConfigMutation((raw) => { raw.laptopName = name }, () => { config.laptopName = name })
    audit.log('system', 'info', `اسم اللاب بقى: ${name}`, { by })
    return { laptopName: name }
  }

  const onAuditEvent = (event) => {
    const payload = `event: ${event.type}\ndata: ${JSON.stringify(event.data)}\n\n`
    for (const client of sseClients) {
      try { client.write(payload) } catch { sseClients.delete(client) }
    }
  }
  audit.bus.on('event', onAuditEvent)

  const server = http.createServer(async (request, response) => {
    try {
      const provided = request.headers['x-admin-secret']
      if (!constantEqual(provided, secret)) {
        return json(response, { error: 'قناة الإدارة المحلية مرفوضة.' }, 403)
      }
      const url = new URL(request.url, 'http://admin.local')
      const pathname = url.pathname

      if (request.method === 'GET' && pathname === '/admin/tailnet/pending') {
        return json(response, tailnetLock.pending())
      }
      if (request.method === 'POST' && pathname === '/admin/tailnet/sign') {
        const { nodeKey } = await readJson(request, 1024)
        const approver = process.env.USERNAME || process.env.USER || 'local-admin'
        return json(response, await tailnetLock.sign(nodeKey, { deviceName: 'Windows (local admin)', approver }, () => {
          if (response.destroyed) throw failure(403, 'قناة الإدارة المحلية اتقفلت.')
        }))
      }

      if (request.method === 'GET' && pathname === '/admin/events') {
        response.writeHead(200, {
          'Content-Type': 'text/event-stream; charset=utf-8',
          'Cache-Control': 'no-store',
          Connection: 'keep-alive',
        })
        response.write(`event: hello\ndata: ${JSON.stringify({ ok: true, ts: Date.now() })}\n\n`)
        sseClients.add(response)
        const heartbeat = setInterval(() => {
          try { response.write(': keepalive\n\n') } catch {}
        }, 15000)
        request.once('close', () => {
          clearInterval(heartbeat)
          sseClients.delete(response)
          if (sseClients.size === 0) desktop.ensureFallbackIndicator()
        })
        return
      }

      if (request.method === 'GET' && pathname === '/admin/status') {
        const lockScreenBinary = path.join(process.env.ProgramFiles || 'C:\\Program Files',
          'PrivateRemoteControl', 'SessionHost', 'PrivateRemoteControlDesktop.exe')
        const [identity, tailscale, desktopReady, driveReady, transcodeReady, apk, devices, lockScreenBinaryStat] = await Promise.all([
          auth.ensureServerIdentity(),
          getTailscaleCached(),
          desktop.available(),
          drive.ready(),
          media.ready(),
          getApkReleaseInfo(),
          auth.listDevices(),
          process.platform === 'win32' ? fs.stat(lockScreenBinary).catch(() => null) : null,
        ])
        const sess = desktop.listSessions()
        const rdp = config.desktop?.windows
          ? {
            configured: true,
            host: config.desktop.windows.host ?? '',
            port: config.desktop.windows.port ?? 33489,
            fingerprint: config.desktop.windows.fingerprint ?? '',
            nlaRequired: true,
          }
          : { configured: false, host: '', port: 33489, fingerprint: '', nlaRequired: true }
        return json(response, {
          status: 'running',
          pid: process.pid,
          startedAt,
          uptimeSec: Math.floor((Date.now() - startedAt) / 1000),
          device: config.laptopName ?? config.device ?? 'اللابتوب',
          laptopName: config.laptopName ?? null,
          localPort: config.port,
          tailscalePort: config.tailscale?.port ?? 10000,
          tailscaleHost: config.tailscale?.host ?? tailscale.dnsName,
          tailscale,
          serverFingerprint: identity.fingerprint,
          shortServerFingerprint: identity.shortFingerprint,
          desktopReady,
          lockScreenServiceInstalled: lockScreenBinaryStat?.isFile() === true,
          driveConnected: driveReady,
          transcodeReady,
          rdp,
          apk,
          devicesCount: devices.length,
          trustedCount: devices.filter((d) => d.trusted).length,
          activeSessionsCount: sess.sessions.length,
          pendingApprovalsCount: sess.approvals.length,
          authPolicy: {
            requireDeviceKey: authPolicy.requireDeviceKey,
            allowLegacyClients: authPolicy.allowLegacyClients,
            maxDevices: authPolicy.maxDevices,
          },
        })
      }

      if (request.method === 'GET' && pathname === '/admin/devices') {
        return json(response, { devices: await auth.listDevices(), maxDevices: authPolicy.maxDevices })
      }

      if (request.method === 'GET' && pathname === '/admin/pair/status') {
        return json(response, await auth.getPairingStatus())
      }

      if (request.method === 'POST' && pathname === '/admin/pair/create') {
        const body = await readJson(request)
        return json(response, await auth.createAdminPairingCode({ trustOnPair: body.trustOnPair === true }))
      }

      if (request.method === 'POST' && pathname === '/admin/pair/cancel') {
        return json(response, await auth.cancelPairingCode())
      }

      const trustMatch = /^\/admin\/devices\/([^/]+)\/trust$/.exec(pathname)
      if (request.method === 'POST' && trustMatch) {
        const body = await readJson(request)
        return json(response, await auth.setDeviceTrust(decodeURIComponent(trustMatch[1]), body.trusted === true))
      }

      const revokeMatch = /^\/admin\/devices\/([^/]+)\/revoke$/.exec(pathname)
      if (request.method === 'POST' && revokeMatch) {
        return json(response, await auth.revokeDevice(decodeURIComponent(revokeMatch[1])))
      }

      if (request.method === 'GET' && pathname === '/admin/sessions') {
        return json(response, desktop.listSessions())
      }

      const endMatch = /^\/admin\/sessions\/([^/]+)\/end$/.exec(pathname)
      if (request.method === 'POST' && endMatch) {
        return json(response, desktop.endSession(decodeURIComponent(endMatch[1])))
      }

      const voMatch = /^\/admin\/sessions\/([^/]+)\/view-only$/.exec(pathname)
      if (request.method === 'POST' && voMatch) {
        const body = await readJson(request)
        return json(response, desktop.setViewOnly(decodeURIComponent(voMatch[1]), body.viewOnly === true))
      }

      const appMatch = /^\/admin\/approvals\/([^/]+)\/decide$/.exec(pathname)
      if (request.method === 'POST' && appMatch) {
        const body = await readJson(request)
        return json(response, await desktop.decideApproval(
          decodeURIComponent(appMatch[1]),
          body.decision === 'approve' ? 'approve' : 'reject',
          body.trust === true,
        ))
      }

      if (request.method === 'POST' && pathname === '/admin/laptop-name') {
        const { name } = await readJson(request)
        return json(response, await setLaptopName(name))
      }

      if (request.method === 'GET' && pathname === '/admin/storage') {
        return json(response, await files.storageSummary())
      }

      if (request.method === 'POST' && pathname === '/admin/storage/root-writable') {
        const body = await readJson(request)
        const updated = files.setRootWritable(body.id, body.writable === true)
        await persistConfigMutation((raw) => {
          const target = Array.isArray(raw.roots) ? raw.roots.find((r) => r.id === updated.id) : null
          if (target) target.writable = updated.writable
        }).catch(() => {})
        audit.log('system', 'info', `تم تعديل صلاحية المجلد (${updated.label}) إلى ${updated.writable ? 'قراءة وكتابة' : 'قراءة فقط'}.`, updated)
        return json(response, updated)
      }

      if (request.method === 'GET' && pathname === '/admin/transfers') {
        return json(response, audit.transfersSnapshot())
      }

      if (request.method === 'GET' && pathname === '/admin/trash') {
        return json(response, { entries: await files.trashEntries({ trusted: true }) })
      }

      if (request.method === 'POST' && pathname === '/admin/trash/restore') {
        const body = await readJson(request)
        const res = await files.mutate('restore', { root: body.root, id: body.id }, { trusted: true })
        audit.log('system', 'info', 'تمت استعادة عنصر من سلة المحذوفات.', { root: body.root })
        return json(response, res)
      }

      if (request.method === 'POST' && pathname === '/admin/trash/delete') {
        const body = await readJson(request)
        const res = await files.deleteTrashEntry(body.root, body.id)
        audit.log('system', 'warn', 'تم حذف عنصر نهائيًا من سلة المحذوفات.', { root: body.root })
        return json(response, res)
      }

      if (request.method === 'GET' && pathname === '/admin/logs') {
        return json(response, {
          logs: audit.listLogs({
            category: url.searchParams.get('category') ?? '',
            severity: url.searchParams.get('severity') ?? '',
            limit: url.searchParams.get('limit') ?? 200,
          }),
        })
      }

      if (request.method === 'POST' && pathname === '/admin/auth/policy') {
        const body = await readJson(request)
        const changes = {}
        const { allowLegacyClients, maxDevices } = body
        if (production && allowLegacyClients === true) throw failure(403, 'Device signatures are required.')
        if (maxDevices !== undefined) {
          if (!Number.isInteger(maxDevices) || maxDevices < 1 || maxDevices > 10) {
            throw failure(400, 'حد الأجهزة لازم يكون من 1 لـ 10.')
          }
          changes.maxDevices = maxDevices
        }
        if (typeof allowLegacyClients === 'boolean') changes.allowLegacyClients = allowLegacyClients
        if (Object.keys(changes).length) {
          await persistConfigMutation((raw) => {
            raw.auth = { ...(raw.auth ?? {}), ...changes }
            if (changes.allowLegacyClients !== undefined) raw.auth.requireDeviceKey = true
          }, () => Object.assign(authPolicy, changes))
        }
        if (changes.allowLegacyClients !== undefined) {
          audit.log('security', 'info', `تم تحديث وضع توافق أندرويد 1.1.5 إلى: ${allowLegacyClients ? 'مفعّل' : 'مقفل (مفتاح جهاز فقط)'}.`)
        }
        if (changes.maxDevices !== undefined) {
          audit.log('security', 'info', `حد الأجهزة المقترنة بقى ${maxDevices}.`)
        }
        return json(response, { requireDeviceKey: authPolicy.requireDeviceKey, allowLegacyClients: authPolicy.allowLegacyClients, maxDevices: authPolicy.maxDevices })
      }

      return json(response, { error: 'مسار الإدارة غير موجود.' }, 404)
    } catch (error) {
      const status = error.status ?? 500
      const message = error.status ? error.message : 'تعذّر تنفيذ أمر الإدارة.'
      if (!response.headersSent) json(response, { error: message }, status)
      else response.destroy()
    }
  })

  if (process.platform !== 'win32') {
    await fs.unlink(pipePath).catch(() => {})
  }
  await new Promise((resolve, reject) => {
    server.once('error', reject)
    server.listen(pipePath, resolve)
  })

  const channelMeta = {
    pipePath: serviceAdmin ? `\\\\.\\pipe\\PrivateRemoteControl-Admin-${serviceAdmin.frontend}` : pipePath,
    secret,
    pid: process.pid,
    port: config.port,
    startedAt,
  }
  const holding = channelFile + '.' + randomUUID() + '.next'
  await fs.writeFile(holding, JSON.stringify(channelMeta, null, 2), { flag: 'wx', mode: 0o600 })
  await whileHeld(() => fs.rename(holding, channelFile))
  await protectPath(channelFile)

  return {
    pipePath,
    secret,
    channelFile,
    setLaptopName,
    hasExternalStopBar: () => sseClients.size > 0,
    close: async () => {
      audit.bus.off('event', onAuditEvent)
      for (const client of sseClients) {
        try { client.end() } catch {}
      }
      sseClients.clear()
      await new Promise((resolve) => server.close(resolve))
      await fs.unlink(channelFile).catch(() => {})
      if (process.platform !== 'win32') await fs.unlink(pipePath).catch(() => {})
    },
  }
}
