import { execFile } from 'node:child_process'
import { trustedController } from './uac-alerts.mjs'
import { makeTasks, ownerTaskCommands, taskBodyLimit, taskError, taskOutputLimit, taskStartTimeoutMs } from './tasks.mjs'
import { makeTheme } from './theme.mjs'

const actionTimeoutMs = 100_000 // A service restart must wait for both SCM transitions.
const machineWrites = new Set(['kill', 'priority', 'services', 'rollback'])

function helperResult(result) {
  if (result.code === 3) throw taskError('no-session')
  if (result.code !== 0) {
    throw taskError(result.refusal === 'console-unavailable' ? 'no-session' : 'unavailable')
  }
  let data
  try { data = JSON.parse(result.stdout.toString('utf8')) }
  catch { throw taskError('unavailable') }
  if (!data || typeof data !== 'object') throw taskError('unavailable')
  if (typeof data.category === 'string') throw taskError(data.category)
  return data
}

function directOperation(binary, args, payload, timeout) {
  return new Promise((resolve) => {
    const child = execFile(binary, args, {
      windowsHide: true, timeout, maxBuffer: taskOutputLimit, encoding: 'buffer',
    }, (error, stdout) => resolve({ code: error ? error.code : 0, stdout }))
    child.stdin.on('error', () => {}) // The helper can reject input before reading it.
    child.stdin.end(payload)
  })
}

export function makeTaskRoutes({ desktop, auth, audit, installDirectory, binary, args = [], systemService, testMode }) {
  async function run(command, input, deviceName = '') {
    if (!binary || process.platform !== 'win32') throw taskError('unavailable')
    const payload = input ? Buffer.from(JSON.stringify(input)) : Buffer.alloc(0)
    if (payload.length > taskBodyLimit) throw taskError('body-limit')
    const owner = ownerTaskCommands.has(command)
    const timeout = command === 'task-start' ? taskStartTimeoutMs : owner ? 8000 : actionTimeoutMs
    const result = owner && systemService ?
      await desktop.runConsoleOperation(command, { payload, maxBytes: taskOutputLimit }, undefined, timeout) :
      await directOperation(binary, owner ? [...args, command] :
        [...args, command, installDirectory, String(process.pid), deviceName], payload, timeout)
    try { return helperResult(result) }
    catch (error) {
      if (command !== 'task-startup-set' || !systemService || error.details?.category !== 'denied') throw error
      // The console token may be unelevated. The machine helper can only resolve an HKLM
      // or all-users item. HKCU items always use the owner's token.
      return run('task-startup-machine-set', input, deviceName).catch((fallback) => {
        throw fallback.details?.category === 'not-found' ? error : fallback
      })
    }
  }

  const tasks = makeTasks(run, testMode)
  const theme = makeTheme(run, testMode)
  // Keep service/process writes and rollback controls in order without blocking owner launches or reads.
  let machine = Promise.resolve()
  let themeWrites = Promise.resolve()
  const authorize = async ({ device, legacy }) => {
    const live = !legacy && trustedController(device) && await auth.getDeviceById(device.id)
    if (!trustedController(live) || desktop.isDeviceViewOnly(live.id)) throw taskError('forbidden')
    return live
  }

  return async (request, pathname, authCtx, readJson) => {
    const device = await authorize(authCtx)
    const themeRoute = pathname === '/api/desktop/theme'
    const action = themeRoute ? 'theme' : pathname.slice('/api/desktop/tasks/'.length)
    if (request.method === 'GET') return themeRoute ? theme.get() : tasks.read(action)
    if (request.method !== 'POST') throw taskError('not-found')

    let body
    const entry = { deviceName: device.deviceName, deviceId: device.id, action, target: action }
    const write = async () => {
      const live = await authorize(authCtx)
      return themeRoute ? theme.set(body) : tasks.write(action, body, live.deviceName)
    }
    try {
      try { body = await readJson(request, taskBodyLimit) }
      catch (error) { throw taskError(error.status === 413 ? 'body-limit' : 'invalid') }
      // Record what was acted on, without recording arbitrary launch arguments.
      const target = body.name ?? body.id ?? body.command ?? body.mode ?? body.rollbackId
      if (typeof target === 'string') {
        entry.target = target
        if (action === 'start' && /^https?:\/\//i.test(target)) {
          try {
            const url = new URL(target)
            entry.target = url.origin
          } catch { entry.target = 'URL' }
        }
      }
      if (Number.isInteger(body.pid)) entry.pid = body.pid
      if (typeof body.action === 'string') entry.operation = body.action
      if (typeof body.priority === 'string') entry.operation = body.priority
      if (typeof body.enabled === 'boolean') entry.enabled = body.enabled
      let result
      if (themeRoute) {
        const queued = themeWrites.then(write)
        themeWrites = queued.catch(() => {})
        result = await queued
      } else if (machineWrites.has(action)) {
        const queued = machine.then(write)
        machine = queued.catch(() => {})
        result = await queued
      } else result = await write()
      audit.log('security', 'info', 'تم تنفيذ طلب إدارة ويندوز.', { ...entry, result: 'ok', rollbackId: result.rollbackId })
      return result
    } catch (error) {
      audit.log('security', 'warn', 'تعذّر تنفيذ طلب إدارة ويندوز.', { ...entry, result: error.details?.category ?? 'unavailable' })
      throw error
    }
  }
}
