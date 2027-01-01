import fs from 'node:fs'
import fsp from 'node:fs/promises'
import path from 'node:path'
import { randomBytes } from 'node:crypto'
import { failure } from '../files.mjs'
import { DEFAULT_WAIT_MS, makeLongPoll } from '../long-poll.mjs'

// Laptop Health (a separate, unelevated service) and this server meet in a bridge folder:
// it drops alerts into alerts\, and the phone's commands are written for it into commands\.
// See docs/briefs/HEALTH-ALERTS-CONTRACT.md for the file formats both sides enforce.

/** Both sides enforce this list; Laptop Health ignores anything else. */
export const HEALTH_COMMANDS = Object.freeze(['status', 'stopcharge', 'restorecharge', 'shutdown', 'cancel', 'lock'])

const ID_PATTERN = /^\d{13}-[0-9a-f]{6}$/
const ALERT_FILE_PATTERN = /^(\d{13}-[0-9a-f]{6})\.json$/
const ID_TIME_DIGITS = 13
// Sorts before every real id, so a phone that saw an empty folder still gets the first alert written after it.
const EMPTY_CURSOR = '0'.repeat(ID_TIME_DIGITS) + '-000000'
const MAX_ALERT_BYTES = 16 * 1024
const MAX_ALERTS_PER_REPLY = 20
// Battery and heat news older than this is no longer actionable, so a phone back from a long sleep is not flooded.
const RECENT_MS = 30 * 60_000
// Both programs read the same clock; an id further ahead is a bug that would pin the cursor and hide later alerts.
const MAX_FUTURE_MS = 60_000
// fs.watch misses events on some volumes and stops when the folder is recreated; a cheap listing covers that.
const POLL_FALLBACK_MS = 2_000
const MAX_TITLE_LENGTH = 120
const MAX_MESSAGE_LENGTH = 2_000
const MAX_ACTIONS = 4
const MAX_LABEL_LENGTH = 40
const MIN_PRIORITY = 1
const MAX_PRIORITY = 5
// Control characters, and bidi overrides that could make a title read differently from what it says.
const UNSAFE_TEXT = /[\p{Cc}\u202a-\u202e\u2066-\u2069]/u
const COMMAND_BODY_KEYS = ['command']
// A person tapping notification buttons stays far below this; a looping client does not.
const COMMANDS_PER_WINDOW = 10
const COMMAND_WINDOW_MS = 60_000
// Remember which broken files were already reported without letting a flood of them grow memory.
const MAX_REPORTED_FILES = 500
const MS_PER_SECOND = 1_000

const DISABLED = Object.freeze({ enabled: false })
// The decoder accepts the UTF-8 BOM emitted by Windows PowerShell and rejects corrupt bytes.
const UTF8 = new TextDecoder('utf-8', { fatal: true })

/** The folder Laptop Health's installer creates. Other platforms have no Laptop Health, so the feature stays off. */
export function defaultHealthBridge(platform = process.platform) {
  if (platform !== 'win32') return null
  return path.join(process.env.ProgramData || 'C:\\ProgramData', 'Laptop Health', 'bridge')
}

class InvalidAlert extends Error {}

function check(condition, reason) {
  if (!condition) throw new InvalidAlert(reason)
}

const isPlainObject = (value) => value !== null && typeof value === 'object' && !Array.isArray(value)
const idTime = (id) => Number(id.slice(0, ID_TIME_DIGITS))

function isText(value, maxLength, { allowEmpty = false } = {}) {
  return typeof value === 'string' && value.length <= maxLength && (allowEmpty || value.trim() !== '') && !UNSAFE_TEXT.test(value)
}

function parseTags(tags) {
  const list = tags ?? []
  check(Array.isArray(list) && list.every((tag) => typeof tag === 'string' && !UNSAFE_TEXT.test(tag)), 'tags')
  return list
}

function parseActions(actions) {
  const list = actions ?? []
  check(Array.isArray(list) && list.length <= MAX_ACTIONS, 'actions')
  return list.map((action) => {
    check(isPlainObject(action) && isText(action.label, MAX_LABEL_LENGTH), 'action label')
    check(HEALTH_COMMANDS.includes(action.command), 'action command')
    return { label: action.label, command: action.command }
  })
}

/**
 * Builds the alert the phone receives from untrusted file content; only known, checked fields pass.
 * Returns null when a valid alert is older than the 30-minute delivery window.
 */
function parseAlert(raw, id, nowMs) {
  check(isPlainObject(raw) && raw.id === id, 'id')
  check(Number.isSafeInteger(raw.time) && raw.time > 0 && raw.time * MS_PER_SECOND <= nowMs, 'time')
  check(isText(raw.title, MAX_TITLE_LENGTH), 'title')
  // PowerShell here-strings carry Windows line ends; the phone only needs \n.
  const flatMessage = typeof raw.message === 'string' ? raw.message.replace(/[\r\n\t]/g, ' ') : null
  check(isText(flatMessage, MAX_MESSAGE_LENGTH, { allowEmpty: true }), 'message')
  const message = raw.message.replaceAll('\r\n', '\n')
  check(!message.includes('\r'), 'message')
  check(Number.isInteger(raw.priority) && raw.priority >= MIN_PRIORITY && raw.priority <= MAX_PRIORITY, 'priority')
  const tags = parseTags(raw.tags)
  const actions = parseActions(raw.actions)
  // A valid alert that aged past the delivery window is dropped quietly, not reported as broken.
  if (raw.time * MS_PER_SECOND < nowMs - RECENT_MS) return null
  return { id, time: raw.time, title: raw.title, message, priority: raw.priority, tags, actions }
}

/** Verifies both the bridge root and its child folder are real directories, never symlinks or NTFS junctions. */
async function isBridgeSubdirectory(root, childName) {
  if (!root) return false
  try {
    const child = path.join(root, childName)
    const [rootStat, childStat] = await Promise.all([fsp.lstat(root), fsp.lstat(child)])
    if (!rootStat.isDirectory() || rootStat.isSymbolicLink()) return false
    if (!childStat.isDirectory() || childStat.isSymbolicLink()) return false
    const [realRoot, realChild] = await Promise.all([fsp.realpath(root), fsp.realpath(child)])
    return path.relative(realRoot, realChild) === childName
  } catch {
    return false
  }
}

/**
 * Reads a small regular file that the unelevated Laptop Health account may have planted. Links are refused,
 * and the opened handle must be the very file that was checked, so this server never reads past the folder.
 */
async function readBoundedRegularFile(directory, filename, limit) {
  const file = path.join(directory, filename)
  const before = await fsp.lstat(file, { bigint: true })
  check(before.isFile() && !before.isSymbolicLink() && before.nlink === 1n, 'not a plain file')
  check(before.size <= limit, 'too large')
  const handle = await fsp.open(file, 'r')
  try {
    const [opened, realDir, realFile] = await Promise.all([
      handle.stat({ bigint: true }),
      fsp.realpath(directory),
      fsp.realpath(file),
    ])
    check(path.relative(realDir, realFile) === filename, 'escaped folder')
    check(opened.isFile() && opened.nlink === 1n && opened.ino === before.ino &&
      opened.dev === before.dev && opened.size === before.size, 'changed while reading')
    const size = Number(opened.size)
    const buffer = Buffer.alloc(size)
    const { bytesRead } = await handle.read(buffer, 0, size, 0)
    check(bytesRead === size, 'changed while reading')
    return buffer
  } finally {
    await handle.close()
  }
}

function parseJson(bytes) {
  try { return JSON.parse(UTF8.decode(bytes)) } catch { throw new InvalidAlert('not UTF-8 JSON') }
}

function newId(nowMs) {
  return String(nowMs).padStart(ID_TIME_DIGITS, '0') + '-' + randomBytes(3).toString('hex')
}

function parseCommand(body) {
  const keys = isPlainObject(body) ? Object.keys(body) : []
  if (keys.length !== COMMAND_BODY_KEYS.length || keys[0] !== COMMAND_BODY_KEYS[0] || !HEALTH_COMMANDS.includes(body.command)) {
    throw failure(400, 'هذا الأمر غير مسموح به.')
  }
  return body.command
}

/** At most COMMANDS_PER_WINDOW accepted commands per device in any COMMAND_WINDOW_MS. */
function makeRateLimit(now) {
  const recent = new Map()
  return function take(deviceId) {
    const since = now() - COMMAND_WINDOW_MS
    const times = (recent.get(deviceId) ?? []).filter((time) => time > since)
    if (times.length >= COMMANDS_PER_WINDOW) {
      recent.set(deviceId, times)
      throw failure(429, 'أُرسلت أوامر كثيرة خلال دقيقة. انتظر قليلًا ثم أعد المحاولة.')
    }
    times.push(now())
    recent.set(deviceId, times)
  }
}

/** Writes `<id>.tmp` as a new file, then renames it to `<id>.json`, so a reader never sees half a command. */
async function writeAtomically(directory, id, data) {
  const temporary = path.join(directory, id + '.tmp')
  let created = false
  try {
    await fsp.writeFile(temporary, JSON.stringify(data), { encoding: 'utf8', flag: 'wx' })
    created = true
    await fsp.rename(temporary, path.join(directory, id + '.json'))
  } catch {
    if (created) await fsp.rm(temporary, { force: true }).catch(() => {})
    throw failure(500, 'تعذّر تسليم الأمر إلى برنامج صحة الحاسوب.')
  }
}

export function makeHealthAlerts({ audit, bridge, now = Date.now }) {
  const root = typeof bridge === 'string' && path.isAbsolute(bridge) ? bridge : null
  const alertsDirectory = root && path.join(root, 'alerts')
  const commandsDirectory = root && path.join(root, 'commands')
  const polls = makeLongPoll()
  const takeCommandSlot = makeRateLimit(now)
  const reported = new Set()
  const watcher = makeFolderWatcher()

  const enabled = () => isBridgeSubdirectory(root, 'alerts')
  const commandsEnabled = () => isBridgeSubdirectory(root, 'commands')

  function reportOnce(file, reason) {
    if (reported.has(file)) return
    if (reported.size >= MAX_REPORTED_FILES) reported.clear()
    reported.add(file)
    audit.log('system', 'warn', 'تم تجاهل ملف تنبيه غير صالح من برنامج صحة الحاسوب.', { file, reason })
  }

  /** Alert ids in the folder, oldest first. Temp files are ignored; malformed or future filenames log once. */
  async function listIds() {
    let names
    try { names = await fsp.readdir(alertsDirectory) } catch { return [] }
    const latest = now() + MAX_FUTURE_MS
    const ids = []
    for (const name of names) {
      if (name.endsWith('.tmp')) continue
      const id = ALERT_FILE_PATTERN.exec(name)?.[1]
      if (!id) {
        reportOnce(name, 'filename')
        continue
      }
      if (idTime(id) > latest) {
        reportOnce(name, 'future id')
        continue
      }
      ids.push(id)
    }
    return ids.sort()
  }

  const newestId = async () => (await listIds()).at(-1) ?? EMPTY_CURSOR

  async function readAlert(id) {
    const filename = id + '.json'
    try {
      const text = await readBoundedRegularFile(alertsDirectory, filename, MAX_ALERT_BYTES)
      return parseAlert(parseJson(text), id, now())
    } catch (error) {
      // A file Laptop Health removed between listing and reading is not a fault.
      if (error.code !== 'ENOENT') reportOnce(filename, error instanceof InvalidAlert ? error.message : 'unreadable')
      return null
    }
  }

  /** Valid recent alerts after `after`, oldest first, and the cursor that follows the last one looked at. */
  async function collect(after) {
    const oldest = now() - RECENT_MS
    const alerts = []
    let cursor = after
    for (const id of (await listIds()).filter((candidate) => candidate > after)) {
      if (alerts.length === MAX_ALERTS_PER_REPLY) break
      cursor = id
      if (idTime(id) < oldest) continue
      const alert = await readAlert(id)
      if (alert) alerts.push(alert)
    }
    return { enabled: true, cursor, alerts }
  }

  /**
   * Starts fs.watch plus the polling fallback while at least one phone waits, and wakes every waiter when a
   * newer alert id appears. `retain` resolves once the watcher knows the newest id, so nothing slips between.
   */
  function makeFolderWatcher() {
    let users = 0
    let newest = null
    let ready = null
    let timer = null
    let watch = null
    let inflight = null
    let dirty = false
    // A listing started before the last stop must not set the baseline of the next start.
    let generation = 0

    function refresh() {
      if (inflight) {
        dirty = true
        return inflight
      }
      const run = generation
      const listing = (async () => {
        const current = await newestId()
        if (run !== generation) return
        if (newest !== null && current !== newest) polls.wakeAll()
        newest = current
      })().finally(() => {
        if (inflight === listing) inflight = null
        if (dirty && run === generation) {
          dirty = false
          void refresh()
        }
      })
      inflight = listing
      return listing
    }

    function start() {
      timer = setInterval(() => void refresh(), POLL_FALLBACK_MS)
      timer.unref()
      try {
        watch = fs.watch(alertsDirectory, { persistent: false }, () => void refresh())
        watch.on('error', closeWatch)
      } catch {
        watch = null
      }
      ready = refresh()
    }

    function closeWatch() {
      watch?.close()
      watch = null
    }

    function stop() {
      generation++
      clearInterval(timer)
      timer = null
      closeWatch()
      newest = null
      ready = null
      inflight = null
      dirty = false
    }

    return {
      retain() {
        if (users++ === 0) start()
        return ready
      },
      release() {
        if (users > 0 && --users === 0) stop()
      },
      close() {
        users = 0
        stop()
      },
    }
  }

  async function waitForNewer(deviceId, response, ms, cursor) {
    const waiting = polls.wait(deviceId, response, ms)
    // A newer request may replace this one before it is awaited below; keep that from counting as unhandled.
    waiting.catch(() => {})
    try {
      await watcher.retain()
      // An alert written before the watcher took its first look would otherwise wait for the full hold.
      if ((await newestId()) > cursor) polls.wake(deviceId)
      await waiting
    } finally {
      watcher.release()
    }
  }

  /** Long poll: without `after`, only the current cursor, so a fresh phone does not replay old alerts. */
  async function read(deviceId, after, response, ms = DEFAULT_WAIT_MS) {
    if (!await enabled()) return DISABLED
    if (!after) return { enabled: true, cursor: await newestId(), alerts: [] }
    if (!ID_PATTERN.test(after)) throw failure(400, 'مؤشر التنبيهات غير صالح.')
    let reply = await collect(after)
    if (!reply.alerts.length && reply.cursor === after && !response.destroyed) {
      await waitForNewer(deviceId, response, ms, after)
      if (response.destroyed) return null
      reply = await enabled() ? await collect(after) : DISABLED
    }
    return response.destroyed ? null : reply
  }

  /** Hands a whitelisted command to Laptop Health; `authorize` re-checks the device right before writing. */
  async function command(body, device, authorize = async () => {}) {
    const name = parseCommand(body)
    if (!await commandsEnabled()) return DISABLED
    await authorize()
    takeCommandSlot(device.id)
    const nowMs = now()
    const id = newId(nowMs)
    await writeAtomically(commandsDirectory, id, {
      id, command: name, time: Math.floor(nowMs / MS_PER_SECOND), device: device.deviceName ?? '',
    })
    audit.log('security', 'info', 'أُرسل أمر إلى برنامج صحة الحاسوب من الهاتف.', {
      action: 'health-command', deviceId: device.id, deviceName: device.deviceName, command: name,
    })
    return { ok: true }
  }

  function invalidate(deviceId) {
    polls.wake(deviceId)
  }

  function close() {
    watcher.close()
    polls.wakeAll()
  }

  return { read, command, invalidate, close }
}
