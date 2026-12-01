import fs from 'node:fs/promises'
import path from 'node:path'
import { failure, chunkSize } from './files.mjs'

const scope = 'https://www.googleapis.com/auth/drive.file'
const tokenUrl = 'https://oauth2.googleapis.com/token'
const api = 'https://www.googleapis.com/drive/v3'
const upload = 'https://www.googleapis.com/upload/drive/v3/files?'
const uuid = /^[a-f0-9]{8}(-[a-f0-9]{4}){3}-[a-f0-9]{12}$/i

export function credentialsFile() {
  return process.env.LOCALAPPDATA ? path.join(process.env.LOCALAPPDATA, 'Private Remote Control', 'drive.json') : null
}

export async function tokenRequest(fields, network = fetch) {
  const response = await network(tokenUrl, {
    method: 'POST', redirect: 'error', body: new URLSearchParams(fields),
    signal: AbortSignal.timeout(20000),
  })
  if (!response.ok) throw failure(403, 'اربط حساب جوجل من اللابتوب من جديد.')
  return response.json()
}

export function driveSession(value) {
  try {
    const url = new URL(value)
    if (url.origin === 'https://www.googleapis.com' && url.pathname === '/upload/drive/v3/files' && url.searchParams.has('upload_id')) return url.href
  } catch {}
  throw failure(502, 'جوجل رجّع عنوان رفع غير صالح.')
}

async function googleError(response) {
  const reasons = await response.json().catch(() => ({}))
  const reason = reasons.error?.errors?.[0]?.reason
  if (reason === 'storageQuotaExceeded') throw failure(507, 'مساحة جوجل درايف خلصت.')
  if (response.status === 401) throw failure(403, 'اربط حساب جوجل من اللابتوب من جديد.')
  if (response.status === 403 && !['userRateLimitExceeded','rateLimitExceeded'].includes(reason)) {
    throw failure(403, 'جوجل رفض الرفع. راجع إذن جوجل درايف من اللابتوب.')
  }
  throw failure(502, 'الرفع لجوجل وقف. استكمله من عمليات النقل.')
}

export function makeDrive({ config, files, network = fetch }) {
  const credentials = config.driveCredentials ?? credentialsFile()
  const jobs = path.join(config.runtime, 'drive')
  const pending = new Set()
  let token
  let renewing

  async function auth() {
    const stat = credentials ? await fs.stat(credentials).catch(() => null) : null
    if (!stat?.isFile()) throw failure(409, 'اربط حساب جوجل من اللابتوب الأول.')
    if (token?.revision === stat.mtimeMs && token?.expires > Date.now()) return token.value
    if (renewing) return renewing
    renewing = (async () => {
      const saved = JSON.parse(await fs.readFile(credentials, 'utf8'))
      const result = await tokenRequest({
        grant_type: 'refresh_token', client_id: saved.clientId, client_secret: saved.clientSecret,
        refresh_token: saved.refreshToken,
      }, network)
      if (!result.access_token) throw failure(403, 'اربط حساب جوجل من اللابتوب من جديد.')
      token = { value: result.access_token, expires: Date.now() + (result.expires_in - 60) * 1000, revision: stat.mtimeMs }
      return token.value
    })()
    try { return await renewing }
    finally { renewing = undefined }
  }

  async function apiCall(url, options = {}) {
    return network(url, {
      ...options, redirect: 'manual', signal: AbortSignal.timeout(35000),
      headers: { Authorization: 'Bearer ' + await auth(), ...options.headers },
    })
  }

  async function persist(target, data) {
    const next = target + '.next'
    await fs.writeFile(next, JSON.stringify(data), { mode: 0o600 })
    await fs.rename(next, target)
  }

  async function sessionStatus(job) {
    const result = await network(driveSession(job.session), {
      method: 'PUT', redirect: 'manual', signal: AbortSignal.timeout(35000),
      headers: { 'Content-Length': '0', 'Content-Range': 'bytes */' + job.size }, body: Buffer.alloc(0),
    })
    if (result.status === 404 || result.status === 410) return null
    return stepResult(job, result)
  }

  async function stepResult(job, result) {
    if (result.ok) {
      const data = await result.json().catch(() => ({}))
      if (data.id !== job.driveId || String(data.size) !== String(job.size)) {
        throw failure(502, 'جوجل ما أكدش إن كل الملف وصل.')
      }
      return { complete: true, offset: job.size }
    }
    if (result.status === 308) {
      const range = result.headers.get('range')
      const match = /^bytes=0-(\d+)$/.exec(range ?? '')
      const offset = match ? Number(match[1]) + 1 : 0
      if (!Number.isSafeInteger(offset) || offset > job.size || (range && !match)) throw failure(502, 'جوجل رجّع حالة رفع غير صالحة.')
      return { complete: false, offset }
    }
    return googleError(result)
  }

  async function existing(job) {
    const result = await apiCall(api + '/files/' + encodeURIComponent(job.driveId) + '?fields=id,size,trashed')
    if (result.status === 404) return false
    if (!result.ok) await googleError(result)
    const data = await result.json()
    if (data.trashed || data.id !== job.driveId || String(data.size) !== String(job.size)) {
      throw failure(409, 'الملف المرفوع اتغير على درايف.')
    }
    return true
  }

  async function createSession(job) {
    const result = await apiCall(upload + 'uploadType=resumable&fields=id,size', {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json; charset=utf-8', 'X-Upload-Content-Length': String(job.size),
        'X-Upload-Content-Type': 'application/octet-stream',
      },
      body: JSON.stringify({ id: job.driveId, name: job.name }),
    })
    if (!result.ok) await googleError(result)
    return driveSession(result.headers.get('location'))
  }

  async function zeroFile(job) {
    const boundary = 'private-server-' + job.id
    const metadata = JSON.stringify({ id: job.driveId, name: job.name })
    const body = '--' + boundary + '\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n' + metadata
      + '\r\n--' + boundary + '\r\nContent-Type: application/octet-stream\r\n\r\n\r\n--' + boundary + '--'
    const result = await apiCall(upload + 'uploadType=multipart&fields=id,size', {
      method: 'POST', headers: { 'Content-Type': 'multipart/related; boundary=' + boundary }, body,
    })
    if (result.status === 409 && await existing(job)) return { offset: 0, complete: true }
    return stepResult(job, result)
  }

  async function manage(source, input) {
    const { id } = input
    if (typeof id !== 'string' || !uuid.test(id) || !Number.isSafeInteger(input.size) || input.size < 0
      || typeof input.name !== 'string' || input.name.trim() === '' || input.name.length > 255) {
      throw failure(400, 'بيانات الرفع لجوجل مش صالحة.')
    }
    if (pending.has(id)) throw failure(409, 'فيه جزء من الملف بيتنقل دلوقتي.')
    pending.add(id)
    try {
      await fs.mkdir(jobs, { recursive: true })
      const target = path.join(jobs, id + '.json')
      let job
      try { job = JSON.parse(await fs.readFile(target, 'utf8')) }
      catch (error) { if (error.code !== 'ENOENT') throw error }
      const required = source === 'laptop' ? ['root','path','version','size','name'] : ['size','name']
      if (job && (job.source !== source || required.some((key) => job[key] !== input[key]))) {
        throw failure(409, 'الرفع ده مربوط بملف تاني.')
      }
      if (job?.complete) return { complete: true, offset: job.size }
      let file
      if (source === 'laptop') {
        file = await files.resolve(input.root, input.path)
        if (!file.stat.isFile() || file.name !== input.name || files.version(file.stat) !== input.version || file.stat.size !== input.size) {
          throw failure(409, 'الملف على اللاب اتغير. اختاره من جديد.')
        }
      }
      if (!job) {
        const ids = await apiCall(api + '/files/generateIds?count=1&space=drive&type=files')
        if (!ids.ok) await googleError(ids)
        const data = await ids.json()
        if (!/^[a-zA-Z0-9_-]+$/.test(data.ids?.[0] ?? '')) throw failure(502, 'جوجل مرجّعش رقم للملف.')
        job = { id, source, driveId: data.ids[0] }
        for (const key of required) job[key] = input[key]
        await persist(target, job)
      }
      let state = job.session ? await sessionStatus(job) : null
      if (!state) {
        if (await existing(job)) state = { offset: job.size, complete: true }
        else if (job.size === 0) state = await zeroFile(job)
        else {
          job.session = await createSession(job)
          await persist(target, job)
          state = { offset: 0, complete: false }
        }
      }
      if (state.complete) {
        job.complete = true
        delete job.session
        await persist(target, job)
        return state
      }
      if (source === 'phone') return { ...state, session: job.session }
      const buffer = Buffer.alloc(Math.min(chunkSize, job.size - state.offset))
      if (buffer.length === 0) throw failure(502, 'جوجل ما أكدش اكتمال الرفع.')
      const handle = await fs.open(file.target, 'r')
      try {
        if (files.version(await handle.stat()) !== job.version) throw failure(409, 'الملف على اللاب اتغير.')
        let read = 0
        while (read < buffer.length) {
          const result = await handle.read(buffer, read, buffer.length - read, state.offset + read)
          if (!result.bytesRead) throw failure(409, 'الملف على اللاب اتغير.')
          read += result.bytesRead
        }
        if (files.version(await handle.stat()) !== job.version) throw failure(409, 'الملف على اللاب اتغير.')
      } finally { await handle.close() }
      const sent = await network(driveSession(job.session), {
        method: 'PUT', redirect: 'manual', signal: AbortSignal.timeout(90000),
        headers: {
          'Content-Length': String(buffer.length),
          'Content-Range': 'bytes ' + state.offset + '-' + (state.offset + buffer.length - 1) + '/' + job.size,
          'Content-Type': 'application/octet-stream',
        },
        body: buffer,
      })
      const advanced = await stepResult(job, sent)
      if (advanced.complete) {
        job.complete = true
        delete job.session
        await persist(target, job)
      }
      return advanced
    } finally { pending.delete(id) }
  }

  return {
    ready: async () => Boolean(credentials && (await fs.stat(credentials).catch(() => null))?.isFile()),
    phone: (input) => manage('phone', input),
    laptop: (input) => manage('laptop', input),
  }
}

export { scope }
