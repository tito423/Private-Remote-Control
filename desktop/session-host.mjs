import { createHmac, randomBytes, timingSafeEqual } from 'node:crypto'
import { once } from 'node:events'
import { readFile } from 'node:fs/promises'
import { createConnection } from 'node:net'
import path from 'node:path'
import { PassThrough, Readable } from 'node:stream'
import { setTimeout as delay } from 'node:timers/promises'

const secretFile = process.env.ProgramData && path.join(process.env.ProgramData, 'PrivateRemoteControl', 'session-host.secret')
const servicePipe = '\\\\.\\pipe\\PrivateRemoteControlSessionHost'
const alertsPipe = servicePipe + '-alerts'

function makeReader(stream) {
  const iterator = stream[Symbol.asyncIterator]()
  let buffered = Buffer.alloc(0)
  async function read(length, allowEnd = false) {
    const pieces = []
    let remaining = length
    while (remaining > 0) {
      if (buffered.length === 0) {
        const { value, done } = await iterator.next()
        if (done) {
          if (allowEnd && remaining === length) return null
          throw new Error('Incomplete desktop packet')
        }
        buffered = value
      }
      const count = Math.min(remaining, buffered.length)
      pieces.push(buffered.subarray(0, count))
      buffered = buffered.subarray(count)
      remaining -= count
    }
    return pieces.length === 1 ? pieces[0] : Buffer.concat(pieces, length)
  }
  read.chunk = async () => {
    if (buffered.length === 0) return (await iterator.next()).value
    const chunk = buffered
    buffered = Buffer.alloc(0)
    return chunk
  }
  return read
}

async function* readFrames(read, terminal) {
  let header
  while ((header = await read(4, true))) {
    const value = header.readInt32BE()
    if (terminal(value)) return
    if (value < -2 || value > 16 * 1024 * 1024) throw new Error('Invalid desktop frame')
    if (value === -1) {
      yield Buffer.concat([header, await read(16)])
    } else if (value === -2) {
      const size = await read(4)
      const length = size.readInt32BE()
      if (length < 1 || length > 64 * 1024) throw new Error('Invalid desktop control frame')
      yield Buffer.concat([header, size, await read(length)])
    } else {
      yield value === 0 ? header : Buffer.concat([header, await read(value)])
    }
  }
}

export function captureLockTransition(helper) {
  return Readable.from(readFrames(makeReader(helper.stdout), (tag) => {
    if (tag !== -5) return false
    helper.locked = true
    return true
  }), { objectMode: false })
}

export function desktopPackets(stream) {
  return readFrames(makeReader(stream), () => false)
}

const operationChannel = { audio: 'audio', mic: 'mic', 'mic-restore': 'mic', 'rdp-power': 'rdp-power', 'task-start': 'task-start' }
const empty = Buffer.alloc(0)

function requestOperation(command, { args = [], payload = empty }, handle, options = {}) {
  const channel = operationChannel[command] ?? 'operation'
  return requestSessionHost((secret) => [secret, command, payload.length, ...args].join(' '), async (connection) => {
    try {
      if (payload.length) connection.socket.write(payload)
      return await handle(connection)
    } catch (error) {
      connection.socket.destroy()
      throw error
    }
  }, { ...options, retryBusy: true, pipePath: options.operationPipes?.[channel] ?? servicePipe + '-' + channel })
}

export function runSessionOperation(command, { maxBytes = 0, ...request } = {}, options) {
  return requestOperation(command, request, async ({ socket, read }) => {
    try {
      const header = await read(5)
      const code = header[0]
      const length = header.readUInt32BE(1)
      if (length > maxBytes || (code !== 0 && length !== 0)) throw new Error('Invalid desktop operation result')
      return { code, stdout: length ? await read(length) : empty }
    } finally {
      socket.destroy()
    }
  }, options)
}

export function openSessionOperation(command, request, options) {
  return requestOperation(command, request, async ({ socket, read, closed, cancel }) => {
    const code = (await read(1))[0]
    if (code !== 0) {
      socket.destroy()
      return { code }
    }
    cancel.throwIfAborted()
    return { code, socket, closed, read }
  }, options)
}

async function requestSessionHost(header, handle, {
  secretPath = secretFile,
  pipePath = servicePipe,
  signal,
  retryBusy = false,
  timeoutMs = 2800,
} = {}) {
  if (!secretPath) return { refusal: 'secret-unavailable' }
  const timeout = AbortSignal.timeout(timeoutMs)
  const cancel = signal ? AbortSignal.any([timeout, signal]) : timeout
  let socket
  let stage = 'secret-unavailable'
  const abort = () => socket?.destroy()
  cancel.addEventListener('abort', abort, { once: true })
  try {
    const secret = await readFile(secretPath, { encoding: 'utf8', signal: cancel })
    if (!/^[0-9a-f]{64}$/.test(secret)) return { refusal: 'invalid-secret' }
    cancel.throwIfAborted()

    stage = 'pipe-unavailable'
    for (;;) {
      socket = createConnection(pipePath)
      socket.on('error', () => {})
      try {
        await once(socket, 'connect', { signal: cancel })
        break
      } catch (error) {
        socket.destroy()
        if (!retryBusy || error.code !== 'EBUSY') throw error
        // The operation listener is re-used for the next client. Retry only before
        // authentication so a possibly completed clipboard write is never replayed.
        await delay(40, undefined, { signal: cancel })
      }
    }
    const closed = new Promise((resolve) => socket.once('close', resolve))
    const read = makeReader(socket)

    stage = 'pipe-refused'
    const nonce = randomBytes(32)
    socket.write(nonce)
    const proof = createHmac('sha256', Buffer.from(secret, 'hex')).update(nonce).digest()
    if (!timingSafeEqual(await read(proof.length), proof)) {
      socket.destroy()
      return { refusal: stage }
    }
    socket.write(header(secret) + '\n')
    return await handle({ socket, closed, read, cancel })
  } catch {
    socket?.destroy()
    return { refusal: timeout.aborted ? 'timeout' : stage }
  } finally {
    cancel.removeEventListener('abort', abort)
  }
}

export function readUacSnapshot(options = {}) {
  return requestSessionHost((secret) => secret, async ({ socket, read }) => {
    try {
      const length = (await read(4)).readInt32BE()
      if (length < 1 || length > 244 * 1024) throw new Error('Invalid UAC snapshot')
      return { snapshot: JSON.parse((await read(length)).toString('utf8')) }
    } finally {
      socket.destroy()
    }
  }, { pipePath: alertsPipe, ...options })
}

export function answerUacPrompt(id, answer, options = {}) {
  if (typeof id !== 'string' || id.length !== 32 || !/^[0-9a-f]+$/.test(id) ||
      (answer !== 'yes' && answer !== 'no')) {
    return Promise.resolve({ result: 'failed' })
  }
  return requestSessionHost((secret) => [secret, 'answer', id, answer].join(' '), async ({ socket, read }) => {
    try {
      const result = (await read(1))[0]
      return { result: result === 1 ? 'ok' : result === 2 ? 'closed' : 'failed' }
    } finally {
      socket.destroy()
    }
  }, { pipePath: alertsPipe, timeoutMs: 5000, ...options })
}

// fullDesktop: the SYSTEM helper keeps the whole control session (unlocked desktop,
// UAC secure desktop, lock screen), so clicks reach elevated windows. Callers ask
// for it only for a trusted, signed device in control mode.
export function connectSessionHost({ monitor, quality, localCursor, protoV2, externalStopBar, fullDesktop = false }, options) {
  const header = (secret) => [secret, monitor, quality, +localCursor, +protoV2, +externalStopBar,
    ...(fullDesktop ? [1] : [])].join(' ')
  return requestSessionHost(header, async ({ socket, closed, read, cancel }) => {
    const ready = (await read(1))[0]
    if (ready !== 1 && ready !== 4) {
      socket.destroy()
      if (ready === 2) return { ordinaryDesktop: true }
      return { refusal: ready === 3 ? 'console-unavailable' : ready === 5 ? 'capture-unavailable' : 'pipe-refused' }
    }
    if (ready === 4 && !fullDesktop) {
      socket.destroy()
      return { refusal: 'pipe-refused' }
    }
    cancel.throwIfAborted()

    const helper = {
      stdin: socket,
      stderr: new PassThrough(),
      closed,
      exitCode: null,
      signalCode: null,
      handoff: false,
      localStopped: false,
      kill() { socket.destroy() },
    }
    closed.then(() => { helper.exitCode = helper.localStopped ? 6 : 0; helper.stderr.end() })
    helper.stdout = (async function* () {
      try {
        yield* readFrames(read, (tag) => {
          if (tag !== -3 && tag !== -4) return false
          helper.handoff = tag === -3
          helper.localStopped = tag === -4
          return true
        })
      } catch (error) {
        if (!socket.destroyed) throw error
      } finally {
        socket.destroy()
      }
    })()
    return { helper, fullDesktop: fullDesktop === true && ready === 1, signIn: ready === 4 }
  }, options)
}
