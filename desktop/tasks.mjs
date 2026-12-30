import { setTimeout as delay } from 'node:timers/promises'
import { failure } from '../files.mjs'

// Use the same limit in HTTP and the native helper protocol.
export const taskBodyLimit = 4 * 1024
export const taskOutputLimit = 8 * 1024 * 1024
export const taskStartTimeoutMs = 120_000 // Leave time to answer the UAC prompt.

const errors = {
  invalid: [400, 'الطلب غير صالح. / Invalid request.'],
  'body-limit': [400, 'حجم الطلب أكبر من ٤ كيلوبايت. / Request exceeds 4 KiB.'],
  forbidden: [403, 'متاح للأجهزة الموثوقة بصلاحية التحكم فقط. / A trusted device with control access is required.'],
  protected: [403, 'إنهاؤها يوقف ويندوز. استخدم إعادة التشغيل. / Ending this process would crash Windows. Use Restart.'],
  'safety-protected': [403, 'إيقافها يمنع استعادة الاتصال عن بُعد. / Stopping this would prevent remote connection recovery.'],
  'accept-risk': [400, 'قد ينقطع الاتصال. سيحاول اللابتوب استعادته بعد دقيقتين. / The connection may drop. The laptop will try to restore it in two minutes.'],
  'cannot-stop': [403, 'ويندوز لا يسمح بإيقاف هذه الخدمة. / Windows reports that this service cannot accept stop requests.'],
  'rollback-unavailable': [409, 'تعذّر تجهيز استعادة الاتصال، ولم تبدأ العملية. / Connection recovery could not be prepared. The action was not started.'],
  denied: [403, 'ويندوز رفض الصلاحية. / Windows denied access.'],
  'not-found': [404, 'العنصر غير موجود. / The target was not found.'],
  'name-mismatch': [409, 'اسم العملية اتغيّر. حدّث القائمة. / Process name changed. Refresh the list.'],
  'no-session': [409, 'مفيش حد مسجّل دخول على اللابتوب. / Nobody is signed in on the laptop.'],
  cancelled: [409, 'تم إلغاء التشغيل. / The launch was cancelled.'],
  unavailable: [409, 'تعذّر تنفيذ الطلب في ويندوز. / Windows could not complete the request.'],
}

export function taskError(category) {
  const [status, message] = errors[category] ?? errors.unavailable
  return failure(status, message, { category: Object.hasOwn(errors, category) ? category : 'unavailable' })
}

export const isTaskPath = (pathname) => pathname === '/api/desktop/theme' || pathname.startsWith('/api/desktop/tasks/')
export const ownerTaskCommands = new Set(['task-start', 'task-windows', 'task-window-list', 'task-window-set', 'task-apps',
  'task-startup-get', 'task-startup-set', 'theme-get', 'theme-set'])

const priorities = ['idle', 'below', 'normal', 'above', 'high']
const serviceActions = ['start', 'stop', 'restart']
export const windowActions = ['focus', 'minimize', 'maximize', 'restore', 'close']
const singleLine = (value, limit) => typeof value === 'string' && value.length <= limit && !/[\x00\r\n\u2028\u2029]/u.test(value)
const risk = ({ acceptRisk }) => acceptRisk === true ? { acceptRisk: true } : {}

function processTarget(body) {
  const { pid, name } = body
  if (!Number.isInteger(pid) || pid < 0 || pid > 0x7fffffff || !singleLine(name, 260) ||
      !name.trim() || body.confirm !== true) throw taskError('invalid')
  return { pid, name, confirm: true, ...risk(body) }
}

const writes = {
  kill(body) {
    if (typeof body.tree !== 'boolean') throw taskError('invalid')
    return { ...processTarget(body), tree: body.tree }
  },
  priority(body) {
    if (!priorities.includes(body.priority)) throw taskError('invalid')
    return { ...processTarget(body), priority: body.priority }
  },
  start({ command, arguments: args, admin }) {
    if (!singleLine(command, 1024) || !command.trim() || !singleLine(args, 2048) ||
        typeof admin !== 'boolean') throw taskError('invalid')
    return { command, arguments: args, admin }
  },
  startup({ id, enabled }) {
    if (!singleLine(id, taskBodyLimit) || !id.trim() || typeof enabled !== 'boolean') throw taskError('invalid')
    return { id, enabled }
  },
  services({ name, action, confirm, acceptRisk }) {
    if (!singleLine(name, 256) || !name.trim() || !serviceActions.includes(action) ||
        confirm !== true) throw taskError('invalid')
    return { name, action, confirm, ...risk({ acceptRisk }) }
  },
  window({ id, action }) {
    if (typeof id !== 'string' || !/^[1-9][0-9]{0,18}$/.test(id) || !windowActions.includes(action)) throw taskError('invalid')
    return { id, action }
  },
  rollback({ rollbackId, action }) {
    if (typeof rollbackId !== 'string' || !/^[0-9a-f]{32}$/.test(rollbackId) ||
        !['keep', 'now'].includes(action)) throw taskError('invalid')
    return { rollbackId, action }
  },
}

// First sample is taken over half a second. Later refreshes reuse the preceding machine sample.
const sampleIntervalMs = 500
const maxSampleAgeMs = 10_000

export function makeTasks(run, testMode) {
  let previous
  let pendingSample

  async function sampleProcesses() {
    const current = await run('task-processes')
    const before = previous && current.time > previous.time && current.time - previous.time <= maxSampleAgeMs ?
      previous : current
    const after = before === current ? await delay(sampleIntervalMs).then(() => run('task-processes')) : current
    previous = after
    return { before, after }
  }

  async function processes() {
    if (!pendingSample) pendingSample = sampleProcesses().finally(() => { pendingSample = undefined })
    const [sample, windows] = await Promise.all([pendingSample, run('task-windows').catch((error) => {
      if (error.details?.category === 'no-session') return {}
      throw error
    })])
    const { before, after } = sample
    const prior = new Map(before.processes.map((row) => [row.pid, row]))
    const elapsed = (after.time - before.time) * 10_000 * after.cpuCount
    const percent = (part, total) => total > 0 ? Math.round(Math.max(0, Math.min(100, 100 * part / total)) * 10) / 10 : 0
    return {
      time: after.time, cpuCount: after.cpuCount,
      totals: {
        cpuPercent: percent(after.totalTicks - before.totalTicks - (after.idleTicks - before.idleTicks),
          after.totalTicks - before.totalTicks),
        memoryUsedBytes: after.memoryUsedBytes, memoryTotalBytes: after.memoryTotalBytes,
      },
      processes: after.processes.map(({ ticks, started, ...row }) => {
        const old = prior.get(row.pid)
        const window = windows[row.pid]
        return {
          ...row, title: window?.title ?? '', kind: window ? 'app' : row.kind,
          responding: window?.responding ?? true,
          cpuPercent: old?.started === started && started !== '0' ? percent(ticks - old.ticks, elapsed) : 0,
        }
      }),
    }
  }

  const reads = {
    processes,
    apps: () => run('task-apps'),
    performance: () => run('task-performance'),
    startup: () => run('task-startup-get'),
    services: () => run('task-services-get'),
    rollback: () => run('task-rollback-get'),
    window: () => run('task-window-list'),
  }

  const fixture = testMode ? makeTaskFixture() : null
  return {
    read(action) {
      if (!Object.hasOwn(reads, action)) throw taskError('not-found')
      return fixture ? fixture.read(action) : reads[action]()
    },
    write(action, body, deviceName) {
      if (!Object.hasOwn(writes, action)) throw taskError('not-found')
      const input = writes[action](body)
      const command = Object.hasOwn(reads, action) ? action + '-set' : action
      return fixture ? fixture.write(action, input) : run('task-' + command, input, deviceName)
    },
  }
}

function makeTaskFixture() {
  const processRow = (pid, parentPid, name, extra) => ({
    pid, parentPid, name, title: '', path: '', kind: 'background',
    cpuPercent: 0, memoryBytes: 1024, sessionId: 1, user: 'Test owner',
    elevated: false, responding: true, guard: 'none', self: false, ...extra,
  })
  let processes = [
    processRow(1234, 900, 'chrome.exe', { title: 'Test window', kind: 'app', cpuPercent: 3.2 }),
    processRow(1235, 1234, 'chrome.exe'),
    processRow(4, 0, 'System', { kind: 'windows', sessionId: 0, guard: 'critical' }),
    processRow(900, 0, 'node.exe', { self: true, guard: 'connection' }),
    processRow(901, 4, 'svchost.exe', { kind: 'windows', sessionId: 0, guard: 'connection' }),
    processRow(902, 4, 'tailscaled.exe', { kind: 'background', guard: 'connection' }),
  ]
  const items = [{ id: 'fixture-notepad', name: 'Notepad', command: 'notepad.exe', location: 'HKCU Run', enabled: true }]
  const windows = [
    { id: '1001', title: 'Windows PowerShell', process: 'powershell', state: 'normal', foreground: true },
    { id: '1002', title: 'Notepad', process: 'notepad', state: 'minimized', foreground: false },
  ]
  const services = [
    ['Tailscale', 'Tailscale', 'connection', 'auto'],
    ['PrivateRemoteControlServer', 'Private Remote Control', 'connection', 'auto'],
    ['FixtureDependency', 'Fixture Dependency', 'connection', 'manual'],
    ['FixtureShared', 'Fixture Shared Host', 'connection', 'manual'],
    ['Schedule', 'Task Scheduler', 'critical', 'auto'],
    ['FixtureScheduleDependency', 'Task Scheduler Dependency', 'critical', 'manual'],
    ['FixtureNonstoppable', 'Nonstoppable Service', 'critical', 'auto'],
    ['FixtureService', 'Fixture Service', 'none', 'manual'],
  ].map(([name, displayName, guard, startType]) => ({
    name, displayName, guard, startType, status: 'running', canStop: name !== 'FixtureNonstoppable',
  }))
  const pending = new Map()
  let nextRollback = 0
  function arm(restore = () => {}) {
    const rollbackId = (++nextRollback).toString(16).padStart(32, '0')
    const rollbackAt = 1798630120000
    pending.set(rollbackId, { rollbackId, rollbackAt, restore })
    return { rollbackId, rollbackAt }
  }
  const reads = {
    processes: () => ({ time: 1798630000000, cpuCount: 16,
      totals: { cpuPercent: 12.5, memoryUsedBytes: 4096, memoryTotalBytes: 8192 }, processes }),
    apps: () => ({ apps: [{ name: 'Notepad', command: 'C:\\Start Menu\\Notepad.lnk' }] }),
    performance: () => ({
      cpu: { percent: 12.5, name: 'Test CPU', cores: 8, threads: 16, speedMHz: 3300 },
      memory: { usedBytes: 4096, totalBytes: 8192, committedBytes: 5120 },
      disks: [{ name: 'C:', activePercent: 3, readBps: 512, writeBps: 256, freeBytes: 4096, totalBytes: 8192 }],
      network: [{ name: 'Wi-Fi', sendBps: 128, receiveBps: 256 }],
      gpu: [{ name: 'Test GPU', percent: 4 }],
      battery: { percent: 80, charging: true }, uptimeSeconds: 3600,
    }),
    startup: () => ({ items }),
    services: () => ({ services: services.map((row) => ({ ...row, guard: row.canStop ? row.guard : 'critical' })) }),
    rollback: () => ({ rollbacks: [...pending.values()].map(({ rollbackId, rollbackAt }) => ({ rollbackId, rollbackAt })) }),
    window: () => ({ windows }),
  }
  return {
    read: (action) => reads[action](),
    write(action, input) {
      if (action === 'start') {
        if (!processes.some(({ pid }) => pid === 5678))
          processes.push(processRow(5678, 900, 'notepad.exe', { title: 'Notepad', kind: 'app' }))
        return { ok: true, pid: 5678 }
      }
      if (action === 'window') {
        const index = windows.findIndex(({ id }) => id === input.id)
        if (index < 0) throw taskError('not-found')
        if (input.action === 'close') windows.splice(index, 1)
        else windows[index].state = { minimize: 'minimized', maximize: 'maximized' }[input.action] ?? 'normal'
        return { ok: true }
      }
      if (action === 'rollback') {
        const rollback = pending.get(input.rollbackId)
        if (!rollback) throw taskError('not-found')
        if (input.action === 'now') rollback.restore()
        pending.delete(input.rollbackId)
        return { ok: true }
      }
      if (action === 'startup') {
        const item = items.find(({ id }) => id === input.id)
        if (!item) throw taskError('not-found')
        item.enabled = input.enabled
        return { ok: true }
      }
      if (action === 'services') {
        const service = services.find(({ name }) => name.toLowerCase() === input.name.toLowerCase())
        if (!service) throw taskError('not-found')
        let rollback
        if (input.action === 'stop') {
          if (service.name === 'Schedule' || service.name === 'FixtureScheduleDependency') throw taskError('safety-protected')
          if (!service.canStop) throw taskError('cannot-stop')
          if (service.guard === 'connection' && !input.acceptRisk) throw taskError('accept-risk')
          if (service.guard === 'connection') rollback = arm(() => { service.status = 'running'; service.canStop = true })
        }
        if (input.action === 'restart' && service.name === 'PrivateRemoteControlServer') rollback = arm()
        service.status = input.action === 'stop' ? 'stopped' : 'running'
        service.canStop = service.name !== 'FixtureNonstoppable' && service.status === 'running'
        return { ok: true, ...rollback }
      }
      const process = processes.find(({ pid }) => pid === input.pid)
      if (!process) throw taskError('not-found')
      if (process.name.toLowerCase() !== input.name.toLowerCase()) throw taskError('name-mismatch')
      const tree = (row) => [...processes.filter(({ parentPid }) => parentPid === row.pid).flatMap(tree), row]
      const targets = input.tree ? tree(process) : [process]
      if (targets.some(({ guard }) => guard === 'critical')) throw taskError('protected')
      const connection = targets.some(({ guard }) => guard === 'connection')
      if (connection && !input.acceptRisk) throw taskError('accept-risk')
      if (action !== 'kill') return { ok: true, ...(connection ? arm() : undefined) }
      const ended = targets.map(({ pid }) => pid)
      const rollback = connection ? arm(() => { processes.push(...targets.filter((row) => row.guard === 'connection')) }) : undefined
      processes = processes.filter(({ pid }) => !ended.includes(pid))
      return { ok: true, ended, ...rollback }
    },
  }
}
