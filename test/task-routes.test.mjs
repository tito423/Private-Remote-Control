import assert from 'node:assert/strict'
import { test } from 'node:test'
import { makeAudit } from '../audit.mjs'
import { makeTaskRoutes } from '../desktop/task-routes.mjs'

const device = { id: 'fixture-tasks', deviceName: 'Fixture owner phone', trusted: true }

test('task writes audit the device, target, result and scheduled return', async () => {
  const audit = makeAudit()
  const route = makeTaskRoutes({
    desktop: { isDeviceViewOnly: () => false }, audit, testMode: true,
    auth: { getDeviceById: async () => device },
  })
  const post = (routePath, body) => route({ method: 'POST' }, '/api/desktop/' + routePath, { device }, async () => body)
  await post('theme', { mode: 'dark' })
  await post('tasks/start', { command: 'notepad.exe', arguments: 'argument-omitted-from-audit', admin: true })
  await assert.rejects(post('tasks/kill', { name: 'System', pid: 4, confirm: true, tree: true }), { status: 403 })
  const rollback = await post('tasks/services', { name: 'Tailscale', action: 'stop', confirm: true, acceptRisk: true })
  await post('tasks/rollback', { rollbackId: rollback.rollbackId, action: 'keep' })
  const entries = audit.listLogs({ category: 'security' }).map(({ meta }) => meta)
  assert.equal(entries.length, 5)
  assert.ok(entries.every((meta) => meta.deviceName === device.deviceName))
  assert.deepEqual(entries.map(({ action, target, result }) => [action, target, result]), [
    ['rollback', rollback.rollbackId, 'ok'],
    ['services', 'Tailscale', 'ok'],
    ['kill', 'System', 'protected'],
    ['start', 'notepad.exe', 'ok'],
    ['theme', 'dark', 'ok'],
  ])
  assert.equal(entries[1].rollbackId, rollback.rollbackId)
  assert.doesNotMatch(JSON.stringify(entries), /argument-omitted-from-audit/)
})

test('service mode forwards owner-only operations on the session pipe and maps a signed-out console to 409', async (t) => {
  if (process.platform !== 'win32') return t.skip('Windows task transport')
  const called = []
  const route = makeTaskRoutes({
    desktop: {
      isDeviceViewOnly: () => false,
      runConsoleOperation: async (command, { payload }, _signal, timeout) => {
        called.push({ command, payload: payload.length && JSON.parse(payload), timeout })
        return command === 'theme-get' ? { code: 3 } : { code: 0, stdout: Buffer.from('{"ok":true,"pid":5678}') }
      },
    },
    audit: makeAudit(), auth: { getDeviceById: async () => device }, systemService: true,
    binary: 'must-not-spawn.exe',
  })
  await assert.rejects(route({ method: 'GET' }, '/api/desktop/theme', { device }), {
    status: 409, details: { category: 'no-session' },
  })
  const payload = { command: 'notepad', arguments: '', admin: true }
  assert.deepEqual(await route({ method: 'POST' }, '/api/desktop/tasks/start', { device }, async () => payload), { ok: true, pid: 5678 })
  assert.deepEqual(called, [{ command: 'theme-get', payload: 0, timeout: 8000 },
    { command: 'task-start', payload, timeout: 120000 }])
})
