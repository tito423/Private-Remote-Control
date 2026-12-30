import fs from 'node:fs/promises'
import path from 'node:path'
import { randomUUID } from 'node:crypto'
import { execFile, spawn } from 'node:child_process'
import { promisify } from 'node:util'
import { once } from 'node:events'
import { isIPv4 } from 'node:net'
import { createInterface } from 'node:readline'
import { pipeline } from 'node:stream/promises'
import { setTimeout as delay } from 'node:timers/promises'
import { failure } from '../files.mjs'
import { makeAuth, makePairingCode } from '../auth.mjs'
import { protectPath, whileHeld } from '../audit.mjs'
import { captureLockTransition, connectSessionHost, desktopPackets, openSessionOperation, runSessionOperation } from './session-host.mjs'
import { DesktopResume } from './resume.mjs'

const execute = promisify(execFile)

/** The delay lets the phone receive the answer before Windows closes the server. */
const powerDelaySeconds = 5
const powerActions = {
  restart: { flag: '/r', label: 'إعادة تشغيل اللابتوب' },
  shutdown: { flag: '/s', label: 'إيقاف تشغيل اللابتوب' },
}

export { makePairingCode }

// While Windows signs in, signs out or switches the console, the session service
// refuses for a few seconds. The phone waits 48 s for a new stream, but only about
// 4 s without data in a running one.
const CONSOLE_CHANGING = new Set(['console-unavailable', 'capture-unavailable'])
const START_RETRY_MS = 12_000
const HANDOFF_RETRY_MS = 3_000
const RETRY_EVERY_MS = 300

export const CLIPBOARD_TEXT_MAX_BYTES = 1024 * 1024 // 1 MB UTF-8
export const CLIPBOARD_IMAGE_MAX_BYTES = 10 * 1024 * 1024 // 10 MB PNG
const PNG_SIGNATURE = Buffer.from([0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A])
const OPERATION_TIMEOUT_MS = 8000
const MIC_FRAME_BYTES = 16384 // The same maximum as the desktop helper's PCM reader.
const SCREENSHOT_MAX_BYTES = 24 * 1024 * 1024
const MAX_HISTORY_ENTRIES = 100
// Bounded memory of recently ended sessions so /api/desktop/resume can tell the same phone
// whether the drop was transient (auto-reconnect) or terminal (Stop / revoked).
const MAX_ENDED_SESSIONS = 32
const ENDED_SESSION_TTL_MS = 5 * 60_000
const SCREEN_START_FAILED = 'تعذّر بدء بث شاشة ويندوز. / Could not start the Windows screen stream.'

const STOPPED_END_REASONS = new Set([
  'local-stopped',
  'admin-stopped',
  'client-stopped',
  'replaced-by-same-device',
  'view-only-ended',
])
const REVOKED_END_REASONS = new Set([
  'revoked',
  'untrusted',
  'device-changed',
])
const CONSOLE_CHANGE_END_REASONS = new Set([
  'console-changed',
  'sign-in-handoff-failed',
  'protected-desktop-disconnected',
])
const TRANSIENT_END_REASONS = new Set([
  'closed',
  'resume-expired',
  'first-frame-timeout',
  'helper-exited-before-first-frame',
  'invalid-helper-output',
])

export function describeSessionEnd(reason = 'ended') {
  if (STOPPED_END_REASONS.has(reason)) return { reason, category: 'stopped', retryable: false }
  if (REVOKED_END_REASONS.has(reason)) return { reason, category: 'revoked', retryable: false }
  if (CONSOLE_CHANGE_END_REASONS.has(reason)) return { reason, category: 'console-changed', retryable: true }
  if (TRANSIENT_END_REASONS.has(reason)) return { reason, category: 'transient', retryable: true }
  // Fail-closed: unrecognized termination reasons must not trigger silent auto-reconnect.
  return { reason, category: 'ended', retryable: false }
}

export function watchWindowsSignInPower({ binary, args = [], windows, audit, systemService = false, sessionHost }) {
  if (!binary || typeof windows?.host !== 'string' || !isIPv4(windows.host)) return
  const [first, second] = windows.host.split('.').map(Number)
  if (first !== 100 || second < 64 || second > 127) return
  const port = windows.port
  if (!Number.isInteger(port) || port < 1 || port > 65535) return

  if (systemService) {
    const stop = new AbortController()
    void (async () => {
      let reported = false
      while (!stop.signal.aborted) {
        const result = await openSessionOperation('rdp-power', { args: [windows.host, String(port)] },
          { ...sessionHost, signal: stop.signal })
        if (result.socket) {
          const close = () => result.socket.destroy()
          if (stop.signal.aborted) close()
          else stop.signal.addEventListener('abort', close, { once: true })
          reported = false
          await result.closed
          stop.signal.removeEventListener('abort', close)
        }
        if (!stop.signal.aborted && !reported) {
          reported = true
          audit?.log('system', 'warn', 'تعذّر تشغيل مراقبة الطاقة لاتصال ويندوز.')
        }
        // The server and SessionHost can start in either order, or restart independently.
        await delay(2000, undefined, { signal: stop.signal, ref: false }).catch(() => {})
      }
    })()
    return () => stop.abort()
  }

  const helper = spawn(binary, [...args, 'rdp-power', windows.host, String(port)], {
    windowsHide: true,
    stdio: ['pipe', 'ignore', 'ignore'],
  })
  let stopping = false
  let closed = false
  let timer
  helper.on('error', () => {})
  helper.stdin.on('error', () => {})
  helper.once('close', (code) => {
    closed = true
    clearTimeout(timer)
    if (!stopping && code !== 0) audit?.log('system', 'warn', 'تعذّر تشغيل مراقبة الطاقة لاتصال ويندوز.')
  })
  return () => {
    if (stopping || closed) return
    stopping = true
    helper.stdin.end()
    timer = setTimeout(() => helper.kill(), 1200)
    timer.unref()
  }
}

const allowedButtons = new Set(['left-down', 'left-up', 'right-down', 'right-up'])
const allowedKeys = new Set([
  8, 9, 13, 16, 17, 18, 19, 20, 27, 32, 33, 34, 35, 36, 37, 38, 39, 40, 44, 45, 46,
  91, 92, 93, 106, 107, 109, 110, 111,
  186, 187, 188, 189, 190, 191, 192, 219, 220, 221, 222,
  ...Array.from({ length: 10 }, (_, index) => 48 + index),
  ...Array.from({ length: 26 }, (_, index) => 65 + index),
  ...Array.from({ length: 10 }, (_, index) => 96 + index),
  ...Array.from({ length: 24 }, (_, index) => 112 + index),
])

/** The zoomed part of the monitor a phone shows, in monitor fractions; null is the whole monitor. */
export function streamView(message) {
  const parts = ['x', 'y', 'width', 'height'].map((key) => message[key])
  if (!parts.every((value) => typeof value === 'number' && Number.isFinite(value) && value >= 0 && value <= 1)) {
    throw failure(400, 'منطقة التكبير غير صالحة.')
  }
  const [x, y, width, height] = parts
  if (width >= 0.995 && height >= 0.995) return null
  if (x + width > 1.000001 || y + height > 1.000001) throw failure(400, 'منطقة التكبير غير صالحة.')
  return { x, y, width, height }
}

export function cleanEvents(events) {
  if (!Array.isArray(events) || !events.length || events.length > 64) throw failure(400, 'إدخال التحكم غير صالح.')
  return events.map((event) => {
    if (!event || typeof event !== 'object') throw failure(400, 'إدخال التحكم غير صالح.')
    const { op } = event
    if (allowedButtons.has(op)) return { op }
    if (op === 'move' && [event.x, event.y].every((value) => Number.isFinite(value) && value >= 0 && value <= 1)) {
      return { op, x: event.x, y: event.y }
    }
    if (op === 'wheel' && Number.isInteger(event.delta) && Math.abs(event.delta) <= 12) {
      if (event.deltaX === undefined) return { op, delta: event.delta }
      if (Number.isInteger(event.deltaX) && Math.abs(event.deltaX) <= 12) {
        return { op, delta: event.delta, deltaX: event.deltaX }
      }
    }
    if (op === 'key' && allowedKeys.has(event.key) && Number.isInteger(event.mod) && event.mod >= 0 && event.mod <= 15) {
      return { op, key: event.key, mod: event.mod }
    }
    if (op === 'text' && typeof event.text === 'string' && event.text.length > 0 && event.text.length <= 1000) {
      return { op, text: event.text }
    }
    throw failure(400, 'إدخال التحكم غير صالح.')
  })
}

export function makeDesktop({
  binary,
  state,
  args = [],
  auth: sharedAuth,
  audit,
  approvalTimeoutMs = 30_000,
  hasExternalStopBar = () => false,
  testMode = false,
  systemService = false,
  sessionHost,
  onSecureViewer = () => {},
  onSecureInput = () => {},
  onViewOnly = () => {},
}) {
  let active = null
  let startingSession = null
  const approvals = new Map() // id -> { id, deviceId, deviceName, platform, shortFingerprint, monitor, quality, createdAt, expiresAt, resolve }
  const endedSessions = new Map() // id -> { deviceId, reason, category, retryable, endedAt }
  let historyCache = null
  let historyWrites = Promise.resolve()

  function rememberSessionEnd(session, endInfo) {
    if (!session?.id) return
    const now = Date.now()
    for (const [id, entry] of endedSessions) {
      if (now - entry.endedAt > ENDED_SESSION_TTL_MS) endedSessions.delete(id)
    }
    endedSessions.set(session.id, { deviceId: session.deviceId, ...endInfo, endedAt: now })
    while (endedSessions.size > MAX_ENDED_SESSIONS) {
      const oldest = endedSessions.keys().next().value
      endedSessions.delete(oldest)
    }
  }

  const auth = sharedAuth ?? makeAuth({
    state,
    audit,
    onDeviceInvalidated: (deviceId, reason) => terminateByDevice(deviceId, reason),
  })

  const historyFile = state ? path.join(state, 'session-history.json') : null

  async function loadHistory() {
    if (historyCache) return historyCache
    if (!historyFile) {
      historyCache = []
      return historyCache
    }
    try {
      const parsed = JSON.parse(await fs.readFile(historyFile, 'utf8'))
      historyCache = Array.isArray(parsed) ? parsed.slice(0, MAX_HISTORY_ENTRIES) : []
    } catch {
      historyCache = []
    }
    return historyCache
  }

  async function persistHistory(list) {
    if (!historyFile) return
    try {
      await fs.mkdir(path.dirname(historyFile), { recursive: true })
      const temp = historyFile + '.' + randomUUID() + '.next'
      await fs.writeFile(temp, JSON.stringify(list, null, 2), { flag: 'wx', mode: 0o600 })
      try { await whileHeld(() => fs.rename(temp, historyFile)) }
      finally { await fs.unlink(temp).catch(() => {}) }
      await protectPath(historyFile)
    } catch {}
  }

  function recordSessionEnd(session, reason) {
    if (!session || session.historyRecorded) return
    session.historyRecorded = true
    const endedAt = Date.now()
    const entry = {
      id: session.id,
      deviceId: session.deviceId,
      deviceName: session.deviceName,
      platform: session.platform,
      shortFingerprint: session.shortFingerprint,
      trusted: session.trusted,
      monitor: session.monitor,
      viewOnly: session.viewOnly,
      startedAt: session.startedAt,
      endedAt,
      durationMs: Math.max(0, endedAt - session.startedAt),
      reason: String(reason || 'closed').slice(0, 64),
    }
    const append = (list) => {
      list.unshift(entry)
      if (list.length > MAX_HISTORY_ENTRIES) list.length = MAX_HISTORY_ENTRIES
      const snapshot = list.slice()
      historyWrites = historyWrites.then(() => persistHistory(snapshot))
      return historyWrites
    }
    if (historyCache) void append(historyCache).catch(() => {})
    else void loadHistory().then(append).catch(() => {})
  }

  async function available() {
    return Boolean(binary && (await fs.stat(binary).catch(() => null))?.isFile())
  }

  function sessionSummary(session) {
    if (!session) return null
    return {
      id: session.id,
      deviceId: session.deviceId,
      deviceName: session.deviceName,
      platform: session.platform,
      shortFingerprint: session.shortFingerprint,
      trusted: session.trusted,
      monitor: session.monitor,
      quality: session.quality,
      viewOnly: session.viewOnly,
      ownerViewOnly: session.ownerViewOnly,
      clipboardEnabled: session.clipboardEnabled,
      privacyActive: session.privacyActive,
      lockOnEnd: session.lockOnEnd,
      startedAt: session.startedAt,
    }
  }

  function listSessions() {
    return {
      sessions: active ? [sessionSummary(active)] : [],
      approvals: [...approvals.values()].map(({ resolve, timer, ...pub }) => pub),
      history: historyCache ? historyCache.slice(0, 50) : [],
    }
  }

  async function getSessionHistory() {
    const history = await loadHistory()
    return {
      active: active ? [sessionSummary(active)] : [],
      history: history.slice(0, 50),
    }
  }

  function isDeviceViewOnly(deviceId) {
    return Boolean(deviceId && active && active.deviceId === deviceId && active.viewOnly === true)
  }

  function stopAudioForSession(session) {
    if (!session?.audio) return
    const { response, process: proc } = session.audio
    session.audio = null
    try { response?.destroy() } catch {}
    try { proc?.stdin?.end() } catch {}
    try { if (proc && proc.exitCode === null) proc.kill() } catch {}
  }

  function currentViewer(session) {
    return session?.resume ? session.resume.response : session?.response
  }

  function hasViewer(session) {
    const response = currentViewer(session)
    return Boolean(response && !response.destroyed && !session.ended)
  }

  async function withViewerOperation(session, options, run) {
    const viewer = currentViewer(session)
    if (active !== session || !session.visible || !hasViewer(session)) {
      throw failure(409, 'جلسة التحكم غير نشطة.')
    }
    if (options.write && session.viewOnly) throw failure(403, 'الجلسة في وضع العرض فقط.')
    if (options.clipboard && !session.clipboardEnabled) throw failure(403, 'مزامنة الحافظة متوقفة في الجلسة الحالية.')
    const controller = new AbortController()
    const abort = () => controller.abort()
    const entry = { ...options, abort }
    session.operations.add(entry)
    viewer.once('close', abort)
    try {
      const result = await run(controller.signal)
      if (controller.signal.aborted) throw failure(409, 'جلسة التحكم غير نشطة.')
      return result
    } finally {
      viewer.off('close', abort)
      session.operations.delete(entry)
    }
  }

  function updateClipboardWatcher(session) {
    if (!session.fullDesktop || !session.process.stdin.writable) return
    session.process.stdin.write(JSON.stringify({
      control: 'watch-clipboard',
      enabled: session.visible && hasViewer(session) && session.clipboardEnabled,
    }) + '\n')
  }

  function runConsoleOperation(command, options, signal, timeoutMs = OPERATION_TIMEOUT_MS) {
    return runSessionOperation(command, options, { ...sessionHost, timeoutMs, signal })
  }

  function terminateSession(session, reason = 'ended') {
    if (!session) return false
    if (session.ended) return false
    session.ended = true
    for (const operation of session.operations) operation.abort()
    session.endReason = reason
    const endInfo = describeSessionEnd(reason)
    rememberSessionEnd(session, endInfo)
    session.resume?.stop(endInfo)
    stopAudioForSession(session)
    if (!session.resume) {
      try { session.response?.destroy() } catch {}
    }
    try { session.process?.stdin?.end() } catch {}
    killHelper(session)
    if (active === session) active = null
    recordSessionEnd(session, reason)
    audit?.log('session', reason === 'revoked' || reason === 'untrusted' ? 'warn' : 'info',
      `انتهت جلسة التحكم في الشاشة (${session.deviceName})`, { sessionId: session.id, deviceId: session.deviceId, reason })
    audit?.emit('session-ended', { id: session.id, deviceId: session.deviceId, reason })
    return true
  }

  // A dropped session waits a minute for its phone. When that phone opens the screen
  // again instead of resuming, it takes its own place at once.
  async function releaseOwnSession(deviceId) {
    if (active?.deviceId === deviceId) terminateSession(active, 'replaced-by-same-device')
    if (startingSession?.deviceId !== deviceId) return
    startingSession.cancel.abort()
    const deadline = Date.now() + 1000
    while (startingSession && Date.now() < deadline) await delay(20)
  }

  function killHelper(session) {
    const helper = session.process
    if (!helper || helper.exitCode !== null || helper.signalCode !== null || helper.killed) return
    try {
      helper.kill()
      // An immediate kill skips the stream helper's finally block.
      if (session.lockOnEnd && !systemService) {
        const lock = spawn(binary, [...args, 'lock'], { windowsHide: true, stdio: 'ignore' })
        lock.on('error', () => {})
      }
    } catch {}
  }

  function terminateByDevice(deviceId, reason = 'revoked') {
    if (startingSession?.deviceId === deviceId) startingSession.cancel.abort()
    for (const [id, pending] of approvals) {
      if (pending.deviceId === deviceId) {
        clearTimeout(pending.timer)
        approvals.delete(id)
        pending.resolve({ approved: false, reason })
        audit?.emit('approval-resolved', { id, decision: 'reject', reason })
      }
    }
    if (active && active.deviceId === deviceId) {
      terminateSession(active, reason)
    }
  }

  function endSession(sessionId) {
    if (!active || (sessionId && active.id !== sessionId)) throw failure(404, 'مفيش جلسة تحكم نشطة بالرقم ده.')
    terminateSession(active, 'admin-stopped')
    return { ok: true }
  }

  function dropLockScreen(session) {
    for (const operation of session.operations) if (operation.write) operation.abort()
    session.cancelLockHandoff?.()
    onViewOnly(session.deviceId)
    if (session.process.closed) {
      session.process.handoff = true
      session.process.kill()
    }
  }

  function setViewOnly(sessionId, value) {
    if (!active || (sessionId && active.id !== sessionId)) throw failure(404, 'مفيش جلسة تحكم نشطة.')
    const session = active
    const changed = session.viewOnly !== (value === true)
    session.viewOnly = session.ownerViewOnly = value === true
    if (session.viewOnly) dropLockScreen(session)
    if (changed) session.resume?.invalidate()
    const summary = sessionSummary(session)
    audit?.log('session', 'info', session.viewOnly ? 'تم تفعيل وضع العرض فقط للجلسة الحالية.' : 'تم السماح بالتحكم الكامل للجلسة الحالية.', {
      sessionId: session.id, viewOnly: session.viewOnly,
    })
    audit?.emit('session-updated', summary)
    return summary
  }

  function ensureFallbackIndicator() {
    if (active && active.externalStopBar && active.process?.stdin?.writable) {
      active.externalStopBar = false
      try { active.process.stdin.write('{"control":"show-indicator"}\n') } catch {}
    }
  }

  async function requestApproval(device, monitor, quality, response) {
    if (approvals.size >= 4) throw failure(429, 'في طلبات موافقة كتيرة منتظرة.')
    const id = randomUUID()
    const createdAt = Date.now()
    const expiresAt = createdAt + approvalTimeoutMs
    const payload = {
      id,
      deviceId: device.id,
      deviceName: device.deviceName,
      platform: device.platform,
      shortFingerprint: device.shortFingerprint || '',
      monitor,
      quality,
      createdAt,
      expiresAt,
    }
    audit?.log('security', 'info', `طلب تحكم من جهاز غير موثوق بانتظار موافقة المالك: ${device.deviceName}`, {
      approvalId: id, deviceId: device.id,
    })
    return new Promise((resolve) => {
      const cleanup = () => {
        clearTimeout(timer)
        response.off('close', onDisconnect)
        approvals.delete(id)
      }
      const onDisconnect = () => {
        cleanup()
        audit?.emit('approval-resolved', { id, decision: 'reject', reason: 'client-disconnected' })
        resolve({ approved: false, reason: 'client-disconnected' })
      }
      const timer = setTimeout(() => {
        cleanup()
        audit?.log('security', 'warn', `انتهت مهلة الموافقة (30 ثانية) وتم رفض التحكم للجهاز: ${device.deviceName}`, {
          approvalId: id, deviceId: device.id,
        })
        audit?.emit('approval-resolved', { id, decision: 'reject', reason: 'timeout' })
        resolve({ approved: false, reason: 'timeout' })
      }, approvalTimeoutMs)
      response.once('close', onDisconnect)
      approvals.set(id, {
        ...payload,
        timer,
        resolve: (result) => {
          cleanup()
          resolve(result)
        },
      })
      audit?.emit('approval-requested', payload)
    })
  }

  async function decideApproval(approvalId, decision, trust = false) {
    const pending = approvals.get(approvalId)
    if (!pending) throw failure(404, 'طلب الموافقة غير موجود أو انتهت مهلته.')
    const approved = decision === 'approve'
    if (approved && trust === true) {
      await auth.setDeviceTrust(pending.deviceId, true).catch(() => {})
    }
    pending.resolve({ approved, trust: approved && trust === true, reason: approved ? 'owner-approved' : 'owner-rejected' })
    audit?.log('security', approved ? 'info' : 'warn',
      approved ? `وافق المالك على جلسة التحكم للجهاز: ${pending.deviceName}` : `رفض المالك جلسة التحكم للجهاز: ${pending.deviceName}`,
      { approvalId, deviceId: pending.deviceId, trust: approved && trust === true })
    audit?.emit('approval-resolved', { id: approvalId, decision: approved ? 'approve' : 'reject', trust: approved && trust === true })
    return { ok: true, id: approvalId, decision: approved ? 'approve' : 'reject' }
  }

  async function pair(input, options) {
    if (!await available()) throw failure(503, 'التحكم في الشاشة مش متفعّل على اللاب.')
    return auth.pair(input, options)
  }

  async function authorize(value) {
    if (!await available()) throw failure(503, 'التحكم في الشاشة مش متفعّل على اللاب.')
    const result = await auth.verifyLegacyDesktopKey(value)
    return result.device
  }

  async function screens(device, { signed = false } = {}) {
    if (!await available()) throw failure(503, 'التحكم في الشاشة مش متفعّل على اللاب.')
    if (systemService) {
      const live = await requireLiveDevice(device)
      if (!signed || live.trusted !== true) throw failure(403, 'قائمة الشاشات متاحة للأجهزة الموثوقة فقط.')
      const result = await runConsoleOperation('screens', { maxBytes: 65536 })
      // The existing pre-logon relay can still open all displays while no owner desktop is available.
      if (result.code === 3) return [{ id: -1, width: 0, height: 0, x: 0, y: 0, primary: true }]
      if (result.code !== 0) throw failure(409, 'تعذّر قراءة قائمة الشاشات الآن.')
      return JSON.parse(result.stdout)
    }
    try {
      const result = await execute(binary, [...args, 'screens'], { windowsHide: true, timeout: 6000, maxBuffer: 65536 })
      return JSON.parse(result.stdout)
    } catch {
      throw failure(409, 'ويندوز محتاج يفتح جلسة سطح المكتب الأول.')
    }
  }

  async function requireLiveDevice(device) {
    if (!device?.id) throw failure(403, 'الجهاز غير مقترن.')
    const live = await auth.getDeviceById(device.id)
    if (!live) throw failure(403, 'تم إلغاء اقتران الجهاز.')
    return live
  }

  async function enforceClipboardPolicy(device, { write = false } = {}) {
    if (!await available()) throw failure(503, 'التحكم في الشاشة مش متفعّل على اللاب.')
    const live = await requireLiveDevice(device)
    if (live.trusted !== true) {
      throw failure(403, 'مزامنة الحافظة متوقفة للأجهزة غير الموثوقة.')
    }
    // Review 2026-11-29 (Claude): clipboard only inside this device's own
    // live session, so the laptop clipboard is never read or written while no
    // session (and no stop bar) is visible on the laptop.
    if (!hasViewer(active) || active.deviceId !== live.id) {
      throw failure(409, 'جلسة التحكم غير نشطة.')
    }
    if (!active.clipboardEnabled) throw failure(403, 'مزامنة الحافظة متوقفة في الجلسة الحالية.')
    if (write && active.viewOnly) throw failure(403, 'الجلسة في وضع العرض فقط.')
    return active
  }

  async function clipboardGet(device, { since = 0 } = {}) {
    const session = await enforceClipboardPolicy(device, { write: false })
    const sinceNum = Number.isInteger(since) && since > 0 && since <= 0xFFFFFFFF ? since : 0
    const cmdArgs = [...args, 'clipboard-get']
    if (sinceNum > 0) cmdArgs.push(String(sinceNum))
    let parsed
    try {
      const result = systemService ?
        await withViewerOperation(session, { clipboard: true }, (signal) =>
          runConsoleOperation('clipboard-get', { args: [String(sinceNum)], maxBytes: 20 * 1024 * 1024 }, signal)) :
        await execute(binary, cmdArgs, { windowsHide: true, timeout: OPERATION_TIMEOUT_MS, maxBuffer: 20 * 1024 * 1024 })
      if (systemService && result.code !== 0) throw new Error('Clipboard unavailable')
      parsed = JSON.parse(result.stdout)
    } catch {
      throw failure(409, 'تعذّر قراءة حافظة ويندوز الآن.')
    }
    if (parsed.unchanged) return { seq: parsed.seq ?? sinceNum, unchanged: true }
    if (parsed.kind === 'too-large') {
      throw failure(413, 'محتوى حافظة اللابتوب أكبر من الحد المسموح.')
    }
    if (parsed.kind === 'image') {
      const b64 = typeof parsed.imageBase64 === 'string' ? parsed.imageBase64 : ''
      const byteLen = Buffer.from(b64, 'base64').length
      if (byteLen > CLIPBOARD_IMAGE_MAX_BYTES) {
        throw failure(413, 'صورة الحافظة أكبر من الحد المسموح (١٠ ميجابايت).')
      }
      return {
        seq: parsed.seq ?? 0,
        kind: 'image',
        mime: 'image/png',
        imageBase64: b64,
        bytes: byteLen,
      }
    }
    const text = typeof parsed.text === 'string' ? parsed.text : ''
    const utf8Bytes = Buffer.byteLength(text, 'utf8')
    if (utf8Bytes > CLIPBOARD_TEXT_MAX_BYTES) {
      throw failure(413, 'نص الحافظة أكبر من الحد المسموح (١ ميجابايت).')
    }
    return {
      seq: parsed.seq ?? 0,
      kind: text.length > 0 ? 'text' : (parsed.kind || 'empty'),
      text,
      bytes: utf8Bytes,
    }
  }

  async function clipboardSet(device, payload) {
    const session = await enforceClipboardPolicy(device, { write: true })
    const input = typeof payload === 'string' ? { kind: 'text', text: payload } : (payload && typeof payload === 'object' ? payload : null)
    if (!input) throw failure(400, 'بيانات الحافظة غير صالحة.')

    const kind = input.kind === 'image' ? 'image' : 'text'
    if (kind === 'image') {
      if (typeof input.imageBase64 !== 'string' || !input.imageBase64.length) {
        throw failure(400, 'بيانات صورة الحافظة غير صالحة.')
      }
      const maxBase64Len = Math.ceil(CLIPBOARD_IMAGE_MAX_BYTES * 4 / 3) + 64
      if (input.imageBase64.length > maxBase64Len) {
        throw failure(413, 'صورة الحافظة أكبر من الحد المسموح (١٠ ميجابايت).')
      }
      const raw = Buffer.from(input.imageBase64, 'base64')
      if (raw.length === 0) throw failure(400, 'صورة الحافظة فارغة.')
      if (raw.length > CLIPBOARD_IMAGE_MAX_BYTES) {
        throw failure(413, 'صورة الحافظة أكبر من الحد المسموح (١٠ ميجابايت).')
      }
      if (raw.length < PNG_SIGNATURE.length || !raw.subarray(0, PNG_SIGNATURE.length).equals(PNG_SIGNATURE)) {
        throw failure(400, 'صورة الحافظة لازم تكون بصيغة PNG.')
      }
      return writeClipboard(session, 'clipboard-set-image', raw, 'image')
    }

    const text = input.text ?? ''
    if (typeof text !== 'string') throw failure(400, 'نص الحافظة غير صالح.')
    const raw = Buffer.from(text, 'utf8')
    if (raw.length > CLIPBOARD_TEXT_MAX_BYTES) {
      throw failure(413, 'نص الحافظة أكبر من الحد المسموح (١ ميجابايت).')
    }
    return writeClipboard(session, 'clipboard-set', raw, 'text')
  }

  async function writeClipboard(session, command, payload, kind) {
    if (!systemService) return spawnClipboardWrite(command, payload, kind)
    const result = await withViewerOperation(session, { clipboard: true, write: true }, (signal) =>
      runConsoleOperation(command, { payload, maxBytes: 4096 }, signal))
    if (result.code === 4) throw failure(413, 'محتوى الحافظة يتجاوز الحد المسموح.')
    if (result.refusal === 'timeout') throw failure(504, 'تعذّر تحديث الحافظة.')
    if (result.code !== 0) throw failure(409, 'تعذّر تحديث حافظة ويندوز الآن.')
    return JSON.parse(result.stdout)
  }

  function spawnClipboardWrite(subcommand, buffer, kind) {
    return new Promise((resolve, reject) => {
      const child = spawn(binary, [...args, subcommand], { windowsHide: true, stdio: ['pipe', 'pipe', 'ignore'] })
      const chunks = []
      child.stdout.on('data', (chunk) => { if (chunks.length < 16) chunks.push(chunk) })
      const timer = setTimeout(() => { child.kill(); reject(failure(504, 'تعذّر تحديث الحافظة.')) }, 8000)
      child.once('error', () => { clearTimeout(timer); reject(failure(409, 'تعذّر تحديث الحافظة.')) })
      child.stdin.on('error', () => {})
      child.once('close', (code) => {
        clearTimeout(timer)
        if (code === 0) {
          let out = { ok: true, kind, bytes: buffer.length }
          try {
            const parsed = JSON.parse(Buffer.concat(chunks).toString('utf8'))
            if (parsed && typeof parsed === 'object') out = { ...out, ...parsed, ok: true }
          } catch {}
          resolve(out)
        } else if (code === 4) {
          reject(failure(413, 'محتوى الحافظة يتجاوز الحد المسموح.'))
        } else {
          reject(failure(409, 'تعذّر تحديث حافظة ويندوز الآن.'))
        }
      })
      child.stdin.end(buffer)
    })
  }

  async function screenshot(device, monitor = 0) {
    if (!await available()) throw failure(503, 'التحكم في الشاشة مش متفعّل على اللاب.')
    const live = await requireLiveDevice(device)
    // Review 2026-11-29 (Claude): a screenshot is screen access, so it needs
    // the same approved, visible session as the stream.
    if (!hasViewer(active) || active.deviceId !== live.id) {
      throw failure(409, 'جلسة التحكم غير نشطة.')
    }
    if (!Number.isInteger(monitor) || monitor < -1 || monitor > 15) {
      throw failure(400, 'اختيار الشاشة غير صالح.')
    }
    if (systemService) {
      if (live.trusted !== true) throw failure(403, 'لقطة الشاشة متاحة للأجهزة الموثوقة فقط.')
      const result = await withViewerOperation(active, {}, (signal) => runConsoleOperation('screenshot', {
        args: [String(monitor)], maxBytes: SCREENSHOT_MAX_BYTES,
      }, signal))
      if (result.refusal === 'timeout') throw failure(504, 'انتهت مهلة التقاط الشاشة.')
      if (result.code !== 0 || !result.stdout.subarray(0, PNG_SIGNATURE.length).equals(PNG_SIGNATURE)) {
        throw failure(409, 'تعذّر التقاط لقطة الشاشة الآن.')
      }
      return result.stdout
    }
    return new Promise((resolve, reject) => {
      const child = spawn(binary, [...args, 'screenshot', String(monitor)], { windowsHide: true, stdio: ['ignore', 'pipe', 'ignore'] })
      const chunks = []
      let total = 0
      const timer = setTimeout(() => { child.kill(); reject(failure(504, 'انتهت مهلة التقاط الشاشة.')) }, 8000)
      child.stdout.on('data', (chunk) => {
        total += chunk.length
        if (total > SCREENSHOT_MAX_BYTES) { child.kill(); return }
        chunks.push(chunk)
      })
      child.once('error', () => { clearTimeout(timer); reject(failure(409, 'تعذّر التقاط لقطة الشاشة.')) })
      child.once('close', (code) => {
        clearTimeout(timer)
        if (code !== 0) return reject(failure(409, 'تعذّر التقاط لقطة الشاشة الآن.'))
        const buf = Buffer.concat(chunks)
        if (buf.length < PNG_SIGNATURE.length || !buf.subarray(0, PNG_SIGNATURE.length).equals(PNG_SIGNATURE)) {
          return reject(failure(409, 'صورة الشاشة غير صالحة.'))
        }
        resolve(buf)
      })
    })
  }

  // Phone microphone -> laptop microphone (VB-CABLE). Trusted device, its own live control
  // session, not view-only. The body is raw PCM 16 kHz mono s16le for as long as it streams.
  let micSession = null
  async function withConsoleMedia(command, session, response, options, run, replaced) {
    return withViewerOperation(session, options, async (viewerSignal) => {
      const gone = new AbortController()
      const onClose = () => gone.abort()
      response.once('close', onClose)
      const signal = AbortSignal.any(replaced ? [viewerSignal, gone.signal, replaced] : [viewerSignal, gone.signal])
      let socket
      const abort = () => socket?.destroy()
      try {
        if (response.destroyed) gone.abort()
        const operation = await openSessionOperation(command, {}, { timeoutMs: 6000, ...sessionHost, signal })
        socket = operation.socket
        signal.throwIfAborted()
        signal.addEventListener('abort', abort, { once: true })
        return await run(operation, signal)
      } finally {
        socket?.destroy()
        response.off('close', onClose)
        signal.removeEventListener('abort', abort)
      }
    })
  }

  async function* microphoneFrames(request) {
    for await (const chunk of request) {
      for (let offset = 0; offset < chunk.length; offset += MIC_FRAME_BYTES) {
        const data = chunk.subarray(offset, offset + MIC_FRAME_BYTES)
        const header = Buffer.alloc(4)
        header.writeUInt32BE(data.length)
        yield header
        yield data
      }
    }
    yield Buffer.alloc(4)
  }

  async function relayMicrophone(request, response, session, live, nextNonce) {
    const capture = new AbortController()
    session.microphone?.abort()
    session.microphone = capture
    let started = false
    let restored = false
    try {
      return await withConsoleMedia('mic', session, response, { write: true }, async ({ code, socket, read }, signal) => {
        if (code === 5) throw failure(503, 'الميكروفون الافتراضي (VB-CABLE) مش متركّب على اللاب.')
        if (!socket) throw failure(409, 'تعذّر بدء ميكروفون الموبايل على اللاب.')
        started = true
        audit?.log('security', 'info', 'بدأ ميكروفون الموبايل على اللاب.', { sessionId: session.id, deviceId: live.id })
        const completed = read(1).then(([status]) => {
          if (status !== 0) throw failure(409, 'تعذّر تشغيل ميكروفون الموبايل على اللاب.')
          restored = true
        })
        await Promise.all([completed, pipeline(microphoneFrames(request), socket, { end: false, signal })])
        response.writeHead(200, { 'Content-Type': 'application/json', 'Cache-Control': 'no-store',
          ...(nextNonce ? { 'X-Auth-Next-Nonce': nextNonce } : {}) })
        response.end('{"ok":true}')
      }, capture.signal)
    } finally {
      if (session.microphone === capture) session.microphone = null
      if (started) {
        if (!restored) restoreMicrophone()
        audit?.log('security', 'info', 'وقف ميكروفون الموبايل على اللاب.', { sessionId: session.id, deviceId: live.id })
      }
    }
  }

  async function micStream(request, response, device, sessionId, { nextNonce = '' } = {}) {
    if (!await available()) throw failure(503, 'التحكم في الشاشة مش متفعّل على اللاب.')
    const live = await requireLiveDevice(device)
    if (live.trusted !== true) throw failure(403, 'ميكروفون الموبايل للأجهزة الموثوقة بس.')
    if (!hasViewer(active) || active.id !== sessionId || active.deviceId !== live.id) throw failure(409, 'جلسة التحكم غير نشطة.')
    if (active.viewOnly) throw failure(403, 'الجلسة في وضع العرض فقط.')
    if (systemService) return relayMicrophone(request, response, active, live, nextNonce)
    if (micSession) { try { micSession.stdin.end() } catch {} }
    const helper = spawn(binary, [...args, 'mic'], { windowsHide: true, stdio: ['pipe', 'ignore', 'pipe'] })
    micSession = helper
    let reason = ''
    helper.stderr.on('data', (chunk) => { reason += chunk })
    helper.stdin.on('error', () => {})
    const session = active
    audit?.log('security', 'info', 'بدأ ميكروفون الموبايل على اللاب.', { sessionId: session.id, deviceId: live.id })
    const stop = () => { try { helper.stdin.end() } catch {} }
    const viewer = session.resume?.response
    const watch = setInterval(() => {
      if (active !== session || !hasViewer(session) || session.viewOnly || (session.resume && viewer !== session.resume.response)) {
        stop()
        request.destroy()
      }
    }, 250)
    viewer?.once('close', stop)
    try {
      await pipeline(request, helper.stdin).catch(() => {})
      const code = helper.exitCode ?? await new Promise((resolve) => {
        const timer = setTimeout(() => { try { helper.kill() } catch {}; resolve(-1) }, 4000)
        helper.once('exit', (value) => { clearTimeout(timer); resolve(value) })
      })
      if (code === 5 || reason.includes('virtual-cable-missing')) throw failure(503, 'الميكروفون الافتراضي (VB-CABLE) مش متركّب على اللاب.')
      if (!response.headersSent) {
        response.writeHead(200, { 'Content-Type': 'application/json', 'Cache-Control': 'no-store',
          ...(nextNonce ? { 'X-Auth-Next-Nonce': nextNonce } : {}) })
        response.end('{"ok":true}')
      }
    } finally {
      clearInterval(watch)
      if (micSession === helper) micSession = null
      audit?.log('security', 'info', 'وقف ميكروفون الموبايل على اللاب.', { sessionId: session.id, deviceId: live.id })
    }
  }

  async function audioStream(response, device, sessionId, { nextNonce = '' } = {}) {
    if (!await available()) throw failure(503, 'التحكم في الشاشة مش متفعّل على اللاب.')
    const live = await requireLiveDevice(device)
    if (!hasViewer(active) || active.id !== sessionId || active.deviceId !== live.id) {
      throw failure(409, 'جلسة التحكم غير نشطة.')
    }
    if (systemService) {
      if (live.trusted !== true) throw failure(403, 'بث الصوت متاح للأجهزة الموثوقة فقط.')
      const session = active
      stopAudioForSession(session)
      session.audio = { response }
      try {
        return await withConsoleMedia('audio', session, response, {}, async ({ socket, read }) => {
          if (!socket) throw failure(409, 'تعذّر بدء بث الصوت من اللابتوب.')
          const starting = setTimeout(() => socket.destroy(), 6000)
          let header
          try { header = await read(8) }
          finally { clearTimeout(starting) }
          response.writeHead(200, {
            'Content-Type': 'application/octet-stream', 'Cache-Control': 'no-store', 'X-Desktop-Audio': 'pcm16',
            ...(nextNonce ? { 'X-Auth-Next-Nonce': nextNonce } : {}),
          })
          await pipeline((async function* () {
            yield header
            let chunk
            while ((chunk = await read.chunk()) !== undefined) yield chunk
          })(), response)
        })
      } finally {
        if (session.audio?.response === response) session.audio = null
      }
    }
    stopAudioForSession(active)
    const session = active
    const helper = spawn(binary, [...args, 'audio'], { windowsHide: true, stdio: ['pipe', 'pipe', 'ignore'] })
    helper.stdin.on('error', () => {})
    session.audio = { response, process: helper }

    const cleanup = () => {
      if (session.audio?.process === helper) session.audio = null
      try { helper.stdin.end() } catch {}
      try { if (helper.exitCode === null) helper.kill() } catch {}
    }
    response.once('close', cleanup)
    const starting = setTimeout(() => helper.kill(), 6000)
    try {
      const chunks = helper.stdout[Symbol.asyncIterator]()
      const first = await chunks.next()
      clearTimeout(starting)
      if (first.done || !first.value || first.value.length < 8) {
        throw failure(409, 'تعذّر بدء بث الصوت من اللابتوب.')
      }
      const headers = {
        'Content-Type': 'application/octet-stream',
        'Cache-Control': 'no-store',
        'X-Desktop-Audio': 'pcm16',
      }
      if (nextNonce) headers['X-Auth-Next-Nonce'] = nextNonce
      response.writeHead(200, headers)
      await pipeline((async function* () {
        yield first.value
        for await (const chunk of chunks) yield chunk
      })(), response)
    } finally {
      clearTimeout(starting)
      response.off('close', cleanup)
      cleanup()
    }
  }

  async function stream(response, device, monitor, quality, localCursor = false, {
    viewOnly = false,
    nextNonce = '',
    protoV2 = false,
    clipboard = true,
    signed = true,
    resumable = false,
  } = {}) {
    resumable = resumable && protoV2 && signed && Boolean(device.publicKey)
    if (!await available()) {
      console.warn('Desktop stream did not start: desktop-helper-unavailable')
      throw failure(503, SCREEN_START_FAILED)
    }
    if (!Number.isInteger(monitor) || monitor < -1 || monitor > 15 || !Number.isInteger(quality) || quality < 0 || quality > 3) {
      throw failure(400, 'اختيار الشاشة أو الجودة غير صالح.')
    }
    const heldByOther = (held) => held && !(signed && held.deviceId === device.id)
    if (heldByOther(active) || heldByOther(startingSession)) throw failure(409, 'في جلسة تحكم مفتوحة بالفعل.')

    let liveDevice = await auth.getDeviceById(device.id)
    if (!liveDevice) throw failure(403, 'تم إلغاء اقتران الجهاز.')

    let effectiveTrusted = liveDevice.trusted === true
    if (systemService && (!signed || !effectiveTrusted || viewOnly)) {
      throw failure(403, 'في وضع الخدمة، التحكم عبر مضيف الجلسة متاح للأجهزة الموثوقة فقط.')
    }
    if (!effectiveTrusted) {
      const approval = await requestApproval(liveDevice, monitor, quality, response)
      if (!approval.approved) {
        throw failure(403, approval.reason === 'timeout'
          ? 'انتهت مهلة موافقة المالك (30 ثانية) وتم رفض الجلسة.'
          : 'المالك رفض طلب التحكم في الشاشة.')
      }
      liveDevice = await auth.getDeviceById(device.id)
      if (!liveDevice) throw failure(403, 'تم إلغاء اقتران الجهاز.')
      effectiveTrusted = liveDevice.trusted === true
    }

    if (signed) await releaseOwnSession(liveDevice.id)
    if (active || startingSession) throw failure(409, 'في جلسة تحكم مفتوحة بالفعل.')
    if (response.destroyed) return
    const useExternalStopBar = hasExternalStopBar()
    const spawnHelper = (monitor, quality, externalStopBar, watchLock = false) => spawn(binary, [...args, 'stream', String(monitor), String(quality)], {
      windowsHide: true,
      stdio: ['pipe', 'pipe', 'pipe'],
      env: {
        ...process.env,
        PRIVATE_SERVER_LOCAL_CURSOR: localCursor ? '1' : '0',
        PRIVATE_SERVER_EXTERNAL_STOPBAR: externalStopBar ? '1' : '0',
        PRIVATE_SERVER_PROTO_V2: protoV2 ? '1' : '0',
        PRIVATE_SERVER_LOCK_HANDOFF: watchLock === 'after-unlock' ? watchLock : watchLock ? '1' : '0',
      },
    })
    const sessionId = randomUUID()
    const canUseSessionHost = signed && effectiveTrusted && !viewOnly &&
      (sessionHost || (!testMode && process.platform === 'win32'))
    let helper
    let watchLock = false
    // A control session runs in the SYSTEM helper on every desktop (like AnyDesk), so
    // clicks reach elevated windows (Avast, installers, UAC). Falls back to the user
    // helper when the service is missing or refuses.
    let fullDesktop = false
    let signIn = false
    let sessionHostRefusal
    async function openLockScreen(monitor, quality, externalStopBar, signal, full = false) {
      const result = await connectSessionHost({ monitor, quality, localCursor, protoV2, externalStopBar, fullDesktop: full },
        { ...sessionHost, signal })
      if (result.refusal && !signal.aborted) audit?.log('security', 'warn', 'مسار شاشة القفل ما اتفتحش.', {
        sessionId, deviceId: liveDevice.id, reason: result.refusal,
      })
      if (result.refusal && !signal.aborted) console.warn('Desktop session host refused: ' + result.refusal)
      return result
    }
    async function openWhileConsoleChanges(retryMs, open, signal) {
      const deadline = Date.now() + (sessionHost?.retryMs ?? retryMs)
      while (true) {
        const result = await open()
        const passing = CONSOLE_CHANGING.has(result.refusal) || (systemService && result.refusal === 'pipe-unavailable')
        if (!passing || signal.aborted || Date.now() >= deadline) return result
        await delay(RETRY_EVERY_MS, undefined, { signal }).catch(() => {})
      }
    }
    if (canUseSessionHost) {
      const cancel = new AbortController()
      const abort = () => cancel.abort()
      startingSession = { deviceId: liveDevice.id, cancel }
      response.once('close', abort)
      try {
        const result = await openWhileConsoleChanges(START_RETRY_MS,
          () => openLockScreen(monitor, quality, useExternalStopBar, cancel.signal, true), cancel.signal)
        helper = result.helper
        fullDesktop = Boolean(helper) && result.fullDesktop === true
        signIn = result.signIn === true
        sessionHostRefusal = result.refusal
        watchLock = result.ordinaryDesktop === true
        if (response.destroyed || cancel.signal.aborted) {
          helper?.kill()
          if (!response.destroyed) throw failure(403, 'اتلغت صلاحية الجهاز قبل بدء الجلسة.')
          return
        }
      } finally {
        response.off('close', abort)
        startingSession = null
      }
    }
    if (sessionHostRefusal === 'console-unavailable') {
      throw failure(503, SCREEN_START_FAILED, describeSessionEnd('console-changed'))
    }
    if (systemService && !helper) {
      throw failure(503, SCREEN_START_FAILED, describeSessionEnd('console-changed'))
    }
    const waitForImage = Boolean(canUseSessionHost)
    const lockScreen = Boolean(helper) && !fullDesktop
    if (fullDesktop) audit?.log('security', 'info', 'التحكم شغال بصلاحية النظام (يوصل للنوافذ المرفوعة).', {
      sessionId, deviceId: liveDevice.id,
    })
    helper ??= spawnHelper(monitor, quality, useExternalStopBar, watchLock)
    const session = {
      id: sessionId,
      process: helper,
      response,
      deviceId: liveDevice.id,
      deviceName: liveDevice.deviceName,
      platform: liveDevice.platform,
      shortFingerprint: liveDevice.shortFingerprint || '',
      trusted: effectiveTrusted,
      monitor,
      quality,
      fps: 0,
      viewOnly: viewOnly === true,
      ownerViewOnly: false,
      clipboardEnabled: effectiveTrusted && clipboard !== false,
      visible: false,
      operations: new Set(),
      privacyActive: false,
      lockOnEnd: false,
      audio: null,
      externalStopBar: useExternalStopBar,
      startedAt: Date.now(),
      count: 0,
      since: Date.now(),
      ended: false,
      historyRecorded: false,
      secureFrame: false,
      fullDesktop,
    }
    active = session
    let endReason = 'closed'
    let helperStatus, exited, starting, output, switching, startupTimedOut
    let lockScreenActive = lockScreen
    function logLockScreen(phase) {
      audit?.log('security', 'info', phase === 'start' ? 'بدأت جلسة سطح مكتب ويندوز المحمي.' : 'انتهت جلسة سطح مكتب ويندوز المحمي.', {
        sessionId, deviceId: liveDevice.id, phase,
      })
    }
    if (lockScreenActive) logLockScreen('start')
    function attachHelper(child, watchLock = false) {
      helper = session.process = child
      output = watchLock ? captureLockTransition(child) : child.stdout
      // A new response starts between complete desktop packets.
      if ((resumable || waitForImage) && !watchLock && !child.closed) output = desktopPackets(output)
      helper.stdin.on('error', () => {})
      helperStatus = createInterface({ input: helper.stderr, crlfDelay: Infinity })
      helperStatus.on('line', (line) => {
        if (active !== session || (line !== 'PS_PRIVACY_ON' && line !== 'PS_PRIVACY_OFF')) return
        session.privacyActive = line === 'PS_PRIVACY_ON'
        audit?.emit('session-updated', sessionSummary(session))
      })
      exited = helper.closed ? helper.closed.then(() => [child.localStopped ? 6 : 0]) :
        once(helper, 'close').catch(() => [-1])
      starting = setTimeout(() => {
        startupTimedOut = true
        child.kill()
      }, 9000)
    }
    attachHelper(helper, watchLock)
    const clearSecureViewer = () => {
      if (!session.secureFrame) return
      session.secureFrame = false
      onSecureViewer(null, session.id)
    }
    const close = () => {
      session.visible = false
      updateClipboardWatcher(session)
      for (const operation of session.operations) operation.abort()
      clearSecureViewer()
      if (active === session) active = null
      switching?.abort()
      stopAudioForSession(session)
      helper.stdin.end()
      const grace = setTimeout(() => killHelper(session), 1200)
      exited.finally(() => clearTimeout(grace))
    }
    response.once('close', close)
    const revoked = setInterval(async () => {
      try {
        const current = await auth.getDeviceById(liveDevice.id)
        if (!current || (session.resume ? !session.resume.matches(current) : session.trusted && !current.trusted)) {
          terminateSession(session, 'device-changed')
        }
      } catch { terminateSession(session, 'device-changed') }
    }, 2000)
    try {
      const frames = async function* () {
        while (true) {
          let firstImage = false
          const pending = []
          for await (const chunk of output) {
            if (waitForImage && !firstImage) {
              const tag = chunk.readInt32BE()
              if (tag <= 0) {
                if (tag < 0 && pending.length < 32) pending.push(chunk)
                continue
              }
              firstImage = true
            }
            clearTimeout(starting)
            if (lockScreenActive && !session.secureFrame && chunk.length >= 4 && chunk.readInt32BE(0) > 0 &&
                !session.viewOnly && active === session && (!session.resume || hasViewer(session))) {
              session.secureFrame = true
              onSecureViewer({ id: session.id, deviceId: session.deviceId })
            }
            yield* pending.splice(0)
            yield chunk
          }
          clearSecureViewer()
          const [code] = await exited
          if (code === 6) {
            endReason = 'local-stopped'
            recordSessionEnd(session, endReason)
            return
          }
          if ((!helper.handoff && !helper.locked) || active !== session || !hasViewer(session)) {
            if (active === session && hasViewer(session) && !helper.localStopped &&
                (fullDesktop || lockScreenActive || signIn || systemService)) {
              endReason = 'console-changed'
            }
            return
          }
          clearTimeout(starting)
          helperStatus.close()
          if (lockScreenActive) logLockScreen('stop')
          lockScreenActive = false
          if (signIn && session.viewOnly) {
            endReason = 'view-only-ended'
            return
          }
          let next
          watchLock = helper.handoff && canUseSessionHost && !session.viewOnly
          let nextFullDesktop = false
          if ((helper.locked || signIn || systemService) && !session.viewOnly) {
            switching = new AbortController()
            session.cancelLockHandoff = () => switching?.abort()
            const signal = switching.signal
            let result = await openWhileConsoleChanges(HANDOFF_RETRY_MS, () => openLockScreen(session.monitor, session.quality,
              session.externalStopBar, signal, signIn || systemService), signal)
            if (signIn && result.refusal === 'pipe-unavailable' && !signal.aborted) {
              await delay(250, undefined, { signal }).catch(() => {})
              if (!signal.aborted) result = await openLockScreen(session.monitor, session.quality, session.externalStopBar, signal, true)
            }
            switching = null
            session.cancelLockHandoff = null
            next = result.helper
            if (result.ordinaryDesktop) watchLock = 'after-unlock'
            if (active !== session || !hasViewer(session)) {
              next?.kill()
              return
            }
            if (session.viewOnly) {
              next?.kill()
              next = null
            }
            nextFullDesktop = result.fullDesktop === true
            if (signIn && !nextFullDesktop) {
              next?.kill()
              endReason = 'sign-in-handoff-failed'
              console.warn('Desktop stream ended: ' + endReason)
              return
            }
            signIn = result.signIn === true
          }
          if (systemService && !next) {
            endReason = 'console-changed'
            return
          }
          lockScreenActive = Boolean(next) && !nextFullDesktop
          if (lockScreenActive) logLockScreen('start')
          session.fullDesktop = nextFullDesktop
          attachHelper(next ?? spawnHelper(session.monitor, session.quality, session.externalStopBar, watchLock), watchLock)
          if (session.fps) helper.stdin.write(JSON.stringify({ control: 'quality', quality: session.quality, fps: session.fps }) + '\n')
          if (session.view) helper.stdin.write(JSON.stringify({ control: 'view', ...session.view }) + '\n')
          if (session.lockOnEnd && !systemService) helper.stdin.write('{"control":"lock-on-end","enabled":true}\n')
          updateClipboardWatcher(session)
        }
      }
      const chunks = frames()
      const next = await chunks.next()
      clearTimeout(starting)
      if (next.done) {
        endReason = startupTimedOut ? 'first-frame-timeout' : 'helper-exited-before-first-frame'
        console.warn('Desktop stream did not start: ' + endReason)
        throw failure(503, SCREEN_START_FAILED, describeSessionEnd(endReason))
      }
      if (resumable) {
        if (response.destroyed || active !== session) return
        session.resume = new DesktopResume({
          device: liveDevice,
          pause: () => {
            clearSecureViewer()
            stopAudioForSession(session)
            updateClipboardWatcher(session)
            for (const operation of session.operations) operation.abort()
            if (lockScreenActive || switching) {
              terminateSession(session, 'protected-desktop-disconnected')
              return
            }
            if (helper.stdin.writable) helper.stdin.write('{"control":"release-input"}\n{"control":"privacy","enabled":false}\n')
            audit?.emit('session-updated', sessionSummary(session))
          },
          expire: () => terminateSession(session, 'resume-expired'),
        })
        response.off('close', close)
        session.resume.attach(response, streamHeaders(session, nextNonce))
      } else response.writeHead(200, streamHeaders(session, nextNonce))
      session.visible = true
      updateClipboardWatcher(session)
      console.log('Desktop session started')
      audit?.log('session', 'info', `بدأت جلسة تحكم في الشاشة (${liveDevice.deviceName})`, {
        sessionId: session.id, deviceId: liveDevice.id, monitor, quality, viewOnly: session.viewOnly, trusted: session.trusted,
      })
      audit?.emit('session-started', sessionSummary(session))
      const packets = (async function* () {
        yield next.value
        for await (const chunk of chunks) yield chunk
      })()
      if (session.resume) {
        for await (const packet of packets) session.resume.write(packet)
      } else await pipeline(packets, response)
    } catch (error) {
      if (!response.headersSent && !response.destroyed && !error.status) {
        endReason = startupTimedOut ? 'first-frame-timeout' : 'invalid-helper-output'
        console.warn('Desktop stream did not start: ' + endReason)
        throw failure(503, SCREEN_START_FAILED, describeSessionEnd(endReason))
      }
      throw error
    } finally {
      clearTimeout(starting)
      clearInterval(revoked)
      helperStatus.close()
      const wasEnded = session.ended
      const endInfo = describeSessionEnd(wasEnded ? (session.endReason ?? 'terminated') : endReason)
      if (!wasEnded) {
        session.ended = true
        session.endReason = endReason
        rememberSessionEnd(session, endInfo)
      }
      session.resume?.stop(wasEnded ? null : endInfo)
      response.off('close', close)
      close()
      if (lockScreenActive) logLockScreen('stop')
      recordSessionEnd(session, wasEnded ? 'terminated' : endReason)
      if (!wasEnded) {
        audit?.log('session', 'info', `انتهت جلسة التحكم في الشاشة (${liveDevice.deviceName})`, {
          sessionId: session.id, deviceId: liveDevice.id, reason: endReason,
        })
        audit?.emit('session-ended', { id: session.id, deviceId: liveDevice.id, reason: endReason })
      }
      console.log('Desktop session ended')
    }
  }

  function streamHeaders(session, nextNonce) {
    return {
      'Content-Type': 'application/octet-stream',
      'Cache-Control': 'no-store',
      'X-Desktop-Session': session.id,
      'X-Desktop-Trusted': session.trusted ? '1' : '0',
      'X-Desktop-Clipboard': session.clipboardEnabled ? '1' : '0',
      'X-Desktop-View-Only': session.viewOnly ? '1' : '0',
      ...(nextNonce ? { 'X-Auth-Next-Nonce': nextNonce } : {}),
    }
  }

  async function resumeStream(response, device, id, token, nextNonce) {
    const live = await requireLiveDevice(device)
    const session = active
    if (response.destroyed) return
    if (session?.id !== id || !session.resume) {
      const ended = id ? endedSessions.get(id) : null
      if (ended && ended.deviceId === live.id && Date.now() - ended.endedAt <= ENDED_SESSION_TTL_MS) {
        throw failure(410, 'Desktop session cannot be resumed.', {
          reason: ended.reason, category: ended.category, retryable: ended.retryable,
        })
      }
      if (!session && !ended) {
        // Server restarted or handed off between boot and interactive modes; this live device
        // may open a fresh stream rather than waiting for a manual tap.
        throw failure(410, 'Desktop session cannot be resumed.', {
          reason: 'session-expired', category: 'transient', retryable: true,
        })
      }
      throw failure(410, 'Desktop session cannot be resumed.', {
        reason: 'session-unavailable', category: 'stopped', retryable: false,
      })
    }
    session.resume.resume(response, streamHeaders(session, nextNonce), live, token)
    updateClipboardWatcher(session)
    audit?.log('session', 'info', 'اتكمل اتصال جلسة التحكم.', { sessionId: id, deviceId: live.id })
    audit?.emit('session-updated', sessionSummary(session))
  }

  function pingStream(device, id, lease) {
    if (active?.id !== id || !active.resume) throw failure(410, 'Desktop connection expired.')
    active.resume.ping(device, lease)
  }

  async function endClientStream(device, id) {
    const live = await requireLiveDevice(device)
    if (active?.id === id && active.resume?.matches(live)) terminateSession(active, 'client-stopped')
  }

  function input(device, message, { signed = true } = {}) {
    if (!hasViewer(active) || active.id !== message.session || active.deviceId !== device.id) {
      throw failure(409, 'جلسة التحكم انتهت.')
    }
    if (active.viewOnly) {
      throw failure(403, 'الجلسة في وضع العرض فقط.')
    }
    if (active.resume && !signed) throw failure(403, 'Device signature required.')
    if (active.process.closed && (!signed || device.trusted !== true)) {
      throw failure(403, 'توقيع جهاز موثوق مطلوب للتحكم في الشاشة المحمية.')
    }
    // A pipe helper takes input on the lock screen (secureFrame) or as the full-desktop control helper.
    if (!active.process.stdin.writable || (active.process.closed && !active.secureFrame && !active.fullDesktop)) return { ok: true }
    const events = cleanEvents(message.events)
    if (Date.now() - active.since > 1000) { active.since = Date.now(); active.count = 0 }
    active.count += events.length
    if (active.count > 200 || active.process.stdin.writableLength > 72000) throw failure(429, 'طلبات التحكم متلاحقة.')
    const packet = JSON.stringify(events)
    if (packet.length > 14000) throw failure(400, 'دفعة التحكم كبيرة.')
    active.process.stdin.write(packet + '\n')
    if (active.secureFrame) onSecureInput(active.id)
    return { ok: true }
  }

  async function control(device, message) {
    if (!message || typeof message !== 'object') throw failure(400, 'أمر الجلسة غير صالح.')
    const live = await requireLiveDevice(device)
    if (!hasViewer(active) || active.id !== message.session || active.deviceId !== live.id) {
      throw failure(409, 'جلسة التحكم انتهت.')
    }
    const op = message.op
    const sendHelper = (obj) => {
      if (active.process?.stdin?.writable) {
        active.process.stdin.write(JSON.stringify(obj) + '\n')
      }
    }

    if (op === 'clipboard') {
      const enabled = message.enabled === true
      if (enabled && live.trusted !== true) {
        throw failure(403, 'مزامنة الحافظة متاحة للأجهزة الموثوقة بس.')
      }
      active.clipboardEnabled = enabled
      updateClipboardWatcher(active)
      if (!enabled) for (const operation of active.operations) if (operation.clipboard) operation.abort()
      const summary = sessionSummary(active)
      audit?.emit('session-updated', summary)
      return { ok: true, clipboardEnabled: active.clipboardEnabled }
    }

    if (op === 'viewOnly') {
      if (active.ownerViewOnly && message.enabled !== true) throw failure(403, 'المالك فعّل وضع العرض فقط.')
      const changed = active.viewOnly !== (message.enabled === true)
      active.viewOnly = message.enabled === true
      if (active.viewOnly) dropLockScreen(active)
      if (changed) active.resume?.invalidate()
      const summary = sessionSummary(active)
      audit?.emit('session-updated', summary)
      return { ok: true, viewOnly: active.viewOnly }
    }

    if (op === 'monitor') {
      const mon = Number(message.monitor)
      if (!Number.isInteger(mon) || mon < -1 || mon > 15) throw failure(400, 'رقم الشاشة غير صالح.')
      active.monitor = mon
      active.view = null // The helper drops a zoom when the monitor changes.
      sendHelper({ control: 'monitor', monitor: mon })
      audit?.emit('session-updated', sessionSummary(active))
      return { ok: true, monitor: mon }
    }

    if (op === 'view') {
      const view = streamView(message)
      active.view = view
      sendHelper({ control: 'view', ...(view ?? { x: 0, y: 0, width: 1, height: 1 }) })
      return { ok: true, view }
    }

    if (op === 'quality') {
      const q = Number(message.quality)
      const fps = message.fps === undefined ? 0 : Number(message.fps)
      if (!Number.isInteger(q) || q < 0 || q > 3) throw failure(400, 'الجودة غير صالحة.')
      if (!Number.isInteger(fps) || (fps !== 0 && (fps < 4 || fps > 30))) throw failure(400, 'معدل الإطارات غير صالح.')
      active.quality = q
      active.fps = fps
      sendHelper({ control: 'quality', quality: q, fps })
      audit?.emit('session-updated', sessionSummary(active))
      return { ok: true, quality: q, fps }
    }

    if (op === 'privacy') {
      if (live.trusted !== true) throw failure(403, 'وضع الخصوصية متاح للأجهزة الموثوقة بس.')
      if (active.viewOnly) throw failure(403, 'الجلسة في وضع العرض فقط.')
      const enabled = message.enabled === true
      sendHelper({ control: 'privacy', enabled })
      audit?.log('session', 'info', enabled ? 'تم طلب إخفاء شاشة اللابتوب (وضع الخصوصية).' : 'تم طلب إيقاف وضع الخصوصية.', {
        sessionId: active.id, deviceId: live.id,
      })
      return { ok: true, privacyActive: active.privacyActive }
    }

    if (op === 'lockOnEnd') {
      if (live.trusted !== true) throw failure(403, 'قفل اللابتوب متاح للأجهزة الموثوقة بس.')
      if (active.viewOnly) throw failure(403, 'الجلسة في وضع العرض فقط.')
      const enabled = message.enabled === true
      if (systemService) {
        const session = active
        const result = await withViewerOperation(session, { write: true }, (signal) =>
          runConsoleOperation('lock-on-end', { args: [enabled ? '1' : '0'] }, signal))
        if (result.code !== 0) throw failure(409, 'تعذّر ضبط قفل اللابتوب عند إنهاء الجلسة.')
        session.lockOnEnd = enabled
        audit?.emit('session-updated', sessionSummary(session))
        return { ok: true, lockOnEnd: enabled }
      }
      active.lockOnEnd = enabled
      sendHelper({ control: 'lock-on-end', enabled })
      audit?.emit('session-updated', sessionSummary(active))
      return { ok: true, lockOnEnd: active.lockOnEnd }
    }

    if (op === 'lockNow') {
      if (live.trusted !== true) throw failure(403, 'قفل اللابتوب متاح للأجهزة الموثوقة بس.')
      if (active.viewOnly) throw failure(403, 'الجلسة في وضع العرض فقط.')
      const session = active
      if (systemService) {
        const result = await withViewerOperation(session, { write: true }, (signal) => runConsoleOperation('lock', {}, signal))
        if (result.code !== 0) throw failure(409, 'تعذّر قفل شاشة اللابتوب الآن.')
      } else sendHelper({ control: 'lock-now' })
      audit?.log('session', 'info', `تم قفل شاشة اللابتوب عن بُعد (${live.deviceName})`, { sessionId: session.id, deviceId: live.id })
      return { ok: true }
    }

    if (op === 'sas') {
      if (live.trusted !== true) throw failure(403, 'Ctrl+Alt+Del متاح للأجهزة الموثوقة بس.')
      if (active.viewOnly) throw failure(403, 'الجلسة في وضع العرض فقط.')
      sendHelper({ control: 'sas' })
      return { ok: true }
    }

    if (op === 'chat') {
      const text = typeof message.text === 'string' ? message.text.trim() : ''
      if (!text || text.length > 500) throw failure(400, 'نص الرسالة غير صالح.')
      sendHelper({ control: 'chat', text })
      return { ok: true }
    }

    if (powerActions[op]) {
      const { flag, label } = powerActions[op]
      if (live.trusted !== true) throw failure(403, `${label} متاح للأجهزة الموثوقة بس.`)
      if (active.viewOnly) throw failure(403, 'الجلسة في وضع العرض فقط.')
      if (message.confirm !== true) throw failure(400, `لازم تأكيد ${label}.`)
      audit?.log('security', 'warn', `طلب ${label} عن بُعد (${live.deviceName})`, {
        sessionId: active.id, deviceId: live.id,
      })
      if (testMode) return { ok: true, simulated: true, action: op, delaySeconds: powerDelaySeconds }
      const shutdownExe = path.join(process.env.WINDIR ?? 'C:\\Windows', 'System32', 'shutdown.exe')
      await execute(shutdownExe, [flag, '/t', String(powerDelaySeconds), '/c', `Private Remote Control remote ${op}`],
        { windowsHide: true, timeout: 4000 })
      return { ok: true, delaySeconds: powerDelaySeconds }
    }

    throw failure(400, 'أمر التحكم غير معروف.')
  }

  // A mic session that was killed mid-way leaves VB-CABLE as the default microphone: put the
  // laptop microphone back at start.
  const micRecovery = new AbortController()
  let recoveringMic = false
  function restoreMicrophone() {
    if (!binary) return
    if (!systemService) {
      try { spawn(binary, [...args, 'mic-restore'], { windowsHide: true, stdio: 'ignore' }).on('error', () => {}) } catch {}
      return
    }
    const { signal } = micRecovery
    if (!recoveringMic) {
      recoveringMic = true
      void (async () => {
        while (!signal.aborted) {
          const result = await runConsoleOperation('mic-restore', {}, signal)
          if (result.code === 0) return
          // A service can start before the owner logs in. Retry after the console is available.
          await delay(5000, undefined, { signal, ref: false }).catch(() => {})
        }
      })().finally(() => { recoveringMic = false })
    }
    return () => micRecovery.abort()
  }

  return {
    available,
    hasWork: () => Boolean(active || startingSession || approvals.size),
    authorize,
    pair,
    screens,
    stream,
    resumeStream,
    pingStream,
    endClientStream,
    audioStream,
    micStream,
    restoreMicrophone,
    screenshot,
    input,
    control,
    clipboardGet,
    clipboardSet,
    listSessions,
    getSessionHistory,
    isDeviceViewOnly,
    runConsoleOperation,
    endSession,
    setViewOnly,
    decideApproval,
    terminateByDevice,
    ensureFallbackIndicator,
  }
}
