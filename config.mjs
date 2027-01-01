import { existsSync, statSync } from 'node:fs'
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

const isFolder = (target) => {
  try { return statSync(target).isDirectory() } catch { return false }
}

// Only folders that ordinary users cannot write to, because the service runs this program as LocalSystem.
function adminOnlyFfmpeg(programFiles = process.env.ProgramFiles) {
  if (!programFiles) return false
  return [path.join(programFiles, 'ShareX', 'ffmpeg.exe'), path.join(programFiles, 'ffmpeg', 'bin', 'ffmpeg.exe')]
    .find((candidate) => existsSync(candidate)) ?? false
}

export function serviceConfig(config, { data, root, ownerSid, programFiles }) {
  if (!validOwnerSid(ownerSid) || (config.ownerSid !== undefined && config.ownerSid !== ownerSid)) {
    throw new Error('Service configuration owner does not match the installed owner.')
  }
  return {
    ...config, ownerSid,
    runtime: path.join(data, 'runtime'),
    // A trusted phone already controls the whole desktop as LocalSystem, so it may also use the
    // owner's folders and drives (server.mjs refuses files to untrusted phones in service mode).
    // The program's own folders, keys and pairing state stay hidden. A missing folder is skipped
    // so it can never stop the server. No program path is taken from the JSON.
    roots: (Array.isArray(config.roots) ? config.roots : []).filter((item) => path.isAbsolute(item?.path ?? '') && isFolder(item.path)),
    disks: config.disks === true,
    excluded: [root, data, path.dirname(root), path.dirname(data)],
    ffmpeg: adminOnlyFfmpeg(programFiles), driveCredentials: false,
    // The Laptop Health bridge is a fixed folder; the JSON must not point LocalSystem elsewhere.
    healthBridge: undefined,
    admin: true, adminPipeId: undefined,
    adminChannelFile: path.join(data, 'channel', 'admin-channel.json'),
    desktop: {
      binary: path.join(root, 'app', 'PrivateRemoteControlDesktop.exe'),
      state: path.join(data, 'runtime', 'desktop', 'auth'),
      windows: config.desktop.windows,
      ...(config.desktop.test === true ? { test: true } : {}),
    },
  }
}
