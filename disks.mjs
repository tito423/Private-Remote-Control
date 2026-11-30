import fs from 'node:fs/promises'
import path from 'node:path'
import { execFile } from 'node:child_process'
import { promisify } from 'node:util'

const execute = promisify(execFile)
const type = new Set(['Fixed','Removable','CDRom','Ram'])
const volumePath = /^[a-z]:\\$/i
const command = `
[Console]::OutputEncoding = [Text.UTF8Encoding]::new($false)
$result = @(
  foreach ($disk in [IO.DriveInfo]::GetDrives()) {
    if ($disk.IsReady -and $disk.DriveType.ToString() -in 'Fixed','Removable','CDRom','Ram') {
      $label = ''
      try { $label = $disk.VolumeLabel } catch {}
      [PSCustomObject]@{ base=$disk.RootDirectory.FullName; kind=$disk.DriveType.ToString(); label=$label }
    }
  }
)
ConvertTo-Json -InputObject $result -Compress
`

export function diskCatalog(enabled, read = readWindowsDisks) {
  let catalog = new Map()
  let expires = 0
  let active
  return async () => {
    if (!enabled || Date.now() < expires) return catalog
    if (!active) {
      active = (async () => {
        const disks = await read()
        const next = new Map()
        for (const disk of disks) {
          if (!type.has(disk.kind) || !volumePath.test(disk.base)) continue
          const letter = disk.base[0].toUpperCase()
          const id = 'disk-' + letter.toLowerCase()
          next.set(id, {
            id, base: disk.base, label: 'قرص \u200e' + letter + ':\u200e',
            detail: disk.label?.trim() || '', theme:'disk', writable:false, volume:true,
          })
        }
        catalog = next
        expires = Date.now() + 10000
        return catalog
      })()
    }
    try { return await active }
    finally { active = undefined }
  }
}

async function readWindowsDisks() {
  if (process.platform !== 'win32') return []
  const powershell = path.join(process.env.WINDIR ?? 'C:\\Windows','System32','WindowsPowerShell','v1.0','powershell.exe')
  const { stdout } = await execute(powershell,['-NoLogo','-NoProfile','-NonInteractive','-Command',command],{
    windowsHide:true, timeout:6000, encoding:'utf8', maxBuffer:128 * 1024,
  })
  const output = JSON.parse(stdout)
  const ready = []
  for (const entry of output) {
    if (!volumePath.test(entry.base)) continue
    try {
      const canonical = await fs.realpath(entry.base)
      if (volumePath.test(canonical)) ready.push({ ...entry, base:canonical })
    } catch {}
  }
  return ready
}
