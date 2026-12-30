import test from 'node:test'
import assert from 'node:assert/strict'
import fs from 'node:fs/promises'
import os from 'node:os'
import path from 'node:path'
import http from 'node:http'
import { once } from 'node:events'
import { PassThrough, Readable } from 'node:stream'
import { randomUUID, generateKeyPairSync, sign as cryptoSign } from 'node:crypto'
import { fileURLToPath } from 'node:url'
import { serve } from '../server.mjs'
import { makeDesktop, makePairingCode, CLIPBOARD_TEXT_MAX_BYTES, CLIPBOARD_IMAGE_MAX_BYTES, cleanEvents } from '../desktop/desktop.mjs'
import { DesktopResume } from '../desktop/resume.mjs'
import { desktopPackets } from '../desktop/session-host.mjs'

const PNG_1X1 = Buffer.from(
  'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII=',
  'base64',
)

async function setupServer(t, { trustOnPair = true } = {}) {
  const temp = await fs.realpath(os.tmpdir())
  const base = await fs.mkdtemp(path.join(temp, 'private-server-parity-'))
  t.after(async () => {
    await fs.rm(base, { recursive: true, force: true }).catch(() => {})
  })
  const shared = path.join(base, 'shared')
  const runtime = path.join(base, 'runtime')
  const state = path.join(runtime, 'desktop-state')
  const inputLog = path.join(runtime, 'desktop-input.jsonl')
  await fs.mkdir(shared, { recursive: true })
  await fs.mkdir(state, { recursive: true })

  const reserve = http.createServer().listen(0, '127.0.0.1')
  await once(reserve, 'listening')
  const port = reserve.address().port
  await new Promise((resolve) => reserve.close(resolve))

  const fixture = fileURLToPath(new URL('../desktop/fixture.mjs', import.meta.url))
  const server = await serve({
    port,
    roots: [{ id: 'files', label: 'الملفات', path: shared }],
    runtime,
    demo: true,
    desktop: {
      binary: process.execPath,
      args: [fixture, '-', inputLog],
      state,
      test: true,
      approvalTimeoutMs: 5000,
    },
    auth: { requireDeviceKey: true, allowLegacyClients: false },
    admin: false,
  })
  t.after(() => new Promise((resolve) => server.close(resolve)))

  const address = `http://127.0.0.1:${port}`

  async function pairDevice(deviceName, trusted = trustOnPair) {
    const code = await makePairingCode(state, { trustOnPair: trusted })
    const kp = generateKeyPairSync('ec', { namedCurve: 'prime256v1' })
    const publicKey = kp.publicKey.export({ format: 'pem', type: 'spki' }).toString('utf8')
    const res = await fetch(`${address}/api/auth/pair`, {
      method: 'POST',
      headers: { 'X-Private-Remote-Control': '1', Origin: address, 'Content-Type': 'application/json' },
      body: JSON.stringify({ code, publicKey, deviceName, platform: 'android' }),
    })
    assert.equal(res.status, 200)
    const info = await res.json()

    async function signedFetch(method, urlPath, body, extraHeaders = {}, signal) {
      const chRes = await fetch(`${address}/api/auth/challenge`, {
        method: 'GET',
        headers: { 'X-Private-Remote-Control': '1' },
      })
      assert.equal(chRes.status, 200)
      const { nonce } = await chRes.json()
      const ts = String(Date.now())
      const parsed = new URL(urlPath, address)
      const canonical = `${method.toUpperCase()}\n${parsed.pathname}${parsed.search}\n${ts}\n${nonce}\n${info.deviceId}`
      const sig = cryptoSign('sha256', Buffer.from(canonical, 'utf8'), kp.privateKey).toString('base64url')
      const headers = {
        'X-Private-Remote-Control': '1',
        'X-Device-Id': info.deviceId,
        'X-Auth-Nonce': nonce,
        'X-Auth-Timestamp': ts,
        'X-Auth-Signature': sig,
        ...extraHeaders,
      }
      if (method !== 'GET' && method !== 'HEAD') headers.Origin = address
      if (body !== undefined && typeof body === 'object' && !(body instanceof Buffer)) {
        headers['Content-Type'] = 'application/json'
        body = JSON.stringify(body)
      }
      return fetch(`${address}${urlPath}`, { method, headers, body, signal })
    }

    return { ...info, signedFetch }
  }

  return { base, shared, runtime, state, inputLog, address, port, server, pairDevice }
}

test('Task Manager and theme require trusted device signatures without a screen session', async (t) => {
  const { pairDevice, address, state } = await setupServer(t)
  const owner = await pairDevice('Tasks phone')
  const untrusted = await pairDevice('Untrusted phone', false)
  const request = (client, method, suffix, body) => client.signedFetch(method, '/api/desktop/' + suffix, body)
  const paths = [
    ['GET', 'tasks/processes'], ['GET', 'tasks/apps'], ['GET', 'tasks/performance'],
    ['GET', 'tasks/startup'], ['GET', 'tasks/services'], ['GET', 'tasks/rollback'], ['GET', 'theme'],
    ['GET', 'tasks/window'], ['POST', 'tasks/window'],
    ['POST', 'tasks/kill'], ['POST', 'tasks/priority'], ['POST', 'tasks/start'],
    ['POST', 'tasks/startup'], ['POST', 'tasks/services'], ['POST', 'tasks/rollback'], ['POST', 'theme'],
  ]
  async function forbidden(response) {
    assert.equal(response.status, 403)
    assert.deepEqual(Object.keys(await response.json()).sort(), ['category', 'error'])
  }
  for (const [method, route] of paths)
    await forbidden(await request(untrusted, method, route, method === 'POST' ? {} : undefined))
  const legacyCode = await makePairingCode(state, { trustOnPair: true })
  const pairing = await fetch(address + '/api/desktop/pair', {
    method: 'POST', headers: { 'X-Private-Remote-Control': '1', Origin: address },
    body: JSON.stringify({ code: legacyCode, deviceName: 'Legacy phone' }),
  })
  assert.equal(pairing.status, 200)
  const legacy = await pairing.json()
  assert.ok(legacy.key)
  await forbidden(await fetch(address + '/api/desktop/tasks/processes', {
    headers: { 'X-Private-Remote-Control': '1', 'X-Desktop-Key': legacy.key },
  }))
  assert.equal((await request(owner, 'GET', 'theme')).status, 200)
  const stop = new AbortController()
  try {
    const viewer = await owner.signedFetch('GET', '/api/desktop/stream?viewOnly=1&v=2', undefined, {}, stop.signal)
    assert.equal(viewer.status, 200)
    for (const [method, route] of paths)
      await forbidden(await request(owner, method, route, method === 'POST' ? {} : undefined))
  } finally { stop.abort() }
})

test('Task Manager fixture covers every route, bilingual errors, and safety-return controls', async (t) => {
  const { pairDevice } = await setupServer(t)
  const client = await pairDevice('Fixture phone')
  const results = {}
  async function call(method, path, body, status = 200, category) {
    const response = await client.signedFetch(method, '/api/desktop/' + path, body)
    assert.equal(response.status, status, method + ' ' + path)
    const value = await response.json()
    if (category) {
      assert.equal(value.category, category)
      assert.match(value.error, /[\u0600-\u06ff].* \/ [A-Za-z]/u)
    }
    if (status === 200) results[method + ' ' + path] ??= value
    return value
  }
  const get = (path) => call('GET', path)
  const post = (path, body, status, category) => call('POST', path, body, status, category)
  const { processes } = await get('tasks/processes')
  assert.deepEqual(Object.keys(processes[0]).sort(), ['cpuPercent', 'elevated', 'guard', 'kind', 'memoryBytes',
    'name', 'parentPid', 'path', 'pid', 'responding', 'self', 'sessionId', 'title', 'user'])
  assert.ok(processes.some((row) => row.self && row.guard === 'connection'))
  assert.equal((await get('tasks/apps')).apps[0].name, 'Notepad')
  assert.equal((await get('tasks/performance')).cpu.threads, 16)
  const { items: [item] } = await get('tasks/startup')
  assert.deepEqual(await post('tasks/startup', { id: item.id, enabled: false }), { ok: true })
  assert.equal((await get('tasks/startup')).items[0].enabled, false)
  const { services } = await get('tasks/services')
  assert.equal(services.find(({ name }) => name === 'Schedule').guard, 'critical')
  assert.deepEqual(await get('theme'), { apps: 'light', system: 'dark' })
  assert.deepEqual(await post('theme', { mode: 'toggle' }), { ok: true, apps: 'dark', system: 'dark' })
  assert.deepEqual(await post('theme', { mode: 'light' }), { ok: true, apps: 'light', system: 'light' })
  assert.deepEqual(await post('tasks/start', { command: 'notepad', arguments: '', admin: false }), { ok: true, pid: 5678 })
  const { windows } = await get('tasks/window')
  assert.deepEqual(Object.keys(windows[0]).sort(), ['foreground', 'id', 'process', 'state', 'title'])
  assert.deepEqual(await post('tasks/window', { id: windows[1].id, action: 'restore' }), { ok: true })
  assert.equal((await get('tasks/window')).windows[1].state, 'normal')
  await post('tasks/window', { id: windows[1].id, action: 'delete' }, 400, 'invalid')
  await post('tasks/window', { id: '0x10', action: 'focus' }, 400, 'invalid')
  await post('tasks/window', { id: '999999', action: 'focus' }, 404, 'not-found')
  assert.deepEqual(await post('tasks/window', { id: windows[1].id, action: 'close' }), { ok: true })
  assert.equal((await get('tasks/window')).windows.length, 1)
  const chrome = { pid: 1234, name: 'CHROME.EXE', confirm: true }
  assert.deepEqual(await post('tasks/priority', { ...chrome, priority: 'above' }), { ok: true })
  await post('tasks/kill', { ...chrome, name: 'notepad.exe', tree: true }, 409, 'name-mismatch')
  await post('tasks/kill', { ...chrome, pid: 999, tree: true }, 404, 'not-found')
  await post('tasks/kill', { pid: 4, name: 'System', confirm: true, tree: false, acceptRisk: true }, 403, 'protected')
  await post('tasks/priority', { pid: 4, name: 'System', confirm: true, priority: 'idle' }, 403, 'protected')
  await post('tasks/kill', { ...chrome, tree: false, confirm: false }, 400, 'invalid')
  assert.deepEqual(await post('tasks/kill', { ...chrome, tree: true }), { ok: true, ended: [1235, 1234] })
  assert.ok(!(await get('tasks/processes')).processes.some(({ pid }) => pid === 1234 || pid === 1235))

  await post('tasks/services', { name: 'Schedule', action: 'stop', confirm: true, acceptRisk: true }, 403, 'safety-protected')
  await post('tasks/services', { name: 'FixtureScheduleDependency', action: 'stop', confirm: true, acceptRisk: true }, 403, 'safety-protected')
  assert.deepEqual(await post('tasks/services', { name: 'Schedule', action: 'restart', confirm: true }), { ok: true })
  await post('tasks/services', { name: 'FixtureNonstoppable', action: 'stop', confirm: true }, 403, 'cannot-stop')
  const stopService = { name: 'Tailscale', action: 'stop', confirm: true }
  await post('tasks/services', { ...stopService, acceptRisk: 'true' }, 400, 'accept-risk')
  const stopped = await post('tasks/services', { ...stopService, acceptRisk: true })
  assert.match(stopped.rollbackId, /^[0-9a-f]{32}$/)
  assert.deepEqual(await get('tasks/rollback'), { rollbacks: [{ rollbackId: stopped.rollbackId, rollbackAt: stopped.rollbackAt }] })
  assert.deepEqual(await post('tasks/rollback', { action: 'now', rollbackId: stopped.rollbackId }), { ok: true })
  assert.equal((await get('tasks/services')).services.find(({ name }) => name === 'Tailscale').status, 'running')
  const stoppedAgain = await post('tasks/services', { ...stopService, acceptRisk: true })
  await post('tasks/rollback', { action: 'keep', rollbackId: stoppedAgain.rollbackId })
  assert.equal((await get('tasks/services')).services.find(({ name }) => name === 'Tailscale').status, 'stopped')
  assert.deepEqual(await get('tasks/rollback'), { rollbacks: [] })
  await post('tasks/rollback', { action: 'now', rollbackId: stoppedAgain.rollbackId }, 404, 'not-found')
  const connection = { pid: 902, name: 'tailscaled.exe', confirm: true, tree: false }
  await post('tasks/kill', connection, 400, 'accept-risk')
  const reprioritized = await post('tasks/priority', { ...connection, acceptRisk: true, priority: 'above' })
  assert.ok(reprioritized.rollbackId && reprioritized.rollbackAt)
  const ended = await post('tasks/kill', { ...connection, acceptRisk: true })
  assert.deepEqual(ended.ended, [902])
  assert.ok(ended.rollbackId && ended.rollbackAt)
  for (const path of ['tasks/kill', 'tasks/priority', 'tasks/start', 'tasks/startup', 'tasks/services', 'tasks/rollback', 'theme'])
    await post(path, {}, 400, 'invalid')
  await post('tasks/priority', { ...chrome, priority: 'realtime' }, 400, 'invalid')
  await post('tasks/start', { command: 'notepad\n', arguments: '', admin: false }, 400, 'invalid')
  await post('tasks/start', { command: 'a'.repeat(1025), arguments: '', admin: false }, 400, 'invalid')
  await post('tasks/start', { command: 'notepad', arguments: 'a'.repeat(2049), admin: false }, 400, 'invalid')
  await post('tasks/startup', { id: 'missing', enabled: true }, 404, 'not-found')
  await post('tasks/services', { name: 'missing', action: 'start', confirm: true }, 404, 'not-found')
  await post('theme', { mode: 'dark', padding: 'ش'.repeat(2048) }, 400, 'body-limit')
  await post('theme', '{', 400, 'invalid')
  await call('GET', 'tasks/unknown', undefined, 404, 'not-found')
  if (process.env.PRC_TASK_SAMPLES === '1') console.log('PRC_TASK_SAMPLES ' + JSON.stringify(results))
})

test('desktop resumes the existing helper after a socket drop with a single-use, signed device capability', async (t) => {
  const { pairDevice, inputLog } = await setupServer(t)
  const client = await pairDevice('Resume phone')
  const other = await pairDevice('Another phone')
  const cut = new AbortController()
  const resumedCut = new AbortController()
  t.after(() => { cut.abort(); resumedCut.abort() })
  const res = await client.signedFetch('GET', '/api/desktop/stream?monitor=1&quality=1&v=2&resume=1', undefined, {}, cut.signal)
  assert.equal(res.status, 200)
  const token = res.headers.get('X-Desktop-Resume')
  const ticket = res.headers.get('X-Desktop-Session')
  const lease = res.headers.get('X-Desktop-Lease')
  const stop = () => client.signedFetch('POST', `/api/desktop/end?session=${ticket}`).then((r) => r.text())
  try {
    assert.match(token, /^[\w-]{43}$/)
    assert.equal((await client.signedFetch('GET', `/api/desktop/ping?session=${ticket}&lease=${lease}`)).status, 200)
    assert.equal((await client.signedFetch('POST', '/api/desktop/control', { session: ticket, op: 'quality', quality: 2, fps: 15 })).status, 200)
    const start = performance.now()
    cut.abort()
    const resumePath = `/api/desktop/resume?session=${ticket}`
    const proof = { 'X-Desktop-Resume': token }
    assert.equal((await other.signedFetch('GET', resumePath, undefined, proof)).status, 410)
    let next
    while (performance.now() - start < 3000) {
      next = await client.signedFetch('GET', resumePath, undefined, proof, resumedCut.signal)
      if (next.status !== 409) break
      await next.text()
      await new Promise((resolve) => setTimeout(resolve, 35))
    }
    assert.equal(next?.status, 200)
    assert.equal(next.headers.get('X-Desktop-Session'), ticket)
    assert.notEqual(next.headers.get('X-Desktop-Resume'), token)
    const first = await next.body.getReader().read()
    assert.equal(first.done, false)
    const elapsed = Math.round(performance.now() - start)
    t.diagnostic(`socket abort to resumed bytes: ${elapsed} ms`)
    assert.ok(elapsed < 3000)
    assert.equal((await client.signedFetch('GET', resumePath, undefined, proof)).status, 410)
    assert.equal((await client.signedFetch('GET', `/api/desktop/ping?session=${ticket}&lease=${lease}`)).status, 410)
    const history = await (await client.signedFetch('GET', '/api/desktop/sessions')).json()
    assert.equal(history.active[0].monitor, 1)
    assert.equal(history.active[0].quality, 2)
    assert.equal(history.history.length, 0)
    assert.equal((await client.signedFetch('POST', '/api/desktop/input', { session: ticket, events: [{ op: 'key', key: 0x25, mod: 0 }] })).status, 200)
    assert.match(await fs.readFile(inputLog, 'utf8'), /"control":"release-input"/)
    await stop()
    assert.equal((await client.signedFetch('GET', resumePath, undefined, { 'X-Desktop-Resume': next.headers.get('X-Desktop-Resume') })).status, 410)
  } finally { await stop() }
})

test('view-only rejects input and invalidates the previous resume capability', async (t) => {
  const { pairDevice } = await setupServer(t)
  const client = await pairDevice('View-only phone')
  const cut = new AbortController()
  t.after(() => cut.abort())
  const opened = await client.signedFetch('GET', '/api/desktop/stream?v=2&resume=1', undefined, {}, cut.signal)
  assert.equal(opened.status, 200)
  const session = opened.headers.get('X-Desktop-Session')
  const token = opened.headers.get('X-Desktop-Resume')
  try {
    assert.equal((await client.signedFetch('POST', '/api/desktop/control', { session, op: 'viewOnly', enabled: true })).status, 200)
    assert.equal((await client.signedFetch('POST', '/api/desktop/input', { session, events: [{ op: 'key', key: 0x25, mod: 0 }] })).status, 403)
    assert.equal((await client.signedFetch('GET', `/api/desktop/resume?session=${session}`, undefined, { 'X-Desktop-Resume': token })).status, 410)
  } finally { await (await client.signedFetch('POST', `/api/desktop/end?session=${session}`)).text() }
})

test('a silent connection is detached within five seconds without ending its desktop session', async (t) => {
  const { pairDevice } = await setupServer(t)
  const client = await pairDevice('Silent phone')
  const opened = await client.signedFetch('GET', '/api/desktop/stream?v=2&resume=1')
  assert.equal(opened.status, 200)
  const session = opened.headers.get('X-Desktop-Session')
  const token = opened.headers.get('X-Desktop-Resume')
  const started = performance.now()
  const resumedCut = new AbortController()
  try {
    await assert.rejects(opened.arrayBuffer())
    const elapsed = Math.round(performance.now() - started)
    t.diagnostic(`silent path detached after ${elapsed} ms`)
    assert.ok(elapsed >= 3500 && elapsed < 5000)
    const input = await client.signedFetch('POST', '/api/desktop/input', { session, events: [{ op: 'key', key: 9, mod: 0 }] })
    assert.equal(input.status, 409)
    const resumed = await client.signedFetch('GET', `/api/desktop/resume?session=${session}`, undefined, {
      'X-Desktop-Resume': token,
    }, resumedCut.signal)
    assert.equal(resumed.status, 200)
    assert.equal(resumed.headers.get('X-Desktop-Session'), session)
  } finally {
    resumedCut.abort()
    await (await client.signedFetch('POST', `/api/desktop/end?session=${session}`)).text()
  }
})

test('a desktop capability expires in sixty seconds and is bound to the pairing key', () => {
  const device = { id: 'device', publicKey: 'first key', trusted: true }
  let time = 0
  const resume = new DesktopResume({ device, now: () => time })
  const token = resume.issue()
  resume.detachedUntil = 70_000
  assert.throws(() => resume.resume(null, {}, { ...device, publicKey: 'another key' }, token), { status: 410 })
  assert.throws(() => resume.resume(null, {}, { ...device, trusted: false }, token), { status: 410 })
  time = 60_000
  assert.throws(() => resume.resume(null, {}, device, token), { status: 410 })
})

test('desktop packet framing stays aligned through partial pipe writes', async () => {
  const fixture = Buffer.concat([Buffer.from('000000036a706700000000', 'hex'), Buffer.from('fffffffe000000027b7d', 'hex')])
  const pieces = [...fixture].map((byte) => Buffer.from([byte]))
  const packets = await Array.fromAsync(desktopPackets(Readable.from(pieces)))
  assert.deepEqual(packets.map((packet) => packet.readInt32BE()), [3, 0, -2])
  assert.deepEqual(Buffer.concat(packets), fixture)
})

test('clipboard sync both directions preserves exact Arabic/Unicode, PNG images, and enforces size caps without logging secrets', async (t) => {
  const { runtime, pairDevice } = await setupServer(t, { trustOnPair: true })
  const client = await pairDevice('Owner Phone', true)

  // Review 2026-11-29: no live session = no clipboard, either direction.
  assert.equal((await client.signedFetch('GET', '/api/desktop/clipboard')).status, 409)
  assert.equal((await client.signedFetch('POST', '/api/desktop/clipboard', { kind: 'text', text: 'x' })).status, 409)
  const sessionCtrl = new AbortController()
  t.after(() => sessionCtrl.abort())
  const sessionRes = await client.signedFetch('GET', '/api/desktop/stream?monitor=0&quality=1&v=2', undefined, {}, sessionCtrl.signal)
  assert.equal(sessionRes.status, 200)
  const other = await pairDevice('Other Trusted Phone', true)
  assert.equal((await other.signedFetch('GET', '/api/desktop/clipboard')).status, 409)

  // 1. Phone -> Laptop with exact Arabic, Unicode, emojis, RTL marks, quotes
  const arabicPayload = 'مرحبا بالعالم! 🔐 اختبار الحافظة العربية 100% — «نص دقيق»\nسطر ثاني\tTab\u200F'
  const setRes = await client.signedFetch('POST', '/api/desktop/clipboard', { kind: 'text', text: arabicPayload })
  assert.equal(setRes.status, 200)
  const setJson = await setRes.json()
  assert.equal(setJson.ok, true)
  assert.equal(setJson.kind, 'text')
  assert.ok(setJson.seq >= 1)

  // Read back and verify exact match
  const getRes = await client.signedFetch('GET', '/api/desktop/clipboard')
  assert.equal(getRes.status, 200)
  const getJson = await getRes.json()
  assert.equal(getJson.kind, 'text')
  assert.equal(getJson.text, arabicPayload)
  assert.equal(getJson.bytes, Buffer.byteLength(arabicPayload, 'utf8'))

  // Conditional fetch with matching seq returns unchanged:true
  const sameRes = await client.signedFetch('GET', `/api/desktop/clipboard?since=${getJson.seq}`)
  assert.equal(sameRes.status, 200)
  assert.equal((await sameRes.json()).unchanged, true)

  // 2. Laptop -> Phone: simulate Windows user copying Arabic text
  const laptopText = 'تم النسخ من اللابتوب بنجاح ✓ — Private Remote Control 🚀'
  const clipFile = path.join(runtime, 'mock-clipboard.json')
  await fs.writeFile(clipFile, JSON.stringify({
    seq: getJson.seq + 5,
    kind: 'text',
    text: laptopText,
    bytes: Buffer.byteLength(laptopText, 'utf8'),
  }))
  const pullRes = await client.signedFetch('GET', `/api/desktop/clipboard?since=${getJson.seq}`)
  assert.equal(pullRes.status, 200)
  const pullJson = await pullRes.json()
  assert.equal(pullJson.text, laptopText)
  assert.equal(pullJson.seq, getJson.seq + 5)

  // 3. PNG image sync both directions + reject non-PNG
  const badImgRes = await client.signedFetch('POST', '/api/desktop/clipboard', {
    kind: 'image',
    mime: 'image/png',
    imageBase64: Buffer.from('not-a-real-png-file').toString('base64'),
  })
  assert.equal(badImgRes.status, 400)

  const imgSetRes = await client.signedFetch('POST', '/api/desktop/clipboard', {
    kind: 'image',
    mime: 'image/png',
    imageBase64: PNG_1X1.toString('base64'),
  })
  assert.equal(imgSetRes.status, 200)
  const imgGetRes = await client.signedFetch('GET', '/api/desktop/clipboard')
  assert.equal(imgGetRes.status, 200)
  const imgGetJson = await imgGetRes.json()
  assert.equal(imgGetJson.kind, 'image')
  assert.equal(imgGetJson.mime, 'image/png')
  assert.deepEqual(Buffer.from(imgGetJson.imageBase64, 'base64'), PNG_1X1)

  // 4. Size caps: exact 1 MB UTF-8 succeeds; 1 MB + 1 byte fails with 413
  const exact1Mb = 'a'.repeat(CLIPBOARD_TEXT_MAX_BYTES)
  assert.equal((await client.signedFetch('POST', '/api/desktop/clipboard', { kind: 'text', text: exact1Mb })).status, 200)
  const over1MbAscii = 'a'.repeat(CLIPBOARD_TEXT_MAX_BYTES + 1)
  assert.equal((await client.signedFetch('POST', '/api/desktop/clipboard', { kind: 'text', text: over1MbAscii })).status, 413)
  // Arabic characters are 2 bytes each in UTF-8: 600,000 Arabic chars = 1,200,000 bytes > 1 MB
  const over1MbArabic = 'أ'.repeat(600_000)
  assert.equal((await client.signedFetch('POST', '/api/desktop/clipboard', { kind: 'text', text: over1MbArabic })).status, 413)

  // 5. Image size cap: > 10 MB PNG fails with 413
  const over10MbPng = Buffer.concat([PNG_1X1, Buffer.alloc(CLIPBOARD_IMAGE_MAX_BYTES + 64)])
  const overImgRes = await client.signedFetch('POST', '/api/desktop/clipboard', {
    kind: 'image',
    mime: 'image/png',
    imageBase64: over10MbPng.toString('base64'),
  })
  assert.equal(overImgRes.status, 413)
})

test('clipboard contents are never logged to audit or session history', async (t) => {
  const { makeAudit } = await import('../audit.mjs')
  const { makeAuth } = await import('../auth.mjs')
  const temp = await fs.realpath(os.tmpdir())
  const base = await fs.mkdtemp(path.join(temp, 'private-server-clip-audit-'))
  t.after(() => fs.rm(base, { recursive: true, force: true }).catch(() => {}))

  const audit = makeAudit()
  const auth = makeAuth({ state: base, audit })
  const code = await makePairingCode(base, { trustOnPair: true })
  const kp = generateKeyPairSync('ec', { namedCurve: 'prime256v1' })
  const paired = await auth.pair({
    code,
    publicKey: kp.publicKey.export({ format: 'pem', type: 'spki' }).toString('utf8'),
    deviceName: 'Audit Check Phone',
    platform: 'android',
  })
  const device = await auth.getDeviceById(paired.deviceId)
  const fixture = fileURLToPath(new URL('../desktop/fixture.mjs', import.meta.url))
  const desktop = makeDesktop({
    binary: process.execPath,
    args: [fixture, '-', path.join(base, 'in.jsonl')],
    state: base,
    auth,
    audit,
    testMode: true,
  })
  const secretMarker = 'TOP_SECRET_CLIPBOARD_MARKER_99887766_سري'
  await assert.rejects(desktop.clipboardSet(device, { kind: 'text', text: secretMarker }), (e) => e.status === 409)
  const fakeResponse = new PassThrough()
  fakeResponse.writeHead = () => fakeResponse
  fakeResponse.resume()
  // stream() resolves only when the session ends, so start it and wait until
  // the session is live (the clipboard stops answering 409).
  const streaming = desktop.stream(fakeResponse, device, 0, 1, false, { protoV2: true }).catch(() => {})
  t.after(async () => { fakeResponse.destroy(); await streaming })
  for (let i = 0; i < 100; i++) {
    try { await desktop.clipboardGet(device); break } catch (e) {
      if (e.status !== 409 || i === 99) throw e
      await new Promise((r) => setTimeout(r, 50))
    }
  }
  await desktop.clipboardSet(device, { kind: 'text', text: secretMarker })
  const got = await desktop.clipboardGet(device)
  assert.equal(got.text, secretMarker)

  const logsJson = JSON.stringify(audit.listLogs({ limit: 500 }))
  assert.equal(logsJson.includes(secretMarker), false)
})

test('clipboard sync is OFF and blocked server-side for untrusted devices', async (t) => {
  const { pairDevice } = await setupServer(t, { trustOnPair: false })
  const untrusted = await pairDevice('Guest Phone', false)

  assert.equal((await untrusted.signedFetch('GET', '/api/desktop/clipboard')).status, 403)
  assert.equal((await untrusted.signedFetch('POST', '/api/desktop/clipboard', { kind: 'text', text: 'nope' })).status, 403)
})

test('view-only mode enforces server-side blocking on input, clipboard-write, file-send, privacy, and restart', async (t) => {
  const { pairDevice } = await setupServer(t, { trustOnPair: true })
  const client = await pairDevice('Trusted Phone', true)

  const controller = new AbortController()
  t.after(() => controller.abort())
  const streamRes = await client.signedFetch('GET', '/api/desktop/stream?monitor=0&quality=1&viewOnly=1&v=2', undefined, {}, controller.signal)
  assert.equal(streamRes.status, 200)
  assert.equal(streamRes.headers.get('x-desktop-trusted'), '1')
  assert.equal(streamRes.headers.get('x-desktop-clipboard'), '1')
  const sessionId = streamRes.headers.get('x-desktop-session')
  assert.ok(sessionId)

  // Keyboard/mouse input blocked in view-only
  assert.equal((await client.signedFetch('POST', '/api/desktop/input', {
    session: sessionId,
    events: [{ op: 'key', key: 65, mod: 0 }],
  })).status, 403)

  // Clipboard write blocked in view-only, while read still works for trusted device
  assert.equal((await client.signedFetch('POST', '/api/desktop/clipboard', { kind: 'text', text: 'blocked' })).status, 403)
  assert.equal((await client.signedFetch('GET', '/api/desktop/clipboard')).status, 200)

  // File send (upload) blocked in view-only
  assert.equal((await client.signedFetch('POST', '/api/upload/start', {
    id: randomUUID(), root: 'files', path: '', name: 'blocked.txt', size: 12,
  })).status, 403)

  // Privacy & restart blocked in view-only
  assert.equal((await client.signedFetch('POST', '/api/desktop/control', { session: sessionId, op: 'privacy', enabled: true })).status, 403)
  assert.equal((await client.signedFetch('POST', '/api/desktop/control', { session: sessionId, op: 'restart', confirm: true })).status, 403)
  assert.equal((await client.signedFetch('POST', '/api/desktop/control', { session: sessionId, op: 'shutdown', confirm: true })).status, 403)

  // Toggle viewOnly OFF -> input, clipboard-write, and upload succeed
  const toggleRes = await client.signedFetch('POST', '/api/desktop/control', { session: sessionId, op: 'viewOnly', enabled: false })
  assert.equal(toggleRes.status, 200)
  assert.equal((await toggleRes.json()).viewOnly, false)

  assert.equal((await client.signedFetch('POST', '/api/desktop/input', {
    session: sessionId,
    events: [{ op: 'key', key: 27, mod: 0 }],
  })).status, 200)
  assert.equal((await client.signedFetch('POST', '/api/desktop/clipboard', { kind: 'text', text: 'allowed now' })).status, 200)
  assert.equal((await client.signedFetch('POST', '/api/upload/start', {
    id: randomUUID(), root: 'files', path: '', name: 'allowed.txt', size: 12,
  })).status, 200)

  // Toggle clipboard OFF inside session -> clipboard GET/POST blocked
  assert.equal((await client.signedFetch('POST', '/api/desktop/control', { session: sessionId, op: 'clipboard', enabled: false })).status, 200)
  assert.equal((await client.signedFetch('GET', '/api/desktop/clipboard')).status, 403)
  assert.equal((await client.signedFetch('POST', '/api/desktop/clipboard', { kind: 'text', text: 'off' })).status, 403)

  controller.abort()
})

test('multi-monitor (-1 all), special keys, audio PCM stream, screenshot PNG, control commands, and session history', async (t) => {
  const { inputLog, pairDevice } = await setupServer(t, { trustOnPair: true })
  const client = await pairDevice('Parity Phone', true)

  // Ping keep-alive
  const pingRes = await client.signedFetch('GET', '/api/desktop/ping')
  assert.equal(pingRes.status, 200)
  assert.equal((await pingRes.json()).ok, true)

  // Multi-monitor list
  const screens = await (await client.signedFetch('GET', '/api/desktop/screens')).json()
  assert.equal(screens.length, 2)

  // Review 2026-11-29: a screenshot is screen access, refused without a session.
  assert.equal((await client.signedFetch('GET', '/api/desktop/screenshot?monitor=-1')).status, 409)

  // Start stream on monitor -1 (all monitors) at quality 3
  const controller = new AbortController()
  t.after(() => controller.abort())
  const streamRes = await client.signedFetch('GET', '/api/desktop/stream?monitor=-1&quality=3&v=2', undefined, {}, controller.signal)
  assert.equal(streamRes.status, 200)
  const sessionId = streamRes.headers.get('x-desktop-session')

  // High-res PNG screenshot of all monitors (-1), inside the session
  const shotRes = await client.signedFetch('GET', '/api/desktop/screenshot?monitor=-1')
  assert.equal(shotRes.status, 200)
  assert.equal(shotRes.headers.get('content-type'), 'image/png')
  const shotBuf = Buffer.from(await shotRes.arrayBuffer())
  assert.deepEqual(shotBuf.subarray(0, 8), PNG_1X1.subarray(0, 8))
  const intruder = await pairDevice('Intruder Phone', true)
  assert.equal((await intruder.signedFetch('GET', '/api/desktop/screenshot?monitor=0')).status, 409)

  // All P1.3 special keys + sticky modifiers + Arabic Unicode text pass validation & reach helper
  const keyEvents = [
    { op: 'key', key: 27, mod: 0 },  // Esc
    { op: 'key', key: 9, mod: 4 },   // Alt+Tab
    { op: 'key', key: 36, mod: 0 },  // Home
    { op: 'key', key: 35, mod: 0 },  // End
    { op: 'key', key: 33, mod: 0 },  // PgUp
    { op: 'key', key: 34, mod: 0 },  // PgDn
    { op: 'key', key: 45, mod: 0 },  // Insert
    { op: 'key', key: 46, mod: 0 },  // Delete
    { op: 'key', key: 44, mod: 0 },  // PrtScn
    { op: 'key', key: 112, mod: 0 }, // F1
    { op: 'key', key: 123, mod: 0 }, // F12
    { op: 'key', key: 91, mod: 0 },  // Win
    { op: 'text', text: 'السلام عليكم 123' },
  ]
  assert.deepEqual(cleanEvents(keyEvents), keyEvents)
  assert.equal((await client.signedFetch('POST', '/api/desktop/input', { session: sessionId, events: keyEvents })).status, 200)

  // Live control operations: monitor switch, quality+fps, privacy, lockOnEnd, lockNow, sas, chat, restart
  assert.equal((await client.signedFetch('POST', '/api/desktop/control', { session: sessionId, op: 'monitor', monitor: 1 })).status, 200)
  assert.equal((await client.signedFetch('POST', '/api/desktop/control', { session: sessionId, op: 'quality', quality: 2, fps: 24 })).status, 200)
  assert.equal((await client.signedFetch('POST', '/api/desktop/control', { session: sessionId, op: 'privacy', enabled: true })).status, 200)
  assert.equal((await client.signedFetch('POST', '/api/desktop/control', { session: sessionId, op: 'lockOnEnd', enabled: true })).status, 200)
  assert.equal((await client.signedFetch('POST', '/api/desktop/control', { session: sessionId, op: 'lockNow' })).status, 200)
  assert.equal((await client.signedFetch('POST', '/api/desktop/control', { session: sessionId, op: 'sas' })).status, 200)
  assert.equal((await client.signedFetch('POST', '/api/desktop/control', { session: sessionId, op: 'chat', text: 'أهلاً من الموبايل' })).status, 200)
  // Restart requires explicit confirm:true
  assert.equal((await client.signedFetch('POST', '/api/desktop/control', { session: sessionId, op: 'restart', confirm: false })).status, 400)
  const restartRes = await client.signedFetch('POST', '/api/desktop/control', { session: sessionId, op: 'restart', confirm: true })
  assert.equal(restartRes.status, 200)
  assert.equal((await restartRes.json()).simulated, true)
  // So does shutting down, and the answer names the action that ran
  assert.equal((await client.signedFetch('POST', '/api/desktop/control', { session: sessionId, op: 'shutdown' })).status, 400)
  const shutdownRes = await client.signedFetch('POST', '/api/desktop/control', { session: sessionId, op: 'shutdown', confirm: true })
  assert.equal((await shutdownRes.json()).action, 'shutdown')

  // Remote audio stream: rejects wrong session, streams valid PCM16 header + samples for active session
  assert.equal((await client.signedFetch('GET', '/api/desktop/audio?session=wrong-id')).status, 409)
  const audioCtrl = new AbortController()
  t.after(() => audioCtrl.abort())
  const audioRes = await client.signedFetch('GET', `/api/desktop/audio?session=${sessionId}`, undefined, {}, audioCtrl.signal)
  assert.equal(audioRes.status, 200)
  assert.equal(audioRes.headers.get('x-desktop-audio'), 'pcm16')
  const audioReader = audioRes.body.getReader()
  let audioBuf = Buffer.alloc(0)
  while (audioBuf.length < 128) {
    const chunk = await audioReader.read()
    if (chunk.done) break
    audioBuf = Buffer.concat([audioBuf, Buffer.from(chunk.value)])
  }
  assert.equal(audioBuf.readUInt32BE(0), 48000)
  assert.equal(audioBuf.readUInt16BE(4), 2)
  assert.equal(audioBuf.readUInt16BE(6), 16)
  audioCtrl.abort()

  // Verify helper stdin received control commands and Arabic text
  await new Promise((r) => setTimeout(r, 80))
  const logged = await fs.readFile(inputLog, 'utf8')
  assert.match(logged, /"control":"monitor"/)
  assert.match(logged, /"control":"privacy"/)
  assert.match(logged, /"control":"sas"/)
  assert.match(logged, /"control":"chat"/)
  assert.match(logged, /السلام عليكم/)

  // Close stream and verify session history was recorded cleanly (no secrets)
  controller.abort()
  await new Promise((r) => setTimeout(r, 250))
  const histRes = await client.signedFetch('GET', '/api/desktop/sessions')
  assert.equal(histRes.status, 200)
  const hist = await histRes.json()
  assert.equal(hist.active.length, 0)
  assert.ok(hist.history.length >= 1)
  assert.equal(hist.history[0].deviceName, 'Parity Phone')
  assert.equal(hist.history[0].id, sessionId)
  assert.ok(hist.history[0].durationMs >= 0)
  assert.equal('publicKey' in hist.history[0], false)
  assert.equal('privateKey' in hist.history[0], false)
})

test('session status waits for the curtain and records the laptop Stop before stream EOF', { timeout: 8000 }, async (t) => {
  const device = { id: 'fixture', deviceName: 'Windows Client', platform: 'windows', trusted: true }
  const base = await fs.mkdtemp(path.join(os.tmpdir(), 'private-server-laptop-stop-'))
  t.after(() => fs.rm(base, { recursive: true, force: true }).catch(() => {}))
  const lockMarker = path.join(base, 'locked')
  const helper = [
    "const { createInterface } = require('node:readline')",
    "const args = process.argv.slice(1)",
    "if (args[1] === 'lock') { require('node:fs').writeFileSync(args[0], 'locked'); process.exit(0) }",
    "process.stdout.write(Buffer.alloc(4))",
    "createInterface({ input: process.stdin }).on('line', line => {",
    "  const message = JSON.parse(line)",
    "  if (message.control === 'privacy') process.stderr.write(message.enabled ? 'PS_PRIVACY_ON\\n' : 'PS_PRIVACY_OFF\\n')",
    "  if (message.control === 'sas') process.exit(6)",
    "})",
  ].join('\n')
  const desktop = makeDesktop({
    binary: process.execPath,
    args: ['--eval', helper, '--', lockMarker],
    auth: { getDeviceById: async () => device },
    testMode: true,
  })
  await desktop.getSessionHistory()
  const response = new PassThrough()
  response.writeHead = () => response
  response.resume()
  const started = once(response, 'data')
  const stream = desktop.stream(response, device, 0, 1, false, { protoV2: true })
  try {
    await started
    const { id: session } = desktop.listSessions().sessions[0]
    const requested = await desktop.control(device, { session, op: 'privacy', enabled: true })
    assert.equal(requested.privacyActive, false)
    for (let i = 0; i < 30 && !desktop.listSessions().sessions[0].privacyActive; i++)
      await new Promise(resolve => setTimeout(resolve, 10))
    assert.equal(desktop.listSessions().sessions[0].privacyActive, true)

    const stopped = once(response, 'end')
    await desktop.control(device, { session, op: 'sas' })
    await stopped
    const { history } = await desktop.getSessionHistory()
    assert.equal(history.find(item => item.id === session).reason, 'local-stopped')
  } finally {
    response.destroy()
    await stream
  }

  const forced = new PassThrough()
  forced.writeHead = () => forced
  forced.resume()
  const ready = once(forced, 'data')
  const forcedStream = desktop.stream(forced, device, 0, 1).catch(() => {})
  try {
    await ready
    const { id: session } = desktop.listSessions().sessions[0]
    await desktop.control(device, { session, op: 'lockOnEnd', enabled: true })
    desktop.endSession(session)
    for (let i = 0; i < 40; i++) {
      if (await fs.readFile(lockMarker, 'utf8').catch(() => '') === 'locked') break
      await new Promise(resolve => setTimeout(resolve, 20))
    }
    assert.equal(await fs.readFile(lockMarker, 'utf8'), 'locked')
    assert.equal((await desktop.getSessionHistory()).history[0].reason, 'admin-stopped')
  } finally {
    forced.destroy()
    await forcedStream
  }
})
