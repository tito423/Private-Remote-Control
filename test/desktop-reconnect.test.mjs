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
import { setTimeout as delay } from 'node:timers/promises'
import { describeSessionEnd, makeDesktop } from '../desktop/desktop.mjs'

const secret = 'c4'.repeat(32)
const lockFrame = Buffer.from([0, 0, 0, 1, 43])

function int32(value) {
  const buffer = Buffer.alloc(4)
  buffer.writeInt32BE(value)
  return buffer
}

function parseControlEvents(buffer) {
  const events = []
  let offset = 0
  while (offset + 4 <= buffer.length) {
    const tag = buffer.readInt32BE(offset)
    offset += 4
    if (tag === -1) {
      offset += 16
    } else if (tag === -2) {
      if (offset + 4 > buffer.length) break
      const len = buffer.readInt32BE(offset)
      offset += 4
      if (offset + len > buffer.length) break
      events.push(JSON.parse(buffer.subarray(offset, offset + len).toString('utf8')))
      offset += len
    } else if (tag > 0) {
      offset += tag
    }
  }
  return events
}

async function until(ready) {
  for (let i = 0; i < 150 && !ready(); i++) await delay(20)
  assert.ok(ready(), 'expected state not reached in time')
}

async function setupPipeDesktop(t, { onHeader, systemService = false, deviceState } = {}) {
  const directory = await fs.mkdtemp(path.join(os.tmpdir(), 'ps-reconnect-'))
  t.after(() => fs.rm(directory, { recursive: true, force: true }))
  const secretPath = path.join(directory, 'secret')
  const pipePath = process.platform === 'win32'
    ? '\\\\.\\pipe\\ps-reconnect-test-' + randomUUID()
    : path.join(directory, 'socket')
  await fs.writeFile(secretPath, secret)

  const sockets = new Set()
  let connections = 0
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
        socket.write(proof)
      }
      const end = bytes.indexOf(10)
      if (proofSent && end !== -1) {
        headerReceived = true
        onHeader(socket, connections)
      }
    })
  })
  server.listen(pipePath)
  await once(server, 'listening')
  t.after(() => {
    for (const socket of sockets) socket.destroy()
    return new Promise((resolve) => server.close(resolve))
  })

  const device = deviceState ?? { id: 'phone-1', deviceName: 'Owner phone', publicKey: 'key-1', trusted: true }
  const desktop = makeDesktop({
    binary: process.execPath,
    args: ['--eval', 'setInterval(() => {}, 1000)', '--'],
    audit: { log() {}, emit() {} },
    auth: { getDeviceById: async (id) => (id === device.id && !device.revoked ? device : null) },
    testMode: true,
    systemService,
    sessionHost: { secretPath, pipePath, retryMs: 0 },
  })

  function makeResponse() {
    const chunks = []
    let headers = {}
    const res = new Writable({
      write(chunk, _encoding, callback) {
        chunks.push(Buffer.from(chunk))
        callback()
      },
    })
    res.writeHead = (_code, nextHeaders = {}) => { headers = { ...nextHeaders } }
    res.flushHeaders = () => {}
    return {
      res,
      get headers() { return headers },
      get output() { return Buffer.concat(chunks) },
      get events() { return parseControlEvents(Buffer.concat(chunks)) },
    }
  }

  return { desktop, device, makeResponse, get connections() { return connections } }
}

test('describeSessionEnd distinguishes retryable console/transient drops from terminal stop/revoked reasons', () => {
  for (const reason of ['console-changed', 'sign-in-handoff-failed', 'protected-desktop-disconnected']) {
    assert.deepEqual(describeSessionEnd(reason), { reason, category: 'console-changed', retryable: true })
  }
  for (const reason of ['closed', 'resume-expired', 'first-frame-timeout', 'helper-exited-before-first-frame']) {
    assert.deepEqual(describeSessionEnd(reason), { reason, category: 'transient', retryable: true })
  }
  for (const reason of ['local-stopped', 'admin-stopped', 'client-stopped', 'replaced-by-same-device', 'view-only-ended']) {
    assert.deepEqual(describeSessionEnd(reason), { reason, category: 'stopped', retryable: false })
  }
  for (const reason of ['revoked', 'untrusted', 'device-changed']) {
    assert.deepEqual(describeSessionEnd(reason), { reason, category: 'revoked', retryable: false })
  }
  // Fail-closed for unknown/default reasons.
  assert.deepEqual(describeSessionEnd('ended'), { reason: 'ended', category: 'ended', retryable: false })
  assert.deepEqual(describeSessionEnd('mystery-reason'), { reason: 'mystery-reason', category: 'ended', retryable: false })
})

test('resumable stream emits a retryable session-ended packet when the console changes and /resume agrees', async (t) => {
  const { desktop, device, makeResponse } = await setupPipeDesktop(t, {
    systemService: true,
    onHeader(socket, connection) {
      if (connection === 1) {
        // Pre-logon sign-in frame followed by handoff signal (-3).
        socket.write(Buffer.concat([Buffer.from([4]), lockFrame, int32(-3)]))
      } else {
        // Console is mid-transition during handoff -> refusal 3 (console-unavailable).
        socket.end(Buffer.from([3]))
      }
    },
  })
  const first = makeResponse()
  await desktop.stream(first.res, device, 0, 1, false, { signed: true, protoV2: true, resumable: true })

  const endEvent = first.events.find((evt) => evt.type === 'session-ended')
  assert.deepEqual(endEvent, {
    type: 'session-ended',
    reason: 'sign-in-handoff-failed',
    category: 'console-changed',
    retryable: true,
  })

  const sessionId = first.headers['X-Desktop-Session']
  const token = first.headers['X-Desktop-Resume']
  await assert.rejects(
    desktop.resumeStream(makeResponse().res, device, sessionId, token, ''),
    (error) => error.status === 410 && error.details?.reason === 'sign-in-handoff-failed' && error.details?.retryable === true,
  )
})

test('resumable stream emits non-retryable session-ended for local Stop, admin Stop, and revoke/untrust', async (t) => {
  // 1. Local Stop on the laptop (-4 tag).
  const localStop = await setupPipeDesktop(t, {
    onHeader(socket) {
      socket.write(Buffer.concat([Buffer.from([1]), lockFrame, int32(-4)]))
    },
  })
  const r1 = localStop.makeResponse()
  await localStop.desktop.stream(r1.res, localStop.device, 0, 1, false, { signed: true, protoV2: true, resumable: true })
  assert.deepEqual(r1.events.find((e) => e.type === 'session-ended'), {
    type: 'session-ended',
    reason: 'local-stopped',
    category: 'stopped',
    retryable: false,
  })
  await assert.rejects(
    localStop.desktop.resumeStream(localStop.makeResponse().res, localStop.device, r1.headers['X-Desktop-Session'], r1.headers['X-Desktop-Resume'], ''),
    (error) => error.status === 410 && error.details?.reason === 'local-stopped' && error.details?.retryable === false,
  )

  // 2. Admin Stop mid-session.
  const adminStop = await setupPipeDesktop(t, {
    onHeader(socket) { socket.write(Buffer.concat([Buffer.from([1]), lockFrame])) },
  })
  const r2 = adminStop.makeResponse()
  const running2 = adminStop.desktop.stream(r2.res, adminStop.device, 0, 1, false, { signed: true, protoV2: true, resumable: true })
  await until(() => Boolean(r2.headers['X-Desktop-Session']))
  adminStop.desktop.endSession(r2.headers['X-Desktop-Session'])
  await running2
  assert.deepEqual(r2.events.find((e) => e.type === 'session-ended'), {
    type: 'session-ended',
    reason: 'admin-stopped',
    category: 'stopped',
    retryable: false,
  })

  // 3. Untrusted mid-session.
  const untrustState = { id: 'phone-1', deviceName: 'Owner phone', publicKey: 'key-1', trusted: true }
  const untrusted = await setupPipeDesktop(t, {
    deviceState: untrustState,
    onHeader(socket) { socket.write(Buffer.concat([Buffer.from([1]), lockFrame])) },
  })
  const r3 = untrusted.makeResponse()
  const running3 = untrusted.desktop.stream(r3.res, untrustState, 0, 1, false, { signed: true, protoV2: true, resumable: true })
  await until(() => Boolean(r3.headers['X-Desktop-Session']))
  untrustState.trusted = false
  untrusted.desktop.terminateByDevice(untrustState.id, 'untrusted')
  await running3
  assert.deepEqual(r3.events.find((e) => e.type === 'session-ended'), {
    type: 'session-ended',
    reason: 'untrusted',
    category: 'revoked',
    retryable: false,
  })
  await assert.rejects(
    untrusted.desktop.resumeStream(untrusted.makeResponse().res, untrustState, r3.headers['X-Desktop-Session'], r3.headers['X-Desktop-Resume'], ''),
    (error) => error.status === 410 && error.details?.reason === 'untrusted' && error.details?.retryable === false,
  )
})

test('protected-desktop disconnect marks /resume as retryable=true for the same phone only', async (t) => {
  const { desktop, device, makeResponse } = await setupPipeDesktop(t, {
    onHeader(socket) {
      // Ready byte 4 = pre-logon/lock screen (lockScreenActive = true).
      socket.write(Buffer.concat([Buffer.from([4]), lockFrame]))
    },
  })
  const first = makeResponse()
  const running = desktop.stream(first.res, device, 0, 1, false, { signed: true, protoV2: true, resumable: true })
  await until(() => Boolean(first.headers['X-Desktop-Session']))
  // Simulate a transient socket drop while on the protected desktop.
  first.res.destroy()
  await running

  const sessionId = first.headers['X-Desktop-Session']
  const token = first.headers['X-Desktop-Resume']
  await assert.rejects(
    desktop.resumeStream(makeResponse().res, device, sessionId, token, ''),
    (error) => error.status === 410 && error.details?.reason === 'protected-desktop-disconnected' && error.details?.retryable === true,
  )

  // Unknown session ID on a clean server (e.g. after server restart) is retryable for a live device.
  await assert.rejects(
    desktop.resumeStream(makeResponse().res, device, randomUUID(), token, ''),
    (error) => error.status === 410 && error.details?.reason === 'session-expired' && error.details?.retryable === true,
  )
})

test('console-unavailable 503 on stream open includes retryable console-changed details', async (t) => {
  const { desktop, device, makeResponse } = await setupPipeDesktop(t, {
    onHeader(socket) { socket.end(Buffer.from([3])) },
  })
  await assert.rejects(
    desktop.stream(makeResponse().res, device, 0, 1, false, { signed: true, protoV2: true, resumable: true }),
    (error) => error.status === 503 && error.details?.reason === 'console-changed' && error.details?.retryable === true,
  )
})

test('Android ReconnectPolicy unit tests pass (backoff, 60 s window, stop conditions)', async (t) => {
  const java = (tool) => process.env.JAVA_HOME ? path.join(process.env.JAVA_HOME, 'bin', tool) : tool
  const dir = await fs.mkdtemp(path.join(os.tmpdir(), 'prc-reconnect-policy-java-'))
  t.after(() => fs.rm(dir, { recursive: true, force: true }))
  try {
    execFileSync(java('javac'), [
      '-d', dir,
      'android/src/app/privateserver/mobile/ReconnectPolicy.java',
      'test/android-reconnect/ReconnectPolicyTest.java',
    ])
  } catch (error) {
    if (error.code === 'ENOENT') return t.skip('JDK unavailable')
    throw error
  }
  execFileSync(java('java'), ['-cp', dir, 'app.privateserver.mobile.ReconnectPolicyTest'], { stdio: 'inherit' })
})
