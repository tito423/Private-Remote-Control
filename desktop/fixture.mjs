import fs from 'node:fs'
import path from 'node:path'

const media = process.argv[2]
const inputLog = process.argv[3]
const mode = process.argv[4]

const MAX_TEXT_BYTES = 1024 * 1024
const MAX_IMAGE_BYTES = 10 * 1024 * 1024
const PNG_SIG = Buffer.from([0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A])

// Temp file next to inputLog to emulate a persistent Windows clipboard across invocations
function clipFile() {
  if (!inputLog || inputLog === '-') return null
  return path.join(path.dirname(inputLog), 'mock-clipboard.json')
}

function readMockClip() {
  const file = clipFile()
  if (!file) return { seq: 1, kind: 'empty', text: '', bytes: 0 }
  try {
    return JSON.parse(fs.readFileSync(file, 'utf8'))
  } catch {
    return { seq: 1, kind: 'empty', text: '', bytes: 0 }
  }
}

function writeMockClip(next) {
  const file = clipFile()
  const prev = readMockClip()
  const record = { ...next, seq: (prev.seq || 0) + 1 }
  if (file) fs.writeFileSync(file, JSON.stringify(record))
  return record
}

if (mode === 'screens') {
  process.stdout.write(JSON.stringify([
    { id: 0, width: 1280, height: 720, x: 0, y: 0, primary: true },
    { id: 1, width: 1920, height: 1080, x: 1280, y: 0, primary: false },
  ]))
} else if (mode === 'clipboard-get') {
  const since = Number(process.argv[5] || 0)
  const clip = readMockClip()
  if (since > 0 && since === clip.seq) {
    process.stdout.write(JSON.stringify({ seq: clip.seq, unchanged: true }))
  } else {
    process.stdout.write(JSON.stringify(clip))
  }
} else if (mode === 'clipboard-set') {
  const chunks = []
  let total = 0
  process.stdin.on('data', (chunk) => {
    total += chunk.length
    if (total > MAX_TEXT_BYTES) process.exit(4)
    chunks.push(chunk)
  })
  process.stdin.on('end', () => {
    const raw = Buffer.concat(chunks)
    const text = raw.toString('utf8')
    const saved = writeMockClip({ kind: text.length ? 'text' : 'empty', text, bytes: raw.length })
    process.stdout.write(JSON.stringify({ ok: true, seq: saved.seq, kind: 'text', bytes: raw.length }))
  })
} else if (mode === 'clipboard-set-image') {
  const chunks = []
  let total = 0
  process.stdin.on('data', (chunk) => {
    total += chunk.length
    if (total > MAX_IMAGE_BYTES) process.exit(4)
    chunks.push(chunk)
  })
  process.stdin.on('end', () => {
    const raw = Buffer.concat(chunks)
    if (raw.length < PNG_SIG.length || !raw.subarray(0, PNG_SIG.length).equals(PNG_SIG)) process.exit(4)
    const saved = writeMockClip({
      kind: 'image',
      mime: 'image/png',
      imageBase64: raw.toString('base64'),
      bytes: raw.length,
    })
    process.stdout.write(JSON.stringify({ ok: true, seq: saved.seq, kind: 'image', bytes: raw.length }))
  })
} else if (mode === 'screenshot') {
  // Minimal valid 1x1 PNG
  const minimalPng = Buffer.from(
    'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII=',
    'base64',
  )
  process.stdout.write(minimalPng)
} else if (mode === 'audio') {
  // 8-byte PCM header: 48000 Hz, 2 channels, 16-bit LE
  const header = Buffer.alloc(8)
  header.writeUInt32BE(48000, 0)
  header.writeUInt16BE(2, 4)
  header.writeUInt16BE(16, 6)
  process.stdout.write(header)
  // 20ms frame of 48kHz stereo 16-bit PCM = 3840 bytes
  const pcm = Buffer.alloc(3840)
  for (let i = 0; i < 960; i++) {
    const v = Math.round(Math.sin((2 * Math.PI * 440 * i) / 48000) * 8000)
    pcm.writeInt16LE(v, i * 4)
    pcm.writeInt16LE(v, i * 4 + 2)
  }
  const timer = setInterval(() => {
    try { process.stdout.write(pcm) } catch { clearInterval(timer); process.exit(0) }
  }, 20)
  process.stdin.on('end', () => { clearInterval(timer); process.exit(0) })
  process.stdout.on('error', () => { clearInterval(timer); process.exit(0) })
} else if (mode === 'stream') {
  const content = media === '-' ? Buffer.from('private-server-test-frame') : fs.readFileSync(media)
  const header = Buffer.alloc(4)
  header.writeUInt32BE(content.length)
  const frames = Buffer.concat([header, content])
  process.stdout.write(Buffer.alloc(4))
  const start = Date.now()
  const timer = setInterval(() => {
    const elapsed = Date.now() - start
    if (elapsed < 1400 || (elapsed >= 7500 && elapsed < 11500)) process.stdout.write(Buffer.alloc(4))
    else process.stdout.write(frames)
  }, 650)
  process.stdin.on('data', (data) => { if (inputLog !== '-') fs.appendFileSync(inputLog, data) })
  process.stdin.on('end', () => clearInterval(timer))
  process.stdout.on('error', () => process.exit(0))
}
