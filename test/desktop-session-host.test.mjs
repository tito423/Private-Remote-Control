import assert from 'node:assert/strict'
import { execFileSync } from 'node:child_process'
import { createHmac, randomUUID } from 'node:crypto'
import { once } from 'node:events'
import fs from 'node:fs/promises'
import { createServer } from 'node:net'
import os from 'node:os'
import path from 'node:path'
import { Writable } from 'node:stream'
import { test } from 'node:test'
import { makeDesktop } from '../desktop/desktop.mjs'
import { makeUacAlerts, watchUacAlerts } from '../desktop/uac-alerts.mjs'
import { startScheduledServer } from '../desktop/boot-server.mjs'
import { logConsoleToFile, whileHeld } from '../audit.mjs'
import { setTimeout as delay } from 'node:timers/promises'

const secret = 'b5'.repeat(32)
const ordinaryFrame = Buffer.from([0, 0, 0, 1, 42])
const lockFrame = Buffer.from([0, 0, 0, 1, 43])

test('Secure desktop selection uses the Windows lock state and input desktop together', async (t) => {
  if (process.platform !== 'win32') return t.skip('Windows .NET Framework required')
  const csc = path.join(process.env.WINDIR, 'Microsoft.NET/Framework64/v4.0.30319/csc.exe')
  try { await fs.access(csc) } catch { return t.skip('Windows .NET Framework compiler unavailable') }
  const directory = await fs.mkdtemp(path.join(os.tmpdir(), 'ps-desktop-decision-'))
  t.after(() => fs.rm(directory, { recursive: true, force: true }))
  const binary = path.join(directory, 'decision.exe')
  const sources = ['desktop/DesktopHost.cs', 'desktop/DesktopPower.cs', 'desktop/SessionService.cs', 'desktop/SessionOperations.cs',
    'desktop/UacMonitor.cs', 'desktop/UacPrompt.cs', 'desktop/PhoneMic.cs', 'desktop/StopBarFold.cs', 'desktop/DesktopCapture.cs', 'desktop/DxgiCapture.cs', 'desktop/DxgiNative.cs',
    'test/desktop-session-host/WindowsDesktopDecision.cs']
  const absoluteSources = sources.map((source) => path.resolve(source))
  execFileSync(csc, ['/nologo', '/target:exe', '/platform:x64', '/warnaserror+', '/main:WindowsDesktopDecision',
    '/reference:System.Drawing.dll', '/reference:System.Windows.Forms.dll', '/reference:System.Web.Extensions.dll',
    '/reference:System.ServiceProcess.dll', '/reference:System.Core.dll', '/reference:System.Management.dll',
    ...['UIAutomationClient', 'UIAutomationTypes', 'WindowsBase'].map((name) => '/reference:' + path.join(path.dirname(csc), 'WPF', name + '.dll')),
    `/out:${binary}`, ...absoluteSources], { stdio: 'inherit' })
  execFileSync(binary, { stdio: 'inherit' })
})

async function until(ready) {
  for (let attempt = 0; attempt < 200 && !ready(); attempt++) await delay(20)
  assert.ok(ready(), 'the expected state was not reached in time')
}

function int32(value) {
  const buffer = Buffer.alloc(4)
  buffer.writeInt32BE(value)
  return buffer
}

async function setup(t, { retryMs = 0, trusted = true, secretOnDisk = secret, service = true, onHeader, ordinary = '', onSecureViewer, onSecureInput } = {}) {
  const directory = await fs.mkdtemp(path.join(os.tmpdir(), 'ps-session-'))
  t.after(() => fs.rm(directory, { recursive: true, force: true }))
  const secretPath = path.join(directory, 'secret')
  const pipePath = process.platform === 'win32' ?
    '\\\\.\\pipe\\ps-session-test-' + randomUUID() : path.join(directory, 'socket')
  if (secretOnDisk !== null) await fs.writeFile(secretPath, secretOnDisk)
  let connections = 0
  let header = null
  if (service) {
    const sockets = new Set()
    const server = createServer((socket) => {
      connections++
      sockets.add(socket)
      socket.on('error', () => {})
      socket.once('close', () => sockets.delete(socket))
      let bytes = Buffer.alloc(0)
      let proofSent = false
      let headerReceived = false
      socket.on('data', (chunk) => {
        if (headerReceived) return
        bytes = Buffer.concat([bytes, chunk])
        if (!proofSent && bytes.length >= 32) {
          const proof = createHmac('sha256', Buffer.from(secret, 'hex')).update(bytes.subarray(0, 32)).digest()
          bytes = bytes.subarray(32)
          proofSent = true
          socket.write(proof.subarray(0, 7))
          socket.write(proof.subarray(7))
        }
        const end = bytes.indexOf(10)
        if (proofSent && end !== -1) {
          headerReceived = true
          header = bytes.subarray(0, end).toString('utf8')
          if (onHeader) onHeader(socket, connections)
          else socket.destroy()
        }
      })
    })
    server.listen(pipePath)
    await once(server, 'listening')
    t.after(() => {
      for (const socket of sockets) socket.destroy()
      return new Promise((resolve) => server.close(resolve))
    })
  }

  const device = { id: 'test-phone', deviceName: 'Test phone', trusted }
  const logs = []
  const audit = {
    log: (...args) => logs.push(args),
    emit(event, data) {
      if (event === 'approval-requested') void desktop.decideApproval(data.id, 'approve')
    },
  }
  const desktop = makeDesktop({
    binary: process.execPath,
    args: ['--eval', 'process.stdout.write(Buffer.from([0, 0, 0, 1, 42]));' + ordinary, '--'],
    audit,
    auth: { getDeviceById: async () => device },
    testMode: true,
    sessionHost: { secretPath, pipePath, retryMs },
    onSecureViewer,
    onSecureInput,
  })
  const chunks = []
  const makeResponse = (received = []) => {
    const next = new Writable({
      write(chunk, _encoding, callback) {
        received.push(chunk)
        callback()
      },
    })
    next.writeHead = (code) => { assert.equal(code, 200) }
    next.flushHeaders = () => {}
    return next
  }
  const response = makeResponse(chunks)
  return {
    desktop, device, response, logs, makeResponse,
    get connections() { return connections },
    get header() { return header },
    get output() { return Buffer.concat(chunks) },
  }
}

const fallbackCases = [
  { label: 'missing secret skips the pipe', secretOnDisk: null, attempts: 0, reason: 'secret-unavailable' },
  { label: 'wrong secret cannot authenticate the pipe', secretOnDisk: '5b'.repeat(32), attempts: 1, reason: 'pipe-refused' },
  { label: 'server refusal after header falls back', attempts: 1, sendsHeader: true, reason: 'pipe-refused' },
  { label: 'missing service falls back', service: false, attempts: 0, reason: 'pipe-unavailable' },
  { label: 'untrusted device stays on ordinary helper even after approval', trusted: false, attempts: 0 },
  { label: 'view-only device stays on ordinary helper', viewOnly: true, attempts: 0 },
]

for (const scenario of fallbackCases) {
  test('Lock screen: ' + scenario.label, async (t) => {
    const result = await setup(t, scenario)
    await result.desktop.stream(result.response, result.device, 0, 1, false, { viewOnly: scenario.viewOnly })
    assert.equal(result.connections, scenario.attempts)
    // A control session asks the service for the full-desktop SYSTEM helper (last field).
    assert.equal(result.header, scenario.sendsHeader ? secret + ' 0 1 0 0 0 1' : null)
    assert.deepEqual(result.output, ordinaryFrame)
    assert.equal(result.logs.find((entry) => entry[0] === 'security' && entry[3]?.reason)?.[3].reason, scenario.reason)
    assert.equal(JSON.stringify(result.logs).includes(secret), false)
  })
}

test('Full desktop: a trusted control session runs in the SYSTEM helper and audits it', async (t) => {
  const result = await setup(t, {
    onHeader(socket) {
      const cursorSeed = Buffer.concat([int32(-1), Buffer.alloc(16)])
      const event = Buffer.concat([int32(-2), int32(2), Buffer.from('{}')])
      socket.write(Buffer.concat([Buffer.from([1]), cursorSeed, event, lockFrame.subarray(0, 3)]))
      socket.write(Buffer.concat([lockFrame.subarray(3), int32(-3)]))
    },
  })
  await result.desktop.stream(result.response, result.device, -1, 3, true, { protoV2: true })
  assert.equal(result.connections, 1)
  assert.equal(result.header, secret + ' -1 3 1 1 0 1')
  assert.deepEqual(result.output, Buffer.concat([int32(-1), Buffer.alloc(16), int32(-2), int32(2),
    Buffer.from('{}'), lockFrame, ordinaryFrame]))
  // Not a lock-screen session: no protected-desktop start/stop, one full-desktop audit line.
  assert.deepEqual(result.logs.filter((entry) => entry[0] === 'security' && entry[3]?.phase).length, 0)
  assert.ok(result.logs.some((entry) => entry[0] === 'security' && entry[2].includes('بصلاحية النظام')))
  assert.equal(JSON.stringify(result.logs).includes(secret), false)
})

test('Cold boot: a signed trusted phone receives Winlogon before an owner logs on and follows the owner desktop', async (t) => {
  const input = []
  const frames = []
  let result
  result = await setup(t, {
    onHeader(socket, connection) {
      if (connection === 1) {
        socket.write(Buffer.concat([Buffer.from([4]), int32(0), lockFrame]))
        socket.on('data', (data) => {
          input.push(JSON.parse(data.toString('utf8')))
          socket.write(int32(-3))
        })
      } else {
        socket.end(Buffer.concat([Buffer.from([1]), ordinaryFrame]))
      }
    },
    onSecureViewer(viewer) {
      if (!viewer) return
      frames.push(viewer.id)
      result.desktop.input(result.device, { session: viewer.id, events: [{ op: 'key', key: 9, mod: 0 }] }, { signed: true })
    },
  })
  await result.desktop.stream(result.response, result.device, -1, 1, false, { signed: true, protoV2: true })
  assert.equal(result.connections, 2)
  assert.equal(result.header, secret + ' -1 1 0 1 0 1')
  assert.deepEqual(result.output, Buffer.concat([lockFrame, ordinaryFrame]))
  assert.deepEqual(input, [[{ op: 'key', key: 9, mod: 0 }]])
  assert.equal(frames.length, 1)
  assert.deepEqual(result.logs.filter((entry) => entry[3]?.phase).map((entry) => entry[3].phase), ['start', 'stop'])
})

test('Cold boot: an unavailable or different console produces a bilingual error before streaming', async (t) => {
  const result = await setup(t, { onHeader(socket) { socket.write(Buffer.from([3])) } })
  await assert.rejects(
    result.desktop.stream(result.response, result.device, 0, 1),
    (error) => error.status === 503 && /تعذّر.*Could not start/.test(error.message),
  )
  assert.equal(result.output.length, 0)
  assert.ok(result.logs.some((entry) => entry[3]?.reason === 'console-unavailable'))
})

test('Windows sign-in: a console that is still changing is asked again until it is ready', async (t) => {
  const image = Buffer.from([0, 0, 0, 1, 42])
  const result = await setup(t, {
    retryMs: 5000,
    onHeader(socket, connections) {
      if (connections < 3) return socket.end(Buffer.from([3]))
      socket.end(Buffer.concat([Buffer.from([1]), image]))
    },
  })
  await result.desktop.stream(result.response, result.device, 0, 1)
  assert.equal(result.connections, 3)
  assert.deepEqual(result.output, image)
})

test('A phone whose session dropped opens the screen again at once; another phone still waits', async (t) => {
  const image = Buffer.from([0, 0, 0, 1, 42])
  const result = await setup(t, { onHeader(socket) { socket.write(Buffer.concat([Buffer.from([1]), image])) } })
  result.device.publicKey = 'same-phone-key'
  const options = { protoV2: true, resumable: true }
  const first = result.makeResponse()
  void result.desktop.stream(first, result.device, 0, 1, false, options).catch(() => {})
  await until(() => result.desktop.hasWork() && result.connections === 1)
  await delay(100)
  first.destroy()
  await delay(50)
  await assert.rejects(
    result.desktop.stream(result.makeResponse(), { ...result.device, id: 'other-phone' }, 0, 1, false, options),
    { status: 409 },
  )
  const received = []
  const second = result.makeResponse(received)
  void result.desktop.stream(second, result.device, 0, 1, false, options).catch(() => {})
  await until(() => received.length > 0)
  assert.equal(result.connections, 2)
  second.destroy()
  result.desktop.terminateByDevice(result.device.id)
})

test('Cold boot: blank packets before EOF never start a black stream', async (t) => {
  const result = await setup(t, { onHeader(socket) { socket.end(Buffer.concat([Buffer.from([4]), int32(0)])) } })
  await assert.rejects(
    result.desktop.stream(result.response, result.device, 0, 1),
    (error) => error.status === 503 && /Could not start/.test(error.message),
  )
  assert.equal(result.output.length, 0)
})

test('Cold boot: a helper that sends blank packets without an image times out', { timeout: 15000 }, async (t) => {
  const result = await setup(t, { onHeader(socket) { socket.write(Buffer.concat([Buffer.from([4]), int32(0)])) } })
  await assert.rejects(
    result.desktop.stream(result.response, result.device, 0, 1),
    (error) => error.status === 503 && /Could not start/.test(error.message),
  )
  assert.equal(result.output.length, 0)
  assert.ok(result.logs.some((entry) => entry[3]?.reason === 'first-frame-timeout'))
})

test('Cold boot: the interactive server waits for the live desktop before taking the port', async (t) => {
  const runtime = await fs.mkdtemp(path.join(os.tmpdir(), 'ps-boot-handoff-'))
  t.after(() => fs.rm(runtime, { recursive: true, force: true }))
  let busy = true
  let listening = false
  const boot = {
    hasDesktopWork: () => busy,
    close(callback) {
      listening = false
      callback()
    },
  }
  let bootListening
  const bootStarted = new Promise((resolve) => { bootListening = resolve })
  const handoff = startScheduledServer({ beforeLogon: true, runtime, start: async () => {
    listening = true
    bootListening()
    return boot
  } })
  await Promise.race([bootStarted, handoff])
  const interactive = {}
  const next = startScheduledServer({ beforeLogon: false, runtime, start: async () => {
    if (listening) throw Object.assign(new Error('Port in use'), { code: 'EADDRINUSE' })
    return interactive
  } })
  try {
    await Promise.race([handoff, next, (async () => {
      for (let attempt = 0; attempt < 30 && !boot.handingOff; attempt++) await delay(100)
    })()])
    assert.equal(boot.handingOff, true)
    assert.equal(listening, true)
  } finally {
    busy = false
    const [, interactiveServer] = await Promise.all([handoff, next])
    assert.strictEqual(interactiveServer, interactive)
  }
})

test('Lock screen: a stalled handshake falls back within three seconds', async (t) => {
  const result = await setup(t, { onHeader() {} })
  const started = Date.now()
  await result.desktop.stream(result.response, result.device, 0, 1)
  assert.deepEqual(result.output, ordinaryFrame)
  assert.equal(result.logs.find((entry) => entry[0] === 'security')?.[3]?.reason, 'timeout')
  assert.ok(result.logs.length > 0 && Date.now() - started < 3400)
})

test('Lock screen: an ordinary session switches when Windows locks and preserves the local Stop reason', async (t) => {
  const result = await setup(t, {
    ordinary: "if (process.env.PRIVATE_SERVER_LOCK_HANDOFF === '1') process.stdout.write(Buffer.from([255, 255, 255, 251]))",
    onHeader(socket, connection) {
      if (connection === 1) socket.write(Buffer.from([2]))
      else socket.write(Buffer.concat([Buffer.from([1]), lockFrame, int32(-4)]))
    },
  })
  await result.desktop.stream(result.response, result.device, 0, 1)
  assert.equal(result.connections, 2)
  assert.deepEqual(result.output, Buffer.concat([ordinaryFrame, lockFrame]))
  assert.deepEqual(result.logs.filter((entry) => entry[0] === 'security').map((entry) => entry[3].phase), ['start', 'stop'])
  assert.equal(result.logs.find((entry) => entry[3]?.reason)?.[3].reason, 'local-stopped')
})

test('Lock screen: a lock signal still hands off after the service reported an intervening unlock', async (t) => {
  const result = await setup(t, {
    ordinary: "if (['1', 'after-unlock'].includes(process.env.PRIVATE_SERVER_LOCK_HANDOFF)) process.stdout.write(Buffer.from([255, 255, 255, 251]))",
    onHeader(socket, connection) {
      if (connection <= 2) socket.end(Buffer.from([2]))
      else socket.end(Buffer.concat([Buffer.from([1]), lockFrame, int32(-4)]))
    },
  })
  await result.desktop.stream(result.response, result.device, 0, 1)
  assert.equal(result.connections, 3)
  assert.deepEqual(result.output, Buffer.concat([ordinaryFrame, ordinaryFrame, lockFrame]))
})

test('Full desktop: enabling view-only closes the SYSTEM pipe and continues with the ordinary helper', async (t) => {
  const result = await setup(t, {
    onHeader(socket) { socket.write(Buffer.concat([Buffer.from([1]), lockFrame])) },
  })
  result.response.writeHead = (_code, headers) => {
    result.desktop.setViewOnly(headers['X-Desktop-Session'], true)
  }
  await result.desktop.stream(result.response, result.device, 0, 1)
  assert.equal(result.connections, 1)
  assert.deepEqual(result.output, Buffer.concat([lockFrame, ordinaryFrame]))
  assert.equal(result.header, secret + ' 0 1 0 0 0 1')
  assert.ok(result.logs.some((entry) => entry[0] === 'security' && entry[2].includes('بصلاحية النظام')))
})

test('Winlogon input reaches the relay only from the signed trusted control session', async (t) => {
  const packets = []
  const views = []
  const controls = []
  const result = await setup(t, {
    onSecureViewer: (...change) => views.push(change),
    onSecureInput: (sessionId) => controls.push(sessionId),
    onHeader(socket) {
      socket.write(Buffer.concat([Buffer.from([4]), lockFrame]))
      socket.on('data', (chunk) => {
        packets.push(chunk.toString('utf8'))
        socket.write(int32(-4))
      })
    },
  })
  let session
  result.response.writeHead = (_code, headers) => {
    session = headers['X-Desktop-Session']
    const message = { session, events: [{ op: 'move', x: .4, y: .5 }] }
    assert.throws(() => result.desktop.input(result.device, message, { signed: false }), { status: 403 })
    assert.throws(() => result.desktop.input({ ...result.device, trusted: false }, message), { status: 403 })
    assert.throws(() => result.desktop.input({ ...result.device, id: 'other' }, message), { status: 409 })
    assert.equal(result.desktop.input(result.device, message).ok, true)
  }
  await result.desktop.stream(result.response, result.device, 0, 1)
  assert.deepEqual(packets, ['[{"op":"move","x":0.4,"y":0.5}]\n'])
  assert.deepEqual(views, [[{ id: session, deviceId: result.device.id }], [null, session]])
  assert.deepEqual(controls, [session])
})

test('UAC audit associates a short prompt with the secure viewer and input after it closes', async () => {
  const entries = []
  const alerts = makeUacAlerts({
    auth: { listDevices: async () => [] },
    audit: { log: (category, _severity, _message, meta) => entries.push({ category, ...meta }) },
    isViewOnly: () => false,
  })
  const viewer = { id: 'session', deviceId: 'phone' }
  const id = '1'.repeat(32)
  const started = Date.now() - 1
  alerts.setViewer(viewer)
  alerts.control(viewer.id)
  alerts.control(viewer.id)
  alerts.setViewer(null, viewer.id)
  await alerts.update({
    generation: '2'.repeat(32),
    events: [
      { id, phase: 'start', seq: 1, at: started },
      { id, phase: 'stop', seq: 2, at: Date.now() + 1 },
    ],
  })
  assert.deepEqual(entries.map(({ phase }) => phase), ['start', 'view-start', 'control', 'view-stop', 'stop'])
  assert.ok(entries.every(({ category, promptId }) => category === 'security' && promptId === id))
  assert.ok(entries.slice(1, -1).every(({ sessionId, deviceId }) => sessionId === viewer.id && deviceId === viewer.deviceId))
})

test('A phone alert waits for the picture its Yes / No buttons need, but not forever', async (t) => {
  t.mock.timers.enable({ apis: ['setTimeout'] })
  const phone = { id: 'phone', trusted: true, platform: 'android', legacy: false }
  const alerts = makeUacAlerts({
    auth: { listDevices: async () => [phone], getDeviceById: async () => phone },
    audit: { log() {} }, isViewOnly: () => false, pictureWaitMs: 2_500,
  })
  const generation = '3'.repeat(32), quick = '4'.repeat(32), slow = '5'.repeat(32)
  const shown = async () => (await alerts.read(phone, '', { destroyed: false })).alerts.map(({ id, image }) => ({ id, buttons: image !== null }))
  const picture = (id) => ({ id, jpeg: Buffer.from([0xff, 0xd8, 0xff, 0xd9]).toString('base64') })

  const events = [{ id: quick, phase: 'start', seq: 1 }]
  await alerts.update({ generation, events })
  assert.deepEqual(await shown(), [], 'an alert without buttons must not pop up first')
  await alerts.update({ generation, events, image: picture(quick) })
  assert.deepEqual(await shown(), [{ id: quick, buttons: true }])

  events.push({ id: quick, phase: 'stop', seq: 2 }, { id: slow, phase: 'start', seq: 3 })
  await alerts.update({ generation, events })
  t.mock.timers.tick(2_499)
  assert.deepEqual(await shown(), [])
  t.mock.timers.tick(1)
  assert.deepEqual(await shown(), [{ id: slow, buttons: false }], 'a prompt with no picture is still announced')
  await alerts.update({ generation, events, image: picture(slow) })
  assert.deepEqual(await shown(), [{ id: slow, buttons: true }])
})

test('A prompt behind the lock screen is announced at once, and answered only after the laptop is unlocked', async () => {
  const phone = { id: 'phone', trusted: true, platform: 'android', legacy: false }
  const answers = []
  const alerts = makeUacAlerts({
    auth: { listDevices: async () => [phone], getDeviceById: async () => phone },
    audit: { log() {} }, isViewOnly: () => false,
    submitAnswer: async (id, choice) => { answers.push([id, choice]); return { result: 'ok' } },
  })
  const id = '7'.repeat(32), generation = '6'.repeat(32), events = [{ id, phase: 'start', seq: 1 }]
  const image = { id, jpeg: Buffer.from([0xff, 0xd8, 0xff, 0xd9]).toString('base64') }
  const read = async () => (await alerts.read(phone, '', { destroyed: false })).alerts
  const approve = () => alerts.answer(phone, async () => ({ id, answer: 'yes' }))

  await alerts.update({ generation, events, locked: true, image })
  assert.deepEqual(await read(), [{ id, locked: true, program: null, publisher: null, image: null }])
  await assert.rejects(approve(), { status: 423 })
  assert.deepEqual(answers, [], 'nothing may be approved behind the lock screen')

  await alerts.update({ generation, events, locked: false, image })
  const [unlocked] = await read()
  assert.equal(unlocked.locked, false)
  assert.ok(unlocked.image)
  assert.deepEqual(await approve(), { result: 'approved' })

  await alerts.update({ generation, events, locked: true, image })
  assert.equal((await read())[0].image, null, 'locking again hides the picture')
})

test('A file another program holds for a moment is tried again; a real error is not', async () => {
  let calls = 0
  const held = async () => {
    if (++calls < 3) throw Object.assign(new Error('held'), { code: 'EPERM' })
    return 'saved'
  }
  assert.equal(await whileHeld(held, [1, 1, 1]), 'saved')
  assert.equal(calls, 3)
  await assert.rejects(whileHeld(async () => { throw Object.assign(new Error('held'), { code: 'EBUSY' }) }, [1]), { code: 'EBUSY' })
  let missing = 0
  await assert.rejects(whileHeld(async () => { missing++; throw Object.assign(new Error('gone'), { code: 'ENOENT' }) }, [1, 1]), { code: 'ENOENT' })
  assert.equal(missing, 1)
})

test('The service writes its messages to a file without secrets', async (t) => {
  const directory = await fs.mkdtemp(path.join(os.tmpdir(), 'ps-log-'))
  t.after(() => fs.rm(directory, { recursive: true, force: true }))
  const target = {}
  logConsoleToFile(directory, target)
  target.warn('Desktop stream failed: HTTP 503')
  target.error('token ' + 'a'.repeat(43))
  const [file] = await fs.readdir(directory)
  const lines = (await fs.readFile(path.join(directory, file), 'utf8')).trimEnd().split(String.fromCharCode(10))
  assert.equal(lines.length, 2)
  assert.match(lines[0], /warn Desktop stream failed: HTTP 503$/)
  assert.match(lines[1], /REDACTED/)
  assert.doesNotMatch(lines[1], /a{43}/)
})

test('watchUacAlerts stops serving stale prompts on repeated refusals or exceptions and logs outage transitions once', async () => {
  const phone = { id: 'phone', trusted: true, platform: 'android', legacy: false }
  const alerts = makeUacAlerts({
    auth: { listDevices: async () => [phone], getDeviceById: async () => phone },
    audit: { log() {} }, isViewOnly: () => false, pictureWaitMs: 1,
  })
  const generation = '8'.repeat(32), promptId = '9'.repeat(32)
  const image = { id: promptId, jpeg: Buffer.from([0xff, 0xd8, 0xff, 0xd9]).toString('base64') }
  const warnings = [], infos = []
  const abort = new AbortController()
  let step = 0
  let staleAlertsMidOutage = null
  const loop = watchUacAlerts(alerts, abort.signal, async () => {
    step++
    if (step === 1) return { snapshot: { generation, events: [{ id: promptId, phase: 'start', seq: 1 }], image } }
    if (step === 2) {
      await delay(25)
      throw Object.assign(new Error('pipe broken'), { code: 'EPIPE' })
    }
    if (step === 3) {
      staleAlertsMidOutage = (await alerts.read(phone, '', { destroyed: false })).alerts.length
      return { refusal: 'pipe-unavailable' }
    }
    return { snapshot: { generation, events: [{ id: promptId, phase: 'start', seq: 1 }], image } }
  }, {
    staleMs: 15,
    pollMs: 5,
    log: { warn: (m) => warnings.push(m), log: (m) => { infos.push(m); abort.abort() } },
  })
  await loop
  assert.equal(staleAlertsMidOutage, 0, 'thrown snapshot errors clear stale online alerts past staleMs')
  assert.deepEqual(warnings, ['UAC alerts snapshot unavailable: EPIPE'])
  assert.deepEqual(infos, ['UAC alerts snapshot restored'])
  const current = await alerts.read(phone, '', { destroyed: false })
  assert.equal(current.alerts.length, 1)
})
