import http from 'node:http'
import fs from 'node:fs/promises'
import path from 'node:path'
import os from 'node:os'
import { randomUUID } from 'node:crypto'
import { fileURLToPath } from 'node:url'
import { pipeline } from 'node:stream/promises'
import { makeFiles, type, failure, chunkSize, textLimit } from './files.mjs'
import { credentialsFile, makeDrive } from './drive.mjs'
import { makeDesktop, watchWindowsSignInPower } from './desktop/desktop.mjs'
import { makeUacAlerts, trustedController, watchUacAlerts } from './desktop/uac-alerts.mjs'
import { isTaskPath, taskError } from './desktop/tasks.mjs'
import { makeTaskRoutes } from './desktop/task-routes.mjs'
import { makeMedia } from './media.mjs'
import { createServiceAclProtector, logConsoleToFile, makeAudit, useServiceInheritance } from './audit.mjs'
import { makeAuth } from './auth.mjs'
import { protectLocalState, readLocalConfig, serviceConfig } from './config.mjs'
import { startAdminChannel } from './admin.mjs'
import { makeTailnetLock } from './tailnet-lock.mjs'
import { defaultHealthBridge, makeHealthAlerts } from './desktop/health-alerts.mjs'
import { waitMs } from './long-poll.mjs'
import { isPhoneRelayPath, makePhoneRelay } from './phone-relay.mjs'
import { startScheduledServer } from './desktop/boot-server.mjs'

const directory = path.dirname(fileURLToPath(import.meta.url))
const deliverables = new Map([
  ['/install', { name: 'Private-Remote-Control.apk', mime: 'application/vnd.android.package-archive', attachment: true }],
  ['/preview', { name: 'Private-Remote-Control-preview.png', mime: 'image/png', attachment: false }],
])

function json(response, data, status = 200, extraHeaders = {}) {
  response.writeHead(status, {
    'Content-Type': 'application/json; charset=utf-8',
    'Cache-Control': 'no-store',
    ...extraHeaders,
  })
  response.end(JSON.stringify(data))
}

async function readJson(request, limit = 65536) {
  const size = Number(request.headers['content-length'])
  if (!size || size > limit) throw failure(size > limit ? 413 : 400, 'حجم الطلب غير صالح.')
  let total = 0
  const chunks = []
  for await (const chunk of request) {
    total += chunk.length
    if (total > limit) throw failure(413, 'حجم الطلب كبير.')
    chunks.push(chunk)
  }
  let result
  try { result = JSON.parse(Buffer.concat(chunks).toString('utf8')) }
  catch { throw failure(400, 'الطلب مش مفهوم.') }
  if (!result || typeof result !== 'object' || Array.isArray(result)) throw failure(400, 'الطلب مش مفهوم.')
  return result
}

function publicError(error, where = '') {
  if (error.status) return [error.status, error.message, error.details ?? null]
  const errors = {
    ENOENT: [404, 'العنصر اختفى أو اتنقل.'],
    ENOTDIR: [404, 'المجلد مش موجود.'],
    EACCES: [403, 'ويندوز منع الوصول للعنصر.'],
    EPERM: [403, 'العنصر مقفول أو ويندوز منع الوصول.'],
    EEXIST: [409, 'فيه ملف أو مجلد بنفس الاسم.'],
    ENOSPC: [507, 'المساحة على اللابتوب مش كفاية.'],
    EBUSY: [409, 'العنصر مفتوح في برنامج تاني.'],
  }
  if (!errors[error.code] && error.code !== 'ECONNRESET' && error.code !== 'ERR_STREAM_PREMATURE_CLOSE') {
    // Name the route and the error's own text so an unexpected failure can be traced.
    console.error([where, error.code ?? error.name, error.message].filter(Boolean).join(' '))
  }
  return errors[error.code] ?? [500, 'العملية وقفت. جرّب تاني.']
}

function rangeFor(value, size) {
  const match = /^bytes=(\d*)-(\d*)$/.exec(value)
  if (!match || (!match[1] && !match[2]) || size === 0) return
  const start = match[1] ? Number(match[1]) : Math.max(0, size - Number(match[2]))
  const end = match[1] && match[2] ? Math.min(size - 1, Number(match[2])) : size - 1
  if (Number.isSafeInteger(start) && Number.isSafeInteger(end) && start <= end && start < size) return { start, end }
}

function disposition(name, attachment, asciiFallback = false) {
  const encoded = encodeURIComponent(name.toWellFormed()).replace(/[!'()*]/g, (character) => '%' + character.charCodeAt(0).toString(16))
  const fallback = asciiFallback ? `; filename="${name}"` : ''
  return (attachment ? 'attachment' : 'inline') + fallback + "; filename*=UTF-8''" + encoded
}

async function streamFile(request, response, files, root, relative, download, { nextNonce = '', audit, deviceName = '' } = {}) {
  const item = await files.resolve(root, relative)
  if (!item.stat.isFile()) throw failure(400, 'اختار ملف.')
  const classification = type(item.name)
  const attachment = download || classification.kind === 'file'
  const contentType = attachment ? 'application/octet-stream' : classification.mime
  const file = await fs.open(item.target, 'r')
  const transferId = request.method !== 'HEAD' ? randomUUID() : null
  let sentBytes = 0
  try {
    const current = await file.stat()
    if (!current.isFile() || files.version(current) !== files.version(item.stat)) {
      throw failure(409, 'الملف اتغير. افتحه من جديد.')
    }
    const size = current.size
    const tag = files.version(current)
    const lastModified = new Date(current.mtimeMs).toUTCString()
    const headers = {
      'Content-Type': contentType,
      'Content-Disposition': disposition(item.name, attachment),
      'Cache-Control': 'private, no-store',
      'Accept-Ranges': 'bytes',
      'Last-Modified': lastModified,
      ETag: tag,
    }
    if (nextNonce) headers['X-Auth-Next-Nonce'] = nextNonce
    const requestedRange = request.headers.range
    const ifRange = request.headers['if-range']
    const useRange = requestedRange && (!ifRange || ifRange === tag || ifRange === lastModified)
    const range = useRange ? rangeFor(requestedRange, size) : undefined
    if (useRange && !range) {
      response.writeHead(416, { ...headers, 'Content-Range': `bytes */${size}` })
      response.end()
      return
    }
    if (range) headers['Content-Range'] = `bytes ${range.start}-${range.end}/${size}`
    const totalLength = range ? range.end - range.start + 1 : size
    headers['Content-Length'] = totalLength
    response.writeHead(range ? 206 : 200, headers)
    if (request.method === 'HEAD' || size === 0) {
      response.end()
      return
    }
    if (transferId && audit && totalLength >= 65536) {
      audit.startTransfer({ id: transferId, direction: 'download', name: item.name, root, totalBytes: totalLength, deviceName })
    }
    const stream = file.createReadStream(range)
    if (transferId && audit && totalLength >= 65536) {
      let lastReport = 0
      stream.on('data', (chunk) => {
        sentBytes += chunk.length
        const now = Date.now()
        if (now - lastReport > 250) {
          lastReport = now
          audit.updateTransfer(transferId, sentBytes)
        }
      })
    }
    await pipeline(stream, response)
    if (transferId && audit && totalLength >= 65536) {
      audit.updateTransfer(transferId, sentBytes)
      audit.finishTransfer(transferId, 'completed')
    }
  } catch (error) {
    if (transferId && audit) audit.finishTransfer(transferId, 'failed')
    throw error
  } finally {
    await file.close()
  }
}

export async function serve(config, {
  configPath = null, uacSnapshot, uacAnswer, tailnetCommand, production = false, beforeLogon = false, useWindowsDesktop = true,
  serviceAdmin,
} = {}) {
  const startedAt = Date.now()
  const audit = makeAudit()
  const tailnetLock = makeTailnetLock({ audit, run: tailnetCommand,
    enabled: Boolean(tailnetCommand || (process.platform === 'win32' && config.tailscale && !config.demo && !config.skipTailscaleProbe)),
  })
  const healthAlerts = makeHealthAlerts({
    audit,
    bridge: config.healthBridge === undefined ? defaultHealthBridge() : config.healthBridge,
  })
  const files = await makeFiles(config)
  const drive = makeDrive({ config, files })
  const media = makeMedia({ ffmpegPath: config.ffmpeg })
  const authState = config.desktop?.state ?? path.join(config.runtime, 'desktop')

  const authPolicy = {
    requireDeviceKey: production || config.auth?.requireDeviceKey !== false,
    allowLegacyClients: !production && config.auth?.allowLegacyClients === true,
    // Owner-chosen ceiling on paired devices, 1..10 (owner 2026-11-30).
    maxDevices: Math.min(10, Math.max(1, Number.isInteger(config.auth?.maxDevices) ? config.auth.maxDevices : 10)),
  }

  let desktop
  let phoneRelay
  let admin = null
  const auth = makeAuth({
    state: authState,
    audit,
    maxDevices: () => authPolicy.maxDevices,
    nonceTtlMs: config.auth?.nonceTtlMs,
    clockSkewMs: config.auth?.clockSkewMs,
    cooldownMs: config.auth?.cooldownMs,
    sessionTokenTtlMs: config.auth?.sessionTokenTtlMs,
    onDeviceInvalidated: (deviceId, reason) => {
      desktop?.terminateByDevice(deviceId, reason)
      phoneRelay?.invalidate(deviceId, reason)
      uacAlerts.invalidate(deviceId)
      tailnetLock.invalidate(deviceId)
      healthAlerts.invalidate(deviceId)
    },
  })
  const identity = await auth.ensureServerIdentity()
  phoneRelay = makePhoneRelay({ audit, serverFingerprint: identity.fingerprint })

  const uacAlerts = makeUacAlerts({
    auth, audit, isViewOnly: (id) => desktop.isDeviceViewOnly(id),
    submitAnswer: uacAnswer, readSnapshot: uacSnapshot,
  })
  desktop = makeDesktop({
    binary: config.desktop?.binary,
    args: config.desktop?.args,
    state: authState,
    auth,
    audit,
    approvalTimeoutMs: config.desktop?.approvalTimeoutMs ?? 30_000,
    hasExternalStopBar: () => Boolean(admin?.hasExternalStopBar()),
    testMode: !useWindowsDesktop || Boolean(config.demo && config.desktop?.test),
    systemService: Boolean(serviceAdmin),
    onSecureViewer: uacAlerts.setViewer,
    onSecureInput: uacAlerts.control,
    onViewOnly: uacAlerts.invalidate,
  })
  await desktop.getSessionHistory()
  const plainInstall = process.env.LOCALAPPDATA && path.join(process.env.LOCALAPPDATA, 'Private Remote Control')
  const taskInstall = serviceAdmin?.installRoot ??
    (plainInstall && directory.toLowerCase() === path.join(plainInstall, 'app').toLowerCase() ? plainInstall : directory)
  const taskRoutes = makeTaskRoutes({
    desktop, auth, audit, installDirectory: taskInstall, binary: config.desktop?.binary,
    args: config.desktop?.args, systemService: Boolean(serviceAdmin), testMode: config.desktop?.test === true,
  })

  const clientPort = config.port
  const hostname = config.tailscale?.host?.toLowerCase()
  const publicPort = config.tailscale?.port ?? 443
  const remoteHost = publicPort === 443 ? hostname : hostname + ':' + publicPort
  const login = config.tailscale?.login?.toLowerCase()
  if (config.tailscale && (!/^[a-z0-9.-]+\.ts\.net$/.test(hostname ?? '') || !login)) throw new Error('Invalid Tailscale configuration')

  // As LocalSystem the file routes reach every folder, so only a trusted phone may use them.
  function requireServiceFileAccess(trusted) {
    if (serviceAdmin && !trusted) throw failure(403, 'الملفات متاحة للأجهزة الموثوقة فقط. / Files are open to trusted devices only.')
  }

  const app = http.createServer(async (request, response) => {
    if (request.method === 'GET' && request.url?.split('?', 1)[0] === '/api/desktop/stream') {
      const attempt = randomUUID()
      console.log(new Date().toISOString() + ' Desktop stream requested: ' + attempt)
      response.once('close', () => {
        if (!response.headersSent || response.statusCode !== 200) {
          const result = response.headersSent ? 'HTTP ' + response.statusCode : 'client disconnected before response'
          console.warn(new Date().toISOString() + ' Desktop stream failed: ' + attempt + ' (' + result + ')')
        }
      })
    }
    const host = request.headers.host?.toLowerCase()
    const local = [`127.0.0.1:${clientPort}`, `localhost:${clientPort}`].includes(host)
    const privateNetwork = !!hostname && (host === remoteHost || (publicPort === 443 && host === hostname + ':443'))
    const origin = (privateNetwork ? 'https://' : 'http://') + host
    response.setHeader('Content-Security-Policy', "default-src 'self'; img-src 'self' blob:; media-src 'self' blob:; style-src 'self'; font-src 'self'; script-src 'self'; connect-src 'self'; frame-src 'self'; object-src 'none'; base-uri 'none'; frame-ancestors 'self'; form-action 'none'")
    response.setHeader('Referrer-Policy', 'no-referrer')
    response.setHeader('X-Content-Type-Options', 'nosniff')
    response.setHeader('Cross-Origin-Resource-Policy', 'same-origin')
    response.setHeader('Permissions-Policy', 'camera=(), microphone=(), geolocation=()')
    let taskRequest = isTaskPath(request.url?.split('?', 1)[0] ?? '')
    try {
      if (privateNetwork) {
        const identity = request.headers['tailscale-user-login']
        if (!login || typeof identity !== 'string' || identity.toLowerCase() !== login) {
          audit.log('security', 'warn', 'تم رفض طلب بدون هوية تيل سكيل مطابقة.')
          throw failure(403, 'افتح التطبيق من حساب تيل سكيل المسموح.')
        }
      } else if (production || !local || config.local === false) {
        throw failure(403, 'افتح التطبيق من عنوانه المحدد.')
      }
      const url = new URL(request.url, origin)
      taskRequest = isTaskPath(url.pathname)
      if (url.origin !== origin) throw failure(403, 'عنوان الطلب غير صالح.')
      const get = request.method === 'GET' || request.method === 'HEAD'
      const deliverable = deliverables.get(url.pathname)
      if (get && deliverable && privateNetwork) {
        let name = deliverable.name
        const dist = path.join(directory, 'dist')
        if (url.pathname === '/install') {
          const release = (await fs.readFile(path.join(dist, 'release-name.txt'), 'utf8').catch((error) => {
            if (error.code === 'ENOENT') return ''
            throw error
          })).trim()
          if (release && !/^Private Remote Control [0-9]+\.[0-9]+\.[0-9]+\.apk$/.test(release)) {
            throw new Error('Invalid Android release filename')
          }
          if (release) name = release
        }
        const file = await fs.open(path.join(dist, name), 'r')
        try {
          const stat = await file.stat()
          response.writeHead(200, {
            'Content-Length': stat.size, 'Content-Type': deliverable.mime,
            'Content-Disposition': disposition(name, deliverable.attachment, deliverable.attachment), 'Cache-Control': 'private, no-store',
          })
          if (request.method === 'HEAD') response.end()
          else await pipeline(file.createReadStream(), response)
        } finally { await file.close() }
        return
      }
      if (request.headers['sec-fetch-site'] === 'cross-site' || request.headers['sec-fetch-site'] === 'same-site') {
        throw failure(403, 'افتح التطبيق مباشرة.')
      }

      const allowLegacy = !production && (authPolicy.allowLegacyClients || !authPolicy.requireDeviceKey)

      // Unauthenticated bootstrap endpoints (still require Tailscale identity + X-Private-Remote-Control + Origin for POST)
      if (url.pathname === '/api/auth/challenge' && (request.method === 'POST' || request.method === 'GET')) {
        if (request.headers['x-private-remote-control'] !== '1' || (!get && request.headers.origin !== origin)) {
          throw failure(403, 'الطلب لازم يطلع من التطبيق.')
        }
        return json(response, await auth.issueChallenge())
      }

      if (request.method === 'POST' && (url.pathname === '/api/auth/pair' || url.pathname === '/api/desktop/pair')) {
        if (request.headers['x-private-remote-control'] !== '1' || request.headers.origin !== origin) {
          throw failure(403, 'الطلب لازم يطلع من التطبيق.')
        }
        if (url.pathname === '/api/desktop/pair' && !privateNetwork && !(config.demo && config.desktop?.test)) {
          throw failure(403, 'اتصل من شبكة تيل سكيل الخاصة.')
        }
        const body = await readJson(request, 16384)
        const paired = url.pathname === '/api/desktop/pair'
          ? await desktop.pair(body, { allowLegacyPair: allowLegacy || Boolean(config.demo && config.desktop?.test) })
          : await auth.pair(body, { allowLegacyPair: allowLegacy })
        return json(response, paired)
      }

      const root = url.searchParams.get('root')
      const relative = url.searchParams.get('path') ?? ''

      // /api/file: enforce device-key challenge-response by default; allow legacy Android 1.1.5 only when flag is enabled
      if (get && url.pathname === '/api/file') {
        const authCtx = await auth.authenticateRequest(request, url, { allowLegacy })
        requireServiceFileAccess(authCtx.device?.trusted === true)
        await streamFile(request, response, files, root, relative, url.searchParams.has('download'), {
          nextNonce: authCtx.nextNonce ?? '',
          audit,
          deviceName: authCtx.device?.deviceName ?? '',
        })
        return
      }

      if (request.headers['x-private-remote-control'] !== '1' || (!get && request.headers.origin !== origin)) {
        throw failure(403, 'الطلب لازم يطلع من التطبيق.')
      }

      // Authenticate EVERY remaining /api/* endpoint with device-key challenge-response (or legacy flag)
      const isDesktopRoute = url.pathname.startsWith('/api/desktop/')
      const isTailnetRoute = url.pathname.startsWith('/api/tailnet/')
      const isPhoneRoute = isPhoneRelayPath(url.pathname)
      const isHealthRoute = url.pathname.startsWith('/api/health/')
      if ((isTailnetRoute || isPhoneRoute || isHealthRoute) && !privateNetwork) throw failure(403, 'اتصل من شبكة تيل سكيل الخاصة.')
      if (isDesktopRoute && !privateNetwork && !(config.demo && config.desktop?.test)) {
        throw failure(403, 'اتصل من شبكة تيل سكيل الخاصة.')
      }

      const isLongPollRoute = request.method === 'GET' &&
        ['/api/desktop/uac-alerts', '/api/tailnet/pending', '/api/health/alerts'].includes(url.pathname)
      const authCtx = await auth.authenticateRequest(request, url, {
        allowLegacy,
        requireDesktopKeyIfLegacy: isDesktopRoute,
        deferNextNonce: isLongPollRoute,
        requireSignature: production || isPhoneRoute || isTailnetRoute || isHealthRoute || isTaskPath(url.pathname) || url.pathname === '/api/laptop-name' || url.pathname === '/api/thumb' || url.pathname === '/api/desktop/uac-alerts' ||
          url.pathname.startsWith('/api/desktop/uac-alerts/') || ['/api/desktop/resume', '/api/desktop/end'].includes(url.pathname) ||
          (url.pathname === '/api/desktop/ping' && url.searchParams.has('lease')),
      })
      const trusted = authCtx.device?.trusted === true
      const ownRoute = isDesktopRoute || isTailnetRoute || isPhoneRoute || isHealthRoute ||
        ['/api/info', '/api/laptop-name', '/api/auth/session'].includes(url.pathname)
      if (!ownRoute) requireServiceFileAccess(trusted)
      const extraHeaders = authCtx.nextNonce ? { 'X-Auth-Next-Nonce': authCtx.nextNonce } : {}
      const replyNonceHeaders = () => ({ 'X-Auth-Next-Nonce': auth.issueNextNonce() })

      if (isPhoneRoute) {
        await phoneRelay.route({ request, response, url, privateNetwork, authCtx, json, readJson })
        return
      }

      if (isTailnetRoute) {
        if (!trusted || authCtx.device.platform !== 'android') throw failure(403, 'الطلب ده متاح لموبايل موثوق فقط.')
        if (request.method === 'GET' && url.pathname === '/api/tailnet/pending') {
          const result = await tailnetLock.read(authCtx.device.id, url.searchParams.get('after'), response, waitMs(url))
          if (!result || response.destroyed) return
          const live = await auth.getDeviceById(authCtx.device.id)
          if (!live?.trusted || live.platform !== 'android') throw failure(403, 'الطلب ده متاح لموبايل موثوق فقط.')
          return json(response, result, 200, replyNonceHeaders())
        }
        if (request.method === 'POST' && url.pathname === '/api/tailnet/sign') {
          const deviceId = authCtx.device.id
          if (desktop.isDeviceViewOnly(deviceId)) throw failure(403, 'الجلسة في وضع العرض فقط.')
          const { nodeKey } = await readJson(request, 1024)
          const result = await tailnetLock.sign(nodeKey, { deviceId, deviceName: authCtx.device.deviceName }, async () => {
            const live = await auth.getDeviceById(deviceId)
            if (!live?.trusted || live.platform !== 'android' || desktop.isDeviceViewOnly(deviceId) || response.destroyed) {
              throw failure(403, 'الموافقة محتاجة جهاز موثوق له صلاحية التحكم.')
            }
          })
          return json(response, result, 200, extraHeaders)
        }
      }

      if (isHealthRoute) {
        const phoneOnly = 'تنبيهات صحة الحاسوب متاحة لهاتف موثوق فقط.'
        const eligiblePhone = (device) => !authCtx.legacy && trustedController(device) && device.platform === 'android'
        const requireHealthAccess = (device) => {
          if (!eligiblePhone(device)) throw failure(403, phoneOnly)
          if (device.viewOnly === true || device.canControl === false || desktop.isDeviceViewOnly(device.id)) {
            throw failure(403, 'الجلسة في وضع العرض فقط.')
          }
        }
        requireHealthAccess(authCtx.device)
        const deviceId = authCtx.device.id
        // Trust and control permissions can change while the request is open.
        const requireLivePhone = async () => {
          requireHealthAccess(await auth.getDeviceById(deviceId))
          if (response.destroyed) throw failure(403, phoneOnly)
        }
        if (request.method === 'GET' && url.pathname === '/api/health/alerts') {
          const result = await healthAlerts.read(deviceId, url.searchParams.get('after'), response, waitMs(url))
          if (!result || response.destroyed) return
          await requireLivePhone()
          return json(response, result, 200, replyNonceHeaders())
        }
        if (request.method === 'POST' && url.pathname === '/api/health/command') {
          const body = await readJson(request, 1024)
          const result = await healthAlerts.command(body, authCtx.device, requireLivePhone)
          return json(response, result, 200, extraHeaders)
        }
      }

      // Exchange a signed request for a short-lived device-bound session token (e.g. for media player range streams)
      if (!production && request.method === 'POST' && url.pathname === '/api/auth/session') {
        if (authCtx.legacy) throw failure(403, 'مفتاح الجهاز مطلوب لإنشاء جلسة.')
        const issued = auth.issueSessionToken(authCtx.device)
        return json(response, { ...issued, deviceId: authCtx.device.id, trusted }, 200, extraHeaders)
      }

      if (get && url.pathname === '/api/thumb') {
        const item = await files.resolve(root, relative)
        if (!item.stat.isFile()) throw failure(400, 'اختار ملف.')
        const kind = type(item.name).kind
        if (kind !== 'image' && kind !== 'video') throw failure(400, 'المعاينة للصور والفيديو بس.')
        const jpg = await media.thumbnail(item.target, path.join(config.runtime, 'thumbs'), files.version(item.stat), kind)
        response.writeHead(200, {
          'Content-Type': 'image/jpeg',
          'Content-Length': jpg.length,
          'Cache-Control': 'private, no-store',
          ...extraHeaders,
        })
        response.end(jpg)
        return
      }

      if (get && url.pathname === '/api/transcode') {
        const item = await files.resolve(root, relative)
        if (!item.stat.isFile()) throw failure(400, 'اختار ملف.')
        const kind = type(item.name).kind
        if (kind !== 'video' && kind !== 'audio') throw failure(400, 'التحويل المباشر متاح للصوت والفيديو بس.')
        const start = Number(url.searchParams.get('start') ?? 0)
        const audioIndex = url.searchParams.has('audio') ? Number(url.searchParams.get('audio')) : -1
        if (authCtx.nextNonce) response.setHeader('X-Auth-Next-Nonce', authCtx.nextNonce)
        const tid = randomUUID()
        audit.startTransfer({ id: tid, direction: 'transcode', name: item.name, root, totalBytes: item.stat.size, deviceName: authCtx.device?.deviceName ?? '' })
        try {
          await media.streamTranscode(request, response, item.target, { start, audioIndex, audioOnly: kind === 'audio' })
          audit.finishTransfer(tid, 'completed')
        } catch (err) {
          audit.finishTransfer(tid, 'failed')
          throw err
        }
        return
      }

      if (request.method === 'POST' && url.pathname === '/api/laptop-name') {
        const deviceId = authCtx.device?.id
        const mayRename = async () => {
          const live = deviceId ? await auth.getDeviceById(deviceId) : null
          if (!live?.trusted || desktop.isDeviceViewOnly(deviceId)) throw failure(403, 'تغيير اسم اللاب متاح لجهاز موثوق فقط.')
        }
        if (!privateNetwork || authCtx.legacy || !trusted || !admin) throw failure(403, 'تغيير اسم اللاب متاح لجهاز موثوق فقط.')
        await mayRename()
        const { name } = await readJson(request, 1024)
        return json(response, await admin.setLaptopName(name, { by: authCtx.device.deviceName, allowed: mayRename }), 200, extraHeaders)
      }

      if (get && url.pathname === '/api/info') {
        const identity = await auth.ensureServerIdentity()
        return json(response, {
          device: config.laptopName ?? config.device ?? 'اللابتوب',
          laptopName: config.laptopName ?? null,
          roots: serviceAdmin && !trusted ? [] : await files.roots({ trusted }),
          chunkSize,
          textLimit,
          demo: config.demo === true,
          remote: privateNetwork,
          driveConnected: await drive.ready(),
          transcodeReady: await media.ready(),
          desktopReady: (privateNetwork || (config.demo && config.desktop?.test)) && await desktop.available(),
          rdpReady: Boolean(config.desktop?.windows),
          deviceId: authCtx.device?.id ?? null,
          deviceTrusted: trusted,
          serverFingerprint: identity.fingerprint,
          shortServerFingerprint: identity.shortFingerprint,
          requireDeviceKey: authPolicy.requireDeviceKey,
          allowLegacyClients: authPolicy.allowLegacyClients,
        }, 200, extraHeaders)
      }

      if (isDesktopRoute) {
        if (isTaskPath(url.pathname)) {
          const result = await taskRoutes(request, url.pathname, authCtx, readJson)
          return json(response, result, 200, extraHeaders)
        }
        if (request.method === 'GET' && url.pathname === '/api/desktop/uac-alerts') {
          const alerts = await uacAlerts.read(authCtx.device, url.searchParams.get('after'), response, waitMs(url))
          if (alerts && !response.destroyed) json(response, alerts, 200, replyNonceHeaders())
          return
        }
        if (request.method === 'GET' && url.pathname === '/api/desktop/uac-alerts/image') {
          const jpeg = await uacAlerts.image(authCtx.device, url.searchParams.get('id'))
          response.writeHead(200, {
            'Content-Type': 'image/jpeg', 'Content-Length': jpeg.length,
            'Cache-Control': 'private, no-store', ...extraHeaders,
          })
          response.end(jpeg)
          return
        }
        if (request.method === 'POST' && url.pathname === '/api/desktop/uac-alerts/answer') {
          return json(response, await uacAlerts.answer(authCtx.device, () => readJson(request, 1024)), 200, extraHeaders)
        }
        if (request.method === 'GET' && url.pathname === '/api/desktop/ping') {
          const lease = url.searchParams.get('lease')
          if (lease !== null) desktop.pingStream(authCtx.device, url.searchParams.get('session'), lease)
          return json(response, { ok: true, serverTime: Date.now() }, 200, extraHeaders)
        }
        if (request.method === 'GET' && url.pathname === '/api/desktop/resume') {
          if (app.handingOff) {
            throw failure(503, 'ويندوز بيجهّز سطح المكتب. جرّب تاني. / Windows is preparing the desktop. Try again.', {
              reason: 'console-changed', category: 'console-changed', retryable: true,
            })
          }
          await desktop.resumeStream(response, authCtx.device, url.searchParams.get('session'), request.headers['x-desktop-resume'] ?? '', authCtx.nextNonce)
          return
        }
        if (request.method === 'POST' && url.pathname === '/api/desktop/end') {
          await desktop.endClientStream(authCtx.device, url.searchParams.get('session'))
          return json(response, { ok: true }, 200, extraHeaders)
        }
        if (request.method === 'GET' && url.pathname === '/api/desktop/sessions') {
          return json(response, await desktop.getSessionHistory(), 200, extraHeaders)
        }
        if (request.method === 'GET' && url.pathname === '/api/desktop/windows-sign-in' && config.desktop?.windows) {
          return json(response, config.desktop.windows, 200, extraHeaders)
        }
        if (request.method === 'GET' && url.pathname === '/api/desktop/screens') {
          if (beforeLogon && !serviceAdmin && authCtx.nextNonce && trusted && await desktop.available()) {
            // The background server does not share the console's monitor list.
            return json(response, [{ id: -1, width: 0, height: 0, x: 0, y: 0, primary: true }], 200, extraHeaders)
          }
          return json(response, await desktop.screens(authCtx.device, { signed: Boolean(authCtx.nextNonce) }), 200, extraHeaders)
        }
        if (request.method === 'GET' && url.pathname === '/api/desktop/stream') {
          if (app.handingOff) {
            throw failure(503, 'ويندوز بيجهّز سطح المكتب. جرّب تاني. / Windows is preparing the desktop. Try again.', {
              reason: 'console-changed', category: 'console-changed', retryable: true,
            })
          }
          const uac = url.searchParams.get('uac')
          const signed = Boolean(authCtx.nextNonce)
          if (uac !== null && (!signed || url.searchParams.get('viewOnly') === '1' || !uacAlerts.mayOpen(authCtx.device, uac))) {
            throw failure(410, 'طلب صلاحية المسؤول خلص أو الشاشة المحمية مش متاحة.')
          }
          await desktop.stream(
            response,
            authCtx.device,
            Number(url.searchParams.get('monitor')),
            Number(url.searchParams.get('quality')),
            url.searchParams.get('cursor') === 'local',
            {
              viewOnly: url.searchParams.get('viewOnly') === '1',
              nextNonce: authCtx.nextNonce ?? '',
              protoV2: url.searchParams.get('v') === '2',
              clipboard: url.searchParams.get('clipboard') !== '0',
              signed,
              resumable: url.searchParams.get('resume') === '1',
            },
          )
          return
        }
        if (request.method === 'GET' && url.pathname === '/api/desktop/audio') {
          await desktop.audioStream(response, authCtx.device, url.searchParams.get('session') ?? '', {
            nextNonce: authCtx.nextNonce ?? '',
          })
          return
        }
        if (request.method === 'POST' && url.pathname === '/api/desktop/mic') {
          await desktop.micStream(request, response, authCtx.device, url.searchParams.get('session') ?? '', {
            nextNonce: authCtx.nextNonce ?? '',
          })
          return
        }
        if (request.method === 'GET' && url.pathname === '/api/desktop/screenshot') {
          const mon = url.searchParams.has('monitor') ? Number(url.searchParams.get('monitor')) : 0
          const png = await desktop.screenshot(authCtx.device, mon)
          response.writeHead(200, {
            'Content-Type': 'image/png',
            'Content-Length': png.length,
            'Cache-Control': 'no-store',
            ...extraHeaders,
          })
          response.end(png)
          return
        }
        if (request.method === 'POST' && url.pathname === '/api/desktop/input') {
          return json(response, desktop.input(authCtx.device, await readJson(request, 48000), {
            signed: Boolean(authCtx.nextNonce),
          }), 200, extraHeaders)
        }
        if (request.method === 'POST' && url.pathname === '/api/desktop/control') {
          return json(response, await desktop.control(authCtx.device, await readJson(request, 16384)), 200, extraHeaders)
        }
        if (request.method === 'GET' && url.pathname === '/api/desktop/clipboard') {
          const since = url.searchParams.has('since') ? Number(url.searchParams.get('since')) : 0
          return json(response, await desktop.clipboardGet(authCtx.device, { since }), 200, extraHeaders)
        }
        if (request.method === 'POST' && url.pathname === '/api/desktop/clipboard') {
          const body = await readJson(request, 14 * 1024 * 1024)
          return json(response, await desktop.clipboardSet(authCtx.device, body), 200, extraHeaders)
        }
        throw failure(404, 'الصفحة مش موجودة.')
      }

      if (get && url.pathname === '/api/list') {
        const paged = url.searchParams.get('paged') === '1'
          || url.searchParams.has('limit')
          || url.searchParams.has('cursor')
          || url.searchParams.has('kind')
          || url.searchParams.has('q')
          || url.searchParams.has('sort')
        if (paged) {
          return json(response, await files.listPage(root, relative, {
            kind: url.searchParams.get('kind') ?? '',
            query: url.searchParams.get('q') ?? '',
            sort: url.searchParams.get('sort') ?? 'name',
            dir: url.searchParams.get('dir') ?? '',
            cursor: url.searchParams.get('cursor') ?? 0,
            limit: url.searchParams.get('limit') ?? 200,
            trusted,
          }), 200, extraHeaders)
        }
        return json(response, await files.list(root, relative, { trusted }), 200, extraHeaders)
      }

      if (get && url.pathname === '/api/media/context') {
        const ctx = await files.mediaContext(root, relative)
        return json(response, { ...ctx, transcodeReady: await media.ready() }, 200, extraHeaders)
      }

      if (get && url.pathname === '/api/trash') {
        return json(response, await files.trashEntries({ trusted }), 200, extraHeaders)
      }

      if (get && url.pathname === '/api/text') {
        const item = await files.resolve(root, relative)
        if (!item.stat.isFile() || type(item.name).kind !== 'text' || item.stat.size > textLimit) {
          throw failure(400, 'المعاينة النصية لحد ١ ميجابايت.')
        }
        const file = await fs.open(item.target, 'r')
        try {
          if (files.version(await file.stat()) !== files.version(item.stat)) throw failure(409, 'الملف اتغير.')
          const buffer = Buffer.alloc(item.stat.size)
          const { bytesRead } = await file.read(buffer, 0, buffer.length, 0)
          let value
          try { value = new TextDecoder('utf-8', { fatal: true, ignoreBOM: true }).decode(buffer.subarray(0, bytesRead)) }
          catch { throw failure(400, 'الترميز ده مش مدعوم في محرر النصوص.') }
          return json(response, { value, revision: files.version(item.stat) }, 200, extraHeaders)
        } finally { await file.close() }
      }

      if (request.method === 'POST' && url.pathname === '/api/upload/start') {
        if (desktop.isDeviceViewOnly(authCtx.device?.id)) throw failure(403, 'الجلسة في وضع العرض فقط.')
        const body = await readJson(request)
        const started = await files.uploadStart(body, { trusted })
        if (!started.complete) {
          audit.startTransfer({
            id: body.id, direction: 'upload', name: body.name, root: body.root, totalBytes: body.size,
            deviceName: authCtx.device?.deviceName ?? '',
          })
          if (started.offset > 0) audit.updateTransfer(body.id, started.offset)
        }
        return json(response, started, 200, extraHeaders)
      }

      if (request.method === 'PUT' && url.pathname === '/api/upload/part') {
        if (desktop.isDeviceViewOnly(authCtx.device?.id)) throw failure(403, 'الجلسة في وضع العرض فقط.')
        const uploadId = url.searchParams.get('id')
        const res = await files.uploadPart(uploadId, Number(url.searchParams.get('offset')), Number(request.headers['content-length']), request, { trusted })
        audit.updateTransfer(uploadId, res.offset)
        return json(response, { offset: res.offset, complete: res.complete }, 200, extraHeaders)
      }

      if (request.method === 'POST' && url.pathname === '/api/upload/finish') {
        if (desktop.isDeviceViewOnly(authCtx.device?.id)) throw failure(403, 'الجلسة في وضع العرض فقط.')
        const { id: uploadId } = await readJson(request)
        const res = await files.uploadFinish(uploadId, { trusted })
        audit.updateTransfer(uploadId, res.offset)
        audit.finishTransfer(uploadId, 'completed')
        return json(response, res, 200, extraHeaders)
      }

      if (request.method === 'POST' && url.pathname === '/api/drive/phone') {
        return json(response, await drive.phone(await readJson(request)), 200, extraHeaders)
      }

      if (request.method === 'POST' && url.pathname === '/api/drive/laptop') {
        return json(response, await drive.laptop(await readJson(request)), 200, extraHeaders)
      }

      const mutation = /^\/api\/(mkdir|rename|move|trash|restore|text)$/.exec(url.pathname)
      if (request.method === 'POST' && mutation) {
        return json(
          response,
          await files.mutate(mutation[1], await readJson(request, mutation[1] === 'text' ? textLimit * 6 + 65536 : 65536), { trusted }),
          200,
          extraHeaders,
        )
      }

      throw failure(404, 'الصفحة مش موجودة.')
    } catch (error) {
      if (response.headersSent) response.destroy()
      else if (!response.destroyed) {
        const taskFailure = taskRequest && error.status === 403 && !error.details?.category
        const [status, message, details] = publicError(
          taskFailure ? taskError('forbidden') : error,
          `${request.method} ${request.url?.split('?')[0] ?? ''}`,
        )
        json(response, details ? { error: message, ...details } : { error: message }, status)
      }
    }
  })

  // The phone mic (and the screen/audio streams) are long-lived authenticated requests; Node's
  // default 5-minute requestTimeout would cut them. Headers still time out (headersTimeout),
  // and every route authenticates before it reads a body.
  app.requestTimeout = 0

  await new Promise((resolve, reject) => {
    app.once('error', reject)
    app.listen(config.port, '127.0.0.1', resolve)
  })

  if (config.admin !== false) {
    admin = await startAdminChannel({
      config,
      configPath,
      projectDir: directory,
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
    })
    app.admin = admin
    const origClose = app.close.bind(app)
    app.close = (cb) => {
      const webClosed = new Promise((resolve) => origClose(resolve))
      Promise.all([webClosed, admin.close().catch(() => {})]).then(([error]) => cb?.(error))
      return app
    }
  }

  const closeServer = app.close.bind(app)
  app.hasDesktopWork = desktop.hasWork
  app.close = (callback) => {
    phoneRelay.close()
    return closeServer(callback)
  }

  app.once('close', tailnetLock.watch())
  app.once('close', healthAlerts.close)
  if (useWindowsDesktop && process.platform === 'win32' && !config.demo) {
    const stopMicrophoneRestore = desktop.restoreMicrophone()
    if (stopMicrophoneRestore) app.once('close', stopMicrophoneRestore)
    const stopWindowsSignInPower = watchWindowsSignInPower({ ...config.desktop, audit, systemService: Boolean(serviceAdmin) })
    if (stopWindowsSignInPower) app.once('close', stopWindowsSignInPower)
  }
  if (uacSnapshot || (useWindowsDesktop && process.platform === 'win32' && !config.demo && config.desktop?.binary)) {
    const watching = new AbortController()
    void watchUacAlerts(uacAlerts, watching.signal, uacSnapshot, { log: uacSnapshot ? null : console })
    app.once('close', () => watching.abort())
  }

  audit.log('system', 'info', `بدأ تشغيل الخادم المحلي على 127.0.0.1:${config.port}.`, {
    requireDeviceKey: authPolicy.requireDeviceKey,
    allowLegacyClients: authPolicy.allowLegacyClients,
  })
  return app
}

export function serverOptions(args) {
  const service = args[0] === '--service'
  const beforeLogon = args[0] === '--before-logon'
  if (service && (args.length !== 2 || !path.isAbsolute(args[1]) || args[1].startsWith('--'))) {
    throw new Error('--service requires one explicit absolute configuration path.')
  }
  const filename = path.resolve(args[service || beforeLogon ? 1 : 0] ?? path.join(directory, 'config.local.json'))
  return { service, beforeLogon, filename }
}

export function startServerMode({ service, start, runtime, beforeLogon, scheduled = startScheduledServer }) {
  return service ? start() : scheduled({ start, runtime, beforeLogon })
}

function superviseShutdown(shutdown) {
  let stopping = false
  const stop = async () => {
    if (stopping) return
    stopping = true
    await shutdown()
  }
  // Windows has no graceful SIGTERM for a console-less child. The native host
  // closes the only writer of this private stdin pipe on Stop or Shutdown.
  process.stdin.once('end', stop)
  process.stdin.resume()
  process.once('SIGTERM', stop)
  process.once('SIGINT', stop)
}

async function runServer(options) {
  const { service, beforeLogon, filename } = options
  let config
  let serviceAdmin
  if (service) {
    const { PRC_SERVICE_ROOT: root, PRC_SERVICE_DATA: data, PRC_SERVICE_OWNER: ownerSid,
      PRC_ADMIN_FRONTEND: frontend, PRC_ADMIN_BACKEND: backend } = process.env
    if (process.platform !== 'win32' || !root || !data || !/^prc-[a-f0-9]{32}$/.test(frontend ?? '') ||
        !/^prc-[a-f0-9]{32}$/.test(backend ?? '')) throw new Error('Start service mode with the installed native host.')
    const allowed = [path.join(data, '..', 'config.local.json'), path.join(root, 'app', 'config.local.json')]
    if (!allowed.some((candidate) => candidate.toLowerCase() === filename.toLowerCase())) {
      throw new Error('Service configuration path is outside the installed roots.')
    }
    logConsoleToFile(path.join(data, 'logs'))
    config = serviceConfig(await readLocalConfig(filename), { root, data, ownerSid })
    const protect = createServiceAclProtector()
    await protectLocalState(filename, config, { service, protect })
    serviceAdmin = { frontend, backend, installRoot: root, protectConfig: (next) => protect(next, { ownerSid, ownerRead: true }) }
    useServiceInheritance()
  } else {
    config = await readLocalConfig(filename)
    await protectLocalState(filename, config)
  }
  const drivePath = config.driveCredentials ?? credentialsFile()
  config.excluded = [...(config.excluded ?? []), directory, ...(drivePath ? [path.dirname(drivePath)] : [])]
  if (config.device === 'hostname') config.device = os.hostname()
  const app = await startServerMode({
    service,
    runtime: config.runtime,
    beforeLogon,
    async start() {
      const app = await serve(config, { configPath: filename, beforeLogon, production: true, serviceAdmin })
      console.log('Private Remote Control listening on port ' + config.port + (beforeLogon ? ' (before logon)' : ''))
      return app
    },
  })
  if (service) superviseShutdown(async () => {
    // Stop accepting requests and cancel long polls/streams that would otherwise
    // delay shutdown indefinitely. The Job Object is the final bounded fallback.
    const closed = new Promise((resolve) => app.close(resolve))
    app.closeAllConnections()
    await closed
    process.stdin.pause()
  })
}

if (process.argv[1] && path.resolve(process.argv[1]) === fileURLToPath(import.meta.url)) {
  try {
    await runServer(serverOptions(process.argv.slice(2)))
  } catch (error) {
    if (process.argv[2] !== '--service') throw error
    console.error('Private Remote Control service startup failed: ' + (error.code ?? error.name))
    process.exit(1)
  }
}
