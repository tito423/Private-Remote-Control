import fs from 'node:fs/promises'
import path from 'node:path'
import { spawn, execFile } from 'node:child_process'
import { promisify } from 'node:util'
import { createHash, randomUUID } from 'node:crypto'
import { failure } from './files.mjs'

const exec = promisify(execFile)

async function isFile(candidate) {
  if (!candidate) return false
  try { return (await fs.stat(candidate)).isFile() } catch { return false }
}

export async function findFfmpeg(configured) {
  const candidates = [
    configured,
    process.env.PRIVATE_SERVER_FFMPEG,
    'C:\\Program Files\\ShareX\\ffmpeg.exe',
    'C:\\Program Files\\ffmpeg\\bin\\ffmpeg.exe',
    'C:\\ffmpeg\\bin\\ffmpeg.exe',
  ].filter(Boolean)
  for (const candidate of candidates) {
    if (await isFile(candidate)) return candidate
  }
  try {
    const cmd = process.platform === 'win32' ? 'where.exe' : 'which'
    const { stdout } = await exec(cmd, ['ffmpeg'], { windowsHide: true, timeout: 3000 })
    const first = stdout.split(/\r?\n/).map((line) => line.trim()).find(Boolean)
    if (first && await isFile(first)) return first
  } catch {}
  return null
}

export function makeMedia({ ffmpegPath } = {}) {
  let resolved = ffmpegPath === undefined ? undefined : (ffmpegPath || null)
  let activeStreams = 0
  const MAX_CONCURRENT = 3

  async function binary() {
    if (resolved === undefined) resolved = await findFfmpeg()
    return resolved
  }

  async function ready() {
    return Boolean(await binary())
  }

  async function streamTranscode(request, response, filePath, { start = 0, audioIndex = -1, audioOnly = false } = {}) {
    const exe = await binary()
    if (!exe) throw failure(503, 'تحويل الصوت المباشر مش متاح على اللاب (ffmpeg غير موجود).')
    if (!Number.isFinite(start) || start < 0 || start > 86400 * 7) throw failure(400, 'موضع البداية غير صالح.')
    if (!Number.isInteger(audioIndex) || audioIndex < -1 || audioIndex > 32) throw failure(400, 'رقم مسار الصوت غير صالح.')
    if (activeStreams >= MAX_CONCURRENT) throw failure(429, 'في جلسات تحويل شغّالة دلوقتي. استنى لحظة.')

    const args = ['-hide_banner', '-loglevel', 'error', '-nostdin']
    if (start > 0.05) args.push('-ss', start.toFixed(3))
    args.push('-i', filePath)
    if (audioOnly) {
      args.push('-vn', '-map', audioIndex >= 0 ? `0:a:${audioIndex}` : '0:a:0?')
      args.push('-c:a', 'aac', '-b:a', '192k', '-ac', '2', '-f', 'adts', 'pipe:1')
    } else {
      args.push('-map', '0:v:0?')
      args.push('-map', audioIndex >= 0 ? `0:a:${audioIndex}` : '0:a:0?')
      args.push('-map', '0:s?')
      args.push('-c:v', 'copy', '-c:a', 'aac', '-b:a', '192k', '-ac', '2', '-c:s', 'copy')
      args.push('-f', 'matroska', '-live', '1', 'pipe:1')
    }

    activeStreams++
    const child = spawn(exe, args, { windowsHide: true, stdio: ['ignore', 'pipe', 'pipe'] })
    let closed = false
    const cleanup = () => {
      if (closed) return
      closed = true
      activeStreams = Math.max(0, activeStreams - 1)
      if (child.exitCode === null) {
        try { child.kill('SIGKILL') } catch {}
      }
    }
    request.once('close', cleanup)
    response.once('close', cleanup)
    child.once('exit', cleanup)
    child.once('error', cleanup)

    // Drain stderr silently (never log file paths or user secrets)
    child.stderr.resume()

    const firstChunk = await new Promise((resolve, reject) => {
      const timeout = setTimeout(() => {
        cleanup()
        reject(failure(504, 'تجهيز تحويل الصوت اتأخر.'))
      }, 15000)
      child.stdout.once('data', (chunk) => {
        clearTimeout(timeout)
        resolve(chunk)
      })
      child.stdout.once('end', () => {
        clearTimeout(timeout)
        reject(failure(422, 'تعذّر تحويل مسار الصوت للملف ده.'))
      })
      child.once('error', () => {
        clearTimeout(timeout)
        reject(failure(500, 'تعذّر تشغيل محوّل الصوت.'))
      })
    })

    if (response.destroyed) { cleanup(); return }
    response.writeHead(200, {
      'Content-Type': audioOnly ? 'audio/aac' : 'video/x-matroska',
      'Cache-Control': 'private, no-store',
      'X-Transcoded-Audio': 'aac',
    })
    if (request.method === 'HEAD') {
      response.end()
      cleanup()
      return
    }
    response.write(firstChunk)
    await new Promise((resolve) => {
      child.stdout.pipe(response)
      child.stdout.once('end', resolve)
      child.stdout.once('error', resolve)
      response.once('close', resolve)
    })
    cleanup()
  }

  // ---- thumbnails: small cached JPEGs so the phone never downloads a full photo for a grid cell ----
  const THUMB_MAX_RUNNING = 2
  const THUMB_MAX_WAITING = 48
  const THUMB_MAX_BYTES = 512 * 1024
  // Decode standalone media only. A filename extension is not a reliable demuxer check.
  const THUMB_DEMUXERS = [
    'jpeg_pipe', 'png_pipe', 'apng', 'webp_pipe', 'webp_anim', 'gif', 'gif_pipe',
    'bmp_pipe', 'tiff_pipe', 'jpegxl_pipe', 'jpegxl_anim',
    'mov', 'mp4', 'm4a', '3gp', '3g2', 'mj2', 'heif', 'avif', 'm4v',
    'matroska', 'webm', 'avi', 'mpeg', 'mpegvideo', 'mpegts', 'mpegtsraw', 'asf', 'flv', 'rm',
  ].join(',')
  let thumbRunning = 0
  const thumbQueue = []
  const thumbInFlight = new Map()

  function runThumbFfmpeg(exe, filePath, seek) {
    return new Promise((resolve) => {
      const args = ['-hide_banner', '-loglevel', 'error', '-nostdin']
      if (seek) args.push('-ss', '2')
      args.push('-protocol_whitelist', 'file', '-format_whitelist', THUMB_DEMUXERS,
        '-i', filePath, '-frames:v', '1',
        '-vf', 'scale=320:320:force_original_aspect_ratio=decrease',
        '-q:v', '6', '-f', 'image2', '-vcodec', 'mjpeg', 'pipe:1')
      const child = spawn(exe, args, { windowsHide: true, stdio: ['ignore', 'pipe', 'ignore'] })
      const chunks = []
      let size = 0
      const timer = setTimeout(() => child.kill(), 15000)
      child.stdout.on('data', (chunk) => {
        size += chunk.length
        if (size > THUMB_MAX_BYTES) child.kill()
        else chunks.push(chunk)
      })
      child.on('error', () => { clearTimeout(timer); resolve(null) })
      child.on('close', (code) => {
        clearTimeout(timer)
        resolve(code === 0 && size > 0 && size <= THUMB_MAX_BYTES ? Buffer.concat(chunks) : null)
      })
    })
  }

  async function withThumbSlot(task) {
    if (thumbRunning >= THUMB_MAX_RUNNING) {
      if (thumbQueue.length >= THUMB_MAX_WAITING) throw failure(429, 'معاينات كتير في نفس الوقت. استنى لحظة.')
      await new Promise((resolve) => thumbQueue.push(resolve))
    }
    thumbRunning++
    try { return await task() } finally {
      thumbRunning--
      const next = thumbQueue.shift()
      if (next) next()
    }
  }

  async function thumbnail(filePath, cacheDir, version, kind) {
    const exe = await binary()
    if (!exe) throw failure(503, 'المعاينة مش متاحة على اللاب (ffmpeg غير موجود).')
    const key = createHash('sha256').update(filePath + '\0' + version).digest('hex').slice(0, 40)
    const cached = path.join(cacheDir, key + '.jpg')
    try { return await fs.readFile(cached) } catch {}
    if (thumbInFlight.has(key)) return thumbInFlight.get(key)
    const job = withThumbSlot(async () => {
      let jpg = await runThumbFfmpeg(exe, filePath, kind === 'video')
      if (!jpg && kind === 'video') jpg = await runThumbFfmpeg(exe, filePath, false)
      if (!jpg) throw failure(422, 'تعذّر عمل معاينة للملف ده.')
      await fs.mkdir(cacheDir, { recursive: true })
      const holding = cached + '.' + randomUUID() + '.part'
      await fs.writeFile(holding, jpg)
      await fs.rename(holding, cached).catch(() => fs.unlink(holding).catch(() => {}))
      return jpg
    })
    thumbInFlight.set(key, job)
    try { return await job } finally { thumbInFlight.delete(key) }
  }

  return { ready, streamTranscode, thumbnail }
}
