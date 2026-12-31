import { test } from 'node:test'
import assert from 'node:assert/strict'
import fs from 'node:fs/promises'
import os from 'node:os'
import path from 'node:path'
import { serve } from '../server.mjs'

async function startFixture(t, fileCount) {
  const dir = await fs.mkdtemp(path.join(await fs.realpath(os.tmpdir()), 'ps-big-test-'))
  const library = path.join(dir, 'library')
  const runtime = path.join(dir, 'runtime')
  await fs.mkdir(library, { recursive: true })
  await fs.mkdir(runtime, { recursive: true })
  const exts = ['.jpg', '.png', '.mp4', '.mkv', '.mp3', '.flac', '.txt', '.pdf']
  const BATCH = 200
  for (let i = 0; i < fileCount; i += BATCH) {
    const batch = []
    for (let j = i; j < Math.min(fileCount, i + BATCH); j++) {
      const name = `item_${String(j).padStart(5, '0')}${exts[j % exts.length]}`
      batch.push(fs.writeFile(path.join(library, name), 'x'))
    }
    await Promise.all(batch)
  }
  // Add a video + matching external Arabic subtitle files
  await fs.writeFile(path.join(library, 'Episode_01.mkv'), 'mkv')
  await fs.writeFile(path.join(library, 'Episode_01.ar.srt'), '1\n00:00:01,000 --> 00:00:03,000\nمرحبا\n')
  await fs.writeFile(path.join(library, 'Episode_01.ass'), '[Script Info]\n')
  await fs.writeFile(path.join(library, 'Episode_02.mkv'), 'mkv2')

  const port = 24891
  const server = await serve({
    port,
    roots: [{ id: 'lib', label: 'My Library', path: library }],
    runtime,
    demo: true,
    auth: { allowLegacyClients: true },
    admin: false,
  })
  t.after(async () => {
    server.closeAllConnections()
    await new Promise((r) => server.close(r))
    await fs.rm(dir, { recursive: true, force: true })
  })
  const base = `http://127.0.0.1:${server.address().port}`
  const get = (route) => fetch(base + route, { headers: { 'X-Private-Remote-Control': '1' } })
  return { base, get, library }
}

test('directory listings omit entries whose lstat returns EINVAL', async (t) => {
  const { get, library } = await startFixture(t, 0)
  const lockedEntry = path.join(library, 'DumpStack.log.tmp')
  await fs.writeFile(lockedEntry, '')
  const lstat = fs.lstat
  t.mock.method(fs, 'lstat', async (target, ...options) => {
    if (target === lockedEntry) throw Object.assign(new Error('invalid argument'), { code: 'EINVAL' })
    return lstat(target, ...options)
  })

  const response = await get('/api/list?root=lib')
  assert.equal(response.status, 200)
  const names = ['Episode_01.ar.srt', 'Episode_01.ass', 'Episode_01.mkv', 'Episode_02.mkv']
  assert.deepEqual((await response.json()).map((item) => item.name).sort(), names)

  const pagedResponse = await get('/api/list?root=lib&paged=1')
  assert.equal(pagedResponse.status, 200)
  const page = await pagedResponse.json()
  assert.equal(page.total, names.length)
  assert.deepEqual(page.items.map((item) => item.name).sort(), names)
})

test('paged listing handles 12,000+ files with filtering, search, sorting, section index, and path safety', async (t) => {
  const { get } = await startFixture(t, 12000)

  // Measure first page + event loop responsiveness
  let ticks = 0
  const ticker = setInterval(() => { ticks++ }, 15)
  const t0 = Date.now()
  const res1 = await get('/api/list?root=lib&path=&paged=1&limit=200&cursor=0')
  const firstPageMs = Date.now() - t0
  clearInterval(ticker)

  assert.equal(res1.status, 200)
  const page1 = await res1.json()
  assert.equal(page1.items.length, 200)
  assert.equal(page1.total, 12004)
  assert.equal(page1.filtered, 12004)
  assert.equal(page1.hasMore, true)
  assert.equal(page1.nextCursor, 200)
  assert.equal(page1.counts.image, 3000)
  assert.equal(page1.counts.video, 3002)
  assert.equal(page1.counts.audio, 3000)
  assert.ok(Array.isArray(page1.index) && page1.index.length > 0)
  assert.ok(firstPageMs < 15000, `First page took too long: ${firstPageMs}ms`)

  // Filter images (served from warm directory cache, should be very fast)
  const tFilter = Date.now()
  const imgRes = await get('/api/list?root=lib&path=&paged=1&kind=image&limit=200&cursor=0')
  const filterMs = Date.now() - tFilter
  assert.equal(imgRes.status, 200)
  const imgPage = await imgRes.json()
  assert.equal(imgPage.filtered, 3000)
  assert.equal(imgPage.items.length, 200)
  assert.ok(imgPage.items.every((item) => item.kind === 'image'))
  assert.ok(filterMs < 500, `Cached filter should be fast, got ${filterMs}ms`)

  // Search query
  const searchRes = await get('/api/list?root=lib&path=&paged=1&q=episode&limit=50')
  const searchPage = await searchRes.json()
  assert.equal(searchPage.filtered, 4)

  // Sort descending
  const descRes = await get('/api/list?root=lib&path=&paged=1&kind=video&sort=name&dir=desc&limit=5')
  const descPage = await descRes.json()
  assert.equal(descPage.items.length, 5)
  assert.ok(descPage.items[0].name > descPage.items[4].name)

  // Second page cursor
  const page2Res = await get('/api/list?root=lib&path=&paged=1&limit=200&cursor=200')
  const page2 = await page2Res.json()
  assert.equal(page2.items.length, 200)
  assert.notEqual(page2.items[0].name, page1.items[0].name)

  // Path traversal rejected
  assert.equal((await get('/api/list?root=lib&path=..%2Foutside&paged=1')).status, 400)

  // Media context returns matching external subtitles and video playlist
  const ctxRes = await get('/api/media/context?root=lib&path=Episode_01.mkv')
  assert.equal(ctxRes.status, 200)
  const ctx = await ctxRes.json()
  assert.equal(ctx.subtitles.length, 2)
  assert.ok(ctx.subtitles.some((s) => s.name === 'Episode_01.ar.srt'))
  assert.ok(ctx.subtitles.some((s) => s.name === 'Episode_01.ass'))
  assert.ok(ctx.playlist.length >= 2 && ctx.playlist.length <= 250)
  assert.equal(ctx.playlist[ctx.index].name, 'Episode_01.mkv')

  // Transcode rejects without X-Private-Remote-Control header
  const unauthTranscode = await fetch(
    (await get('/api/info')).url.replace('/api/info', '/api/transcode?root=lib&path=Episode_01.mkv')
  )
  assert.equal(unauthTranscode.status, 403)
})
