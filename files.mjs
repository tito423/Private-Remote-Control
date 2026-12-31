import fs from 'node:fs/promises'
import path from 'node:path'
import { constants, createReadStream } from 'node:fs'
import { createHash, randomUUID } from 'node:crypto'
import { diskCatalog } from './disks.mjs'

const storageName = '.bayt-files'
const idPattern = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i
export const chunkSize = 8 * 1024 * 1024
export const textLimit = 1024 * 1024
const nameCollator = new Intl.Collator('ar', { numeric: true })
const allowedKinds = new Set(['', 'folder', 'image', 'video', 'audio', 'text', 'pdf', 'file'])
const subtitleExtensions = new Set(['srt', 'ass', 'ssa', 'vtt'])
// Windows can return EINVAL from lstat for locked system files, so skip them in listings.
const UNREADABLE_ENTRY_CODES = new Set(['EACCES', 'EPERM', 'EBUSY', 'EINVAL'])

export function failure(status, message, details = null) {
  return Object.assign(new Error(message), details ? { status, details } : { status })
}

export const type = (name) => {
  const extension = path.extname(name).slice(1).toLowerCase()
  const match = [
    ['image', { jpg:'image/jpeg', jpeg:'image/jpeg', png:'image/png', webp:'image/webp', gif:'image/gif', avif:'image/avif',
      bmp:'image/bmp', heic:'image/heic', heif:'image/heif', tiff:'image/tiff', tif:'image/tiff', jxl:'image/jxl' }],
    ['video', { mp4:'video/mp4', m4v:'video/mp4', mov:'video/quicktime', webm:'video/webm', mkv:'video/x-matroska',
      avi:'video/x-msvideo', mpg:'video/mpeg', mpeg:'video/mpeg', wmv:'video/x-ms-wmv', m2ts:'video/mp2t', ts:'video/mp2t',
      flv:'video/x-flv', '3gp':'video/3gpp', '3g2':'video/3gpp2', asf:'video/x-ms-asf', vob:'video/mpeg', rmvb:'video/vnd.rn-realvideo' }],
    ['audio', { mp3:'audio/mpeg', m4a:'audio/mp4', aac:'audio/aac', ogg:'audio/ogg', opus:'audio/ogg', wav:'audio/wav', flac:'audio/flac',
      wma:'audio/x-ms-wma', ac3:'audio/ac3', eac3:'audio/eac3', dts:'audio/vnd.dts', amr:'audio/amr', ape:'audio/ape', aiff:'audio/aiff', aif:'audio/aiff',
      alac:'audio/mp4', caf:'audio/x-caf', dsf:'audio/dsf', wv:'audio/wavpack' }],
    ['pdf', { pdf: 'application/pdf' }],
    ['text', Object.fromEntries('txt md csv json log ini yaml yml tsv srt vtt ass ssa xml'.split(' ').map((ext) => [ext, 'text/plain; charset=utf-8']))],
  ].find(([, extensions]) => Object.hasOwn(extensions, extension))
  return { kind: match?.[0] ?? 'file', mime: match?.[1][extension] ?? 'application/octet-stream', extension }
}

function safeName(name) {
  if (typeof name !== 'string' || !name || name.length > 255 || /[<>:"/\\|?*\x00-\x1f]/.test(name)
    || /[. ]$/.test(name) || /^\s/.test(name) || /^(con|aux|nul|prn|com[1-9¹²³]|lpt[1-9¹²³])(\s*\.|$)/i.test(name)
    || name.toLowerCase() === storageName) {
    throw failure(400, 'الاسم ده مينفعش يتستخدم.')
  }
  return name
}

function segments(relative) {
  if (typeof relative !== 'string' || relative.length > 30000) throw failure(400, 'المسار غير صالح.')
  return relative ? relative.split('/').map(safeName) : []
}

async function exists(target) {
  try { return await fs.lstat(target) }
  catch (error) { if (error.code !== 'ENOENT') throw error }
}

async function statListingEntry(target) {
  try { return await exists(target) }
  catch (error) { if (!UNREADABLE_ENTRY_CODES.has(error.code)) throw error }
}

function inside(root, candidate) {
  const relative = path.relative(root, candidate)
  return relative !== '..' && !relative.startsWith('..' + path.sep) && !path.isAbsolute(relative)
}

async function child(parent, name) {
  const target = path.join(parent, name)
  if (await exists(target)) throw failure(409, 'فيه ملف أو مجلد بنفس الاسم.')
  return target
}

async function noReplace(source, destination) {
  await fs.link(source, destination)
  await fs.unlink(source)
}

async function publishFile(source, destination, keepSource = false) {
  try { await fs.link(source, destination) }
  catch (error) {
    if (!['EPERM', 'ENOTSUP', 'EOPNOTSUPP', 'EXDEV', 'EINVAL', 'ENOSYS'].includes(error.code)) throw error
    await fs.copyFile(source, destination, constants.COPYFILE_EXCL)
  }
  if (!keepSource) await fs.unlink(source)
}

async function sameData(first, second) {
  const [one, two] = await Promise.all([exists(first), exists(second)])
  if (!one?.isFile() || !two?.isFile() || one.size !== two.size) return false
  if (one.ino !== 0 && one.ino === two.ino && one.dev === two.dev) return true
  async function hash(filename) {
    const output = createHash('sha256')
    for await (const data of createReadStream(filename)) output.update(data)
    return output.digest('hex')
  }
  return await hash(first) === await hash(second)
}

export async function makeFiles(config) {
  const excluded = (config.excluded ?? []).map((item) => path.resolve(item))
  const hidden = (target) => excluded.some((location) => inside(location, target))
  const protectedTree = (target) => excluded.some((location) => inside(target, location) || inside(location, target))
  const catalog = diskCatalog(config.disks)
  const roots = new Map()
  for (const item of config.roots) {
    if (!/^[a-z0-9-]+$/.test(item.id) || /^disk-[a-z]$/.test(item.id) || roots.has(item.id) || !path.isAbsolute(item.path)) {
      throw new Error('Invalid root configuration')
    }
    const base = await fs.realpath(item.path)
    if (!(await fs.stat(base)).isDirectory() || hidden(base)) throw new Error('Root must be a shared folder')
    if ([...roots.values()].some((root) => inside(root.base, base) || inside(base, root.base))) {
      throw new Error('Shared folders must not overlap')
    }
    roots.set(item.id, { id: item.id, label: item.label, theme: item.theme ?? 'folder', base,
      volume: item.volume === true, detail: item.detail, writable: !item.volume && item.writable !== false })
  }
  const runtime = path.resolve(config.runtime)
  await fs.mkdir(runtime, { recursive: true })
  const pending = new Map()
  const dirCache = new Map()
  const MAX_CACHE = 8
  let mutationEpoch = 0

  function invalidateCache() {
    mutationEpoch++
    dirCache.clear()
  }

  function cacheGet(key, mtimeMs) {
    const entry = dirCache.get(key)
    if (!entry || entry.mtimeMs !== mtimeMs || entry.epoch !== mutationEpoch) return null
    // Refresh LRU order
    dirCache.delete(key)
    dirCache.set(key, entry)
    return entry
  }

  function cacheSet(key, entry) {
    if (dirCache.has(key)) dirCache.delete(key)
    else if (dirCache.size >= MAX_CACHE) {
      const oldest = dirCache.keys().next().value
      dirCache.delete(oldest)
    }
    dirCache.set(key, entry)
  }

  async function lock(key, work) {
    const previous = pending.get(key) ?? Promise.resolve()
    if (key !== 'files' && pending.has(key)) throw failure(409, 'استنى الجزء اللي بيتنقل يخلص.')
    const operation = previous.catch(() => {}).then(work)
    pending.set(key, operation)
    try { return await operation }
    finally { if (pending.get(key) === operation) pending.delete(key) }
  }

  function isWritable(root, trusted = false) {
    return root.volume ? trusted === true : root.writable === true
  }

  async function getRoot(id, write = false, trusted = false) {
    const root = roots.get(id) ?? (typeof id === 'string' && /^disk-[a-z]$/.test(id) ? (await catalog()).get(id) : undefined)
    if (!root) throw failure(404, 'المجلد مش متاح.')
    if (write && !isWritable(root, trusted)) throw failure(403, 'المجلد ده للقراءة بس.')
    return root
  }

  async function resolve(id, relative, { write = false, directory = false, trusted = false } = {}) {
    const root = await getRoot(id, write, trusted)
    const parts = segments(relative)
    let target = root.base
    let stat = await fs.lstat(target)
    if (stat.isSymbolicLink() || path.relative(root.base, await fs.realpath(target)) !== '') {
      throw failure(403, 'المجلد الأساسي اتغير.')
    }
    for (const part of parts) {
      target = path.join(target, part)
      if (hidden(target)) throw failure(404, 'المجلد مش متاح.')
      stat = await fs.lstat(target)
      if (stat.isSymbolicLink()) throw failure(403, 'الاختصارات خارج المشاركة.')
    }
    const canonical = await fs.realpath(target)
    if (!inside(root.base, canonical)) throw failure(403, 'المسار خارج المشاركة.')
    if (hidden(canonical)) throw failure(404, 'المجلد مش متاح.')
    if (directory && !stat.isDirectory()) throw failure(400, 'اختار مجلد.')
    return { root, target: canonical, stat, parts, name: parts.length ? path.basename(canonical) : undefined }
  }

  function describe(name, stat, relative, root, trusted = false) {
    const directory = stat.isDirectory()
    return {
      name, root: root.id, path: relative, size: directory ? null : stat.size, modified: stat.mtimeMs, version: version(stat),
      kind: directory ? 'folder' : type(name).kind, extension: directory ? '' : type(name).extension, writable: isWritable(root, trusted),
    }
  }

  const version = (stat) => `"${stat.size}-${stat.mtimeMs}-${stat.ino}"`

  async function scanDirectory(id, relative = '') {
    const { root, target, stat: dirStat } = await resolve(id, relative, { directory: true })
    const cacheKey = root.id + '\0' + target
    const cached = cacheGet(cacheKey, dirStat.mtimeMs)
    if (cached) return { root, target, entries: cached.entries, counts: cached.counts }

    const directory = await fs.opendir(target)
    const names = []
    try {
      for await (const entry of directory) {
        if (!entry.isDirectory() && !entry.isFile()) continue
        try { safeName(entry.name) } catch { continue }
        const candidate = path.join(target, entry.name)
        if (hidden(candidate)) continue
        names.push(entry.name)
        if (names.length % 512 === 0) await new Promise((resolveTick) => setImmediate(resolveTick))
      }
    } catch (error) {
      await directory.close().catch(() => {})
      throw error
    }

    const entries = []
    const counts = { all: 0, folder: 0, image: 0, video: 0, audio: 0 }
    const BATCH = 64
    for (let i = 0; i < names.length; i += BATCH) {
      const slice = names.slice(i, i + BATCH)
      const stats = await Promise.all(slice.map(async (name) => {
        const candidate = path.join(target, name)
        const stat = await statListingEntry(candidate)
        return { name, stat }
      }))
      for (const { name, stat } of stats) {
        if (!stat || stat.isSymbolicLink()) continue
        const item = describe(name, stat, [relative, name].filter(Boolean).join('/'), root)
        entries.push({ item, lower: name.toLowerCase() })
        counts.all++
        if (item.kind === 'folder') counts.folder++
        else if (item.kind === 'image') counts.image++
        else if (item.kind === 'video') counts.video++
        else if (item.kind === 'audio') counts.audio++
      }
      if ((i + BATCH) % 256 === 0) await new Promise((resolveTick) => setImmediate(resolveTick))
    }

    entries.sort((a, b) => Number(b.item.kind === 'folder') - Number(a.item.kind === 'folder')
      || nameCollator.compare(a.item.name, b.item.name))
    cacheSet(cacheKey, { mtimeMs: dirStat.mtimeMs, epoch: mutationEpoch, entries, counts })
    return { root, target, entries, counts }
  }

  async function list(id, relative = '', { trusted = false } = {}) {
    const { root, entries } = await scanDirectory(id, relative)
    const writable = isWritable(root, trusted)
    return entries.map((entry) => entry.item.writable === writable ? entry.item : { ...entry.item, writable })
  }

  function sectionLabel(item, sort) {
    if (sort === 'date') {
      const date = new Date(item.modified || 0)
      return `${date.getUTCFullYear()}-${String(date.getUTCMonth() + 1).padStart(2, '0')}`
    }
    if (sort === 'size') {
      const s = item.size ?? 0
      if (item.kind === 'folder') return 'مجلد'
      if (s >= 1024 * 1024 * 1024) return 'GB+'
      if (s >= 100 * 1024 * 1024) return '100MB+'
      if (s >= 10 * 1024 * 1024) return '10MB+'
      if (s >= 1024 * 1024) return '1MB+'
      return '<1MB'
    }
    const ch = (item.name || '#').trim().charAt(0).toUpperCase()
    if (!ch) return '#'
    if (/^[0-9]$/.test(ch)) return '#'
    return ch
  }

  async function listPage(id, relative = '', options = {}) {
    const kind = typeof options.kind === 'string' ? options.kind.trim().toLowerCase() : ''
    if (!allowedKinds.has(kind)) throw failure(400, 'نوع التصفية غير صالح.')
    const query = typeof options.query === 'string' ? options.query.trim().slice(0, 200).toLowerCase() : ''
    const sort = ['name', 'date', 'size'].includes(options.sort) ? options.sort : 'name'
    const dir = options.dir === 'desc' ? -1 : options.dir === 'asc' ? 1 : (sort === 'name' ? 1 : -1)
    const rawLimit = Number(options.limit)
    const limit = Number.isFinite(rawLimit) && rawLimit > 0 ? Math.min(500, Math.max(1, Math.floor(rawLimit))) : 200
    const rawCursor = Number(options.cursor)
    const cursor = Number.isFinite(rawCursor) && rawCursor >= 0 ? Math.floor(rawCursor) : 0

    const { root, entries, counts } = await scanDirectory(id, relative)
    const writable = isWritable(root, options.trusted === true)
    let matched
    if (!kind && !query) {
      matched = entries
    } else {
      matched = []
      for (let i = 0; i < entries.length; i++) {
        const entry = entries[i]
        if (kind && entry.item.kind !== kind) continue
        if (query && !entry.lower.includes(query)) continue
        matched.push(entry)
      }
    }

    let ordered = matched
    if (sort !== 'name' || dir !== 1) {
      ordered = matched.slice().sort((a, b) => {
        const folderDiff = Number(b.item.kind === 'folder') - Number(a.item.kind === 'folder')
        if (folderDiff) return folderDiff
        if (sort === 'date') return ((a.item.modified ?? 0) - (b.item.modified ?? 0)) * dir || nameCollator.compare(a.item.name, b.item.name)
        if (sort === 'size') return ((a.item.size ?? 0) - (b.item.size ?? 0)) * dir || nameCollator.compare(a.item.name, b.item.name)
        return nameCollator.compare(a.item.name, b.item.name) * dir
      })
    }

    const total = entries.length
    const filtered = ordered.length
    const start = Math.min(cursor, filtered)
    const end = Math.min(start + limit, filtered)
    const items = ordered.slice(start, end).map((entry) =>
      entry.item.writable === writable ? entry.item : { ...entry.item, writable })
    const hasMore = end < filtered
    const nextCursor = hasMore ? end : null

    const index = []
    if (cursor === 0 && filtered > 0) {
      let lastLabel = null
      const step = Math.max(1, Math.floor(filtered / 2000))
      for (let i = 0; i < filtered; i += step) {
        const label = sectionLabel(ordered[i].item, sort)
        if (label !== lastLabel) {
          index.push({ label, offset: i })
          lastLabel = label
          if (index.length >= 64) break
        }
      }
    }

    return { items, total, filtered, counts, cursor: start, limit, nextCursor, hasMore, index }
  }

  async function mediaContext(id, relative) {
    const targetItem = await resolve(id, relative)
    if (!targetItem.stat.isFile()) throw failure(400, 'اختار ملف.')
    const parentRelative = targetItem.parts.slice(0, -1).join('/')
    const { entries } = await scanDirectory(id, parentRelative)
    const baseName = targetItem.name.replace(/\.[^.]+$/, '').toLowerCase()
    const targetKind = type(targetItem.name).kind
    const subtitles = []
    const mediaItems = []

    for (const { item } of entries) {
      if (item.kind === 'folder') continue
      if (subtitleExtensions.has(item.extension)) {
        const subBase = item.name.replace(/\.[^.]+$/, '').toLowerCase()
        if (subBase === baseName || subBase.startsWith(baseName + '.') || subBase.startsWith(baseName + '_') || subBase.startsWith(baseName + ' ')) {
          const suffix = subBase.slice(baseName.length).replace(/^[._\s-]+/, '')
          subtitles.push({ name: item.name, root: item.root, path: item.path, extension: item.extension, label: suffix || item.extension.toUpperCase() })
        }
      }
      if (item.kind === targetKind || (targetKind === 'video' && item.kind === 'video') || (targetKind === 'audio' && item.kind === 'audio')) {
        mediaItems.push(item)
      }
    }

    const currentIndex = mediaItems.findIndex((item) => item.path === relative)
    const windowRadius = 100
    let playlist = mediaItems
    let index = currentIndex
    if (mediaItems.length > 250 && currentIndex >= 0) {
      const start = Math.max(0, currentIndex - windowRadius)
      const end = Math.min(mediaItems.length, currentIndex + windowRadius + 1)
      playlist = mediaItems.slice(start, end)
      index = currentIndex - start
    }
    return { subtitles, playlist, index: Math.max(0, index), totalMedia: mediaItems.length }
  }

  async function storage(root, name) {
    try {
      let location = root.base
      for (const part of [storageName, name]) {
        location = path.join(location, part)
        await fs.mkdir(location).catch((error) => { if (error.code !== 'EEXIST') throw error })
        const stat = await fs.lstat(location)
        if (!stat.isDirectory() || stat.isSymbolicLink() || !inside(root.base, await fs.realpath(location))) {
          throw failure(403, 'مجلد التخزين الداخلي اتغير.')
        }
      }
      return location
    } catch (error) {
      if (!root.volume || !['EACCES', 'EPERM', 'EROFS'].includes(error.code)) throw error
      const fallback = path.join(runtime, 'volume-storage', root.id, name)
      await fs.mkdir(fallback, { recursive: true })
      return fallback
    }
  }

  async function moveCrossVolume(source, destination, isDir) {
    try {
      await fs.rename(source, destination)
    } catch (error) {
      if (error.code !== 'EXDEV') throw error
      if (isDir) {
        await fs.cp(source, destination, {
          recursive: true, errorOnExist: true, force: false,
          filter: async (candidate) => {
            if ((await fs.lstat(candidate)).isSymbolicLink()) throw failure(403, 'المجلد فيه اختصارات.')
            return true
          },
        })
        await fs.rm(source, { recursive: true, force: true })
      } else {
        await fs.copyFile(source, destination, constants.COPYFILE_EXCL)
        await fs.unlink(source)
      }
    }
  }

  async function storeTrash(item, relative, trusted = false) {
    const id = randomUUID()
    const bin = path.join(await storage(item.root, 'trash'), id)
    const info = { ...describe(item.name, item.stat, relative, item.root, trusted), id, deleted: Date.now() }
    await fs.mkdir(bin)
    await fs.writeFile(path.join(bin, 'entry.json'), JSON.stringify(info), { flag: 'wx' })
    await moveCrossVolume(item.target, path.join(bin, 'data'), item.stat.isDirectory())
    return info
  }

  async function collectTrashDir(location, entries) {
    if (!await exists(location).catch(() => false)) return
    for (const entry of await fs.readdir(location, { withFileTypes: true })) {
      if (!entry.isDirectory() || !idPattern.test(entry.name)) continue
      const bin = path.join(location, entry.name)
      const data = await statListingEntry(path.join(bin, 'data'))
      const meta = await statListingEntry(path.join(bin, 'entry.json'))
      if (!data || data.isSymbolicLink() || !meta?.isFile() || meta.size > 65536) continue
      try { entries.push(JSON.parse(await fs.readFile(path.join(bin, 'entry.json'), 'utf8'))) } catch {}
    }
  }

  async function trashEntries({ trusted = false } = {}) {
    const entries = []
    const allRoots = [...roots.values(), ...(await catalog()).values()]
    for (const root of allRoots) {
      if (!isWritable(root, trusted)) continue
      const primaryTrash = path.join(root.base, storageName, 'trash')
      if (await exists(primaryTrash).catch(() => false)) {
        const location = await storage(root, 'trash')
        await collectTrashDir(location, entries)
      }
      if (root.volume) {
        const fallbackTrash = path.join(runtime, 'volume-storage', root.id, 'trash')
        await collectTrashDir(fallbackTrash, entries)
      }
    }
    return entries.sort((a, b) => b.deleted - a.deleted)
  }

  async function locateTrashBin(root, id) {
    const candidates = [path.join(root.base, storageName, 'trash', id)]
    if (root.volume) candidates.push(path.join(runtime, 'volume-storage', root.id, 'trash', id))
    for (const candidate of candidates) {
      const stat = await exists(candidate).catch(() => null)
      if (stat?.isDirectory()) return candidate
    }
    throw failure(404, 'العنصر مش موجود.')
  }

  async function deleteTrashEntry(rootId, id) {
    return lock('files', async () => {
      if (!idPattern.test(id)) throw failure(400, 'العنصر غير صالح.')
      const shared = await getRoot(rootId, true, true)
      const bin = await locateTrashBin(shared, id)
      await fs.rm(bin, { recursive: true, force: true })
      invalidateCache()
      return { ok: true, id }
    })
  }

  async function relocate(item, to, target, relative, trusted = false) {
    if (path.relative(item.target, target) === '') return
    if (item.stat.isDirectory() && inside(item.target, target)) throw failure(400, 'المجلد مينفعش ينتقل جوّه نفسه.')
    if (await exists(target)) throw failure(409, 'فيه ملف أو مجلد بنفس الاسم.')
    try {
      if (item.stat.isDirectory()) await fs.rename(item.target, target)
      else await noReplace(item.target, target)
    } catch (error) {
      if (!['EXDEV', 'EPERM', 'ENOTSUP', 'EOPNOTSUPP', 'EINVAL', 'ENOSYS'].includes(error.code)) throw error
      const holding = path.join(await storage(to.root, 'staging'), randomUUID())
      await fs.mkdir(holding)
      const staged = path.join(holding, 'data')
      await fs.cp(item.target, staged, {
        recursive: item.stat.isDirectory(), errorOnExist: true, force: false,
        filter: async (candidate) => {
          if (path.basename(candidate).toLowerCase() === storageName) return false
          if ((await fs.lstat(candidate)).isSymbolicLink()) throw failure(400, 'المجلد فيه اختصارات. انقل الملفات نفسها.')
          return true
        },
      })
      if (await exists(target)) throw failure(409, 'فيه ملف أو مجلد بنفس الاسم.')
      if (item.stat.isDirectory()) await moveCrossVolume(staged, target, true)
      else await publishFile(staged, target)
      await storeTrash(item, relative, trusted)
      await fs.rmdir(holding).catch(() => {})
    }
  }

  async function mutate(action, input, { trusted = false } = {}) {
    return lock('files', async () => {
      const { root, path: relative } = input
      if (action === 'mkdir') {
        const parent = await resolve(root, relative, { write: true, directory: true, trusted })
        await fs.mkdir(await child(parent.target, safeName(input.name)))
      } else if (action === 'restore') {
        if (!idPattern.test(input.id)) throw failure(400, 'العنصر غير صالح.')
        const shared = await getRoot(root, true, trusted)
        const bin = await locateTrashBin(shared, input.id)
        const meta = path.join(bin, 'entry.json')
        if (!(await fs.lstat(meta)).isFile()) throw failure(404, 'العنصر مش موجود.')
        const info = JSON.parse(await fs.readFile(meta, 'utf8'))
        const pieces = segments(info.path)
        const name = pieces.pop()
        const parent = await resolve(root, pieces.join('/'), { write: true, directory: true, trusted })
        const data = path.join(bin, 'data')
        const dataStat = await fs.lstat(data)
        if (dataStat.isSymbolicLink()) throw failure(403, 'العنصر غير متاح.')
        await moveCrossVolume(data, await child(parent.target, name), dataStat.isDirectory())
        await fs.unlink(meta).catch(() => {})
        await fs.rmdir(bin).catch(() => {})
      } else {
        const item = await resolve(root, relative, { write: true, trusted })
        if (!item.parts.length) throw failure(400, 'اختار ملف أو مجلد من جوّه المشاركة.')
        if (protectedTree(item.target)) throw failure(403, 'المجلد ده فيه ملفات تشغيل التطبيق.')
        if (action === 'trash') { const info = await storeTrash(item, relative, trusted); invalidateCache(); return info }
        if (action === 'rename' || action === 'move') {
          const parent = action === 'rename'
            ? await resolve(root, item.parts.slice(0, -1).join('/'), { write: true, directory: true, trusted })
            : await resolve(input.toRoot, input.toPath, { write: true, directory: true, trusted })
          const name = action === 'rename' ? safeName(input.name) : item.name
          const target = path.join(parent.target, name)
          if (target !== item.target && path.relative(item.target, target) === '') await fs.rename(item.target, target)
          else await relocate(item, parent, target, relative, trusted)
        } else if (action === 'text') {
          if (type(item.name).kind !== 'text' || typeof input.text !== 'string' || Buffer.byteLength(input.text) > textLimit) {
            throw failure(400, 'التعديل متاح للنصوص لحد ١ ميجابايت.')
          }
          if (input.revision !== version(item.stat)) throw failure(409, 'الملف اتغير. افتحه من جديد قبل الحفظ.')
          const staging = path.join(await storage(item.root, 'staging'), randomUUID())
          try {
            await fs.writeFile(staging, input.text, { flag: 'wx' })
            if (version(await fs.lstat(item.target)) !== input.revision) throw failure(409, 'الملف اتغير. افتحه من جديد.')
            try { await fs.rename(staging, item.target) }
            catch (error) {
              if (error.code !== 'EXDEV') throw error
              await fs.copyFile(staging, item.target)
            }
          } finally { await fs.unlink(staging).catch(() => {}) }
        } else throw failure(404, 'العملية غير موجودة.')
      }
      invalidateCache()
      return { ok: true }
    })
  }

  async function uploadLocation(id) {
    if (!idPattern.test(id)) throw failure(400, 'رقم النقل غير صالح.')
    return path.join(runtime, id + '.json')
  }

  async function uploadStart(input, { trusted = false } = {}) {
    return lock(input.id, async () => {
      const { id, root, path: relative, size } = input
      const meta = await uploadLocation(id)
      const name = safeName(input.name)
      if (!Number.isSafeInteger(size) || size < 0) throw failure(400, 'حجم الملف غير صالح.')
      const existing = await exists(meta)
      if (existing) {
        const info = JSON.parse(await fs.readFile(meta, 'utf8'))
        if (info.name !== name || info.size !== size || info.root !== root || info.relative !== relative) {
          throw failure(409, 'رقم النقل مستخدم لملف تاني.')
        }
        return uploadState(info, trusted)
      }
      const parent = await resolve(root, relative, { write: true, directory: true, trusted })
      await child(parent.target, name)
      const stage = await storage(parent.root, 'staging')
      await fs.writeFile(path.join(stage, id + '.part'), '', { flag: 'wx' })
      const info = { root, relative, name, size, id }
      await fs.writeFile(meta, JSON.stringify(info), { flag: 'wx' })
      return uploadState(info, trusted)
    })
  }

  async function uploadState(info, trusted = false) {
    const target = path.join(await storage(await getRoot(info.root, true, trusted), 'staging'), info.id + '.part')
    if (info.complete) {
      await fs.unlink(target).catch(() => {})
      return { offset: info.size, complete: true }
    }
    const stat = await exists(target)
    if (!stat?.isFile()) throw failure(409, 'ملف النقل مش موجود.')
    return { target, offset: stat.size, complete: false }
  }

  async function uploadPart(id, offset, length, request, { trusted = false } = {}) {
    return lock(id, async () => {
      const meta = await uploadLocation(id)
      const info = JSON.parse(await fs.readFile(meta, 'utf8'))
      const current = await uploadState(info, trusted)
      if (current.complete) return { offset: current.offset, complete: true }
      if (!Number.isInteger(length) || length < 1 || length > chunkSize || !Number.isSafeInteger(offset) || offset < 0) {
        throw failure(400, 'حجم الجزء غير صالح.')
      }
      if (current.offset !== offset) throw failure(409, 'مكان الاستكمال اتغير.')
      if (offset + length > info.size) throw failure(400, 'الجزء أكبر من الحجم المعلن.')
      const output = await fs.open(current.target, 'r+')
      let written = 0
      try {
        for await (const chunk of request) {
          if (written + chunk.length > length) throw failure(400, 'حجم الجزء غير مطابق.')
          let consumed = 0
          while (consumed < chunk.length) {
            const result = await output.write(chunk, consumed, chunk.length - consumed, offset + written + consumed)
            if (!result.bytesWritten) throw failure(507, 'اللابتوب ماقدرش يكتب الملف.')
            consumed += result.bytesWritten
          }
          written += chunk.length
        }
        if (written !== length) throw failure(400, 'الجزء وصل ناقص.')
      } catch (error) {
        await output.truncate(offset)
        throw error
      } finally { await output.close() }
      return { offset: offset + written, complete: false, info }
    })
  }

  async function uploadFinish(id, { trusted = false } = {}) {
    return lock(id, () => lock('files', async () => {
      const meta = await uploadLocation(id)
      const info = JSON.parse(await fs.readFile(meta, 'utf8'))
      const current = await uploadState(info, trusted)
      if (current.complete) return { offset: info.size, complete: true }
      if (current.offset !== info.size) throw failure(409, 'الملف لسه ناقص.')
      const parent = await resolve(info.root, info.relative, { write: true, directory: true, trusted })
      const destination = path.join(parent.target, info.name)
      const journal = meta + '.next'
      if (await exists(destination)) {
        if (!await exists(journal) || !await sameData(current.target, destination)) throw failure(409, 'فيه ملف أو مجلد بنفس الاسم.')
      } else {
        await fs.writeFile(journal, JSON.stringify({ ...info, complete: true }))
        try { await publishFile(current.target, destination, true) }
        catch (error) {
          if (error.code === 'EEXIST') await fs.unlink(journal).catch(() => {})
          throw error
        }
      }
      await fs.rename(journal, meta)
      await fs.unlink(current.target).catch(() => {})
      invalidateCache()
      return { offset: info.size, complete: true }
    }))
  }

  function setRootWritable(id, writable) {
    const root = roots.get(id)
    if (!root || root.volume) throw failure(404, 'المجلد المشترك غير موجود.')
    root.writable = writable === true
    invalidateCache()
    return { id: root.id, label: root.label, writable: root.writable }
  }

  async function storageSummary() {
    const disks = []
    for (const disk of (await catalog()).values()) {
      let totalBytes = 0
      let freeBytes = 0
      try {
        const stats = await fs.statfs(disk.base)
        totalBytes = Number(stats.blocks) * Number(stats.bsize)
        freeBytes = Number(stats.bavail) * Number(stats.bsize)
      } catch {}
      disks.push({
        id: disk.id,
        label: disk.label,
        detail: disk.detail,
        base: disk.base,
        volume: true,
        writableUntrusted: false,
        writableTrusted: true,
        totalBytes,
        freeBytes,
      })
    }
    const folders = []
    for (const folder of roots.values()) {
      folders.push({
        id: folder.id,
        label: folder.label,
        theme: folder.theme,
        base: folder.base,
        volume: folder.volume,
        writable: folder.writable,
      })
    }
    return { disks, folders }
  }

  return {
    roots: async ({ trusted = false } = {}) => [...roots.values(), ...(await catalog()).values()]
      .map(({ base, ...root }) => ({ ...root, writable: isWritable(root, trusted) })),
    list, listPage, mediaContext, resolve, mutate, trashEntries, deleteTrashEntry,
    setRootWritable, storageSummary, version, uploadFinish, uploadPart,
    uploadStart: async (input, options = {}) => {
      if (!input || !idPattern.test(input.id)) throw failure(400, 'رقم النقل غير صالح.')
      const { offset, complete } = await uploadStart(input, options)
      return { offset, complete }
    },
  }
}
