import test from 'node:test'
import assert from 'node:assert/strict'
import fs from 'node:fs/promises'
import os from 'node:os'
import path from 'node:path'
import http from 'node:http'
import { once } from 'node:events'
import { createHash, generateKeyPairSync, randomUUID, sign as cryptoSign } from 'node:crypto'
import { fileURLToPath } from 'node:url'
import { serve } from '../server.mjs'
import { computePairingFingerprint, makePairingCode } from '../auth.mjs'

const fixtureScript = fileURLToPath(new URL('../desktop/fixture.mjs', import.meta.url))

async function makeTempEnv(t) {
  const tempRoot = await fs.realpath(os.tmpdir())
  const base = await fs.mkdtemp(path.join(tempRoot, 'ps-sec-'))
  t.after(async () => {
    await fs.rm(base, { recursive: true, force: true }).catch(() => {})
  })
  const shared = path.join(base, 'shared')
  const diskVol = path.join(base, 'disk-vol')
  const outside = path.join(base, 'outside')
  const runtime = path.join(base, 'runtime')
  await fs.mkdir(shared, { recursive: true })
  await fs.mkdir(diskVol, { recursive: true })
  await fs.mkdir(outside, { recursive: true })
  await fs.mkdir(runtime, { recursive: true })
  await fs.writeFile(path.join(shared, 'hello.txt'), 'hello-world')
  await fs.writeFile(path.join(shared, 'sample.mp4'), Buffer.alloc(4096, 0x42))
  await fs.writeFile(path.join(diskVol, 'diskfile.txt'), 'disk-content')
  await fs.writeFile(path.join(outside, 'secret.txt'), 'top-secret')
  await fs.writeFile(path.join(outside, 'outside.jpg'), 'outside-root test fixture')
  return { base, shared, diskVol, outside, runtime }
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
      res.on('data', (c) => chunks.push(c))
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

function loopbackTailscaleRequest({ port, host = 'laptop.tailnet.ts.net:10000', login = 'owner@example.invalid', method = 'GET', reqPath, headers = {}, body = null, stream = false }) {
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
      res.on('data', (c) => chunks.push(c))
      res.on('end', () => {
        const buf = Buffer.concat(chunks)
        let data = null
        try { data = JSON.parse(buf.toString('utf8')) } catch { data = buf }
        resolve({ status: res.statusCode, headers: res.headers, data, raw: buf })
      })
    })
    req.on('error', reject)
    if (payload !== null) req.write(payload)
    req.end()
  })
}

function generateDevice(type = 'ecdsa-p256') {
  if (type === 'ed25519') {
    const { publicKey, privateKey } = generateKeyPairSync('ed25519')
    return {
      type,
      publicKeyPem: publicKey.export({ format: 'pem', type: 'spki' }).toString('utf8'),
      publicKeyDer: publicKey.export({ format: 'der', type: 'spki' }),
      sign: (payload) => cryptoSign(null, payload, privateKey).toString('base64url'),
    }
  }
  const { publicKey, privateKey } = generateKeyPairSync('ec', { namedCurve: 'prime256v1' })
  return {
    type,
    publicKeyPem: publicKey.export({ format: 'pem', type: 'spki' }).toString('utf8'),
    publicKeyDer: publicKey.export({ format: 'der', type: 'spki' }),
    sign: (payload) => cryptoSign('sha256', payload, privateKey).toString('base64url'),
  }
}

async function signAndSend({ port, deviceId, device, method = 'GET', reqPath, nonce, timestamp = Date.now(), body = null, extraHeaders = {}, stream = false }) {
  const payload = Buffer.from(`${method.toUpperCase()}\n${reqPath}\n${timestamp}\n${nonce}\n${deviceId}`, 'utf8')
  const signature = device.sign(payload)
  return loopbackTailscaleRequest({
    port,
    method,
    reqPath,
    body,
    stream,
    headers: {
      'X-Device-Id': deviceId,
      'X-Auth-Nonce': nonce,
      'X-Auth-Timestamp': String(timestamp),
      'X-Auth-Signature': signature,
      ...extraHeaders,
    },
  })
}

async function startStrictServer(t, extra = {}) {
  const env = await makeTempEnv(t)
  const port = await freePort()
  const authState = path.join(env.runtime, 'desktop-auth')
  const config = {
    port,
    local: false,
    roots: [
      { id: 'files', label: 'الملفات', path: env.shared, writable: true },
      { id: 'vol-e', label: 'القرص E:', path: env.diskVol, volume: true },
    ],
    runtime: env.runtime,
    excluded: [path.join(env.shared, 'excluded-app')],
    tailscale: { host: 'laptop.tailnet.ts.net', login: 'owner@example.invalid', port: 10000 },
    skipTailscaleProbe: true,
    desktop: {
      binary: process.execPath,
      args: [fixtureScript, '-', path.join(env.runtime, 'desktop-input.jsonl')],
      state: authState,
      approvalTimeoutMs: extra.approvalTimeoutMs ?? 300,
    },
    auth: {
      cooldownMs: 1200,
      ...(extra.auth ?? {}),
    },
    ...(extra.config ?? {}),
  }
  const configPath = extra.persistConfig ? path.join(env.base, 'test-config.json') : null
  if (configPath) await fs.writeFile(configPath, JSON.stringify(config))
  const server = await serve(config, { configPath,
    tailnetCommand: extra.tailnetCommand, useWindowsDesktop: false,
    uacSnapshot: extra.uacSnapshot, uacAnswer: extra.uacAnswer,
    production: extra.production === true, serviceAdmin: extra.serviceAdmin,
  })
  t.after(() => new Promise((resolve) => server.close(resolve)))
  return { env, port, server, authState, configPath, pipePath: server.admin.pipePath, adminSecret: server.admin.secret }
}

test('UAC alerts require a signed trusted phone and never go to devices trusted after the prompt', async (t) => {
  const generation = randomUUID().replaceAll('-', '')
  const first = randomUUID().replaceAll('-', '')
  const second = randomUUID().replaceAll('-', '')
  const events = []
  // Framing fixture for the pipe. The image route serves the exact bytes supplied by the helper.
  const jpeg = Buffer.from([0xff, 0xd8, 0xff, 0xd9])
  let image
  const answers = []
  const { port, pipePath, adminSecret } = await startStrictServer(t, {
    uacSnapshot: async () => ({ snapshot: { generation, events: [...events], image } }),
    uacAnswer: async (id, answer) => {
      answers.push({ id, answer })
      return { result: 'ok' }
    },
  })
  const admin = (method, route, body) => adminRequest(pipePath, adminSecret, method, route, body)
  const route = '/api/desktop/uac-alerts'
  async function pair(platform, trusted) {
    const device = generateDevice()
    const code = await admin('POST', '/admin/pair/create', { trustOnPair: trusted })
    const paired = await loopbackTailscaleRequest({
      port, method: 'POST', reqPath: '/api/auth/pair',
      body: { code: code.data.code, publicKey: device.publicKeyPem, platform },
    })
    assert.equal(paired.status, 200)
    const { deviceId } = paired.data
    return {
      id: deviceId,
      async request(reqPath = route, method = 'GET', body = null, stream = false) {
        const challenge = await loopbackTailscaleRequest({ port, method: 'POST', reqPath: '/api/auth/challenge' })
        return signAndSend({ port, deviceId, device, reqPath, method, body, stream, nonce: challenge.data.nonce })
      },
    }
  }
  async function seen(id, phase) {
    for (let count = 0; count < 100; count++) {
      const { data } = await admin('GET', '/admin/logs?category=security')
      if (data.logs.some((item) => item.meta?.promptId === id && item.meta?.phase === phase)) return
      await new Promise((resolve) => setTimeout(resolve, 35))
    }
    assert.fail('The simulated UAC prompt was not audited')
  }

  const phone = await pair('android', false)
  const guest = await pair('android', false)
  const computer = await pair('windows', true)
  const viewer = await pair('android', true)
  assert.equal((await loopbackTailscaleRequest({ port, reqPath: route })).status, 403)
  assert.equal((await phone.request()).status, 403)
  assert.equal((await computer.request()).status, 403)
  events.push({ id: first, phase: 'start', seq: 1 })
  await seen(first, 'start')
  assert.equal((await admin('POST', '/admin/devices/' + phone.id + '/trust', { trusted: true })).status, 200)
  const initial = await phone.request()
  assert.equal(initial.status, 200)
  assert.deepEqual(initial.data.alerts, [])
  const session = await phone.request('/api/auth/session', 'POST')
  assert.equal(session.status, 200)
  assert.equal((await loopbackTailscaleRequest({
    port, reqPath: route, headers: { 'X-Device-Id': phone.id, 'X-Device-Session': session.data.token },
  })).status, 403)

  const waiting = phone.request(route + '?after=' + initial.data.cursor)
  events.push({ id: first, phase: 'stop', seq: 2 }, { id: second, phase: 'start', seq: 3 })
  let delivered = await waiting
  // The closed prompt wakes the phone first; the new one follows once its picture is overdue.
  while (delivered.status === 200 && !delivered.data.alerts.length) {
    delivered = await phone.request(route + '?after=' + delivered.data.cursor)
  }
  assert.equal(delivered.status, 200)
  assert.deepEqual(delivered.data.alerts, [{ id: second, locked: false, program: null, publisher: null, image: null }])
  assert.equal((await guest.request()).status, 403)
  assert.equal((await computer.request()).status, 403)
  assert.equal((await phone.request('/api/desktop/stream?monitor=0&quality=1&uac=' + first)).status, 410)
  assert.equal((await guest.request('/api/desktop/stream?monitor=0&quality=1&uac=' + second)).status, 410)
  assert.equal((await phone.request('/api/desktop/stream?monitor=0&quality=1&viewOnly=1&uac=' + second)).status, 410)

  const imagePath = route + '/image?id=' + second
  const answer = (device, id, choice = 'no') => device.request(route + '/answer', 'POST', { id, answer: choice })
  assert.equal((await phone.request(imagePath)).status, 404)
  image = { id: second, program: 'Sample app', publisher: 'Verified publisher: Sample Ltd', jpeg: jpeg.toString('base64') }
  const enriched = await phone.request(route + '?after=' + delivered.data.cursor)
  assert.equal(enriched.status, 200)
  assert.deepEqual(enriched.data.alerts, [{ id: second, locked: false, program: image.program, publisher: image.publisher, image: imagePath }])
  const picture = await phone.request(imagePath)
  assert.equal(picture.status, 200)
  assert.equal(picture.headers['content-type'], 'image/jpeg')
  assert.equal(picture.headers['cache-control'], 'private, no-store')
  assert.deepEqual(picture.raw, jpeg)

  const late = await pair('android', true)
  assert.equal((await late.request(imagePath)).status, 403)
  assert.equal((await late.request()).data.alerts.length, 0)
  assert.equal((await answer(late, second, 'yes')).status, 403)
  assert.equal((await guest.request(imagePath)).status, 403)
  assert.equal((await answer(guest, second, 'yes')).status, 403)
  assert.equal((await answer(phone, first)).status, 410)
  assert.equal((await answer(phone, second + '\n')).status, 400)
  assert.equal((await answer(phone, second, 'YES')).status, 400)
  const sessionHeaders = { 'X-Device-Id': phone.id, 'X-Device-Session': session.data.token }
  assert.equal((await loopbackTailscaleRequest({ port, reqPath: imagePath, headers: sessionHeaders })).status, 403)
  assert.equal((await loopbackTailscaleRequest({
    port, method: 'POST', reqPath: route + '/answer', headers: sessionHeaders, body: { id: second, answer: 'yes' },
  })).status, 403)

  const viewing = await viewer.request('/api/desktop/stream?monitor=0&quality=1&viewOnly=1', 'GET', null, true)
  try {
    assert.equal(viewing.status, 200)
    assert.equal((await viewer.request(imagePath)).status, 403)
    assert.equal((await answer(viewer, second)).status, 403)
  } finally {
    viewing.close()
  }
  assert.deepEqual(answers, [])
  assert.deepEqual((await answer(phone, second, 'yes')).data, { result: 'approved' })
  assert.equal((await answer(phone, second)).status, 410)
  assert.deepEqual(answers, [{ id: second, answer: 'yes' }])
  await seen(second, 'answer')
  const { data: log } = await admin('GET', '/admin/logs?category=security')
  assert.ok(log.logs.some(({ meta }) => meta?.phase === 'answer' && meta?.deviceId === phone.id &&
    meta.promptId === second && meta.answer === 'yes' && meta.result === 'approved'))
  assert.ok(log.logs.some(({ meta }) => meta?.phase === 'answer' && meta?.deviceId === viewer.id && meta.result === 'forbidden'))
  assert.ok(log.logs.every(({ meta }) => !meta || (!('jpeg' in meta) && !('program' in meta) && !('publisher' in meta))))
  events.push({ id: second, phase: 'stop', seq: 4 })
  image = undefined
  await seen(second, 'stop')
  assert.equal((await phone.request(imagePath)).status, 410)
  assert.equal((await answer(phone, second)).status, 410)
  const third = randomUUID().replaceAll('-', '')
  events.push({ id: third, phase: 'start', seq: 5 })
  await seen(third, 'start')
  assert.deepEqual((await answer(phone, third)).data, { result: 'denied' })
  assert.deepEqual(answers, [{ id: second, answer: 'yes' }, { id: third, answer: 'no' }])
  await admin('POST', '/admin/devices/' + phone.id + '/trust', { trusted: false })
  assert.equal((await phone.request()).status, 403)
})


test('Tailnet Lock approvals are explicit, signed, trusted, matched to fresh filtered peers and audited', async (t) => {
  const signer = 'tlpub:' + 'a'.repeat(64)
  const node = 'nodekey:' + 'b'.repeat(64)
  const second = 'nodekey:' + 'c'.repeat(64)
  const stale = 'nodekey:' + 'd'.repeat(64)
  const commandCalls = []
  let pending = [
    { Name: 'new-laptop.example.ts.net.', OS: 'windows', NodeKey: node, TailscaleIPs: [[100, 64, 0, 42].join('.')] },
    { DNSName: 'second.example.ts.net.', NodeKey: second, TailscaleIPs: [['fd7a', '115c', 'a1e0', '', '42'].join(':')] },
    { DNSName: 'stale.example.ts.net.', NodeKey: stale },
  ]
  const { port, pipePath, adminSecret } = await startStrictServer(t, {
    auth: { allowLegacyClients: true },
    tailnetCommand: async (args) => {
      assert.ok(Array.isArray(args))
      commandCalls.push(args)
      if (args[1] === 'status') {
        assert.deepEqual(args, ['lock', 'status', '--json'])
        return JSON.stringify({ Enabled: true, PublicKey: signer, TrustedKeys: [{ Public: signer.slice(6) }], FilteredPeers: pending })
      }
      return ''
    },
  })
  const admin = (method, route, body) => adminRequest(pipePath, adminSecret, method, route, body)
  async function pair(trusted, deviceName) {
    const device = generateDevice()
    const { data: { code } } = await admin('POST', '/admin/pair/create', { trustOnPair: trusted })
    const paired = await loopbackTailscaleRequest({
      port, method: 'POST', reqPath: '/api/auth/pair',
      body: { code, publicKey: device.publicKeyPem, platform: 'android', deviceName },
    })
    assert.equal(paired.status, 200)
    const { deviceId } = paired.data
    return {
      deviceId,
      async request(reqPath, method = 'GET', body, stream = false) {
        const { data: { nonce } } = await loopbackTailscaleRequest({ port, method: 'POST', reqPath: '/api/auth/challenge' })
        return signAndSend({ port, deviceId, device, reqPath, method, body, nonce, stream })
      },
    }
  }
  const approval = (phone, key) => phone.request('/api/tailnet/sign', 'POST', { nodeKey: key })
  const phone = await pair(true, 'Owner phone')
  const guest = await pair(false, 'Guest phone')
  const noSignature = await loopbackTailscaleRequest({ port, method: 'POST', reqPath: '/api/tailnet/sign', body: { nodeKey: node } })
  assert.equal(noSignature.status, 403)
  assert.equal((await guest.request('/api/tailnet/pending')).status, 403)
  assert.equal((await approval(guest, node)).status, 403)

  const listed = await phone.request('/api/tailnet/pending')
  assert.equal(listed.status, 200)
  assert.equal(listed.data.canSign, true)
  assert.equal(typeof listed.data.cursor, 'string')
  assert.ok(listed.data.cursor.length > 0)
  assert.deepEqual(listed.data.peers[0], {
    name: 'new-laptop.example.ts.net', os: 'windows', nodeKey: node, tailscaleIPs: [[100, 64, 0, 42].join('.')],
  })
  assert.equal(listed.data.peers[2].nodeKey, stale)
  const adminPending = (await admin('GET', '/admin/tailnet/pending')).data
  assert.equal('cursor' in adminPending, false)
  assert.deepEqual(adminPending, { canSign: listed.data.canSign, peers: listed.data.peers })
  const viewing = await phone.request('/api/desktop/stream?monitor=0&quality=1&viewOnly=1', 'GET', null, true)
  try {
    assert.equal(viewing.status, 200)
    assert.equal((await approval(phone, node)).status, 403)
  } finally {
    viewing.close()
  }

  const another = await pair(true, 'Second owner phone')
  assert.equal((await approval(another, node + ' --flag')).status, 400)
  assert.equal((await approval(another, node + '\n')).status, 400)
  pending = pending.filter((peer) => peer.NodeKey !== stale)
  assert.equal((await approval(another, stale)).status, 409)
  assert.equal((await admin('POST', '/admin/tailnet/sign', { nodeKey: stale })).status, 409)
  assert.equal((await adminRequest(pipePath, 'wrong-secret', 'POST', '/admin/tailnet/sign', { nodeKey: node })).status, 403)
  assert.equal(commandCalls.some((args) => args[1] === 'sign'), false)

  assert.equal((await approval(another, node)).status, 200)
  assert.equal((await approval(another, node)).status, 409)
  assert.equal((await admin('POST', '/admin/tailnet/sign', { nodeKey: second })).status, 200)
  assert.deepEqual(commandCalls.filter((args) => args[1] === 'sign'), [
    ['lock', 'sign', node, signer],
    ['lock', 'sign', second, signer],
  ])
  const { data: { logs } } = await admin('GET', '/admin/logs?category=security')
  const approvals = logs.filter((item) => item.meta?.action === 'tailnet-sign')
  assert.equal(approvals.length, 2)
  assert.ok(approvals.some((item) => item.meta.deviceName === 'Second owner phone' &&
    item.meta.peerName === 'new-laptop.example.ts.net' && item.meta.nodeKeyPrefix === node.slice(0, 16)))
  assert.ok(approvals.some((item) => item.meta.deviceName === 'Windows (local admin)' &&
    item.meta.peerName === 'second.example.ts.net' && item.meta.nodeKeyPrefix === second.slice(0, 16)))
  assert.ok(!JSON.stringify(approvals).includes(node))
})


test('long-poll tailnet cursor wakes on change, replaces older waiter with 409, issues fresh nonce, and re-checks trust', async (t) => {
  const signer = 'tlpub:' + '1'.repeat(64)
  const node = 'nodekey:' + '2'.repeat(64)
  let peers = [{ Name: 'box.example.ts.net.', OS: 'windows', NodeKey: node, TailscaleIPs: [] }]
  const { port, pipePath, adminSecret } = await startStrictServer(t, {
    auth: { nonceTtlMs: 250 },
    tailnetCommand: async (args) => {
      if (args[1] === 'status') {
        return JSON.stringify({ Enabled: true, PublicKey: signer, TrustedKeys: [{ Public: signer.slice(6) }], FilteredPeers: peers })
      }
      return ''
    },
  })
  const admin = (method, route, body) => adminRequest(pipePath, adminSecret, method, route, body)
  const device = generateDevice()
  const { data: { code } } = await admin('POST', '/admin/pair/create', { trustOnPair: true })
  const paired = await loopbackTailscaleRequest({
    port, method: 'POST', reqPath: '/api/auth/pair',
    body: { code, publicKey: device.publicKeyPem, platform: 'android', deviceName: 'Long-poll phone' },
  })
  assert.equal(paired.status, 200)
  const { deviceId } = paired.data
  const signed = async (reqPath, nonce) => {
    const useNonce = nonce ?? (await loopbackTailscaleRequest({ port, method: 'POST', reqPath: '/api/auth/challenge' })).data.nonce
    return signAndSend({ port, deviceId, device, reqPath, nonce: useNonce })
  }
  const signedPost = async (reqPath, body) => {
    const { data: { nonce } } = await loopbackTailscaleRequest({ port, method: 'POST', reqPath: '/api/auth/challenge' })
    return signAndSend({ port, deviceId, device, method: 'POST', reqPath, body, nonce })
  }

  // Without `after`, answers immediately with a cursor.
  const first = await signed('/api/tailnet/pending?wait=1')
  assert.equal(first.status, 200)
  assert.equal(first.data.canSign, true)
  assert.equal(first.data.peers.length, 1)
  const cursor1 = first.data.cursor
  assert.ok(cursor1)

  // With matching `after`, waits longer than nonceTtlMs (250 ms) and still returns a valid next nonce.
  const waitStarted = Date.now()
  const timedOut = await signed(`/api/tailnet/pending?after=${encodeURIComponent(cursor1)}&wait=1`, first.headers['x-auth-next-nonce'])
  assert.equal(timedOut.status, 200)
  assert.ok(Date.now() - waitStarted >= 850)
  assert.equal(timedOut.data.cursor, cursor1)
  const freshNonce = timedOut.headers['x-auth-next-nonce']
  assert.ok(freshNonce)
  const reused = await signed('/api/info', freshNonce)
  assert.equal(reused.status, 200)

  // Second waiting request from the same device replaces the first with 409 and survives.
  const olderWait = signed(`/api/tailnet/pending?after=${encodeURIComponent(cursor1)}&wait=5`)
  await new Promise((resolve) => setTimeout(resolve, 50))
  const newerWait = signed(`/api/tailnet/pending?after=${encodeURIComponent(cursor1)}&wait=5`)
  const olderResult = await olderWait
  assert.equal(olderResult.status, 409)

  // Signing wakes the surviving waiter immediately with a new cursor and empty peers.
  assert.equal((await signedPost('/api/tailnet/sign', { nodeKey: node })).status, 200)
  const woken = await newerWait
  assert.equal(woken.status, 200)
  assert.notEqual(woken.data.cursor, cursor1)
  assert.deepEqual(woken.data.peers, [])

  // Removing trust during a wait wakes and returns 403.
  const trustWait = signed(`/api/tailnet/pending?after=${encodeURIComponent(woken.data.cursor)}&wait=5`)
  await new Promise((resolve) => setTimeout(resolve, 50))
  assert.equal((await admin('POST', '/admin/devices/' + deviceId + '/trust', { trusted: false })).status, 200)
  assert.equal((await trustWait).status, 403)
  assert.equal((await signed('/api/tailnet/pending')).status, 403)
})


test('the laptop owns its name: signed trusted phones rename it, every phone reads it, it is persisted', async (t) => {
  const { port, pipePath, adminSecret, configPath } = await startStrictServer(t, { persistConfig: true, auth: { allowLegacyClients: true } })
  const admin = (method, route, body) => adminRequest(pipePath, adminSecret, method, route, body)
  const saved = async () => JSON.parse(await fs.readFile(configPath, 'utf8')).laptopName
  async function pair(trusted, deviceName) {
    const device = generateDevice()
    const { data: { code } } = await admin('POST', '/admin/pair/create', { trustOnPair: trusted })
    const paired = await loopbackTailscaleRequest({
      port, method: 'POST', reqPath: '/api/auth/pair',
      body: { code, publicKey: device.publicKeyPem, platform: 'android', deviceName },
    })
    const { deviceId } = paired.data
    return {
      deviceId,
      async request(reqPath, method = 'GET', body = null, stream = false) {
        const { data: { nonce } } = await loopbackTailscaleRequest({ port, method: 'POST', reqPath: '/api/auth/challenge' })
        return signAndSend({ port, deviceId, device, reqPath, method, body, nonce, stream })
      },
    }
  }
  const rename = (phone, name) => phone.request('/api/laptop-name', 'POST', { name })
  const owner = await pair(true, 'Owner phone')
  const second = await pair(true, 'Second phone')
  const guest = await pair(false, 'Guest phone')

  assert.equal((await second.request('/api/info')).data.laptopName, null)
  assert.equal((await loopbackTailscaleRequest({ port, method: 'POST', reqPath: '/api/laptop-name', body: { name: 'x' } })).status, 403)
  assert.equal((await rename(guest, 'Guest name')).status, 403)
  for (const bad of ['', '   ', 'a\nb', 'a\u202Eb', 'a\u200Bb', 'x'.repeat(61), 7, null, ['a'], undefined]) {
    assert.equal((await rename(owner, bad)).status, 400)
    assert.equal((await admin('POST', '/admin/laptop-name', { name: bad })).status, 400)
  }
  assert.equal(await saved(), undefined)

  const viewing = await second.request('/api/desktop/stream?monitor=0&quality=1&viewOnly=1', 'GET', null, true)
  try { assert.equal((await rename(second, 'View only')).status, 403) } finally { viewing.close() }

  assert.deepEqual((await rename(owner, '  لاب  البيت ')).data, { laptopName: 'لاب البيت' })
  assert.equal(await saved(), 'لاب البيت')
  const info = (await guest.request('/api/info')).data
  assert.equal(info.laptopName, 'لاب البيت')
  assert.equal(info.device, 'لاب البيت')
  assert.equal((await admin('GET', '/admin/status')).data.device, 'لاب البيت')

  assert.equal((await adminRequest(pipePath, 'wrong-secret', 'POST', '/admin/laptop-name', { name: 'x' })).status, 403)
  assert.equal((await admin('POST', '/admin/laptop-name', { name: 'Desk "1" <b>' })).status, 200)
  assert.equal((await second.request('/api/info')).data.laptopName, 'Desk "1" <b>')
  await admin('POST', '/admin/devices/' + owner.deviceId + '/trust', { trusted: false })
  assert.equal((await rename(owner, 'Not any more')).status, 403)
  assert.equal(await saved(), 'Desk "1" <b>')
})

test('service mode: a trusted phone uses folders and files, an untrusted phone sees none', async (t) => {
  const serviceAdmin = { frontend: randomUUID(), backend: randomUUID() }
  const { port, pipePath, adminSecret, env } = await startStrictServer(t, { serviceAdmin })
  await fs.writeFile(path.join(env.shared, 'note.txt'), 'hello')
  const admin = (method, route, body) => adminRequest(pipePath, adminSecret, method, route, body)
  async function pair(trusted, deviceName) {
    const device = generateDevice()
    const { data: { code } } = await admin('POST', '/admin/pair/create', { trustOnPair: trusted })
    const paired = await loopbackTailscaleRequest({
      port, method: 'POST', reqPath: '/api/auth/pair',
      body: { code, publicKey: device.publicKeyPem, platform: 'android', deviceName },
    })
    const { deviceId } = paired.data
    return async (reqPath) => {
      const { data: { nonce } } = await loopbackTailscaleRequest({ port, method: 'POST', reqPath: '/api/auth/challenge' })
      return signAndSend({ port, deviceId, device, reqPath, method: 'GET', body: null, nonce })
    }
  }
  const owner = await pair(true, 'Owner phone')
  const guest = await pair(false, 'Guest phone')
  assert.ok((await owner('/api/info')).data.roots.some((root) => root.id === 'files'))
  const listing = await owner('/api/list?root=files&path=')
  assert.equal(listing.status, 200)
  assert.ok(JSON.stringify(listing.data).includes('note.txt'))
  assert.equal((await owner('/api/file?root=files&path=note.txt')).status, 200)
  assert.deepEqual((await guest('/api/info')).data.roots, [])
  assert.equal((await guest('/api/list?root=files&path=')).status, 403)
  assert.equal((await guest('/api/file?root=files&path=note.txt')).status, 403)
  assert.equal((await guest('/api/trash')).status, 403)
})

test('admin validates and persists the integer device limit', async (t) => {
  const { pipePath, adminSecret, configPath } = await startStrictServer(t, { persistConfig: true })
  const update = (body) => adminRequest(pipePath, adminSecret, 'POST', '/admin/auth/policy', body)
  const readConfig = async () => JSON.parse(await fs.readFile(configPath, 'utf8'))
  const devices = () => adminRequest(pipePath, adminSecret, 'GET', '/admin/devices')
  assert.equal((await devices()).data.maxDevices, 10)

  for (const maxDevices of [0, 11, 2.5, 'x', '3', true, [3]]) {
    assert.equal((await update({ maxDevices })).status, 400)
  }
  assert.equal((await update({ maxDevices: 0, allowLegacyClients: true })).status, 400)
  const unchanged = await update({})
  assert.equal(unchanged.data.maxDevices, 10)
  assert.equal(unchanged.data.allowLegacyClients, false)
  assert.equal((await readConfig()).auth.maxDevices, undefined)

  const saved = await update({ maxDevices: 3 })
  assert.equal(saved.status, 200)
  assert.equal(saved.data.maxDevices, 3)
  assert.equal((await devices()).data.maxDevices, 3)
  const status = await adminRequest(pipePath, adminSecret, 'GET', '/admin/status')
  assert.equal(status.data.authPolicy.maxDevices, 3)
  assert.equal((await readConfig()).auth.maxDevices, 3)
  assert.equal((await readConfig()).auth.cooldownMs, 1200)

  await fs.rename(configPath, configPath + '.unavailable')
  assert.equal((await update({ maxDevices: 2 })).status, 500)
  assert.equal((await devices()).data.maxDevices, 3)
  await fs.rename(configPath + '.unavailable', configPath)
  const updates = await Promise.all([update({ maxDevices: 10 }), update({ allowLegacyClients: false })])
  assert.deepEqual(updates.map((response) => response.status), [200, 200])
  assert.equal((await readConfig()).auth.maxDevices, 10)
  assert.equal((await readConfig()).auth.allowLegacyClients, false)
})

test('pairing refuses a second device at the limit and accepts it after the limit is raised', async (t) => {
  const { port, pipePath, adminSecret } = await startStrictServer(t, { auth: { maxDevices: 1 } })
  const createCode = async () => {
    const response = await adminRequest(pipePath, adminSecret, 'POST', '/admin/pair/create', {})
    assert.equal(response.status, 200)
    return response.data.code
  }
  const pair = (code, device) => loopbackTailscaleRequest({
    port, method: 'POST', reqPath: '/api/auth/pair', body: { code, publicKey: device.publicKeyPem },
  })
  const first = await pair(await createCode(), generateDevice())
  assert.equal(first.status, 200)

  const second = generateDevice('ed25519')
  const code = await createCode()
  assert.equal((await pair(code, second)).status, 409)
  const full = await adminRequest(pipePath, adminSecret, 'GET', '/admin/devices')
  assert.deepEqual(full.data.devices.map((device) => device.id), [first.data.deviceId])

  const raised = await adminRequest(pipePath, adminSecret, 'POST', '/admin/auth/policy', { maxDevices: 2 })
  assert.equal(raised.status, 200)
  const accepted = await pair(code, second)
  assert.equal(accepted.status, 200)
  const listed = await adminRequest(pipePath, adminSecret, 'GET', '/admin/devices')
  assert.equal(listed.data.maxDevices, 2)
  assert.deepEqual(listed.data.devices.map((device) => device.id).sort(), [first.data.deviceId, accepted.data.deviceId].sort())
})

test('thumbnails require a signed request and enforce media type and shared root boundaries', async (t) => {
  const { env, port, pipePath, adminSecret } = await startStrictServer(t)
  const mediaPath = '/api/thumb?root=files&path=sample.mp4'
  assert.equal((await loopbackTailscaleRequest({ port, reqPath: mediaPath })).status, 403)

  const device = generateDevice()
  const code = await adminRequest(pipePath, adminSecret, 'POST', '/admin/pair/create', {})
  assert.equal(code.status, 200)
  const paired = await loopbackTailscaleRequest({
    port, method: 'POST', reqPath: '/api/auth/pair', body: { code: code.data.code, publicKey: device.publicKeyPem },
  })
  assert.equal(paired.status, 200)
  const { deviceId } = paired.data
  const signed = async (reqPath, method = 'GET') => {
    const challenge = await loopbackTailscaleRequest({ port, method: 'POST', reqPath: '/api/auth/challenge' })
    assert.equal(challenge.status, 200)
    return signAndSend({ port, deviceId, device, reqPath, method, nonce: challenge.data.nonce })
  }

  const session = await signed('/api/auth/session', 'POST')
  assert.equal(session.status, 200)
  const unsignedSession = await loopbackTailscaleRequest({
    port, reqPath: mediaPath, headers: { 'X-Device-Id': deviceId, 'X-Device-Session': session.data.token },
  })
  assert.equal(unsignedSession.status, 403)
  const compatibility = await adminRequest(pipePath, adminSecret, 'POST', '/admin/auth/policy', { allowLegacyClients: true })
  assert.equal(compatibility.status, 200)
  assert.equal((await loopbackTailscaleRequest({ port, reqPath: mediaPath })).status, 403)

  assert.equal((await signed('/api/thumb?root=files&path=hello.txt')).status, 400)
  await fs.symlink(env.outside, path.join(env.shared, 'outside-link'), process.platform === 'win32' ? 'junction' : 'dir')
  for (const [relative, expected] of [['../outside/outside.jpg', 400], ['outside-link/outside.jpg', 403]]) {
    const query = '?root=files&path=' + encodeURIComponent(relative)
    assert.equal((await signed('/api/file' + query)).status, expected)
    assert.equal((await signed('/api/thumb' + query)).status, expected)
  }
})

test('public server requires a signed challenge for files and ignores legacy configuration', async (t) => {
  const { port, pipePath, adminSecret } = await startStrictServer(t, {
    production: true,
    config: { auth: { requireDeviceKey: false, allowLegacyClients: true } },
  })
  assert.equal((await adminRequest(pipePath, adminSecret, 'POST', '/admin/auth/policy', { allowLegacyClients: true })).status, 403)
  const reqPath = '/api/file?root=files&path=hello.txt'
  for (const headers of [{}, { 'X-Desktop-Key': 'A'.repeat(43) }, { 'X-Device-Session': 'A'.repeat(43), 'X-Device-Id': 'placeholder' }]) {
    assert.equal((await loopbackTailscaleRequest({ port, reqPath, headers })).status, 403)
  }
  const device = generateDevice('ecdsa-p256')
  const claim = await adminRequest(pipePath, adminSecret, 'POST', '/admin/pair/create', {})
  const paired = await loopbackTailscaleRequest({ port, method: 'POST', reqPath: '/api/auth/pair',
    body: { code: claim.data.code, publicKey: device.publicKeyPem, deviceName: 'Test client', platform: 'windows' },
  })
  assert.equal(paired.status, 200)
  const challenge = await loopbackTailscaleRequest({ port, reqPath: '/api/auth/challenge' })
  const proof = { port, device, deviceId: paired.data.deviceId, nonce: challenge.data.nonce }
  const file = await signAndSend({ ...proof, reqPath })
  assert.equal(file.status, 200)
  const token = await signAndSend({ ...proof, nonce: file.headers['x-auth-next-nonce'], method: 'POST', reqPath: '/api/auth/session' })
  assert.equal(token.status, 404)
})

test('§8 forged Tailscale header, missing/invalid device signature, replay, and all media endpoints', async (t) => {
  const { port, pipePath, adminSecret } = await startStrictServer(t)

  // 1. Direct loopback with forged Tailscale-User-Login MUST fail without a device key
  for (const endpoint of ['/api/info', '/api/list?root=files', '/api/file?root=files&path=hello.txt', '/api/transcode?root=files&path=sample.mp4', '/api/media/context?root=files&path=sample.mp4', '/api/desktop/screens']) {
    const forged = await loopbackTailscaleRequest({ port, reqPath: endpoint })
    assert.equal(forged.status, 403, `Expected 403 for forged header without device key on ${endpoint}`)
  }

  // 2. Pair ECDSA P-256 and Ed25519 devices via admin pairing code
  const p256 = generateDevice('ecdsa-p256')
  const ed25519 = generateDevice('ed25519')

  const codeRes1 = await adminRequest(pipePath, adminSecret, 'POST', '/admin/pair/create', { trustOnPair: true })
  assert.equal(codeRes1.status, 200)
  assert.match(codeRes1.data.code, /^\d{10}$/)

  const pair1 = await loopbackTailscaleRequest({
    port, method: 'POST', reqPath: '/api/auth/pair',
    body: { code: codeRes1.data.code, publicKey: p256.publicKeyPem, deviceName: 'Owner Laptop 2', platform: 'windows', trusted: false },
  })
  assert.equal(pair1.status, 200)
  assert.equal(pair1.data.trusted, true) // Server-side trustOnPair honoured
  assert.ok(pair1.data.compareFingerprint)
  // Verify mutual pairing fingerprint matches independent computation
  const { createPublicKey } = await import('node:crypto')
  const serverDer = createPublicKey({ key: pair1.data.serverPublicKey, format: 'pem', type: 'spki' }).export({ format: 'der', type: 'spki' })
  assert.equal(pair1.data.compareFingerprint, computePairingFingerprint(serverDer, p256.publicKeyDer, codeRes1.data.code))

  const codeRes2 = await adminRequest(pipePath, adminSecret, 'POST', '/admin/pair/create', { trustOnPair: false })
  const pair2 = await loopbackTailscaleRequest({
    port, method: 'POST', reqPath: '/api/auth/pair',
    // Client attempts to self-elevate trusted:true — MUST be ignored by server
    body: { code: codeRes2.data.code, publicKey: ed25519.publicKeyPem, deviceName: 'Guest Windows', platform: 'windows', trusted: true },
  })
  assert.equal(pair2.status, 200)
  assert.equal(pair2.data.trusted, false)

  // 3. Valid challenge-response succeeds on /api/info, /api/file, /api/media/context (both P-256 and Ed25519)
  const ch1 = await loopbackTailscaleRequest({ port, method: 'POST', reqPath: '/api/auth/challenge' })
  assert.equal(ch1.status, 200)
  const infoRes = await signAndSend({ port, deviceId: pair1.data.deviceId, device: p256, reqPath: '/api/info', nonce: ch1.data.nonce })
  assert.equal(infoRes.status, 200)
  assert.equal(infoRes.data.deviceTrusted, true)
  const nextNonce = infoRes.headers['x-auth-next-nonce']
  assert.ok(nextNonce)

  // 4. Replay of the SAME nonce MUST be refused (403)
  const replayRes = await signAndSend({ port, deviceId: pair1.data.deviceId, device: p256, reqPath: '/api/info', nonce: ch1.data.nonce })
  assert.equal(replayRes.status, 403)

  // 5. Invalid signature (wrong key signing for pair1's deviceId) MUST be refused (403)
  const badSigRes = await signAndSend({ port, deviceId: pair1.data.deviceId, device: ed25519, reqPath: '/api/info', nonce: nextNonce })
  assert.equal(badSigRes.status, 403)

  // 6. Expired timestamp MUST be refused (403)
  const chExpired = await loopbackTailscaleRequest({ port, method: 'POST', reqPath: '/api/auth/challenge' })
  const oldTsRes = await signAndSend({ port, deviceId: pair2.data.deviceId, device: ed25519, reqPath: '/api/info', nonce: chExpired.data.nonce, timestamp: Date.now() - 180_000 })
  assert.equal(oldTsRes.status, 403)

  // 7. Signed /api/file and /api/media/context succeed with Ed25519 device key
  const chFile = await loopbackTailscaleRequest({ port, method: 'POST', reqPath: '/api/auth/challenge' })
  const fileRes = await signAndSend({ port, deviceId: pair2.data.deviceId, device: ed25519, reqPath: '/api/file?root=files&path=hello.txt', nonce: chFile.data.nonce })
  assert.equal(fileRes.status, 200)
  assert.equal(fileRes.raw.toString('utf8'), 'hello-world')

  const mediaRes = await signAndSend({ port, deviceId: pair2.data.deviceId, device: ed25519, reqPath: '/api/media/context?root=files&path=sample.mp4', nonce: fileRes.headers['x-auth-next-nonce'] })
  assert.equal(mediaRes.status, 200)

  // 8. Device-bound session token works on /api/file with matching X-Device-Id, fails with wrong X-Device-Id
  const sessRes = await signAndSend({ port, method: 'POST', deviceId: pair2.data.deviceId, device: ed25519, reqPath: '/api/auth/session', nonce: mediaRes.headers['x-auth-next-nonce'], body: {} })
  assert.equal(sessRes.status, 200)
  const tok = sessRes.data.token
  const goodRange = await loopbackTailscaleRequest({
    port, reqPath: '/api/file?root=files&path=hello.txt',
    headers: { 'X-Device-Id': pair2.data.deviceId, 'X-Device-Session': tok },
  })
  assert.equal(goodRange.status, 200)
  const wrongDeviceRange = await loopbackTailscaleRequest({
    port, reqPath: '/api/file?root=files&path=hello.txt',
    headers: { 'X-Device-Id': pair1.data.deviceId, 'X-Device-Session': tok },
  })
  assert.equal(wrongDeviceRange.status, 403)
  const noDeviceRange = await loopbackTailscaleRequest({
    port, reqPath: '/api/file?root=files&path=hello.txt',
    headers: { 'X-Device-Session': tok },
  })
  assert.equal(noDeviceRange.status, 403)
})

test('§8 pairing code expired, one-use, brute-force burn + cooldown', async (t) => {
  const { port, authState, pipePath, adminSecret } = await startStrictServer(t)
  const dev = generateDevice('ecdsa-p256')

  // Expired code fails
  const expiredCode = await makePairingCode(authState, { ttlMs: 1 })
  await new Promise((r) => setTimeout(r, 25))
  const expRes = await loopbackTailscaleRequest({
    port, method: 'POST', reqPath: '/api/auth/pair',
    body: { code: expiredCode, publicKey: dev.publicKeyPem },
  })
  assert.equal(expRes.status, 403)

  // Brute-force: 5 wrong tries burns code + triggers cooldown (429)
  const created = await adminRequest(pipePath, adminSecret, 'POST', '/admin/pair/create', { trustOnPair: false })
  const wrongCode = created.data.code === '0000000000' ? '1111111111' : '0000000000'
  for (let i = 0; i < 4; i++) {
    const attempt = await loopbackTailscaleRequest({
      port, method: 'POST', reqPath: '/api/auth/pair',
      body: { code: wrongCode, publicKey: dev.publicKeyPem },
    })
    assert.equal(attempt.status, 403)
  }
  // 5th wrong try burns code and responds 429
  const fifth = await loopbackTailscaleRequest({
    port, method: 'POST', reqPath: '/api/auth/pair',
    body: { code: wrongCode, publicKey: dev.publicKeyPem },
  })
  assert.equal(fifth.status, 429)
  // Even the RIGHT code is now refused during cooldown (429)
  const rightAfterBurn = await loopbackTailscaleRequest({
    port, method: 'POST', reqPath: '/api/auth/pair',
    body: { code: created.data.code, publicKey: dev.publicKeyPem },
  })
  assert.equal(rightAfterBurn.status, 429)

  // Fresh code is single-use
  const fresh = await adminRequest(pipePath, adminSecret, 'POST', '/admin/pair/create', { trustOnPair: false })
  const firstUse = await loopbackTailscaleRequest({
    port, method: 'POST', reqPath: '/api/auth/pair',
    body: { code: fresh.data.code, publicKey: dev.publicKeyPem },
  })
  assert.equal(firstUse.status, 200)
  const secondUse = await loopbackTailscaleRequest({
    port, method: 'POST', reqPath: '/api/auth/pair',
    body: { code: fresh.data.code, publicKey: dev.publicKeyPem },
  })
  assert.equal(secondUse.status, 403)
})

test('§8 + DECISIONS: untrusted approval (reject/timeout/approve), view-only enforcement, revoke/untrust kills live session', async (t) => {
  const { port, pipePath, adminSecret } = await startStrictServer(t, { approvalTimeoutMs: 350 })
  const dev = generateDevice('ecdsa-p256')

  // Pair as UNTRUSTED
  const code = (await adminRequest(pipePath, adminSecret, 'POST', '/admin/pair/create', { trustOnPair: false })).data.code
  const paired = (await loopbackTailscaleRequest({
    port, method: 'POST', reqPath: '/api/auth/pair',
    body: { code, publicKey: dev.publicKeyPem, deviceName: 'Untrusted Laptop', platform: 'windows' },
  })).data
  assert.equal(paired.trusted, false)

  // 1. Untrusted stream times out -> 403
  const chTimeout = (await loopbackTailscaleRequest({ port, method: 'POST', reqPath: '/api/auth/challenge' })).data.nonce
  const timeoutRes = await signAndSend({ port, deviceId: paired.deviceId, device: dev, reqPath: '/api/desktop/stream?monitor=0&quality=1', nonce: chTimeout })
  assert.equal(timeoutRes.status, 403)

  // 2. Untrusted stream explicitly rejected by owner -> 403
  const chReject = (await loopbackTailscaleRequest({ port, method: 'POST', reqPath: '/api/auth/challenge' })).data.nonce
  const rejectPromise = signAndSend({ port, deviceId: paired.deviceId, device: dev, reqPath: '/api/desktop/stream?monitor=0&quality=1', nonce: chReject })
  let pendingId = null
  for (let i = 0; i < 20 && !pendingId; i++) {
    await new Promise((r) => setTimeout(r, 20))
    const sess = await adminRequest(pipePath, adminSecret, 'GET', '/admin/sessions')
    pendingId = sess.data.approvals[0]?.id ?? null
  }
  assert.ok(pendingId, 'Expected pending approval for untrusted device')
  await adminRequest(pipePath, adminSecret, 'POST', `/admin/approvals/${pendingId}/decide`, { decision: 'reject' })
  assert.equal((await rejectPromise).status, 403)

  // 3. Untrusted stream approved + elevated to trusted -> stream starts
  const chApprove = (await loopbackTailscaleRequest({ port, method: 'POST', reqPath: '/api/auth/challenge' })).data.nonce
  const reqPath = '/api/desktop/stream?monitor=0&quality=1'
  const ts = Date.now()
  const sig = dev.sign(Buffer.from(`GET\n${reqPath}\n${ts}\n${chApprove}\n${paired.deviceId}`, 'utf8'))
  let streamEnded = false
  let sessionId = null
  const streamOpened = new Promise((resolve, reject) => {
    const req = http.request({
      host: '127.0.0.1', port, path: reqPath, method: 'GET',
      headers: {
        Host: 'laptop.tailnet.ts.net:10000',
        'Tailscale-User-Login': 'owner@example.invalid',
        'X-Private-Remote-Control': '1',
        'X-Device-Id': paired.deviceId,
        'X-Auth-Nonce': chApprove,
        'X-Auth-Timestamp': String(ts),
        'X-Auth-Signature': sig,
      },
    }, (res) => {
      sessionId = res.headers['x-desktop-session']
      res.on('data', () => {})
      res.on('close', () => { streamEnded = true })
      res.on('end', () => { streamEnded = true })
      resolve({ status: res.statusCode, sessionId, req })
    })
    req.on('error', () => { streamEnded = true })
    req.end()
  })

  let approveId = null
  for (let i = 0; i < 20 && !approveId; i++) {
    await new Promise((r) => setTimeout(r, 20))
    const sess = await adminRequest(pipePath, adminSecret, 'GET', '/admin/sessions')
    approveId = sess.data.approvals[0]?.id ?? null
  }
  assert.ok(approveId)
  await adminRequest(pipePath, adminSecret, 'POST', `/admin/approvals/${approveId}/decide`, { decision: 'approve', trust: true })
  const opened = await streamOpened
  assert.equal(opened.status, 200)
  assert.ok(opened.sessionId)
  t.after(() => { try { opened.req.destroy() } catch {} })

  // 4. Server-side view-only enforcement: toggle view-only on admin -> input MUST return 403
  const voRes = await adminRequest(pipePath, adminSecret, 'POST', `/admin/sessions/${opened.sessionId}/view-only`, { viewOnly: true })
  assert.equal(voRes.status, 200)
  assert.equal(voRes.data.viewOnly, true)
  assert.equal(voRes.data.ownerViewOnly, true)

  const chToggle = (await loopbackTailscaleRequest({ port, method: 'POST', reqPath: '/api/auth/challenge' })).data.nonce
  const refusedToggle = await signAndSend({
    port, method: 'POST', deviceId: paired.deviceId, device: dev, reqPath: '/api/desktop/control', nonce: chToggle,
    body: { session: opened.sessionId, op: 'viewOnly', enabled: false },
  })
  assert.equal(refusedToggle.status, 403)

  const chInput = (await loopbackTailscaleRequest({ port, method: 'POST', reqPath: '/api/auth/challenge' })).data.nonce
  const blockedInput = await signAndSend({
    port, method: 'POST', deviceId: paired.deviceId, device: dev, reqPath: '/api/desktop/input', nonce: chInput,
    body: { session: opened.sessionId, events: [{ op: 'move', x: 0.5, y: 0.5 }] },
  })
  assert.equal(blockedInput.status, 403)

  // Disable view-only -> input succeeds
  await adminRequest(pipePath, adminSecret, 'POST', `/admin/sessions/${opened.sessionId}/view-only`, { viewOnly: false })
  const chInput2 = (await loopbackTailscaleRequest({ port, method: 'POST', reqPath: '/api/auth/challenge' })).data.nonce
  const allowedInput = await signAndSend({
    port, method: 'POST', deviceId: paired.deviceId, device: dev, reqPath: '/api/desktop/input', nonce: chInput2,
    body: { session: opened.sessionId, events: [{ op: 'move', x: 0.5, y: 0.5 }] },
  })
  assert.equal(allowedInput.status, 200)

  // 5. Untrust device mid-session -> kills live session immediately!
  const untrustRes = await adminRequest(pipePath, adminSecret, 'POST', `/admin/devices/${paired.deviceId}/trust`, { trusted: false })
  assert.equal(untrustRes.status, 200)
  assert.equal(untrustRes.data.trusted, false)
  const afterUntrust = await adminRequest(pipePath, adminSecret, 'GET', '/admin/sessions')
  assert.equal(afterUntrust.status, 200)
  assert.equal(afterUntrust.data.sessions.length, 0, 'Untrusting must remove the live session before returning')
  for (let i = 0; i < 120 && !streamEnded; i++) await new Promise((r) => setTimeout(r, 25))
  assert.equal(streamEnded, true, 'The client must observe the closed stream')

  // Re-trust -> connects unattended (no approval prompt!), then REVOKE mid-session -> kills session + refuses further requests
  await adminRequest(pipePath, adminSecret, 'POST', `/admin/devices/${paired.deviceId}/trust`, { trusted: true })
  const chUnattended = (await loopbackTailscaleRequest({ port, method: 'POST', reqPath: '/api/auth/challenge' })).data.nonce
  const ts2 = Date.now()
  const sig2 = dev.sign(Buffer.from(`GET\n${reqPath}\n${ts2}\n${chUnattended}\n${paired.deviceId}`, 'utf8'))
  let stream2Ended = false
  const stream2 = await new Promise((resolve) => {
    const req = http.request({
      host: '127.0.0.1', port, path: reqPath, method: 'GET',
      headers: {
        Host: 'laptop.tailnet.ts.net:10000',
        'Tailscale-User-Login': 'owner@example.invalid',
        'X-Private-Remote-Control': '1',
        'X-Device-Id': paired.deviceId,
        'X-Auth-Nonce': chUnattended,
        'X-Auth-Timestamp': String(ts2),
        'X-Auth-Signature': sig2,
      },
    }, (res) => {
      res.on('data', () => {})
      res.on('close', () => { stream2Ended = true })
      res.on('end', () => { stream2Ended = true })
      resolve({ status: res.statusCode, req })
    })
    req.on('error', () => { stream2Ended = true })
    req.end()
  })
  assert.equal(stream2.status, 200)
  t.after(() => { try { stream2.req.destroy() } catch {} })

  const revokeRes = await adminRequest(pipePath, adminSecret, 'POST', `/admin/devices/${paired.deviceId}/revoke`)
  assert.equal(revokeRes.status, 200)
  const afterRevokeStatus = await adminRequest(pipePath, adminSecret, 'GET', '/admin/sessions')
  assert.equal(afterRevokeStatus.status, 200)
  assert.equal(afterRevokeStatus.data.sessions.length, 0, 'Revocation must remove the live session before returning')
  for (let i = 0; i < 120 && !stream2Ended; i++) await new Promise((r) => setTimeout(r, 25))
  assert.equal(stream2Ended, true, 'The revoked client must observe the closed stream')

  const chAfterRevoke = (await loopbackTailscaleRequest({ port, method: 'POST', reqPath: '/api/auth/challenge' })).data.nonce
  const afterRevoke = await signAndSend({ port, deviceId: paired.deviceId, device: dev, reqPath: '/api/info', nonce: chAfterRevoke })
  assert.equal(afterRevoke.status, 403)
})

test('§4 + DECISIONS: disk write policy by trust (trusted=R/W + trash, untrusted=R/O) & path traversal/junction/ADS safety', async (t) => {
  const { env, port, pipePath, adminSecret } = await startStrictServer(t)
  const trustedDev = generateDevice('ecdsa-p256')
  const untrustedDev = generateDevice('ed25519')

  const c1 = (await adminRequest(pipePath, adminSecret, 'POST', '/admin/pair/create', { trustOnPair: true })).data.code
  const pTrusted = (await loopbackTailscaleRequest({
    port, method: 'POST', reqPath: '/api/auth/pair',
    body: { code: c1, publicKey: trustedDev.publicKeyPem, deviceName: 'Trusted PC', platform: 'windows' },
  })).data

  const c2 = (await adminRequest(pipePath, adminSecret, 'POST', '/admin/pair/create', { trustOnPair: false })).data.code
  const pUntrusted = (await loopbackTailscaleRequest({
    port, method: 'POST', reqPath: '/api/auth/pair',
    body: { code: c2, publicKey: untrustedDev.publicKeyPem, deviceName: 'Untrusted PC', platform: 'windows' },
  })).data

  // Untrusted device: disk volume is READ-ONLY
  const chU1 = (await loopbackTailscaleRequest({ port, method: 'POST', reqPath: '/api/auth/challenge' })).data.nonce
  const uMkdir = await signAndSend({
    port, method: 'POST', deviceId: pUntrusted.deviceId, device: untrustedDev, reqPath: '/api/mkdir', nonce: chU1,
    body: { root: 'vol-e', path: '', name: 'denied-dir' },
  })
  assert.equal(uMkdir.status, 403)

  // Trusted device: disk volume is READ/WRITE + trash/restore works
  const chT1 = (await loopbackTailscaleRequest({ port, method: 'POST', reqPath: '/api/auth/challenge' })).data.nonce
  const tMkdir = await signAndSend({
    port, method: 'POST', deviceId: pTrusted.deviceId, device: trustedDev, reqPath: '/api/mkdir', nonce: chT1,
    body: { root: 'vol-e', path: '', name: 'trusted-dir' },
  })
  assert.equal(tMkdir.status, 200)

  const tTrash = await signAndSend({
    port, method: 'POST', deviceId: pTrusted.deviceId, device: trustedDev, reqPath: '/api/trash',
    nonce: tMkdir.headers['x-auth-next-nonce'],
    body: { root: 'vol-e', path: 'diskfile.txt' },
  })
  assert.equal(tTrash.status, 200)
  assert.ok(tTrash.data.id)

  const tRestore = await signAndSend({
    port, method: 'POST', deviceId: pTrusted.deviceId, device: trustedDev, reqPath: '/api/restore',
    nonce: tTrash.headers['x-auth-next-nonce'],
    body: { root: 'vol-e', id: tTrash.data.id },
  })
  assert.equal(tRestore.status, 200)
  assert.equal(await fs.readFile(path.join(env.diskVol, 'diskfile.txt'), 'utf8'), 'disk-content')

  // Path safety: traversal, ADS (:), Windows device names (CON), junction escape
  let nonce = tRestore.headers['x-auth-next-nonce']
  for (const badPath of ['../outside/secret.txt', 'hello.txt:stream', 'CON', 'NUL.txt']) {
    const res = await signAndSend({
      port, deviceId: pTrusted.deviceId, device: trustedDev,
      reqPath: '/api/file?root=files&path=' + encodeURIComponent(badPath), nonce,
    })
    assert.equal(res.status, 400, `Expected 400 for unsafe path: ${badPath}`)
    nonce = (await loopbackTailscaleRequest({ port, method: 'POST', reqPath: '/api/auth/challenge' })).data.nonce
  }

  // Junction / symlink escape MUST be blocked (403)
  const linkPath = path.join(env.shared, 'escape-link')
  await fs.symlink(env.outside, linkPath, process.platform === 'win32' ? 'junction' : 'dir')
  const escRes = await signAndSend({
    port, deviceId: pTrusted.deviceId, device: trustedDev,
    reqPath: '/api/file?root=files&path=' + encodeURIComponent('escape-link/secret.txt'), nonce,
  })
  assert.equal(escRes.status, 403)
})

test('§5 + admin channel + legacy Android 1.1.5 migration & strict toggle', async (t) => {
  const env = await makeTempEnv(t)
  const port = await freePort()
  const authState = path.join(env.runtime, 'desktop-auth')
  await fs.mkdir(authState, { recursive: true })
  // Seed legacy 1.1.5 devices.json
  const legacyToken = 'A'.repeat(43)
  const legacyDigest = createHash('sha256').update(legacyToken).digest('hex')
  await fs.writeFile(path.join(authState, 'devices.json'), JSON.stringify([
    { digest: legacyDigest, until: Date.now() + 86400_000 },
  ]))

  const server = await serve({
    port, local: false,
    roots: [{ id: 'files', label: 'الملفات', path: env.shared, writable: true }],
    runtime: env.runtime,
    tailscale: { host: 'laptop.tailnet.ts.net', login: 'owner@example.invalid', port: 10000 },
    skipTailscaleProbe: true,
    desktop: { binary: process.execPath, args: [fixtureScript, '-', '-'], state: authState },
    auth: { requireDeviceKey: true, allowLegacyClients: false },
  })
  t.after(() => new Promise((resolve) => server.close(resolve)))

  const { pipePath, secret } = server.admin

  // Admin channel rejects wrong secret
  const badAdmin = await adminRequest(pipePath, 'wrong-secret', 'GET', '/admin/status')
  assert.equal(badAdmin.status, 403)

  // Legacy device migrated automatically without re-pair
  const devList = await adminRequest(pipePath, secret, 'GET', '/admin/devices')
  assert.equal(devList.status, 200)
  assert.equal(devList.data.devices.length, 1)
  assert.equal(devList.data.devices[0].legacy, true)

  // Strict mode (default): legacy bearer X-Desktop-Key is refused on /api/info and /api/file
  const strictInfo = await loopbackTailscaleRequest({ port, reqPath: '/api/info', headers: { 'X-Desktop-Key': legacyToken } })
  assert.equal(strictInfo.status, 403)
  const strictFile = await loopbackTailscaleRequest({ port, reqPath: '/api/file?root=files&path=hello.txt', headers: { 'X-Desktop-Key': legacyToken } })
  assert.equal(strictFile.status, 403)

  // Enable legacy Android 1.1.5 flag via admin -> legacy phone works without re-pair
  const toggleRes = await adminRequest(pipePath, secret, 'POST', '/admin/auth/policy', { allowLegacyClients: true })
  assert.equal(toggleRes.status, 200)
  assert.equal(toggleRes.data.allowLegacyClients, true)

  const legacyInfo = await loopbackTailscaleRequest({ port, reqPath: '/api/info' })
  assert.equal(legacyInfo.status, 200)
  const legacyDesktop = await loopbackTailscaleRequest({ port, reqPath: '/api/desktop/screens', headers: { 'X-Desktop-Key': legacyToken } })
  assert.equal(legacyDesktop.status, 200)

  // Audit logs NEVER leak secrets, pairing codes, tokens, or owner login
  const code = (await adminRequest(pipePath, secret, 'POST', '/admin/pair/create', { trustOnPair: false })).data.code
  const logsRes = await adminRequest(pipePath, secret, 'GET', '/admin/logs')
  const logsDump = JSON.stringify(logsRes.data)
  assert.equal(logsDump.includes(secret), false, 'Admin secret must never appear in logs')
  assert.equal(logsDump.includes(code), false, 'Pairing code must never appear in logs')
  assert.equal(logsDump.includes(legacyToken), false, 'Legacy token must never appear in logs')
  assert.equal(logsDump.includes('owner@example.invalid'), false, 'Full Tailscale login must never appear in logs')
})
