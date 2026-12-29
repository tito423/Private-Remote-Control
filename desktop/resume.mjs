import { createHash, randomBytes, randomUUID } from 'node:crypto'
import { failure } from '../files.mjs'

const HEARTBEAT_MS = 1000
const DEAD_PATH_MS = 4200
const TOKEN_MS = 60_000
const MAX_BACKLOG = 12 * 1024 * 1024
// Grace window so the phone can read the final session-ended packet before the socket is destroyed.
const END_FLUSH_TIMEOUT_MS = 300

function digest(token) {
  return createHash('sha256').update(token).digest('hex')
}

function eventPacket(event) {
  const payload = Buffer.from(JSON.stringify(event))
  const packet = Buffer.allocUnsafe(8 + payload.length)
  packet.writeInt32BE(-2)
  packet.writeInt32BE(payload.length, 4)
  payload.copy(packet, 8)
  return packet
}

export class DesktopResume {
  constructor({ device, pause, expire, now = Date.now }) {
    this.deviceId = device.id
    this.publicKey = device.publicKey
    this.trusted = device.trusted === true
    this.pause = pause
    this.expire = expire
    this.now = now
    this.tokens = new Map()
    this.response = null
  }

  issue() {
    const now = this.now()
    for (const [key, deadline] of this.tokens) if (deadline <= now) this.tokens.delete(key)
    const token = randomBytes(32).toString('base64url')
    this.tokens.set(digest(token), now + TOKEN_MS)
    return token
  }

  attach(response, headers) {
    this.response = response
    this.lease = randomUUID()
    this.deadline = this.now() + DEAD_PATH_MS
    this.detachedUntil = 0
    response.once('close', () => { if (this.response === response) this.detach() })
    response.writeHead(200, {
      ...headers,
      'X-Desktop-Lease': this.lease,
      'X-Desktop-Resume': this.issue(),
    })
    response.flushHeaders()
    if (!this.timer) this.timer = setInterval(() => this.tick(), HEARTBEAT_MS / 4).unref()
    this.nextHeartbeat = this.now() + HEARTBEAT_MS
  }

  matches(device) {
    return device?.id === this.deviceId && device.publicKey === this.publicKey && (device.trusted === true) === this.trusted
  }

  resume(response, headers, device, token) {
    if (!this.matches(device) || !/^[\w-]{43}$/.test(token) || !(this.tokens.get(digest(token)) > this.now()) ||
        (!this.response && !(this.detachedUntil > this.now()))) {
      throw failure(410, 'Desktop session cannot be resumed.', {
        reason: 'resume-rejected', category: 'stopped', retryable: false,
      })
    }
    // A valid token and the original device's signature authorize replacing the old socket.
    // After a network switch, that socket can still appear open on the server.
    if (this.response) this.detach()
    this.tokens.clear()
    this.attach(response, headers)
  }

  ping(device, lease) {
    if (!this.response || lease !== this.lease || !this.matches(device)) throw failure(410, 'Desktop connection expired.')
    this.deadline = this.now() + DEAD_PATH_MS
  }

  write(packet) {
    const response = this.response
    if (!response) return
    if (response.destroyed || response.writableLength + packet.length > MAX_BACKLOG) this.detach()
    else response.write(packet)
  }

  detach() {
    const response = this.response
    if (!response) return
    this.response = null
    this.detachedUntil = this.now() + TOKEN_MS
    response.destroy()
    this.pause()
  }

  tick() {
    const now = this.now()
    if (!this.response) {
      if (now >= this.detachedUntil || ![...this.tokens.values()].some((deadline) => deadline > now)) this.expire()
      return
    }
    if (now >= this.deadline) this.detach()
    else if (now >= this.nextHeartbeat) {
      this.nextHeartbeat = now + HEARTBEAT_MS
      this.write(eventPacket({ type: 'heartbeat', resume: this.issue() }))
    }
  }

  invalidate() {
    this.tokens.clear()
    if (!this.response) this.expire()
    else this.write(eventPacket({ type: 'heartbeat', resume: this.issue() }))
  }

  stop(endEvent = null) {
    clearInterval(this.timer)
    this.timer = null
    this.tokens.clear()
    const response = this.response
    this.response = null
    if (!response) return
    if (endEvent && !response.destroyed && !response.writableEnded) {
      try {
        response.write(eventPacket({ type: 'session-ended', ...endEvent }))
        response.end()
        const forceClose = setTimeout(() => { try { response.destroy() } catch {} }, END_FLUSH_TIMEOUT_MS).unref()
        response.once('close', () => clearTimeout(forceClose))
        return
      } catch {}
    }
    response.destroy()
  }
}
