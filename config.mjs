import fs from 'node:fs/promises'
import path from 'node:path'
import { protectPath } from './audit.mjs'

/** A plain one-line name: no control, bidi-override or zero-width characters. Returns null when invalid. */
export function cleanLaptopName(value) {
  if (typeof value !== 'string') return null
  const name = value.normalize('NFC').trim().replace(/ +/g, ' ')
  if (!name || [...name].length > 60 || /[\p{Cc}\p{Cf}\p{Cs}\p{Co}\p{Zl}\p{Zp}]/u.test(name)) return null
  return name
}

const validPort = (value) => Number.isInteger(value) && value > 0 && value <= 65535

export async function readLocalConfig(filename) {
  const config = JSON.parse(await fs.readFile(filename, 'utf8'))
  const tailnet = config.tailscale
  if (!validPort(config.port) || !validPort(tailnet?.port) ||
      !/^[a-z0-9-]+\.[a-z0-9-]+\.ts\.net$/i.test(tailnet.host ?? '') ||
      typeof tailnet.login !== 'string' || !tailnet.login.trim() ||
      tailnet.login === 'you@example.invalid' || !Array.isArray(config.roots)) {
    throw new Error('Run scripts/setup.ps1 to configure this installation.')
  }
  const directory = path.dirname(filename)
  config.runtime = path.resolve(directory, config.runtime ?? 'runtime')
  config.desktop ??= {}
  config.desktop.state = path.resolve(directory, config.desktop.state ?? 'runtime/desktop/auth')
  if (config.desktop.binary) config.desktop.binary = path.resolve(directory, config.desktop.binary)
  config.local = false
  config.demo = false
  config.skipTailscaleProbe = false
  return config
}

export async function protectLocalState(filename, config) {
  await protectPath(filename, { strict: true })
  for (const directory of [config.runtime, config.desktop.state]) {
    await fs.mkdir(directory, { recursive: true, mode: 0o700 })
    await protectPath(directory, { strict: true })
  }
}
