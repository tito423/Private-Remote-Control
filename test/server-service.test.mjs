import assert from 'node:assert/strict'
import fs from 'node:fs/promises'
import http from 'node:http'
import path from 'node:path'
import { randomUUID } from 'node:crypto'
import { execFile } from 'node:child_process'
import { setImmediate } from 'node:timers/promises'
import { test } from 'node:test'
import { fileURLToPath } from 'node:url'
import { promisify } from 'node:util'
import { createServiceAclProtector } from '../audit.mjs'
import { protectLocalState, readLocalConfig, serviceConfig } from '../config.mjs'
import { serve, serverOptions, startServerMode } from '../server.mjs'

const ownerSid = 'S-1-5-21-100-200-300-400'

test('only the owner or SYSTEM with the registered owner SID can update the server service', { skip: process.platform !== 'win32' }, async () => {
  const powershell = path.join(process.env.SystemRoot, 'System32', 'WindowsPowerShell', 'v1.0', 'powershell.exe')
  const script = fileURLToPath(new URL('./server-service/UpdateCallerChecks.ps1', import.meta.url))
  const { stdout } = await promisify(execFile)(powershell, ['-NoProfile', '-ExecutionPolicy', 'Bypass', '-File', script], { timeout: 60_000 })
  const checks = JSON.parse(stdout)
  assert.equal(checks.ownerInstall, 'allowed')
  assert.equal(checks.ownerUpdate, 'Active')
  assert.equal(checks.systemUpdate, 'Active')
  assert.match(checks.wrongOwnerUpdate, /registered service has a different owner/)
  assert.match(checks.otherUpdate, /Elevate the existing Windows owner/)
  assert.match(checks.systemInstall, /Elevate the existing Windows owner/)
})

// Setting the Administrators group as owner needs an elevated token; the installer always runs elevated.
const elevated = process.platform === 'win32' &&
  (await promisify(execFile)('net.exe', ['session']).then(() => true, () => false))

test('an installed server file is owned by Administrators whatever the token default owner is', { skip: !elevated }, async () => {
  const powershell = path.join(process.env.SystemRoot, 'System32', 'WindowsPowerShell', 'v1.0', 'powershell.exe')
  const script = fileURLToPath(new URL('./server-service/CopyOwnerChecks.ps1', import.meta.url))
  const { stdout } = await promisify(execFile)(powershell, ['-NoProfile', '-ExecutionPolicy', 'Bypass', '-File', script], { timeout: 60_000 })
  const checks = JSON.parse(stdout)
  assert.equal(checks.fileOwner, 'S-1-5-32-544', `token default owner ${checks.tokenOwner}`)
  assert.equal(checks.inheritedOnly, true)
  assert.equal(checks.staged, 0)
})

test('service requires the explicit config and preserves both scheduled modes', async (t) => {
  const base = path.resolve('runtime', 'server-mode-test-' + randomUUID())
  await fs.mkdir(base, { recursive: true })
  t.after(() => fs.rm(base, { recursive: true, force: true }))
  const filename = path.join(base, 'explicit.json')
  const raw = { port: 4872, roots: [], tailscale: { host: 'prc.lab.ts.net', port: 10000, login: 'owner@example.test' } }
  await fs.writeFile(filename, JSON.stringify(raw))
  assert.deepEqual(serverOptions(['--service', filename]), { beforeLogon: false, service: true, filename })
  for (const args of [['--service'], ['--service', 'relative.json'], ['--service', filename, 'extra']]) {
    assert.throws(() => serverOptions(args), /explicit absolute/)
  }
  assert.equal(serverOptions(['--before-logon', filename]).beforeLogon, true)
  assert.equal(serverOptions([filename]).service, false)
  assert.equal((await readLocalConfig(filename)).tailscale.host, raw.tailscale.host)
  const config = serviceConfig(await readLocalConfig(filename), { data: base, root: base, ownerSid })
  const calls = []
  await protectLocalState(filename, config, { service: true, protect: async (target, acl) => calls.push({ target, ...acl }) })
  assert.deepEqual(calls, [
    { target: filename, ownerSid, ownerRead: true },
    { target: config.runtime, ownerSid, directory: true },
    { target: config.desktop.state, ownerSid, directory: true },
    { target: path.dirname(config.adminChannelFile), ownerSid, ownerRead: true, directory: true },
  ])
  const app = await startServerMode({
    ...serverOptions(['--service', filename]),
    runtime: config.runtime,
    start: () => serve({ ...config, port: 0, admin: false, skipTailscaleProbe: true },
      { useWindowsDesktop: false, production: true }),
    scheduled: () => assert.fail('A service must never enter the scheduled-task handoff.'),
  })
  t.after(() => new Promise((resolve) => app.close(resolve)))
  const generation = 'd9a30090-c795-4b0b-b2a6-c6dc8756c725'
  const handoff = path.join(config.runtime, 'server-handoff')
  await fs.mkdir(handoff)
  await fs.writeFile(path.join(handoff, 'boot'), generation)
  await fs.writeFile(path.join(handoff, 'interactive'), generation)
  const request = (headers) => new Promise((resolve, reject) => {
    http.get({ host: '127.0.0.1', port: app.address().port, path: '/api/auth/challenge',
      headers: { 'X-Private-Remote-Control': '1', ...headers } }, (response) => {
      response.resume()
      response.once('end', () => resolve(response.statusCode))
      response.once('error', reject)
    }).once('error', reject)
  })
  assert.equal(await request({ 'Tailscale-User-Login': raw.tailscale.login }), 403)
  assert.equal(await request({ Host: raw.tailscale.host + ':10000', 'Tailscale-User-Login': raw.tailscale.login }), 200)
  assert.equal(app.listening, true)
  assert.equal(app.handingOff, undefined)
  assert.equal(await fs.readFile(path.join(handoff, 'boot'), 'utf8'), generation)
})

test('service shares existing owner folders and drives, never its own state or a program path from the config', async (t) => {
  const base = path.resolve('runtime', 'service-roots-' + randomUUID())
  const shared = path.join(base, 'Downloads')
  const tools = path.join(base, 'Program Files')
  await fs.mkdir(shared, { recursive: true })
  t.after(() => fs.rm(base, { recursive: true, force: true }))
  const roots = [{ id: 'downloads', path: shared }, { id: 'gone', path: path.join(base, 'missing') }, { id: 'rel', path: 'shared' }]
  const settings = { roots, disks: true, driveCredentials: 'secret', ffmpeg: 'other.exe', admin: false,
    runtime: 'runtime-from-user', desktop: { binary: 'other.exe', args: ['run'], state: 'state-from-user', test: true } }
  const data = path.join(base, 'ProgramData', 'PRC', 'ServerHost')
  const code = path.join(tools, 'PRC', 'ServerHost')
  const config = serviceConfig(settings, { data, root: code, ownerSid, programFiles: tools })
  assert.deepEqual(config.roots, [roots[0]])
  assert.equal(config.disks, true)
  assert.equal(config.ffmpeg, false)
  assert.ok(config.excluded.includes(path.dirname(data)) && config.excluded.includes(path.dirname(code)))
  await fs.mkdir(path.join(tools, 'ShareX'), { recursive: true })
  await fs.writeFile(path.join(tools, 'ShareX', 'ffmpeg.exe'), '')
  assert.equal(serviceConfig(settings, { data, root: code, ownerSid, programFiles: tools }).ffmpeg,
    path.join(tools, 'ShareX', 'ffmpeg.exe'))
  assert.equal(config.driveCredentials, false)
  assert.equal(config.admin, true)
  assert.equal(config.desktop.binary, path.join(code, 'app', 'PrivateRemoteControlDesktop.exe'))
  assert.equal(config.desktop.state, path.join(data, 'runtime', 'desktop', 'auth'))
  assert.equal(config.desktop.args, undefined)
  assert.equal(config.desktop.test, true)
  assert.throws(() => serviceConfig({ ownerSid: 'S-1-5-32-545' }, { ownerSid }), /does not match/)
})

test('service publishes the owner-facing pipe while the Node backend still requires its secret', async (t) => {
  if (process.platform !== 'win32') return t.skip('Windows named pipes required')
  const base = path.resolve('runtime', 'server-admin-test-' + randomUUID())
  const metadata = path.join(base, 'admin-channel.json')
  const frontend = randomUUID()
  const backend = randomUUID()
  const app = await serve({ port: 0, roots: [], runtime: base, adminChannelFile: metadata },
    { useWindowsDesktop: false, production: true, serviceAdmin: { frontend, backend } })
  t.after(async () => {
    await new Promise((resolve) => app.close(resolve))
    await fs.rm(base, { recursive: true, force: true })
  })
  const channel = JSON.parse(await fs.readFile(metadata, 'utf8'))
  const prefix = String.raw`\\.\pipe\PrivateRemoteControl-Admin-`
  assert.equal(channel.pipePath, prefix + frontend)
  assert.equal(app.admin.pipePath, prefix + backend)

  const probe = (secret) => new Promise((resolve, reject) => {
    http.get({ socketPath: app.admin.pipePath, path: '/admin/nonexistent', headers: { 'X-Admin-Secret': secret } }, (response) => {
      response.resume()
      response.once('end', () => resolve(response.statusCode))
      response.once('error', reject)
    }).once('error', reject)
  })
  assert.equal(await probe('bad'), 403)
  assert.equal(await probe(channel.secret), 404)
})

test('service ACLs serialize icacls, retry slow runs and grant only the intended principals', async () => {
  let active = 0
  let killed = false
  const commands = []
  const protector = createServiceAclProtector({
    wait: async (ms) => assert.equal(ms, 250),
    run: async (exe, args, options) => {
      assert.equal(path.basename(exe), 'icacls.exe')
      assert.equal(options.timeout, 30000)
      assert.equal(++active, 1)
      commands.push(args)
      await setImmediate()
      active--
      if (!killed) { killed = true; throw Object.assign(new Error('slow'), { killed: true, signal: 'SIGTERM' }) }
    },
  })
  await Promise.all([
    protector('owner-readable', { ownerSid, directory: true, ownerRead: true }),
    protector('security-state', { ownerSid, directory: true }),
  ])
  assert.deepEqual(commands.map(([target, op]) => [target, op]), [
    ['owner-readable', '/reset'], ['owner-readable', '/reset'], ['owner-readable', '/inheritance:r'],
    ['security-state', '/reset'], ['security-state', '/inheritance:r'],
  ])
  assert.deepEqual(commands[2].slice(3), ['*S-1-5-18:(OI)(CI)(F)', '*S-1-5-32-544:(OI)(CI)(F)', `*${ownerSid}:(OI)(CI)(RX)`])
  assert.deepEqual(commands[4].slice(3), commands[2].slice(3, 5))
  await assert.rejects(protector('bad-owner', { ownerSid: 'Everyone', ownerRead: true }), /Invalid service owner SID/)
  const deny = createServiceAclProtector({ run: async () => { throw new Error('access denied') } })
  await assert.rejects(deny('denied', {}), /Could not protect/)
})
