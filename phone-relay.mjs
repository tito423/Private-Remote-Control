import { randomUUID } from 'node:crypto'
import { failure } from './files.mjs'

export const MAX_PHONE_FRAME = 8 * 1024 * 1024
const FRAME_HEADER = 4
const ID = /^[a-f0-9]{8}(?:-[a-f0-9]{4}){3}-[a-f0-9]{12}$/
const HOST = '/api/phone-host/'
const PHONES = '/api/phones'

export function isPhoneRelayPath(pathname) {
  return pathname === PHONES || pathname.startsWith(PHONES + '/') || pathname.startsWith(HOST)
}

function boundedSize(request, limit) {
  const value = request.headers['content-length']
  const size = Number(value)
  if (!value || !Number.isSafeInteger(size) || size <= 0) throw failure(400, 'حجم الطلب غير صالح.')
  if (size > limit) throw failure(413, 'حجم الطلب كبير.')
  return size
}

async function readDecisionBody(request, response, readJson) {
  const timeout = setTimeout(() => response.destroy(), 8000)
  try {
    return await readJson(request, 2048)
  } finally {
    clearTimeout(timeout)
  }
}

async function readPacket(request, response, size) {
  const timeout = setTimeout(() => response.destroy(), 8000)
  try {
    const packet = Buffer.allocUnsafe(size)
    let offset = 0
    for await (const chunk of request) {
      if (chunk.length > size - offset) throw failure(400, 'حجم الصورة غير صالح.')
      chunk.copy(packet, offset)
      offset += chunk.length
    }
    if (offset !== size || size < 8 || packet.readInt32BE() !== size - FRAME_HEADER ||
        packet[4] !== 0xff || packet[5] !== 0xd8 ||
        packet[size - 2] !== 0xff || packet[size - 1] !== 0xd9) {
      throw failure(400, 'الصورة غير صالحة.')
    }
    return packet
  } finally {
    clearTimeout(timeout)
  }
}

export function makePhoneRelay({
  audit, serverFingerprint, approvalMs = 30_000, pollMs = 12_000, leaseMs = 35_000,
  heartbeatMs = 10_000, maxHosts = 10,
}) {
  const hosts = new Map()
  const invalidated = new Set()
  let closed = false
  const lockedScreen = Buffer.alloc(FRAME_HEADER)
  const heartbeatBody = Buffer.from('{"type":"phone-heartbeat"}')
  const heartbeat = Buffer.alloc(8 + heartbeatBody.length)
  heartbeat.writeInt32BE(-2)
  heartbeat.writeInt32BE(heartbeatBody.length, 4)
  heartbeatBody.copy(heartbeat, 8)

  function log(event, host, viewer = null, reason = null) {
    audit?.log('session', event === 'refuse' ? 'warn' : 'info', 'مشاركة شاشة الموبايل', {
      event, hostDeviceId: host.device.id, viewerDeviceId: viewer?.device.id ?? null, reason,
    })
  }

  function summary(host) {
    const { id, deviceName } = host.device
    return {
      id, name: deviceName, width: host.width, height: host.height,
      capture: host.viewer?.approved ? 'active' : 'idle',
      busy: host.viewer !== null, viewOnly: !host.control,
    }
  }

  function state(host) {
    const viewer = host.viewer
    return {
      revision: host.revision,
      viewer: viewer && {
        id: viewer.id, deviceId: viewer.device.id, name: viewer.device.deviceName,
        approved: viewer.approved, viewOnly: viewer.viewOnly,
      },
      input: host.inputs.splice(0),
    }
  }

  // Input events a viewer may send to a phone whose owner enabled control. Coordinates are 0..1 of the screen.
  const KEYS = new Set(['back', 'home', 'recents', 'notifications', 'quick', 'power', 'lock', 'screenshot',
    'volume-up', 'volume-down'])
  const unit = (value) => typeof value === 'number' && Number.isFinite(value) && value >= 0 && value <= 1
  const duration = (value) => value === undefined || (Number.isInteger(value) && value >= 1 && value <= 10_000)
  function validInput(event) {
    if (!event || typeof event !== 'object' || Array.isArray(event)) return null
    const { type } = event
    if ((type === 'tap' || type === 'long') && unit(event.x) && unit(event.y)) {
      return { type, x: event.x, y: event.y }
    }
    if ((type === 'swipe' || type === 'drag') && unit(event.x) && unit(event.y) && unit(event.x2) && unit(event.y2) &&
        duration(event.ms)) {
      return { type, x: event.x, y: event.y, x2: event.x2, y2: event.y2, ms: event.ms ?? 250 }
    }
    if (type === 'pinch' && unit(event.x) && unit(event.y) && typeof event.scale === 'number' &&
        event.scale >= 0.2 && event.scale <= 5) {
      return { type, x: event.x, y: event.y, scale: event.scale }
    }
    if (type === 'key' && KEYS.has(event.key)) return { type, key: event.key }
    if (type === 'text' && typeof event.text === 'string' && event.text.length <= 2000) return { type, text: event.text }
    return null
  }

  function changed(host) {
    host.revision++
    host.poll?.finish()
  }

  function endViewer(host, reason, status = 403) {
    const viewer = host.viewer
    if (!viewer) return
    host.viewer = null
    clearTimeout(viewer.approval)
    clearInterval(viewer.heartbeat)
    viewer.pending = null
    viewer.response.removeListener('drain', viewer.drain)
    viewer.response.removeListener('close', viewer.onClose)
    changed(host)
    if (viewer.approved) {
      log('stop', host, viewer, reason)
      if (reason === 'host-locked' && !viewer.blocked &&
          viewer.response.writableLength === 0 && !viewer.response.destroyed) {
        viewer.response.end(lockedScreen)
      } else {
        viewer.response.destroy()
      }
    } else {
      log('refuse', host, viewer, reason)
      if (!viewer.response.destroyed) viewer.send({ error: 'طلب مشاركة الشاشة اترفض أو انتهى.' }, status)
    }
  }

  function remove(host, reason) {
    if (hosts.get(host.device.id) !== host) return
    hosts.delete(host.device.id)
    clearTimeout(host.lease)
    host.poll?.finish(410)
    endViewer(host, reason, 410)
    if (host.upload) host.upload.destroy()
    log('host-offline', host, null, reason)
  }

  function renew(host) {
    clearTimeout(host.lease)
    host.lease = setTimeout(() => remove(host, 'lease-expired'), leaseMs)
    host.lease.unref()
  }

  function registered(device, url) {
    const host = hosts.get(device.id)
    if (!host || host.id !== url.searchParams.get('host')) throw failure(410, 'اتصال الموبايل انتهى.')
    return host
  }

  function poll(host, response, url, send) {
    renew(host)
    if (String(host.revision) !== url.searchParams.get('revision') || host.inputs.length) return send(state(host))
    if (host.poll) throw failure(409, 'فيه طلب متابعة مفتوح.')
    return new Promise((resolve) => {
      const close = () => finish()
      const timer = setTimeout(() => finish(), pollMs)
      function finish(status = 200) {
        clearTimeout(timer)
        response.removeListener('close', close)
        host.poll = null
        if (!response.destroyed) {
          send(status === 200 ? state(host) : { error: 'اتصال الموبايل انتهى.' }, status)
        }
        resolve()
      }
      host.poll = { finish }
      response.once('close', close)
    })
  }

  function openViewer(host, device, response, send, headers, viewOnly) {
    if (device.id === host.device.id) throw failure(403, 'افتح الشاشة من موبايل تاني.')
    if (host.viewer) throw failure(409, 'الموبايل مشغول بطلب مشاركة تاني.')
    return new Promise((resolve) => {
      const viewer = {
        id: randomUUID(), device, response, send, headers, approved: false, blocked: false,
        viewOnly: viewOnly || !host.control, controlLogged: false,
        pending: null, heartbeat: null, inputDenialLogged: false,
        drain: () => {
          viewer.blocked = false
          const packet = viewer.pending
          viewer.pending = null
          if (packet && !response.destroyed) viewer.blocked = !response.write(packet)
        },
        onClose: () => endViewer(host, 'viewer-disconnected'),
        approval: setTimeout(() => endViewer(host, 'approval-timeout'), approvalMs),
      }
      response.once('close', resolve)
      response.once('close', viewer.onClose)
      response.on('drain', viewer.drain)
      host.viewer = viewer
      log('request', host, viewer)
      changed(host)
    })
  }

  function approve(host, viewer) {
    clearTimeout(viewer.approval)
    viewer.approved = true
    viewer.response.writeHead(200, {
      'Content-Type': 'application/octet-stream',
      'Cache-Control': 'no-store',
      'X-Desktop-Session': viewer.id,
      ...viewer.headers,
    })
    viewer.response.flushHeaders()
    viewer.heartbeat = setInterval(() => {
      if (!viewer.blocked && !viewer.response.destroyed) viewer.blocked = !viewer.response.write(heartbeat)
    }, heartbeatMs)
    viewer.heartbeat.unref()
    log('approve', host, viewer)
    log('start', host, viewer)
    changed(host)
  }

  async function route({ request, response, url, privateNetwork, authCtx, json, readJson }) {
    const device = authCtx?.device
    if (!privateNetwork || !authCtx?.nextNonce || authCtx.legacy || device?.platform !== 'android' ||
        !ID.test(device.id) || invalidated.has(device.id)) {
      throw failure(403, 'مشاركة الشاشة محتاجة موبايل مقترن واتصال تيل سكيل.')
    }
    if (closed) throw failure(503, 'مشاركة الشاشة وقفت.')
    if (response.destroyed) return
    const headers = { 'X-Auth-Next-Nonce': authCtx.nextNonce, 'X-Phone-Server-Fingerprint': serverFingerprint }
    const send = (value, status = 200) => json(response, value, status, headers)
    const path = url.pathname
    const method = request.method

    if (method === 'GET' && path === PHONES) {
      return send([...hosts.values()].filter((host) => host.device.id !== device.id).map(summary))
    }

    if (method === 'POST' && path === HOST + 'connect') {
      const body = await readDecisionBody(request, response, readJson)
      if (response.destroyed || closed || invalidated.has(device.id)) return response.destroy()
      if (![body.width, body.height].every((size) => Number.isInteger(size) && size > 0 && size <= 16384)) {
        throw failure(400, 'مقاس شاشة الموبايل غير صالح.')
      }
      const previous = hosts.get(device.id)
      if (!previous && hosts.size >= maxHosts) throw failure(503, 'عدد الموبايلات المتصلة وصل للحد.')
      if (previous) remove(previous, 'replaced')
      const host = {
        id: randomUUID(), device, width: body.width, height: body.height, revision: 0,
        control: body.control === true, viewer: null, poll: null, upload: null, lease: null, inputs: [],
      }
      hosts.set(device.id, host)
      renew(host)
      log('host-online', host)
      return send({ host: host.id }, 201)
    }

    if (path.startsWith(HOST)) {
      const host = registered(device, url)
      if (method === 'GET' && path === HOST + 'events') return poll(host, response, url, send)
      if (method === 'POST' && path === HOST + 'stop') {
        remove(host, url.searchParams.get('locked') === '1' ? 'host-locked' : 'host-stop')
        return send({ ok: true })
      }
      if (method === 'POST' && path === HOST + 'decision') {
        const body = await readDecisionBody(request, response, readJson)
        if (response.destroyed) return
        const viewer = host.viewer
        if (hosts.get(device.id) !== host || !viewer || viewer.id !== body.viewer || viewer.response.destroyed) {
          throw failure(410, 'طلب مشاركة الشاشة انتهى.')
        }
        if (body.approve === false) endViewer(host, 'host-refused')
        else if (body.approve === true && !viewer.approved) approve(host, viewer)
        else throw failure(400, 'قرار المشاركة غير صالح.')
        return send({ ok: true })
      }
      if (method === 'POST' && path === HOST + 'frame') {
        const size = boundedSize(request, MAX_PHONE_FRAME + FRAME_HEADER)
        const viewer = host.viewer
        if (!viewer?.approved || viewer.id !== url.searchParams.get('viewer')) throw failure(410, 'مشاركة الشاشة انتهت.')
        if (host.upload) throw failure(409, 'فيه صورة لسه بتتبعت.')
        host.upload = response
        try {
          const packet = await readPacket(request, response, size)
          if (response.destroyed) return
          if (host.viewer !== viewer || viewer.response.destroyed) throw failure(410, 'مشاركة الشاشة انتهت.')
          if (viewer.blocked) viewer.pending = packet
          else viewer.blocked = !viewer.response.write(packet)
          return send({ ok: true })
        } finally {
          host.upload = null
        }
      }
    }

    const match = /^\/api\/phones\/([^/]+)\/(stream|input)$/.exec(path)
    if (match && ID.test(match[1])) {
      const host = hosts.get(match[1])
      if (!host) throw failure(404, 'الموبايل مش متاح للمشاركة.')
      if (method === 'GET' && match[2] === 'stream') {
        return openViewer(host, device, response, send, headers, url.searchParams.get('viewOnly') === '1')
      }
      if (method === 'POST' && match[2] === 'input') {
        const viewer = host.viewer
        if (viewer?.device.id !== device.id || !viewer.approved || viewer.id !== url.searchParams.get('session')) {
          throw failure(410, 'مشاركة الشاشة انتهت.')
        }
        if (viewer.viewOnly) {
          if (!viewer.inputDenialLogged) {
            viewer.inputDenialLogged = true
            log('input-refused', host, viewer, 'view-only')
          }
          throw failure(403, 'الجلسة في وضع العرض فقط.')
        }
        const body = await readDecisionBody(request, response, readJson)
        if (response.destroyed) return
        const events = (Array.isArray(body.events) ? body.events : [body]).slice(0, 16).map(validInput)
        if (!events.length || events.includes(null)) throw failure(400, 'أمر التحكم غير صالح.')
        if (host.viewer !== viewer) throw failure(410, 'مشاركة الشاشة انتهت.')
        if (!viewer.controlLogged) {
          viewer.controlLogged = true
          log('control', host, viewer)
        }
        host.inputs.push(...events)
        if (host.inputs.length > 64) host.inputs.splice(0, host.inputs.length - 64)
        host.poll?.finish()
        return send({ ok: true })
      }
    }
    throw failure(404, 'طلب مشاركة الشاشة مش موجود.')
  }

  function invalidate(deviceId, reason) {
    // Keep an in-flight, already verified request from reopening a revoked registration.
    if (reason === 'revoked') {
      invalidated.add(deviceId)
      const timer = setTimeout(() => invalidated.delete(deviceId), 60_000)
      timer.unref()
    }
    const host = hosts.get(deviceId)
    if (host) remove(host, reason)
    for (const other of hosts.values()) {
      if (other.viewer?.device.id === deviceId) endViewer(other, reason)
    }
  }

  function close() {
    closed = true
    for (const host of hosts.values()) remove(host, 'server-stop')
  }

  return { route, invalidate, close }
}
