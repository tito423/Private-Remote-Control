import fs from 'node:fs/promises'
import path from 'node:path'
import { createServiceAclProtector, protectPath, validOwnerSid } from './audit.mjs'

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

export async function protectLocalState(filename, config, { service = false, protect = createServiceAclProtector() } = {}) {
  if (service) {
    await protect(filename, { ownerSid: config.ownerSid, ownerRead: true })
    for (const directory of [config.runtime, config.desktop.state]) {
      await fs.mkdir(directory, { recursive: true, mode: 0o700 })
      await protect(directory, { ownerSid: config.ownerSid, directory: true })
    }
    // The app discovers the per-launch admin credential here. It receives read access
    // to this directory alone; server identity and pairing files stay SYSTEM/Admin-only.
    const channelDirectory = path.dirname(config.adminChannelFile)
    await fs.mkdir(channelDirectory, { recursive: true, mode: 0o700 })
    await protect(channelDirectory, { ownerSid: config.ownerSid, directory: true, ownerRead: true })
    return
  }
  await protectPath(filename, { strict: true })
  for (const directory of [config.runtime, config.desktop.state]) {
    await fs.mkdir(directory, { recursive: true, mode: 0o700 })
    await protectPath(directory, { strict: true })
  }
}

export function serviceConfig(config, { data, root, ownerSid }) {
  if (!validOwnerSid(ownerSid) || (config.ownerSid !== undefined && config.ownerSid !== ownerSid)) {
    throw new Error('Service configuration owner does not match the installed owner.')
  }
  return {
    ...config, ownerSid,
    runtime: path.join(data, 'runtime'),
    // Never use LocalSystem's file permissions for remote shares or execute a path from JSON.
    roots: [], disks: false, excluded: [root, data], ffmpeg: false, driveCredentials: false,
    admin: true, adminPipeId: undefined,
    adminChannelFile: path.join(data, 'channel', 'admin-channel.json'),
    desktop: {
      binary: path.join(root, 'app', 'PrivateRemoteControlDesktop.exe'),
      state: path.join(data, 'runtime', 'desktop', 'auth'),
      windows: config.desktop.windows,
    },
  }
}
