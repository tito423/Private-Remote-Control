import test from 'node:test'
import assert from 'node:assert/strict'
import fs from 'node:fs/promises'
import os from 'node:os'
import path from 'node:path'
import { execFile } from 'node:child_process'
import { fileURLToPath } from 'node:url'
import { promisify } from 'node:util'

const script = fileURLToPath(new URL('../scripts/connect-tailscale.ps1', import.meta.url))
const powershell = path.join(process.env.SystemRoot ?? '', 'System32', 'WindowsPowerShell', 'v1.0', 'powershell.exe')
const host = 'laptop.example.ts.net'
const answer = (state, domains) => JSON.stringify({ BackendState: state, Self: { DNSName: `${host}.` }, CertDomains: domains })

/** Runs the script against a fake Tailscale. Each wait applies the next step; opened pages are only recorded. */
async function connect(t, steps) {
  const folder = await fs.mkdtemp(path.join(os.tmpdir(), 'connect-tailscale-'))
  t.after(() => fs.rm(folder, { recursive: true, force: true }))
  for (const [index, step] of steps.entries()) await fs.writeFile(path.join(folder, `${index}.json`), step)
  const wrapper = path.join(folder, 'run.ps1')
  await fs.writeFile(wrapper, `
$global:turn = 0
$fake = '${path.join(folder, 'tailscale.cmd')}'
function Start-Process($Open) { "OPEN $Open" | Out-Host }
function Start-Sleep([int]$Seconds) {
    Copy-Item -LiteralPath ('${folder}\\' + $global:turn + '.json') -Destination '${folder}\\status.json' -ErrorAction Stop
    if ($global:turn -eq 0) { Set-Content -LiteralPath $fake -Value '@if exist "%~dp0status.json" type "%~dp0status.json"' }
    $global:turn++
}
try { $status = & '${script}' -Tailscale $fake; "READY $($status.Self.DNSName)" } catch { "STOPPED $_" }
`)
  const { stdout } = await promisify(execFile)(powershell, ['-NoProfile', '-ExecutionPolicy', 'Bypass', '-File', wrapper], { timeout: 30_000 })
  return stdout.split(/\r?\n/).filter((line) => /^(OPEN|READY|STOPPED)/.test(line)).map((line) => line.replace(`${folder}\\`, ''))
}

test('setup opens the page for each missing Tailscale step, then continues by itself', { skip: process.platform !== 'win32' }, async (t) => {
  const seen = await connect(t, [answer('NeedsLogin', null), answer('NeedsLogin', null), answer('Running', null), answer('Running', [host])])
  assert.deepEqual(seen, [
    'OPEN https://tailscale.com/download/windows',
    'OPEN tailscale-ipn.exe',
    'OPEN https://login.tailscale.com/admin/dns',
    `READY ${host}.`,
  ])
})
