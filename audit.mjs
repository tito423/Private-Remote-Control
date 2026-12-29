import fs from 'node:fs/promises'
import { appendFileSync, renameSync, statSync } from 'node:fs'
import path from 'node:path'
import { EventEmitter } from 'node:events'
import { execFile } from 'node:child_process'
import { promisify } from 'node:util'

const execute = promisify(execFile)

const SENSITIVE_KEYS = new Set([
  'code', 'token', 'key', 'secret', 'password', 'pass', 'authorization',
  'tailscale-user-login', 'x-desktop-key', 'x-auth-signature', 'x-admin-secret',
  'privatekey', 'privatekeypem', 'refreshtoken', 'clientsecret', 'digest', 'salt',
])

const SECRET_PATTERNS = [
  /-----BEGIN [A-Z ]*PRIVATE KEY-----[\s\S]*?-----END [A-Z ]*PRIVATE KEY-----/g,
  /\b[A-Za-z0-9_-]{43}\b/g,
]

function scrubValue(key, value) {
  if (typeof key === 'string' && SENSITIVE_KEYS.has(key.toLowerCase())) return '[REDACTED]'
  if (value === null || value === undefined) return value
  if (typeof value === 'string') {
    let text = value.slice(0, 240)
    for (const pattern of SECRET_PATTERNS) text = text.replace(pattern, '[REDACTED]')
    return text
  }
  if (typeof value === 'number' || typeof value === 'boolean') return value
  if (Array.isArray(value)) return value.slice(0, 12).map((item) => scrubValue('', item))
  if (typeof value === 'object') {
    const out = {}
    for (const [k, v] of Object.entries(value).slice(0, 16)) {
      out[k] = scrubValue(k, v)
    }
    return out
  }
  return String(value).slice(0, 120)
}

let ownerSid

const systemSid = 'S-1-5-18'
const administratorsSid = 'S-1-5-32-544'
export const validOwnerSid = (sid) => typeof sid === 'string' && /^S-1-5-21(?:-\d{1,10}){4}$/.test(sid)

// The native host validates the protected parent ACLs before launching Node. Reset
// first to discard stale explicit ACEs; the inherited intermediate ACL is already safe.
export function createServiceAclProtector({ run = execute, wait = (ms) => new Promise((r) => setTimeout(r, ms)),
  system32 = path.join(process.env.WINDIR ?? 'C:\\Windows', 'System32') } = {}) {
  let pending = Promise.resolve()
  return (target, { ownerSid, directory, ownerRead = false }) => {
    const apply = async () => {
      if (ownerSid !== undefined && !validOwnerSid(ownerSid)) throw new Error('Invalid service owner SID.')
      const inheritance = directory ? '(OI)(CI)' : ''
      const grant = [`*${systemSid}:${inheritance}(F)`, `*${administratorsSid}:${inheritance}(F)`]
      if (ownerSid && ownerRead) grant.push(`*${ownerSid}:${inheritance}(RX)`)
      for (const args of [[target, '/reset'], [target, '/inheritance:r', '/grant:r', ...grant]]) {
        for (let attempt = 0; ; attempt++) {
          try {
            await run(path.join(system32, 'icacls.exe'), args, { windowsHide: true, timeout: 30000 })
            break
          } catch (error) {
            if (attempt === 2 || !(error.killed || error.signal || ['EBUSY', 'ETIMEDOUT'].includes(error.code))) {
              throw new Error('Could not protect Windows service state.')
            }
            await wait(250 * (attempt + 1))
          }
        }
      }
    }
    const result = pending.then(apply)
    pending = result.catch(() => {})
    return result
  }
}

let usingServiceInheritance = false
export function useServiceInheritance() { usingServiceInheritance = true }

// Antivirus and backup programs hold a file for a moment after it changes.
const HELD_FILE = new Set(['EPERM', 'EACCES', 'EBUSY'])
const HELD_FILE_WAITS_MS = [20, 50, 100, 200, 400]

/** Runs a file operation again while another program briefly holds the file. */
export async function whileHeld(operation, waits = HELD_FILE_WAITS_MS) {
  for (const wait of waits) {
    try { return await operation() }
    catch (error) { if (!HELD_FILE.has(error.code)) throw error }
    await new Promise((resolve) => setTimeout(resolve, wait))
  }
  return operation()
}

const SERVICE_LOG_MAX_BYTES = 5 * 1024 * 1024

/** The Windows service has no console, so its messages go to a daily file next to the service log. */
export function logConsoleToFile(directory, target = console) {
  for (const level of ['log', 'warn', 'error']) {
    target[level] = (...parts) => {
      const now = new Date().toISOString()
      const file = path.join(directory, 'server-node-' + now.slice(0, 10) + '.log')
      try {
        if ((statSync(file, { throwIfNoEntry: false })?.size ?? 0) >= SERVICE_LOG_MAX_BYTES) renameSync(file, file + '.previous')
        appendFileSync(file, now + ' ' + level + ' ' + parts.map((part) => scrubValue('', part)).join(' ') + '\n')
      } catch { /* A full disk or a held log must never stop remote control. */ }
    }
  }
}

export async function protectPath(targetPath, { strict = false } = {}) {
  if (usingServiceInheritance) return
  try {
    const stat = await fs.stat(targetPath)
    if (process.platform !== 'win32') {
      await fs.chmod(targetPath, stat.isDirectory() ? 0o700 : 0o600)
      return
    }
    const system32 = path.join(process.env.WINDIR ?? 'C:\\Windows', 'System32')
    ownerSid ??= execute(path.join(system32, 'whoami.exe'), ['/user', '/fo', 'csv', '/nh'], {
      windowsHide: true, timeout: 4000,
    }).then(({ stdout }) => {
      const sid = stdout.match(/\bS-1-(?:\d+-)+\d+\b/)?.[0]
      if (!sid) throw new Error('Could not identify the effective Windows account.')
      return sid
    })
    const perm = stat.isDirectory() ? '(OI)(CI)(F)' : '(F)'
    await execute(path.join(system32, 'icacls.exe'), [
      targetPath, '/inheritance:r', '/grant:r', '*S-1-5-18:' + perm, '*' + await ownerSid + ':' + perm,
    ], { windowsHide: true, timeout: 4000 })
  } catch (error) {
    if (strict) throw error
  }
}

export function makeAudit({ maxLogs = 500, maxHistory = 100 } = {}) {
  const bus = new EventEmitter()
  bus.setMaxListeners(64)
  const logs = []
  let seq = 0
  const activeTransfers = new Map()
  const transferHistory = []

  function log(category, severity, message, meta = {}) {
    const entry = {
      id: ++seq,
      ts: Date.now(),
      category: ['security', 'session', 'transfer', 'tailscale', 'system'].includes(category) ? category : 'system',
      severity: ['info', 'warn', 'error'].includes(severity) ? severity : 'info',
      message: scrubValue('message', String(message ?? '')),
      meta: scrubValue('meta', meta ?? {}),
    }
    logs.push(entry)
    if (logs.length > maxLogs) logs.shift()
    bus.emit('event', { type: 'log-entry', data: entry })
    return entry
  }

  function emit(type, data) {
    bus.emit('event', { type, data })
  }

  function startTransfer({ id, direction, name, root, totalBytes = 0, deviceName = '' }) {
    const item = {
      id,
      direction, // 'upload' | 'download' | 'transcode'
      name: String(name ?? '').slice(0, 200),
      root: String(root ?? ''),
      totalBytes: Number(totalBytes) || 0,
      transferredBytes: 0,
      startedAt: Date.now(),
      updatedAt: Date.now(),
      status: 'active',
      speedBps: 0,
      deviceName: String(deviceName ?? '').slice(0, 80),
    }
    activeTransfers.set(id, item)
    emit('transfer-updated', transfersSnapshot())
    return item
  }

  function updateTransfer(id, transferredBytes) {
    const item = activeTransfers.get(id)
    if (!item) return
    const now = Date.now()
    const elapsedSec = Math.max(0.05, (now - item.startedAt) / 1000)
    item.transferredBytes = Number(transferredBytes) || item.transferredBytes
    item.speedBps = Math.round(item.transferredBytes / elapsedSec)
    item.updatedAt = now
    emit('transfer-updated', transfersSnapshot())
  }

  function finishTransfer(id, status = 'completed') {
    const item = activeTransfers.get(id)
    if (!item) return
    activeTransfers.delete(id)
    const finished = {
      ...item,
      status,
      finishedAt: Date.now(),
    }
    transferHistory.unshift(finished)
    if (transferHistory.length > maxHistory) transferHistory.pop()
    emit('transfer-updated', transfersSnapshot())
  }

  function transfersSnapshot() {
    return {
      active: [...activeTransfers.values()],
      history: transferHistory.slice(0, 50),
    }
  }

  function listLogs({ category = '', severity = '', limit = 200 } = {}) {
    const max = Math.min(maxLogs, Math.max(1, Number(limit) || 200))
    const filtered = logs.filter((entry) =>
      (!category || entry.category === category)
      && (!severity || entry.severity === severity))
    return filtered.slice(-max).reverse()
  }

  return {
    log,
    emit,
    bus,
    listLogs,
    startTransfer,
    updateTransfer,
    finishTransfer,
    transfersSnapshot,
  }
}
