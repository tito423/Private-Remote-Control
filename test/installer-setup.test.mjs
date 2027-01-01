import test from 'node:test'
import assert from 'node:assert/strict'
import { createHash } from 'node:crypto'
import fs from 'node:fs/promises'
import { realpathSync } from 'node:fs'
import os from 'node:os'
import path from 'node:path'
import { execFile } from 'node:child_process'
import { fileURLToPath } from 'node:url'
import { promisify } from 'node:util'

const root = fileURLToPath(new URL('..', import.meta.url))
const powershell = path.join(process.env.SystemRoot ?? '', 'System32', 'WindowsPowerShell', 'v1.0', 'powershell.exe')
const skip = process.platform !== 'win32'
const ownerSid = 'S-1-5-21-100-200-300-400'
const scripts = ['installer/Setup.ps1', 'installer/Setup-Common.ps1', 'installer/New-ServerManifest.ps1',
  'installer/build-installer.ps1', 'desktop/install-server-service.ps1', 'desktop/update-server-service.ps1',
  'desktop/server-service-install-paths.ps1', 'desktop/setup-privileged.ps1', 'installer/Install-Node.ps1',
  'desktop/install-session-service.ps1', 'desktop/update-session-service.ps1', 'desktop/session-service-install-paths.ps1',
  'desktop/uninstall-server-service.ps1', 'test/server-service/UpdateCallerChecks.ps1']

const serverModules = ['admin', 'audit', 'auth', 'config', 'disks', 'drive', 'files', 'long-poll', 'media',
  'phone-relay', 'server', 'tailnet-lock'].map((name) => `${name}.mjs`)
const desktopModules = ['boot-server', 'desktop', 'health-alerts', 'resume', 'session-host', 'task-routes', 'tasks', 'theme', 'uac-alerts']
  .map((name) => `desktop/${name}.mjs`)
const binaries = ['runtime/desktop/PrivateRemoteControlServer.exe', 'runtime/desktop/PrivateRemoteControlDesktop.exe']

/** Runs PowerShell text in a throwaway script. The body prints one "RESULT <json>" line; a thrown error comes back as { error }. */
async function run(t, body) {
  const folder = await fs.mkdtemp(path.join(os.tmpdir(), 'installer-setup-'))
  t.after(() => fs.rm(folder, { recursive: true, force: true }))
  const file = path.join(folder, 'run.ps1')
  await fs.writeFile(file, `$ErrorActionPreference = 'Stop'\ntry {\n${body}\n} catch { Write-Output ('ERROR ' + $_.Exception.Message) }`)
  const { stdout } = await promisify(execFile)(powershell, ['-NoProfile', '-ExecutionPolicy', 'Bypass', '-File', file], { timeout: 60_000 })
  const lines = stdout.split(/\r?\n/)
  const error = lines.find((line) => line.startsWith('ERROR '))
  if (error) return { error: error.slice(6) }
  return JSON.parse(lines.find((line) => line.startsWith('RESULT ')).slice(7))
}

const json = (expression) => `Write-Output ('RESULT ' + (ConvertTo-Json -Compress -Depth 6 -InputObject (${expression})))`
const quote = (value) => `'${value.replaceAll("'", "''")}'`
const common = `. ${quote(path.join(root, 'installer', 'Setup-Common.ps1'))}`

/** Loads only the functions of the service helper file, so its administrator gate and production paths never run. */
const helpers = (fixture) => `
$ast = [Management.Automation.Language.Parser]::ParseFile(${quote(path.join(root, 'desktop', 'server-service-install-paths.ps1'))}, [ref]$null, [ref]$null)
foreach ($function in $ast.FindAll({ param($node) $node -is [Management.Automation.Language.FunctionDefinitionAst] }, $false)) {
    . ([ScriptBlock]::Create($function.Extent.Text))
}
$programRoot = ${quote(path.join(fixture, 'ProgramFiles'))}
$installedExe = Join-Path $programRoot 'PrivateRemoteControlServer.exe'
$nodeSha256 = ${quote('0'.repeat(64))}
function Assert-ServerAccess([string]$Path, [switch]$Legacy) { Assert-ServerPath $Path }
# Ownership needs elevation; server-service.test.mjs covers it on an elevated run.
function Set-ServerFileOwner([string]$Path) { }
`

async function stageApp(t) {
  const fixture = realpathSync.native(await fs.mkdtemp(path.join(os.tmpdir(), 'installer-package-')))
  t.after(() => fs.rm(fixture, { recursive: true, force: true }))
  const app = path.join(fixture, 'app')
  for (const file of [...serverModules, ...desktopModules, ...binaries, 'extra.mjs']) {
    await fs.mkdir(path.dirname(path.join(app, file)), { recursive: true })
    await fs.writeFile(path.join(app, file), `contents of ${file}`)
  }
  return { fixture, app }
}

const digest = (text) => createHash('sha256').update(text).digest('hex')

test('every installer and service script parses', { skip }, async (t) => {
  const list = scripts.map((script) => quote(path.join(root, script))).join(', ')
  const result = await run(t, `
$failures = @(foreach ($file in @(${list})) {
    $errors = $null
    [void][Management.Automation.Language.Parser]::ParseFile($file, [ref]$null, [ref]$errors)
    foreach ($e in $errors) { "$file $($e.Message)" }
})
${json('@($failures)')}`)
  assert.deepEqual(result, [])
})

test('setup installs services on a fresh computer, updates them in place, and keeps the legacy switch', { skip }, async (t) => {
  const result = await run(t, `${common}
${json(`[ordered]@{
    fresh = Get-SetupMode -ServiceInstalled $false
    update = Get-SetupMode -ServiceInstalled $true
    legacy = Get-SetupMode -Legacy -ServiceInstalled $false
    legacyBlocked = $(try { Get-SetupMode -Legacy -ServiceInstalled $true } catch { $_.Exception.Message })
}`)}`)
  assert.equal(result.fresh, 'Install')
  assert.equal(result.update, 'Update')
  assert.equal(result.legacy, 'Legacy')
  assert.match(result.legacyBlocked, /uninstall-server-service\.ps1/)
})

test('setup uses the signed-in owner or the registered owner for a SYSTEM update', { skip }, async (t) => {
  const result = await run(t, `${common}
$registeredOwner = ${quote(ownerSid)}
$registeredAccount = 'LocalSystem'
function Get-ItemProperty([string]$LiteralPath) {
    if ($LiteralPath -ne $ServerServiceKey) { throw 'Unexpected registry path.' }
    @{ ImagePath = ('"C:\\server.exe" "C:\\configuration.json" "{0}"' -f $registeredOwner); ObjectName = $registeredAccount }
}
function Get-Process { throw 'A SYSTEM update must not look for a desktop session.' }
${json(`[ordered]@{
    owner = Resolve-SetupOwnerSid ${quote(ownerSid)} @(${quote(ownerSid)}) -Mode Install
    ownerUpdate = Resolve-SetupOwnerSid ${quote(ownerSid)} @(${quote(ownerSid)}) -Mode Update
    systemUpdate = Get-SetupOwnerSid Update $SetupSystemSid
    systemInstall = $(try { Get-SetupOwnerSid Install $SetupSystemSid } catch { $_.Exception.Message })
    systemLegacy = $(try { Get-SetupOwnerSid Legacy $SetupSystemSid } catch { $_.Exception.Message })
    administrators = $(try { Resolve-SetupOwnerSid 'S-1-5-32-544' -Mode Update } catch { $_.Exception.Message })
    builtInAdmin = $(try { Resolve-SetupOwnerSid 'S-1-5-21-100-200-300-500' @('S-1-5-21-100-200-300-500') -Mode Update } catch { $_.Exception.Message })
    registeredBuiltInAdmin = $(try { $registeredOwner = 'S-1-5-21-100-200-300-500'; Get-SetupOwnerSid Update $SetupSystemSid } catch { $_.Exception.Message })
    wrongServiceAccount = $(try { $registeredAccount = 'LocalService'; Get-SetupOwnerSid Update $SetupSystemSid } catch { $_.Exception.Message })
    differentDesktop = $(try { Resolve-SetupOwnerSid ${quote(ownerSid)} @('S-1-5-21-100-200-300-401') } catch { $_.Exception.Message })
    arguments = Get-ElevatedArguments 'C:\\app\\desktop\\setup-privileged.ps1' @{ Action = 'InstallServices'; OwnerSid = ${quote(ownerSid)} }
}`)}`)
  assert.equal(result.owner, ownerSid)
  assert.equal(result.ownerUpdate, ownerSid)
  assert.equal(result.systemUpdate, ownerSid)
  assert.match(result.systemInstall, /owns this computer/)
  assert.match(result.systemLegacy, /owns this computer/)
  assert.match(result.administrators, /owns this computer/)
  assert.match(result.builtInAdmin, /owns this computer/)
  assert.match(result.registeredBuiltInAdmin, /owns this computer/)
  assert.match(result.wrongServiceAccount, /valid LocalSystem registration/)
  assert.match(result.differentDesktop, /same account/)
  assert.match(result.arguments, /^-NoProfile -ExecutionPolicy Bypass -File "C:\\app\\desktop\\setup-privileged\.ps1"/)
  assert.match(result.arguments, /-Action "InstallServices"/)
  assert.ok(result.arguments.includes(`-OwnerSid "${ownerSid}"`))
})

test('SYSTEM Setup updates from the extracted package without touching the desktop app or tasks', { skip }, async (t) => {
  const { fixture, app } = await stageApp(t)
  const setup = path.join(fixture, 'Setup.ps1')
  const windows = path.join(fixture, 'windows')
  await fs.mkdir(windows)
  await fs.writeFile(path.join(windows, 'PrivateRemoteControl.exe'), '')
  await fs.copyFile(path.join(root, 'installer', 'Setup.ps1'), setup)
  await fs.writeFile(path.join(fixture, 'Setup-Common.ps1'), `${common}
function Get-SetupCallerSid { $SetupSystemSid }
function Test-Path([string]$LiteralPath) {
    if ($LiteralPath -eq $ServerServiceKey) { return $mockInstalled }
    Microsoft.PowerShell.Management\\Test-Path -LiteralPath $LiteralPath
}
function Get-ItemProperty([string]$LiteralPath) {
    if ($LiteralPath -ne $ServerServiceKey -or !$mockInstalled) { throw 'Unexpected registry lookup.' }
    @{ ImagePath = '"C:\\server.exe" "C:\\configuration.json" "${ownerSid}"'; ObjectName = 'LocalSystem' }
}
function Get-Process { throw 'Unexpected process lookup.' }
function Get-ScheduledTask { throw 'Unexpected task lookup.' }
function Invoke-ElevatedScript([string]$Script, [hashtable]$Values) {
    $calls.Add(@{ script = $Script; values = $Values })
}
`)
  const result = await run(t, `
$calls = [Collections.Generic.List[object]]::new()
$env:LOCALAPPDATA = $null
$mockInstalled = $false
$installError = try { & ${quote(setup)} } catch { $_.Exception.Message }
$legacyError = try { & ${quote(setup)} -Legacy } catch { $_.Exception.Message }
$mockInstalled = $true
& ${quote(setup)}
${json('@{ calls = @($calls); installError = $installError; legacyError = $legacyError }')}`)
  assert.match(result.installError, /owns this computer/)
  assert.match(result.legacyError, /owns this computer/)
  assert.deepEqual(result.calls, [{
    script: path.join(app, 'desktop', 'setup-privileged.ps1'),
    values: { Action: 'InstallServices', OwnerSid: ownerSid, Node: path.join(fixture, 'node', 'node.exe') },
  }])
})

test('fresh setup passes the configured legacy state and an update leaves migration inputs absent', { skip }, async (t) => {
  const { app } = await stageApp(t)
  const config = path.join(app, 'test-config.json')
  const node = path.join(app, 'node.exe')
  await fs.writeFile(config, JSON.stringify({ desktop: { state: 'custom/pairing' } }))
  const result = await run(t, `${common}
${json(`[ordered]@{
    fresh = Get-ServiceSetupArguments ${quote(ownerSid)} ${quote(node)} ${quote(config)}
    update = Get-ServiceSetupArguments ${quote(ownerSid)} ${quote(node)}
}`)}`)
  assert.deepEqual(result.update, { Action: 'InstallServices', OwnerSid: ownerSid, Node: node })
  assert.deepEqual(result.fresh, {
    ...result.update, ConfigSource: config, LegacyState: path.join(app, 'custom', 'pairing'),
  })
})

test('the package manifest covers every file the service installer verifies, and rejects tampering', { skip }, async (t) => {
  const { fixture, app } = await stageApp(t)
  const result = await run(t, `${helpers(fixture)}
& ${quote(path.join(root, 'installer', 'New-ServerManifest.ps1'))} -AppRoot ${quote(app)}
$files = @(Get-ServerPackageFiles ${quote(app)})
$sources = @($files | ForEach-Object { $_.Source.Substring(${app.length + 1}).Replace('\\', '/') })
$expected = @($files | ForEach-Object { $_.Expected })
Assert-ServerPackageSources $files
[IO.File]::WriteAllText(${quote(path.join(app, 'server.mjs'))}, 'tampered')
${json(`[ordered]@{
    sources = $sources
    expected = $expected
    tampered = $(try { Assert-ServerPackageSources $files; 'accepted' } catch { $_.Exception.Message })
}`)}`)
  assert.equal(result.error, undefined)
  const manifest = (await fs.readFile(path.join(app, 'server-service.sha256'), 'ascii')).trim().split(/\r?\n/)
  assert.ok(manifest.every((line) => /^[0-9a-f]{64}  [a-zA-Z0-9._/-]+$/.test(line)))
  const listed = manifest.map((line) => line.slice(66))
  assert.deepEqual(listed, [...listed].sort())
  assert.ok(listed.includes('extra.mjs'))
  assert.deepEqual(result.sources.toSorted(), [...serverModules, ...desktopModules, ...binaries].toSorted())
  for (const [index, source] of result.sources.entries()) {
    assert.equal(result.expected[index].toLowerCase(), digest(`contents of ${source}`))
  }
  assert.match(result.tampered, /failed SHA-256 verification/)
})

test('a package manifest that misses a file or repeats one is refused', { skip }, async (t) => {
  const { fixture, app } = await stageApp(t)
  await fs.writeFile(path.join(app, 'server-service.sha256'), `${'a'.repeat(64)}  server.mjs\n`)
  const missing = await run(t, `${helpers(fixture)}\n${json(`@(Get-ServerPackageFiles ${quote(app)}).Count`)}`)
  assert.match(missing.error, /does not list/)
  await fs.writeFile(path.join(app, 'server-service.sha256'), `${'a'.repeat(64)}  server.mjs\n${'b'.repeat(64)}  server.mjs\n`)
  const repeated = await run(t, `${helpers(fixture)}\n${json(`@(Get-ServerPackageFiles ${quote(app)}).Count`)}`)
  assert.match(repeated.error, /duplicate/)
})

test('an update replaces only changed files and puts every previous file back when the new server will not start', { skip }, async (t) => {
  const { fixture } = await stageApp(t)
  const target = path.join(fixture, 'ProgramFiles')
  await fs.mkdir(target, { recursive: true })
  const names = ['a.mjs', 'b.mjs', 'c.mjs']
  for (const name of names) {
    await fs.writeFile(path.join(fixture, `new-${name}`), `new ${name}`)
    await fs.writeFile(path.join(target, name), name === 'c.mjs' ? `new ${name}` : `old ${name}`)
  }
  const entry = (name) => `[PSCustomObject]@{ Source = ${quote(path.join(fixture, `new-${name}`))}; ` +
    `Destination = ${quote(path.join(target, name))}; Expected = '${digest(`new ${name}`).toUpperCase()}' }`
  const entries = `@(${names.map(entry).join(',')})`
  const read = (name) => fs.readFile(path.join(target, name), 'utf8')
  const contents = async () => Promise.all(names.map(read))
  const leftovers = async () => (await fs.readdir(target)).filter((name) => !names.includes(name))

  const changed = await run(t, `${helpers(fixture)}
$files = ${entries}
${json('@(Get-ChangedServerFiles $files | ForEach-Object { Split-Path -Leaf $_.Destination })')}`)
  assert.deepEqual(changed, ['a.mjs', 'b.mjs'])

  const failed = await run(t, `${helpers(fixture)}
$log = [Collections.Generic.List[string]]::new()
$files = ${entries}
try {
    Invoke-ServerFileSwap $files -Activate { $log.Add('start'); throw 'service would not start' } ` +
    `-BeforeRestore { $log.Add('stop') } -AfterRestore { $log.Add('restart') }
} catch { $log.Add($_.Exception.Message) }
${json('@($log)')}`)
  assert.deepEqual(failed, ['start', 'stop', 'restart', 'service would not start'])
  assert.deepEqual(await contents(), ['old a.mjs', 'old b.mjs', 'new c.mjs'])
  assert.deepEqual(await leftovers(), [])

  const unverified = await run(t, `${helpers(fixture)}
$files = ${entries}
$files[1].Expected = ${quote('F'.repeat(64))}
try { Invoke-ServerFileSwap $files -Activate { throw 'must not start' } } catch { ${json('$_.Exception.Message')} }`)
  assert.match(unverified, /failed SHA-256 verification/)
  assert.deepEqual(await contents(), ['old a.mjs', 'old b.mjs', 'new c.mjs'])
  assert.deepEqual(await leftovers(), [])

  const started = await run(t, `${helpers(fixture)}
$files = ${entries}
$log = [Collections.Generic.List[string]]::new()
Invoke-ServerFileSwap $files -Activate { $log.Add('start') } -BeforeRestore { $log.Add('stop') }
${json('@($log)')}`)
  assert.deepEqual(started, ['start'])
  assert.deepEqual(await contents(), ['new a.mjs', 'new b.mjs', 'new c.mjs'])
  assert.deepEqual(await leftovers(), [])
})

test('the port probe answers only while something listens', { skip }, async (t) => {
  const result = await run(t, `${helpers(os.tmpdir())}
$listener = [Net.Sockets.TcpListener]::new([Net.IPAddress]::Loopback, 0)
$listener.Start()
$port = $listener.LocalEndpoint.Port
$open = Test-LocalPortOpen $port
$listener.Stop()
${json('[ordered]@{ open = $open; closed = (Test-LocalPortOpen $port) }')}`)
  assert.deepEqual(result, { open: true, closed: false })
})

test('the server service entry point installs when absent and restarts even when verified files are unchanged', { skip }, async (t) => {
  const { fixture, app } = await stageApp(t)
  const desktop = path.join(app, 'desktop')
  const config = path.join(fixture, 'test-config.json')
  const node = path.join(fixture, 'node.exe')
  const script = path.join(desktop, 'update-server-service.ps1')
  await fs.copyFile(path.join(root, 'desktop', 'update-server-service.ps1'), script)
  await fs.writeFile(config, '{"port":4872}')
  await fs.writeFile(path.join(desktop, 'server-service-install-paths.ps1'), `
$serviceKey = $mockServiceKey
function Assert-ServerCaller {}
function Read-ServerUpdateRecord {
    $calls.Add('validate-registration')
    @{ Config = $mockConfig }
}
function Assert-ServerAccess($Path) {}
function Get-ServerPackageFiles($AppSource) {}
function Get-ServerNodeFile($Path) {}
function Assert-ServerPackageSources($Files) { $calls.Add('verify-package') }
function Get-ChangedServerFiles($Files) {}
function Wait-ServerStopped { $calls.Add('wait-stopped') }
function Start-ServerAndWait($Port) { $calls.Add("ready-$Port") }
function Invoke-ServerFileSwap($Files, $Activate, $BeforeRestore, $AfterRestore) {
    $calls.Add("swap-$($Files.Count)")
    & $Activate
}
`)
  await fs.writeFile(path.join(desktop, 'install-server-service.ps1'), `
param($OwnerSid, $Node, $ConfigSource, $LegacyState, $AppSource)
$calls.Add("install-$OwnerSid")
$calls.Add($ConfigSource)
$calls.Add($LegacyState)
`)
  const result = await run(t, `
$calls = [Collections.Generic.List[string]]::new()
$mockServiceKey = ${quote(path.join(fixture, 'mock-service-key'))}
$mockConfig = ${quote(config)}
$inputs = @{ OwnerSid = ${quote(ownerSid)}; Node = ${quote(node)} }
& ${quote(script)} @inputs -ConfigSource $mockConfig -LegacyState ${quote(fixture)}
New-Item -ItemType File -Path $mockServiceKey | Out-Null
& ${quote(script)} @inputs
${json('@($calls)')}`)
  assert.deepEqual(result, [
    `install-${ownerSid}`, config, fixture,
    'validate-registration', 'verify-package', 'wait-stopped', 'swap-0', 'ready-4872',
  ])
})

test('the session host updater verifies before stopping and rolls back when either service cannot start', { skip }, async (t) => {
  const { fixture, app } = await stageApp(t)
  const desktop = path.join(app, 'desktop')
  const script = path.join(desktop, 'update-session-service.ps1')
  const installedExe = path.join(fixture, 'installed.exe')
  const expected = digest('contents of runtime/desktop/PrivateRemoteControlDesktop.exe')
  await fs.writeFile(installedExe, 'previous version')
  await fs.copyFile(path.join(root, 'desktop', 'update-session-service.ps1'), script)
  await fs.writeFile(path.join(desktop, 'session-service-install-paths.ps1'), `
$ast = [Management.Automation.Language.Parser]::ParseFile(${quote(path.join(root, 'desktop', 'session-service-install-paths.ps1'))}, [ref]$null, [ref]$null)
foreach ($definition in $ast.FindAll({ param($node) $node -is [Management.Automation.Language.FunctionDefinitionAst] }, $false)) {
    . ([ScriptBlock]::Create($definition.Extent.Text))
}
$serviceKey = ${quote(installedExe)}
$installDirectory = ${quote(fixture)}
$programRoot = $installDirectory
$installedExe = $serviceKey
function Assert-InstalledService {}
function Assert-SessionDirectory($Path, $Expected) {}
function Set-SessionServiceLabel {}
function Stop-SessionAndWait { $calls.Add('stop') }
function Start-SessionAndWait {
    $version = [IO.File]::ReadAllText($installedExe)
    $calls.Add($version)
    if ($failSessionStart -and $version -ne 'previous version') { throw 'start failed' }
}
`)
  const result = await run(t, `
$calls = [Collections.Generic.List[string]]::new()
$failSessionStart = $true
try { & ${quote(script)} -OwnerSid ${quote(ownerSid)} -ExpectedHash '${'F'.repeat(64)}' } catch { $calls.Add($_.Exception.Message) }
try { & ${quote(script)} -OwnerSid ${quote(ownerSid)} -ExpectedHash '${expected}' } catch { $calls.Add($_.Exception.Message) }
$failSessionStart = $false
try {
    & ${quote(script)} -OwnerSid ${quote(ownerSid)} -ExpectedHash '${expected}' -AfterStart { throw 'server port timed out' }
} catch { $calls.Add($_.Exception.Message) }
${json('@($calls)')}`)
  assert.deepEqual(result, [
    'The desktop companion failed package SHA-256 verification.', 'stop',
    'contents of runtime/desktop/PrivateRemoteControlDesktop.exe', 'stop', 'previous version', 'start failed',
    'stop', 'contents of runtime/desktop/PrivateRemoteControlDesktop.exe', 'stop', 'previous version', 'server port timed out',
  ])
  assert.equal(await fs.readFile(installedExe, 'utf8'), 'previous version')
  assert.deepEqual((await fs.readdir(fixture)).sort(), ['app', 'installed.exe'])
})

/** Relative imports reachable from a module, as paths from the project root. */
async function importClosure(entry) {
  const seen = new Set()
  const pending = [entry]
  while (pending.length) {
    const file = pending.pop()
    if (seen.has(file)) continue
    seen.add(file)
    const text = await fs.readFile(path.join(root, file), 'utf8')
    for (const [, target] of text.matchAll(/(?:^|\s)(?:import|export)\s[^'"]*?from\s+'(\.{1,2}\/[^']+)'|import\(\s*'(\.{1,2}\/[^']+)'\s*\)/gm)) {
      pending.push(path.posix.normalize(path.posix.join(path.posix.dirname(file), target)))
    }
  }
  return seen
}

test('the installer packages, and the service installs, every module the server imports', async () => {
  const script = await fs.readFile(path.join(root, 'installer/build-installer.ps1'), 'utf8')
  const desktopList = script.match(/foreach \(\$name in ('desktop\.mjs'[\s\S]*?)\) \{/)[1]
  const packaged = new Set([...desktopList.matchAll(/'([^']+\.mjs)'/g)].map(([, name]) => `desktop/${name}`))
  const service = await fs.readFile(path.join(root, 'desktop/server-service-install-paths.ps1'), 'utf8')
  const names = (pattern) => [...service.match(pattern)[1].matchAll(/'([^']+)'/g)].map(([, name]) => name)
  const installed = new Set([...names(/\$modules = @\(([\s\S]*?)\|/).map((name) => `${name}.mjs`),
    ...names(/\$desktopModules = @\(([\s\S]*?)\|/).map((name) => `desktop/${name}.mjs`)])
  for (const file of await importClosure('server.mjs')) {
    assert.ok(installed.has(file), `server.mjs imports ${file}, which the server service does not install`)
  }
  for (const entry of ['server.mjs', ...desktopModules]) {
    for (const file of await importClosure(entry)) {
      const rootModule = !file.includes('/')
      assert.ok(rootModule || packaged.has(file), `${entry} imports ${file}, which build-installer.ps1 does not package`)
    }
  }
})
