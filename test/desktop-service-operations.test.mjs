import assert from 'node:assert/strict'
import { createHmac, randomUUID } from 'node:crypto'
import { once } from 'node:events'
import fs from 'node:fs/promises'
import { createServer } from 'node:net'
import os from 'node:os'
import path from 'node:path'
import { Readable, Writable } from 'node:stream'
import { setTimeout as delay } from 'node:timers/promises'
import { test } from 'node:test'
import { makeDesktop, watchWindowsSignInPower } from '../desktop/desktop.mjs'

const secret = '72'.repeat(32)
const png = Buffer.from([137, 80, 78, 71, 13, 10, 26, 10, 42])
const screens = [{ id: 0, width: 1920, height: 1080, x: 0, y: 0, primary: true },
  { id: 1, width: 1080, height: 1920, x: -1080, y: 0, primary: false }]

function mockReader(socket) {
  const iterator = socket[Symbol.asyncIterator]()
  let pending = Buffer.alloc(0)
  async function read(length) {
    while (pending.length < length) {
      const next = await iterator.next()
      if (next.done) return null
      pending = Buffer.concat([pending, next.value])
    }
    const value = pending.subarray(0, length)
    pending = pending.subarray(length)
    return value
  }
  async function line() {
    const bytes = []
    for (let byte; (byte = await read(1));) {
      if (byte[0] === 10) return Buffer.from(bytes).toString('utf8')
      bytes.push(byte[0])
    }
    return null
  }
  return { read, line }
}

function reply(socket, code, value = Buffer.alloc(0)) {
  const bytes = Buffer.isBuffer(value) ? value : Buffer.from(JSON.stringify(value))
  const header = Buffer.alloc(5)
  header[0] = code
  header.writeUInt32BE(bytes.length, 1)
  socket.write(header.subarray(0, 2))
  socket.write(Buffer.concat([header.subarray(2), bytes]))
}

function response() {
  const chunks = []
  const target = new Writable({
    write(chunk, _encoding, done) { chunks.push(chunk); done() },
  })
  target.data = () => Buffer.concat(chunks)
  target.writeHead = (code, headers) => {
    target.headers = headers
    target.headersSent = true
    target.statusCode = code
    target.emit('headers')
  }
  target.flushHeaders = () => {}
  return target
}

async function until(condition) {
  for (let attempt = 0; attempt < 100; attempt++) {
    if (condition()) return
    await delay(15)
  }
  assert.fail('Expected mock pipe state was not reached')
}

async function fixture(t) {
  const directory = await fs.mkdtemp(path.join(os.tmpdir(), 'prc-service-ops-'))
  const sockets = new Set()
  const servers = []
  const mockErrors = []
  const spawned = path.join(directory, 'direct-spawn')
  t.after(async () => {
    for (const socket of sockets) socket.destroy()
    await Promise.all(servers.map((server) => new Promise((done) => server.close(done))))
    try {
      await assert.rejects(fs.access(spawned), { code: 'ENOENT' })
      assert.deepEqual(mockErrors, [])
    } finally { await fs.rm(directory, { recursive: true, force: true }) }
  })
  const secretPath = path.join(directory, 'mock-proof')
  const calls = []
  const controls = []
  const handlers = new Map()
  await fs.writeFile(secretPath, secret)
  async function listen(channel, run) {
    const pipePath = process.platform === 'win32' ?
      '\\\\.\\pipe\\prc-service-ops-' + randomUUID() : path.join(directory, channel)
    const server = createServer((socket) => {
      sockets.add(socket)
      socket.once('close', () => sockets.delete(socket))
      socket.on('error', () => {})
      void (async () => {
        const reader = mockReader(socket)
        const nonce = await reader.read(32)
        if (!nonce) return
        socket.write(createHmac('sha256', Buffer.from(secret, 'hex')).update(nonce).digest())
        const line = await reader.line()
        if (!line) return
        const [proof, ...header] = line.split(' ')
        assert.equal(proof, secret)
        await run(socket, reader, header)
      })().catch((error) => {
        if (error.code !== 'ECONNRESET' && error.code !== 'ERR_STREAM_PREMATURE_CLOSE') mockErrors.push(error)
        socket.destroy()
      })
    })
    servers.push(server)
    server.listen(pipePath)
    await once(server, 'listening')
    return pipePath
  }

  const pipePath = await listen('stream', async (socket, reader) => {
    socket.write(Buffer.from([1, 0, 0, 0, 1, 42]))
    for (let line; (line = await reader.line());) controls.push(JSON.parse(line))
  })
  const operationPipes = {}
  for (const channel of ['operation', 'audio', 'mic', 'rdp-power']) {
    operationPipes[channel] = await listen(channel, async (socket, reader, [command, size, ...args]) => {
      const payload = Number(size) ? await reader.read(Number(size)) : Buffer.alloc(0)
      const call = { channel, command, payload, args, socket }
      calls.push(call)
      const handler = handlers.get(command)
      assert.ok(handler, 'unexpected operation: ' + command)
      await handler(call, reader)
    })
  }
  const device = { id: 'owner-phone', trusted: true, deviceName: 'Owner phone', publicKey: 'test-public-key' }
  const sessionHost = { secretPath, pipePath, operationPipes, retryMs: 0, timeoutMs: 1300 }
  const legacy = { binary: process.execPath, args: ['--eval', 'require("fs").writeFileSync(process.argv[1], "spawned");', '--', spawned] }
  const desktop = makeDesktop({
    ...legacy, testMode: true, systemService: true, sessionHost,
    auth: { getDeviceById: async (id) => id === device.id ? device : { id, trusted: false } },
  })
  async function open({ resumable = false } = {}) {
    const screen = response()
    const streaming = desktop.stream(screen, device, 0, 1, false, { protoV2: true, resumable })
    streaming.catch(() => {})
    await once(screen, 'headers')
    const session = screen.headers['X-Desktop-Session']
    t.after(async () => { screen.destroy(); await streaming.catch(() => {}) })
    return { screen, session, streaming, control: (op, values = {}) => desktop.control(device, { session, op, ...values }) }
  }
  return { device, desktop, calls, controls, open, handlers, legacy, sessionHost }
}

test('Service mode lists real displays, switches monitor on the relay and takes a bounded screenshot', async (t) => {
  const { device, desktop, open, handlers, controls, calls } = await fixture(t)
  handlers.set('screens', ({ socket }) => reply(socket, 0, screens))
  handlers.set('screenshot', ({ socket, args }) => { assert.deepEqual(args, ['-1']); reply(socket, 0, png) })
  await assert.rejects(desktop.screens(device), { status: 403 })
  assert.deepEqual(await desktop.screens(device, { signed: true }), screens)
  await assert.rejects(desktop.screenshot(device), { status: 409 })
  const { control } = await open()
  await control('monitor', { monitor: 1 })
  await until(() => controls.some((event) => event.control === 'monitor' && event.monitor === 1))
  assert.deepEqual(await desktop.screenshot(device, -1), png)
  handlers.set('screens', ({ socket }) => reply(socket, 3))
  assert.equal((await desktop.screens(device, { signed: true }))[0].id, -1)
  assert.deepEqual(calls.map((call) => call.command), ['screens', 'screenshot', 'screens'])
})

test('Service clipboard carries text and PNG both ways and is disabled with no visible approved viewer', async (t) => {
  const { device, desktop, open, handlers, controls, calls } = await fixture(t)
  const text = 'عربي English\nsecond line'
  const b64 = png.toString('base64')
  handlers.set('clipboard-get', ({ socket, args }) => {
    if (args[0] === '8') reply(socket, 0, { seq: 8, kind: 'image', imageBase64: b64 })
    else if (args[0] === '9') reply(socket, 0, { seq: 9, unchanged: true })
    else reply(socket, 0, { seq: 7, kind: 'text', text })
  })
  handlers.set('clipboard-set', ({ socket, payload }) => {
    assert.ok(payload.equals(Buffer.from(text)) || payload.length === 0)
    reply(socket, 0, { ok: true, kind: 'text', seq: 10 })
  })
  handlers.set('clipboard-set-image', ({ socket, payload }) => {
    assert.deepEqual(payload, png)
    reply(socket, 0, { ok: true, kind: 'image', seq: 11 })
  })
  await assert.rejects(desktop.clipboardGet(device), { status: 409 })
  const { control, screen, streaming } = await open()
  assert.equal((await desktop.clipboardGet(device)).text, text)
  assert.equal((await desktop.clipboardGet(device, { since: 8 })).imageBase64, b64)
  assert.deepEqual(await desktop.clipboardGet(device, { since: 9 }), { seq: 9, unchanged: true })
  assert.equal((await desktop.clipboardSet(device, text)).seq, 10)
  assert.equal((await desktop.clipboardSet(device, '')).seq, 10)
  assert.equal((await desktop.clipboardSet(device, { kind: 'image', imageBase64: b64 })).seq, 11)
  await assert.rejects(desktop.clipboardSet(device, 'x'.repeat(1024 * 1024 + 1)), { status: 413 })
  await assert.rejects(desktop.clipboardSet(device, { kind: 'image', imageBase64: Buffer.alloc(10 * 1024 * 1024 + 1).toString('base64') }), { status: 413 })
  await assert.rejects(desktop.clipboardGet({ id: 'other-phone' }), { status: 403 })
  await control('clipboard', { enabled: false })
  await assert.rejects(desktop.clipboardGet(device), { status: 403 })
  await assert.rejects(desktop.clipboardSet(device, text), { status: 403 })
  await until(() => controls.some((event) => event.control === 'watch-clipboard' && event.enabled === false))
  assert.ok(controls.some((event) => event.control === 'watch-clipboard' && event.enabled === true))
  screen.destroy()
  await streaming.catch(() => {})
  await assert.rejects(desktop.clipboardGet(device), { status: 409 })
  assert.equal(calls.length, 6)
})

test('Service microphone and audio stream concurrently and use independent authenticated lanes', async (t) => {
  const { device, desktop, open, handlers, calls } = await fixture(t)
  const audio = Buffer.from([0, 0, 187, 128, 0, 2, 0, 16, 1, 2, 3, 4])
  const pcm = Buffer.alloc(17000, 42)
  handlers.set('audio', ({ socket }) => {
    socket.write(Buffer.concat([Buffer.alloc(1), audio.subarray(0, 3)]))
    socket.end(audio.subarray(3))
  })
  handlers.set('mic', async ({ socket }, reader) => {
    socket.write(Buffer.alloc(1))
    const received = []
    for (;;) {
      const size = (await reader.read(4)).readUInt32BE()
      if (size === 0) break
      assert.ok(size <= 16384)
      received.push(await reader.read(size))
    }
    assert.deepEqual(Buffer.concat(received), pcm)
    socket.write(Buffer.alloc(1))
  })
  const { session } = await open()
  const audioResponse = response()
  const micResponse = response()
  await Promise.all([
    desktop.audioStream(audioResponse, device, session),
    desktop.micStream(Readable.from([pcm]), micResponse, device, session),
  ])
  assert.equal(audioResponse.headers['X-Desktop-Audio'], 'pcm16')
  assert.deepEqual(audioResponse.data(), audio)
  assert.deepEqual(JSON.parse(micResponse.data()), { ok: true })
  assert.deepEqual(new Set(calls.map(({ channel }) => channel)), new Set(['audio', 'mic']))
  handlers.set('mic', ({ socket }) => socket.write(Buffer.from([5])))
  await assert.rejects(desktop.micStream(Readable.from([pcm]), response(), device, session), { status: 503 })
})

test('Service lock and lock-on-end use the pipe and view-only blocks desktop writes', async (t) => {
  const { device, desktop, open, handlers, calls } = await fixture(t)
  handlers.set('lock', ({ socket }) => reply(socket, 0))
  handlers.set('lock-on-end', ({ socket }) => reply(socket, 0))
  const { session, control } = await open()
  assert.equal((await control('lockOnEnd', { enabled: true })).lockOnEnd, true)
  assert.equal((await control('lockOnEnd', { enabled: false })).lockOnEnd, false)
  assert.equal((await control('lockNow')).ok, true)
  assert.equal((await control('viewOnly', { enabled: true })).viewOnly, true)
  // Applying view-only closes the privileged relay. Deny writes before and after the close.
  const denied = ({ status }) => status === 403 || status === 409
  await assert.rejects(desktop.clipboardSet(device, 'blocked'), denied)
  await assert.rejects(desktop.micStream(Readable.from([]), response(), device, session), denied)
  await assert.rejects(control('lockNow'), denied)
  assert.deepEqual(calls.map(({ command, args }) => [command, args]), [
    ['lock-on-end', ['1']], ['lock-on-end', ['0']], ['lock', []],
  ])
})

test('Service mic recovery and RDP power watching never spawn directly, even without a viewer', async (t) => {
  const { desktop, handlers, legacy, sessionHost, calls } = await fixture(t)
  let rdpClosed = false
  handlers.set('mic-restore', ({ socket }) => reply(socket, 0))
  handlers.set('rdp-power', ({ socket, args }) => {
    assert.deepEqual(args, ['100.64.1.2', '3389'])
    socket.once('close', () => { rdpClosed = true })
    socket.write(Buffer.alloc(1))
    socket.resume()
  })
  const stopMic = desktop.restoreMicrophone()
  t.after(stopMic)
  const stopPower = watchWindowsSignInPower({
    ...legacy, windows: { host: '100.64.1.2', port: 3389 }, systemService: true, sessionHost,
  })
  t.after(stopPower)
  await until(() => calls.length === 2)
  stopPower()
  await until(() => rdpClosed)
  assert.deepEqual(new Set(calls.map(({ command }) => command)), new Set(['rdp-power', 'mic-restore']))
})

test('A pending service clipboard request is cancelled when its viewer detaches and can work after resume', async (t) => {
  const { device, desktop, open, handlers, calls, controls } = await fixture(t)
  let closed = false
  handlers.set('clipboard-get', ({ socket }) => {
    socket.once('close', () => { closed = true })
    socket.resume()
  })
  const { screen, session } = await open({ resumable: true })
  const pending = assert.rejects(desktop.clipboardGet(device), { status: 409 })
  await until(() => calls.length === 1)
  screen.destroy()
  await pending
  await until(() => closed)
  await assert.rejects(desktop.clipboardGet(device), { status: 409 })
  const resumed = response()
  await desktop.resumeStream(resumed, device, session, screen.headers['X-Desktop-Resume'])
  handlers.set('clipboard-get', ({ socket }) => reply(socket, 0, { kind: 'text', seq: 2, text: 'resumed' }))
  assert.equal((await desktop.clipboardGet(device)).text, 'resumed')
  await until(() => controls.filter((event) => event.control === 'watch-clipboard').length >= 3)
  assert.deepEqual(controls.filter((event) => event.control === 'watch-clipboard').map(({ enabled }) => enabled).slice(0, 3),
    [true, false, true])
})
