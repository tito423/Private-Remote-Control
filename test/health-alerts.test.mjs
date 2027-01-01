import test from 'node:test'
import assert from 'node:assert/strict'
import fs from 'node:fs'
import fsp from 'node:fs/promises'
import http from 'node:http'
import os from 'node:os'
import path from 'node:path'
import { EventEmitter, once } from 'node:events'
import { generateKeyPairSync, sign as cryptoSign } from 'node:crypto'
import { fileURLToPath } from 'node:url'
import { makeAudit } from '../audit.mjs'
import { serviceConfig } from '../config.mjs'
import { defaultHealthBridge, HEALTH_COMMANDS, makeHealthAlerts } from '../desktop/health-alerts.mjs'
import { serve } from '../server.mjs'

const fixtureScript = fileURLToPath(new URL('../desktop/fixture.mjs', import.meta.url))

function fakeResponse() {
  const response = new EventEmitter()
  response.destroyed = false
  response.close = () => {
    response.destroyed = true
    response.emit('close')
  }
  return response
}

function alertId(ms, hex = 'a1b2c3') {
  return String(ms).padStart(13, '0') + '-' + hex
}

function makeValidAlert(ms, overrides = {}) {
  const id = overrides.id ?? alertId(ms, overrides.hex ?? 'a1b2c3')
  const raw = {
    id,
    time: Math.floor(ms / 1_000),
    title: 'ارتفعت حرارة المعالج',
    message: 'الحرارة الآن 93 درجة\nالمروحة تعمل بأقصى سرعة',
    priority: 4,
    tags: ['thermometer'],
    actions: [{ label: 'الحالة الآن', command: 'status' }],
    ...overrides,
  }
  delete raw.hex
  return raw
}

async function writeAlertAtomically(alertsDir, alert, { bom = false } = {}) {
  const tmp = path.join(alertsDir, `${alert.id}.tmp`)
  const target = path.join(alertsDir, `${alert.id}.json`)
  const text = (bom ? '\uFEFF' : '') + JSON.stringify(alert)
  await fsp.writeFile(tmp, text, 'utf8')
  await fsp.rename(tmp, target)
}

async function makeBridgeDir(t) {
  const tempRoot = await fsp.realpath(os.tmpdir())
  const base = await fsp.mkdtemp(path.join(tempRoot, 'prc-health-'))
  t.after(async () => {
    await fsp.rm(base, { recursive: true, force: true }).catch(() => {})
  })
  const bridge = path.join(base, 'bridge')
  const alertsDir = path.join(bridge, 'alerts')
  const commandsDir = path.join(bridge, 'commands')
  await fsp.mkdir(alertsDir, { recursive: true })
  await fsp.mkdir(commandsDir, { recursive: true })
  return { base, bridge, alertsDir, commandsDir }
}

async function freePort() {
  const srv = http.createServer().listen(0, '127.0.0.1')
  await once(srv, 'listening')
  const { port } = srv.address()
  await new Promise((resolve) => srv.close(resolve))
  return port
}

function adminRequest(pipePath, secret, method, reqPath, body) {
  return new Promise((resolve, reject) => {
    const payload = body !== undefined ? JSON.stringify(body) : null
    const headers = { 'X-Admin-Secret': secret }
    if (payload !== null) {
      headers['Content-Type'] = 'application/json'
      headers['Content-Length'] = Buffer.byteLength(payload)
    }
    const req = http.request({ socketPath: pipePath, path: reqPath, method, headers }, (res) => {
      const chunks = []
      res.on('data', (chunk) => chunks.push(chunk))
      res.on('end', () => {
        const text = Buffer.concat(chunks).toString('utf8')
        let data = null
        try { data = JSON.parse(text) } catch { data = text }
        resolve({ status: res.statusCode, headers: res.headers, data })
      })
    })
    req.on('error', reject)
    if (payload !== null) req.write(payload)
    req.end()
  })
}

function tailscaleRequest({
  port,
  host = 'laptop.tailnet.ts.net:10000',
  login = 'owner@example.invalid',
  method = 'GET',
  reqPath,
  headers = {},
  body = null,
  stream = false,
}) {
  return new Promise((resolve, reject) => {
    const reqHeaders = {
      Host: host,
      'X-Private-Remote-Control': '1',
      ...headers,
    }
    if (login) reqHeaders['Tailscale-User-Login'] = login
    if (method !== 'GET' && method !== 'HEAD' && !reqHeaders.Origin) {
      reqHeaders.Origin = `https://${host}`
    }
    let payload = null
    if (body !== null) {
      payload = typeof body === 'string' || Buffer.isBuffer(body) ? body : JSON.stringify(body)
      if (!reqHeaders['Content-Type']) reqHeaders['Content-Type'] = 'application/json'
      reqHeaders['Content-Length'] = Buffer.byteLength(payload)
    }
    const req = http.request({ host: '127.0.0.1', port, path: reqPath, method, headers: reqHeaders }, (res) => {
      if (stream) {
        res.resume()
        resolve({ status: res.statusCode, headers: res.headers, close: () => req.destroy() })
        return
      }
      const chunks = []
      res.on('data', (chunk) => chunks.push(chunk))
      res.on('end', () => {
        const text = Buffer.concat(chunks).toString('utf8')
        let data = null
        try { data = JSON.parse(text) } catch { data = text }
        resolve({ status: res.statusCode, headers: res.headers, data })
      })
    })
    req.on('error', reject)
    if (payload !== null) req.write(payload)
    req.end()
  })
}

function generateDeviceKey() {
  const { publicKey, privateKey } = generateKeyPairSync('ec', { namedCurve: 'prime256v1' })
  return {
    publicKeyPem: publicKey.export({ format: 'pem', type: 'spki' }).toString('utf8'),
    sign: (payload) => cryptoSign('sha256', payload, privateKey).toString('base64url'),
  }
}

async function startHealthServer(t, { healthBridge, nonceTtlMs, allowLegacyClients = true } = {}) {
  const tempRoot = await fsp.realpath(os.tmpdir())
  const base = await fsp.mkdtemp(path.join(tempRoot, 'prc-health-srv-'))
  t.after(async () => {
    await fsp.rm(base, { recursive: true, force: true }).catch(() => {})
  })
  const shared = path.join(base, 'shared')
  const runtime = path.join(base, 'runtime')
  await fsp.mkdir(shared, { recursive: true })
  await fsp.mkdir(runtime, { recursive: true })
  const port = await freePort()
  const config = {
    port,
    local: false,
    roots: [{ id: 'files', label: 'الملفات', path: shared, writable: true }],
    runtime,
    healthBridge,
    tailscale: { host: 'laptop.tailnet.ts.net', login: 'owner@example.invalid', port: 10000 },
    skipTailscaleProbe: true,
    desktop: {
      binary: process.execPath,
      args: [fixtureScript, '-', path.join(runtime, 'desktop-input.jsonl')],
      state: path.join(runtime, 'desktop-auth'),
      approvalTimeoutMs: 500,
    },
    auth: {
      allowLegacyClients,
      ...(nonceTtlMs ? { nonceTtlMs } : {}),
    },
  }
  const server = await serve(config, { useWindowsDesktop: false })
  t.after(() => new Promise((resolve) => server.close(resolve)))
  const admin = (method, route, body) => adminRequest(server.admin.pipePath, server.admin.secret, method, route, body)

  async function pair({ platform = 'android', trusted = true, deviceName = 'Owner phone' } = {}) {
    const key = generateDeviceKey()
    const { data: { code } } = await admin('POST', '/admin/pair/create', { trustOnPair: trusted })
    const paired = await tailscaleRequest({
      port,
      method: 'POST',
      reqPath: '/api/auth/pair',
      body: { code, publicKey: key.publicKeyPem, platform, deviceName },
    })
    assert.equal(paired.status, 200)
    const { deviceId } = paired.data
    return {
      deviceId,
      key,
      async request(reqPath, method = 'GET', body = null, { nonce, stream = false } = {}) {
        const useNonce = nonce ?? (await tailscaleRequest({ port, method: 'POST', reqPath: '/api/auth/challenge' })).data.nonce
        const timestamp = Date.now()
        const payload = Buffer.from(`${method.toUpperCase()}\n${reqPath}\n${timestamp}\n${useNonce}\n${deviceId}`, 'utf8')
        return tailscaleRequest({
          port,
          method,
          reqPath,
          body,
          stream,
          headers: {
            'X-Device-Id': deviceId,
            'X-Auth-Nonce': useNonce,
            'X-Auth-Timestamp': String(timestamp),
            'X-Auth-Signature': key.sign(payload),
          },
        })
      },
    }
  }

  return { base, port, server, admin, pair }
}

test('defaultHealthBridge and serviceConfig keep the bridge path fixed and off when missing', async (t) => {
  assert.equal(defaultHealthBridge('linux'), null)
  assert.equal(defaultHealthBridge('darwin'), null)
  assert.match(defaultHealthBridge('win32'), /Laptop Health[\\/]bridge$/)

  const ownerSid = 'S-1-5-21-100-200-300-400'
  const cleaned = serviceConfig(
    { healthBridge: 'C:\\attacker\\bridge', roots: [], desktop: {} },
    { data: 'C:\\ProgramData\\PRC\\ServerHost', root: 'C:\\Program Files\\PRC\\ServerHost', ownerSid },
  )
  assert.equal(cleaned.healthBridge, undefined)

  const { base, pair } = await startHealthServer(t, { healthBridge: path.join(os.tmpdir(), 'prc-health-nonexistent-' + Date.now()) })
  assert.ok(base)
  const phone = await pair()
  assert.deepEqual((await phone.request('/api/health/alerts')).data, { enabled: false })
  assert.deepEqual((await phone.request('/api/health/alerts?after=invalid')).data, { enabled: false })
  assert.deepEqual((await phone.request('/api/health/command', 'POST', { command: 'status' })).data, { enabled: false })
})

test('cursor startup skips existing alerts, validates cursor format, and paginates at 20 oldest-first', async (t) => {
  const { bridge, alertsDir } = await makeBridgeDir(t)
  let clock = 1_798_771_200_000
  const audit = makeAudit()
  const health = makeHealthAlerts({ audit, bridge, now: () => clock })
  t.after(() => health.close())

  // Empty folder returns the zero cursor and no alerts.
  const emptyStart = await health.read('dev-1', null, fakeResponse(), 50)
  assert.deepEqual(emptyStart, { enabled: true, cursor: '0000000000000-000000', alerts: [] })

  // Seed 25 valid alerts within the last 30 minutes.
  const seeded = []
  for (let i = 1; i <= 25; i++) {
    const ms = clock - (26 - i) * 1_000
    const alert = makeValidAlert(ms, {
      hex: i.toString(16).padStart(6, '0'),
      title: `تنبيه رقم ${i}`,
      message: `سطر أول ${i}\r\nسطر ثانٍ\tتفصيل`,
      priority: ((i - 1) % 5) + 1,
      extraIgnoredField: 'dropped',
    })
    seeded.push(alert)
    await writeAlertAtomically(alertsDir, alert, { bom: i === 1 })
  }

  // Fresh phone without `after` (or empty `after=""` as LaptopPoll sends first) gets only the newest cursor, no replay.
  const freshNull = await health.read('dev-1', null, fakeResponse(), 50)
  assert.deepEqual(freshNull, { enabled: true, cursor: seeded[24].id, alerts: [] })
  const freshEmpty = await health.read('dev-1', '', fakeResponse(), 50)
  assert.deepEqual(freshEmpty, { enabled: true, cursor: seeded[24].id, alerts: [] })

  // Malformed `after` cursor is rejected with 400.
  for (const badCursor of ['123', '../alerts', '1798771200000-GGGGGG', '1798771200000-a1b2c3.json']) {
    await assert.rejects(() => health.read('dev-1', badCursor, fakeResponse(), 50), { status: 400 })
  }

  // Polling from the zero cursor returns the first 20 oldest alerts with normalized \n and stripped extra fields.
  const page1 = await health.read('dev-1', emptyStart.cursor, fakeResponse(), 50)
  assert.equal(page1.enabled, true)
  assert.equal(page1.alerts.length, 20)
  assert.equal(page1.cursor, seeded[19].id)
  assert.deepEqual(page1.alerts.map((item) => item.id), seeded.slice(0, 20).map((item) => item.id))
  assert.equal(page1.alerts[0].message, 'سطر أول 1\nسطر ثانٍ\tتفصيل')
  assert.equal('extraIgnoredField' in page1.alerts[0], false)

  // Polling from page1.cursor returns the remaining 5 alerts.
  const page2 = await health.read('dev-1', page1.cursor, fakeResponse(), 50)
  assert.equal(page2.alerts.length, 5)
  assert.equal(page2.cursor, seeded[24].id)
  assert.deepEqual(page2.alerts.map((item) => item.id), seeded.slice(20).map((item) => item.id))
})

test('filters out old, oversize, temp, and invalid alert files while logging each broken file only once', async (t) => {
  const { bridge, alertsDir } = await makeBridgeDir(t)
  const clock = 1_798_775_000_000
  const audit = makeAudit()
  const health = makeHealthAlerts({ audit, bridge, now: () => clock })
  t.after(() => health.close())

  const cursor0 = (await health.read('dev-1', '', fakeResponse(), 50)).cursor

  // 1. Old alert (> 30 min ago): skipped quietly without warning audit entry.
  const oldMs = clock - 31 * 60_000
  await writeAlertAtomically(alertsDir, makeValidAlert(oldMs, { hex: '000001' }))

  // 2. Recent filename with expired raw.time (> 30 min ago): skipped quietly without warning audit entry.
  await writeAlertAtomically(alertsDir, makeValidAlert(clock - 10_000, {
    hex: '000002',
    time: Math.floor((clock - 35 * 60_000) / 1_000),
  }))

  // 3. In-progress *.tmp file: ignored silently without warning audit entry.
  await fsp.writeFile(path.join(alertsDir, `${alertId(clock - 9_000, '000003')}.tmp`), '{half-written', 'utf8')

  // 4. Malformed filename in alerts\: skipped and logged once.
  await fsp.writeFile(path.join(alertsDir, 'not-an-alert-id.json'), '{}', 'utf8')

  // 5. Far-future filename (> now + 60 s): skipped, logged once, and must not poison the cursor.
  const futureAlert = makeValidAlert(clock + 10 * 60_000, { hex: 'ffffff' })
  await writeAlertAtomically(alertsDir, futureAlert)

  // 6. Oversize file (> 16 KB): skipped and logged once.
  const oversizeId = alertId(clock - 8_000, '000004')
  await fsp.writeFile(
    path.join(alertsDir, `${oversizeId}.json`),
    JSON.stringify({ ...makeValidAlert(clock - 8_000, { id: oversizeId }), padding: 'x'.repeat(16 * 1024) }),
    'utf8',
  )

  // 7. Malformed JSON, mismatched id, bad priority, bidi override in title, and non-whitelisted action command.
  const brokenJsonId = alertId(clock - 7_000, '000005')
  await fsp.writeFile(path.join(alertsDir, `${brokenJsonId}.json`), '{broken', 'utf8')

  const mismatchFileId = alertId(clock - 6_000, '000006')
  await fsp.writeFile(
    path.join(alertsDir, `${mismatchFileId}.json`),
    JSON.stringify(makeValidAlert(clock - 6_000, { id: alertId(clock - 6_000, '999999') })),
    'utf8',
  )

  await writeAlertAtomically(alertsDir, makeValidAlert(clock - 5_000, { hex: '000007', priority: 9 }))
  await writeAlertAtomically(alertsDir, makeValidAlert(clock - 4_000, { hex: '000008', title: 'عنوان\u202eمخادع' }))
  await writeAlertAtomically(alertsDir, makeValidAlert(clock - 3_000, {
    hex: '000009',
    actions: [{ label: 'أمر غير مسموح', command: 'format' }],
  }))

  // 8. Valid alert with null tags/actions (PowerShell style) and one valid full alert at <= 16 KB.
  const validMinimal = makeValidAlert(clock - 2_000, { hex: '00000a', tags: null, actions: null, message: '' })
  const validFull = makeValidAlert(clock - 1_000, {
    hex: '00000b',
    priority: 5,
    actions: [
      { label: 'الحالة', command: 'status' },
      { label: 'إيقاف الشحن', command: 'stopcharge' },
      { label: 'قفل', command: 'lock' },
      { label: 'إيقاف التشغيل', command: 'shutdown' },
    ],
  })
  await writeAlertAtomically(alertsDir, validMinimal)
  await writeAlertAtomically(alertsDir, validFull)

  const firstRead = await health.read('dev-1', cursor0, fakeResponse(), 50)
  assert.equal(firstRead.alerts.length, 2)
  assert.equal(firstRead.alerts[0].id, validMinimal.id)
  assert.deepEqual(firstRead.alerts[0].tags, [])
  assert.deepEqual(firstRead.alerts[0].actions, [])
  assert.equal(firstRead.alerts[1].id, validFull.id)
  assert.equal(firstRead.cursor, validFull.id)

  const warningsAfterFirst = audit.listLogs({ category: 'system' })
  assert.equal(warningsAfterFirst.length, 8)
  const warnedFiles = new Set(warningsAfterFirst.map((entry) => entry.meta.file))
  assert.equal(warnedFiles.has('not-an-alert-id.json'), true)
  assert.equal(warnedFiles.has(`${futureAlert.id}.json`), true)
  assert.equal(warnedFiles.has(`${oversizeId}.json`), true)

  // Re-reading from cursor0 must not log duplicate warnings for the same broken files.
  const secondRead = await health.read('dev-1', cursor0, fakeResponse(), 50)
  assert.equal(secondRead.alerts.length, 2)
  assert.equal(audit.listLogs({ category: 'system' }).length, 8)
})

test('refuses NTFS junctions or symlinks on bridge subdirectories', { skip: process.platform !== 'win32' }, async (t) => {
  const { base, bridge, alertsDir } = await makeBridgeDir(t)
  const outsideAlerts = path.join(base, 'outside-alerts')
  await fsp.mkdir(outsideAlerts, { recursive: true })
  await fsp.rm(alertsDir, { recursive: true, force: true })
  await fsp.symlink(outsideAlerts, alertsDir, 'junction')

  const health = makeHealthAlerts({ audit: makeAudit(), bridge })
  t.after(() => health.close())
  assert.deepEqual(await health.read('dev-1', null, fakeResponse(), 50), { enabled: false })
})

test('long-poll wakes immediately on atomic alert file arrival, issues fresh nonce, replaces waiter with 409, and re-checks trust', async (t) => {
  const { bridge, alertsDir } = await makeBridgeDir(t)
  const { admin, pair } = await startHealthServer(t, { healthBridge: bridge, nonceTtlMs: 250 })
  const phone = await pair({ deviceName: 'Owner Android' })

  const initial = await phone.request('/api/health/alerts?wait=1')
  assert.equal(initial.status, 200)
  assert.equal(initial.data.enabled, true)
  assert.deepEqual(initial.data.alerts, [])
  const cursor0 = initial.data.cursor

  // Timeout past nonceTtlMs (250 ms) still issues a usable X-Auth-Next-Nonce.
  const timedStart = Date.now()
  const timedOut = await phone.request(
    `/api/health/alerts?after=${encodeURIComponent(cursor0)}&wait=1`,
    'GET',
    null,
    { nonce: initial.headers['x-auth-next-nonce'] },
  )
  assert.equal(timedOut.status, 200)
  assert.ok(Date.now() - timedStart >= 850)
  assert.deepEqual(timedOut.data.alerts, [])
  const freshNonce = timedOut.headers['x-auth-next-nonce']
  assert.ok(freshNonce)
  assert.equal((await phone.request('/api/info', 'GET', null, { nonce: freshNonce })).status, 200)

  // Second concurrent long-poll from same device replaces the older one with 409.
  const olderWait = phone.request(`/api/health/alerts?after=${encodeURIComponent(cursor0)}&wait=10`)
  await new Promise((resolve) => setTimeout(resolve, 60))
  const newerWait = phone.request(`/api/health/alerts?after=${encodeURIComponent(cursor0)}&wait=10`)
  assert.equal((await olderWait).status, 409)

  // Dropping a new alert atomically wakes the waiting request well before the 10 s hold.
  const wakeStarted = Date.now()
  const incoming = makeValidAlert(Date.now(), { hex: 'feed01', title: 'البطارية توقفت عن الشحن' })
  await writeAlertAtomically(alertsDir, incoming)
  const woken = await newerWait
  assert.equal(woken.status, 200)
  assert.ok(Date.now() - wakeStarted < 2_500)
  assert.equal(woken.data.cursor, incoming.id)
  assert.equal(woken.data.alerts.length, 1)
  assert.equal(woken.data.alerts[0].title, 'البطارية توقفت عن الشحن')

  // Untrusting a phone while its long-poll is open wakes and refuses it with 403.
  const revokedWait = phone.request(`/api/health/alerts?after=${encodeURIComponent(woken.data.cursor)}&wait=10`)
  await new Promise((resolve) => setTimeout(resolve, 60))
  assert.equal((await admin('POST', `/admin/devices/${phone.deviceId}/trust`, { trusted: false })).status, 200)
  assert.equal((await revokedWait).status, 403)
})

test('command whitelist, atomic command file write, per-device rate limit, audit log, and unsigned/untrusted/view-only refusals', async (t) => {
  const { bridge, commandsDir } = await makeBridgeDir(t)
  const { port, admin, pair } = await startHealthServer(t, { healthBridge: bridge, allowLegacyClients: true })

  const owner = await pair({ platform: 'android', trusted: true, deviceName: 'هاتف المالك' })
  const secondOwner = await pair({ platform: 'android', trusted: true, deviceName: 'هاتف احتياطي' })
  const untrusted = await pair({ platform: 'android', trusted: false, deviceName: 'هاتف ضيف' })
  const desktopClient = await pair({ platform: 'windows', trusted: true, deviceName: 'حاسوب آخر' })

  // Non-Tailscale request is refused.
  assert.equal((await tailscaleRequest({ port, login: '', reqPath: '/api/health/alerts' })).status, 403)

  // Unsigned requests are refused even when legacy clients are enabled.
  assert.equal((await tailscaleRequest({ port, reqPath: '/api/health/alerts' })).status, 403)
  assert.equal((await tailscaleRequest({
    port, method: 'POST', reqPath: '/api/health/command', body: { command: 'status' },
  })).status, 403)

  // Session token (non-signed) is refused on both routes.
  const session = await owner.request('/api/auth/session', 'POST')
  assert.equal(session.status, 200)
  const sessionHeaders = { 'X-Device-Id': owner.deviceId, 'X-Device-Session': session.data.token }
  assert.equal((await tailscaleRequest({ port, reqPath: '/api/health/alerts', headers: sessionHeaders })).status, 403)
  assert.equal((await tailscaleRequest({
    port, method: 'POST', reqPath: '/api/health/command', headers: sessionHeaders, body: { command: 'status' },
  })).status, 403)

  // Untrusted phone and non-Android device are refused.
  assert.equal((await untrusted.request('/api/health/alerts')).status, 403)
  assert.equal((await untrusted.request('/api/health/command', 'POST', { command: 'status' })).status, 403)
  assert.equal((await desktopClient.request('/api/health/alerts')).status, 403)
  assert.equal((await desktopClient.request('/api/health/command', 'POST', { command: 'status' })).status, 403)

  // View-only desktop session blocks POST /api/health/command without writing a file or burning rate-limit slots.
  const viewing = await owner.request('/api/desktop/stream?monitor=0&quality=1&viewOnly=1', 'GET', null, { stream: true })
  try {
    assert.equal(viewing.status, 200)
    assert.equal((await owner.request('/api/health/command', 'POST', { command: 'status' })).status, 403)
    assert.deepEqual(await fsp.readdir(commandsDir), [])
  } finally {
    viewing.close()
  }
  await new Promise((resolve) => setTimeout(resolve, 60))

  // Invalid commands and extra body keys are rejected with 400.
  for (const invalidBody of [
    {},
    { command: '' },
    { command: 'reboot' },
    { command: 'STATUS' },
    { command: 'status; whoami' },
    { command: '../status' },
    { command: 'status', extra: true },
    ['status'],
  ]) {
    assert.equal((await owner.request('/api/health/command', 'POST', invalidBody)).status, 400)
  }
  assert.deepEqual(await fsp.readdir(commandsDir), [])

  // Observe commands\ with fs.watch to verify atomic .tmp -> .json creation for all 6 whitelisted commands.
  const seenNames = []
  const watch = fs.watch(commandsDir, (_event, filename) => {
    if (filename) seenNames.push(filename)
  })
  t.after(() => watch.close())

  for (const cmd of HEALTH_COMMANDS) {
    const res = await owner.request('/api/health/command', 'POST', { command: cmd })
    assert.equal(res.status, 200)
    assert.deepEqual(res.data, { ok: true })
  }

  const writtenFiles = (await fsp.readdir(commandsDir)).sort()
  assert.equal(writtenFiles.length, HEALTH_COMMANDS.length)
  assert.ok(writtenFiles.every((name) => /^\d{13}-[0-9a-f]{6}\.json$/.test(name)))
  assert.ok(writtenFiles.every((name) => !name.endsWith('.tmp')))
  assert.ok(seenNames.some((name) => name.endsWith('.tmp')), 'expected atomic .tmp staging file before rename')

  const parsedCommands = []
  for (const name of writtenFiles) {
    const content = JSON.parse(await fsp.readFile(path.join(commandsDir, name), 'utf8'))
    assert.equal(content.id + '.json', name)
    assert.equal(content.device, 'هاتف المالك')
    assert.equal(Number.isInteger(content.time), true)
    assert.ok(Math.abs(content.time - Math.floor(Date.now() / 1_000)) <= 10)
    parsedCommands.push(content.command)
  }
  assert.deepEqual(parsedCommands.sort(), [...HEALTH_COMMANDS].sort())

  // Remaining 4 slots in the 10-per-minute window succeed, 11th is refused with 429, while secondOwner still succeeds.
  for (let i = HEALTH_COMMANDS.length; i < 10; i++) {
    assert.equal((await owner.request('/api/health/command', 'POST', { command: 'status' })).status, 200)
  }
  assert.equal((await owner.request('/api/health/command', 'POST', { command: 'status' })).status, 429)
  assert.equal((await secondOwner.request('/api/health/command', 'POST', { command: 'lock' })).status, 200)

  // Verify security audit entries for accepted commands.
  const { data: { logs } } = await admin('GET', '/admin/logs?category=security')
  const audited = logs.filter((entry) => entry.meta?.action === 'health-command')
  assert.equal(audited.length, 11)
  assert.ok(audited.some((entry) => entry.meta.deviceId === owner.deviceId &&
    entry.meta.deviceName === 'هاتف المالك' && entry.meta.command === 'shutdown'))
  assert.ok(audited.some((entry) => entry.meta.deviceId === secondOwner.deviceId &&
    entry.meta.deviceName === 'هاتف احتياطي' && entry.meta.command === 'lock'))
})
