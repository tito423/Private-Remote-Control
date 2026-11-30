import assert from 'node:assert/strict'
import { randomUUID } from 'node:crypto'
import { EventEmitter } from 'node:events'
import { Readable } from 'node:stream'
import test from 'node:test'
import { MAX_PHONE_FRAME, makePhoneRelay, isPhoneRelayPath } from '../phone-relay.mjs'

const host = { id: randomUUID(), platform: 'android', deviceName: 'Host' }
const viewer = { id: randomUUID(), platform: 'android', deviceName: 'Viewer' }
const other = { id: randomUUID(), platform: 'android', deviceName: 'Other' }
const hostPath = '/api/phone-host/'
const viewerPath = '/api/phones/' + host.id
const authCtx = (device) => ({ device, nextNonce: 'fresh-nonce' })

class Response extends EventEmitter {
  destroyed = false
  blocked = false
  writableLength = 0
  packets = []
  headers = {}

  writeHead(status, headers) { this.status = status; this.headers = headers }
  flushHeaders() { this.emit('headers') }
  write(packet) { this.packets.push(packet); return !this.blocked }
  end(packet) { this.write(packet); this.destroy() }
  destroy() {
    if (this.destroyed) return
    this.destroyed = true
    this.emit('close')
  }
}

function fixture(t, options = {}) {
  const log = []
  const relay = makePhoneRelay({
    audit: { log: (_category, _level, _message, metadata) => log.push(metadata) },
    serverFingerprint: 'fingerprint',
    ...options,
  })
  t.after(() => relay.close())

  function request(pathname, device, { method = 'GET', body, signed = authCtx(device), privateNetwork = true } = {}) {
    const response = new Response()
    const request = Readable.from(body instanceof Buffer ? [body] : [])
    request.method = method
    request.headers = body instanceof Buffer ? { 'content-length': body.length } : {}
    const done = relay.route({
      request, response, privateNetwork, authCtx: signed, url: new URL(pathname, 'https://test.invalid'),
      readJson: async () => body,
      json: (res, data, status, headers) => {
        res.writeHead(status, headers)
        res.data = data
        res.destroy()
      },
    }).catch((error) => {
      response.status = error.status
      response.data = { error: error.message }
      response.destroy()
      if (!error.status) throw error
    })
    return { response, done }
  }

  async function call(...args) {
    const { response, done } = request(...args)
    await done
    return response
  }

  async function register(control = false) {
    const registration = await call(hostPath + 'connect', host, { method: 'POST', body: { width: 1080, height: 2400, control } })
    assert.equal(registration.status, 201)
    return registration.data.host
  }

  async function open(device = viewer, { control = false, viewOnly = false } = {}) {
    const id = await register(control)
    const stream = request(viewerPath + '/stream' + (viewOnly ? '?viewOnly=1' : ''), device)
    const state = await call(hostPath + 'events?host=' + id, host)
    return { id, stream, requestId: state.data.viewer.id }
  }

  function decide(id, requestId, approve, device = host) {
    return call(hostPath + 'decision?host=' + id, device, { method: 'POST', body: { viewer: requestId, approve } })
  }

  function frame(id, requestId, body) {
    return call(hostPath + 'frame?host=' + id + '&viewer=' + requestId, host, { method: 'POST', body })
  }

  function stop(id) {
    return call(hostPath + 'stop?host=' + id, host, { method: 'POST' })
  }

  return { log, relay, request, call, register, open, decide, frame, stop }
}

function packet(value, size = 6) {
  const bytes = Buffer.alloc(4 + size, value)
  bytes.writeInt32BE(size)
  bytes.writeUInt16BE(0xffd8, 4)
  bytes.writeUInt16BE(0xffd9, bytes.length - 2)
  return bytes
}

test('phone paths require the private route and a verified Android device signature', async (t) => {
  const f = fixture(t)
  assert.equal(isPhoneRelayPath('/api/phones'), true)
  assert.equal(isPhoneRelayPath(viewerPath + '/input'), true)
  assert.equal(isPhoneRelayPath(hostPath + 'connect'), true)
  assert.equal(isPhoneRelayPath('/api/phones-extra'), false)
  for (const options of [
    { signed: null },
    { signed: { device: viewer } },
    { signed: { ...authCtx(viewer), legacy: true } },
    { signed: authCtx({ ...viewer, platform: 'windows' }) },
    { privateNetwork: false },
  ]) {
    assert.equal((await f.call('/api/phones', viewer, options)).status, 403)
  }
  const list = await f.call('/api/phones', viewer)
  assert.equal(list.status, 200)
  assert.equal(list.headers['X-Phone-Server-Fingerprint'], 'fingerprint')
})

test('manual approval gates the stream and cannot be given by a different device', async (t) => {
  const f = fixture(t)
  const { id, stream, requestId } = await f.open()
  assert.equal(stream.response.status, undefined)
  assert.equal((await f.frame(id, requestId, packet(2))).status, 410)
  assert.equal((await f.decide(id, requestId, true, other)).status, 410)
  assert.equal((await f.decide(id, randomUUID(), true)).status, 410)
  assert.equal((await f.call(viewerPath + '/stream', other)).status, 409)
  assert.equal((await f.decide(id, requestId, true)).status, 200)
  assert.equal(stream.response.headers['X-Desktop-Session'], requestId)
  assert.equal(stream.response.status, 200)
  const image = packet(9)
  assert.equal((await f.frame(id, requestId, image)).status, 200)
  assert.deepEqual(stream.response.packets, [image])
  assert.equal((await f.stop(id)).status, 200)
  await stream.done
  assert.deepEqual(f.log.map(({event}) => event), ['host-online', 'request', 'approve', 'start', 'stop', 'host-offline'])
})

test('refusal and an expired approval close pending streams', async (t) => {
  const f = fixture(t, { approvalMs: 60 })
  const first = await f.open()
  assert.equal((await f.decide(first.id, first.requestId, false)).status, 200)
  await first.stream.done
  assert.equal(first.stream.response.status, 403)
  const second = await f.open()
  await second.stream.done
  assert.equal(second.stream.response.status, 403)
  assert.equal((await f.decide(second.id, second.requestId, true)).status, 410)
  assert.deepEqual(f.log.filter(({event}) => event === 'refuse').map(({reason}) => reason), ['host-refused', 'approval-timeout'])
})

test('the host long poll wakes on a request and reports viewer cancellation', async (t) => {
  const f = fixture(t)
  const id = await f.register()
  const events = hostPath + 'events?host=' + id + '&revision='
  const pending = f.request(events + '0', host)
  assert.equal(pending.response.status, undefined)
  const stream = f.request(viewerPath + '/stream', viewer)
  await pending.done
  assert.equal(pending.response.data.viewer.name, viewer.deviceName)
  assert.equal(pending.response.data.viewer.approved, false)
  const cancelled = f.request(events + pending.response.data.revision, host)
  stream.response.destroy()
  await cancelled.done
  assert.equal(cancelled.response.data.viewer, null)
})

test('view-only is enforced at the input route and the audit contains metadata only', async (t) => {
  const f = fixture(t)
  const { id, requestId } = await f.open()
  await f.decide(id, requestId, true)
  for (let attempt = 0; attempt < 2; attempt++) {
    const result = await f.call(viewerPath + '/input?session=' + requestId, viewer, {
      method: 'POST', body: { events: [{ type: 'text', text: 'private-text' }] },
    })
    assert.equal(result.status, 403)
  }
  assert.equal(f.log.filter(({event}) => event === 'input-refused').length, 1)
  assert.equal(JSON.stringify(f.log).includes('private-text'), false)
})

test('an exact 8 MiB JPEG packet is accepted and larger or invalid packets cannot enter the stream', async (t) => {
  const f = fixture(t)
  const { id, requestId, stream } = await f.open()
  await f.decide(id, requestId, true)
  const cap = packet(1, MAX_PHONE_FRAME)
  assert.equal((await f.frame(id, requestId, cap)).status, 200)
  assert.equal((await f.frame(id, requestId, packet(1, MAX_PHONE_FRAME + 1))).status, 413)
  assert.equal((await f.frame(id, requestId, Buffer.alloc(10, 8))).status, 400)
  assert.equal(stream.response.packets.length, 1)
  assert.deepEqual(stream.response.packets[0], cap)
})

test('a blocked viewer retains only the latest pending frame and Stop drops it', async (t) => {
  const f = fixture(t)
  const { id, requestId, stream } = await f.open()
  await f.decide(id, requestId, true)
  stream.response.blocked = true
  for (let index = 1; index <= 80; index++) await f.frame(id, requestId, packet(index))
  assert.deepEqual(stream.response.packets, [packet(1)])
  stream.response.emit('drain')
  assert.deepEqual(stream.response.packets, [packet(1), packet(80)])
  await f.frame(id, requestId, packet(81))
  await f.stop(id)
  await stream.done
  stream.response.emit('drain')
  assert.deepEqual(stream.response.packets, [packet(1), packet(80)])
  assert.equal((await f.frame(id, requestId, packet(82))).status, 410)
})

test('host reconnect replaces the old generation and viewer revocation ends its stream', async (t) => {
  const f = fixture(t)
  const first = await f.open()
  await f.decide(first.id, first.requestId, true)
  const second = await f.open()
  await first.stream.done
  assert.notEqual(second.id, first.id)
  assert.equal(first.stream.response.destroyed, true)
  assert.equal((await f.stop(first.id)).status, 410)
  await f.decide(second.id, second.requestId, true)
  f.relay.invalidate(viewer.id, 'revoked')
  await second.stream.done
  assert.equal(second.stream.response.destroyed, true)
  assert.equal((await f.call(viewerPath + '/stream', viewer)).status, 403)
  assert.deepEqual((await f.call('/api/phones', host)).data, [])
})

test('a locked host ends the stream with the desktop lock indicator and no further frames', async (t) => {
  const f = fixture(t)
  const { id, requestId, stream } = await f.open()
  await f.decide(id, requestId, true)
  const result = await f.call(hostPath + 'stop?host=' + id + '&locked=1', host, { method: 'POST' })
  assert.equal(result.status, 200)
  await stream.done
  assert.deepEqual(stream.response.packets, [Buffer.alloc(4)])
  assert.equal((await f.frame(id, requestId, packet(2))).status, 410)
  assert.equal(f.log.find(({event}) => event === 'stop').reason, 'host-locked')
})

test('control reaches the host only from the approved viewer, validated, bounded and audited once', async (t) => {
  const f = fixture(t)
  const { id, requestId } = await f.open(viewer, { control: true })
  const input = (body, device = viewer, session = requestId) =>
    f.call(viewerPath + '/input?session=' + session, device, { method: 'POST', body })
  assert.equal((await input({ type: 'tap', x: 0.5, y: 0.5 })).status, 410)
  await f.decide(id, requestId, true)
  assert.equal((await input({ type: 'tap', x: 0.5, y: 0.5 }, other)).status, 410)
  assert.equal((await input({ type: 'tap', x: 0.5, y: 0.5 }, viewer, randomUUID())).status, 410)
  assert.equal((await input({ type: 'tap', x: 2, y: 0.5 })).status, 400)
  assert.equal((await input({ type: 'key', key: 'format-disk' })).status, 400)
  assert.equal((await input({ type: 'shell', command: 'rm' })).status, 400)
  assert.equal((await input({ events: [{ type: 'tap', x: 0.25, y: 0.75 }, { type: 'key', key: 'back' },
    { type: 'text', text: 'secret-typed' }] })).status, 200)
  for (let i = 0; i < 80; i++) await input({ type: 'key', key: 'home' })
  const state = await f.call(hostPath + 'events?host=' + id + '&revision=-5', host)
  assert.equal(state.data.input.length, 64)
  assert.deepEqual(state.data.input.at(-1), { type: 'key', key: 'home' })
  assert.equal(f.log.filter(({event}) => event === 'control').length, 1)
  assert.equal(JSON.stringify(f.log).includes('secret-typed'), false)
})

test('a viewer that asked for view-only, or a host without control, cannot send input', async (t) => {
  for (const options of [{ control: true, viewOnly: true }, { control: false }]) {
    const f = fixture(t)
    const { id, requestId } = await f.open(viewer, options)
    await f.decide(id, requestId, true)
    const result = await f.call(viewerPath + '/input?session=' + requestId, viewer, {
      method: 'POST', body: { type: 'tap', x: 0.5, y: 0.5 } })
    assert.equal(result.status, 403)
    f.relay.close()
  }
})
