import test from 'node:test'
import assert from 'node:assert/strict'
import fs from 'node:fs/promises'
import os from 'node:os'
import path from 'node:path'
import { createHash, randomUUID } from 'node:crypto'
import { once } from 'node:events'
import http from 'node:http'
import { serve } from '../server.mjs'
import { makeFiles, chunkSize } from '../files.mjs'
import { makeDrive, driveSession } from '../drive.mjs'
import { diskCatalog } from '../disks.mjs'
import { makePairingCode } from '../desktop/desktop.mjs'
import { fileURLToPath } from 'node:url'

const digest = (data) => createHash('sha256').update(data).digest('hex')

async function folders(t) {
  const temp = await fs.realpath(os.tmpdir())
  const base = await fs.mkdtemp(path.join(temp, 'private-server-test-'))
  t.after(async () => {
    const actual = await fs.realpath(base)
    assert.equal(path.dirname(actual),temp)
    assert.match(path.basename(actual),/^private-server-test-/)
    await fs.rm(actual,{ recursive:true,force:true })
  })
  const source = path.join(base,'shared')
  const second = path.join(base,'second')
  await fs.mkdir(source)
  await fs.mkdir(second)
  return {
    source, second, roots: [
      { id: 'files', label: 'الملفات', path: source },
      { id: 'other', label: 'التنزيلات', path: second },
    ], runtime: path.join(base, 'runtime'),
  }
}

async function start(t, options = {}) {
  const fixtures = await folders(t)
  const reserve = http.createServer().listen(0, '127.0.0.1')
  await once(reserve,'listening')
  const port = reserve.address().port
  await new Promise((resolve) => reserve.close(resolve))
  const address = 'http://127.0.0.1:' + port
  const extra = options.configure ? await options.configure(fixtures) : {}
  const server = await serve({
    port, roots: fixtures.roots, runtime: fixtures.runtime,
    excluded: [path.join(fixtures.source,'project','secret')],
    tailscale: { host: 'example.tailnet.ts.net', login: 'owner@example.invalid', port: 10000 },
    auth: { allowLegacyClients: true },
    admin: false,
    ...extra,
  })
  t.after(() => new Promise((resolve) => server.close(resolve)))
  const request = (action, options = {}) => fetch(address + '/api/' + action, {
    ...options,
    headers: { 'X-Private-Remote-Control': '1', Origin: address, ...options.headers },
  })
  const post = (action, data) => request(action, {
    method:'POST', body:JSON.stringify(data), headers:{ 'Content-Type':'application/json' },
  })
  return { ...fixtures, request, post, address, port }
}

test('owner verification, cross-site writes, blocked paths and excluded app folder', async (t) => {
  const { source, request, post, port } = await start(t)
  await fs.mkdir(path.join(source,'project','secret'),{ recursive:true })
  await fs.writeFile(path.join(source,'project','secret','private.txt'),'secret')
  assert.equal((await request('info')).status,200)
  assert.equal((await request('info',{ headers:{ 'Sec-Fetch-Site':'cross-site' } })).status,403)
  assert.equal((await request('mkdir',{ method:'POST', headers:{ Origin:'https://example.net' }, body:'{}' })).status,403)
  const remote = (identity) => new Promise((resolve) => {
    const headers = { Host:'example.tailnet.ts.net:10000','X-Private-Remote-Control':'1' }
    if (identity) headers['Tailscale-User-Login'] = identity
    http.get({ host:'127.0.0.1',port,path:'/api/info',headers }, (result) => {
      result.resume()
      resolve(result.statusCode)
    })
  })
  assert.equal(await remote(),403)
  assert.equal(await remote('someone@example.invalid'),403)
  assert.equal(await remote('owner@example.invalid'),200)
  assert.equal((await request('file?root=files&path=..%2Foutside.txt')).status,400)
  assert.equal((await request('file?root=files&path=project%2Fsecret%2Fprivate.txt')).status,404)
  assert.deepEqual(await (await request('list?root=files&path=project')).json(),[])
  assert.equal((await post('trash',{ root:'files',path:'project' })).status,403)
})

test('create, edit with revision guard, rename, move, trash and restore Arabic filenames', async (t) => {
  const { source, second, request, post } = await start(t)
  const original = 'القائمة.txt'
  const updated = 'ملاحظات.txt'
  assert.equal((await post('mkdir',{root:'files',path:'',name:'تجربة'})).status,200)
  await fs.writeFile(path.join(source,'تجربة',original),'نص قديم')
  const text = await (await request('text?root=files&path=' + encodeURIComponent('تجربة/' + original))).json()
  assert.equal(text.value,'نص قديم')
  const entry = { root:'files',path:'تجربة/' + original }
  assert.equal((await post('text',{ ...entry,revision:'old',text:'محتوى جديد' })).status,409)
  assert.equal((await post('text',{ ...entry,revision:text.revision,text:'محتوى جديد' })).status,200)
  assert.equal((await post('rename',{ ...entry,name:updated })).status,200)
  assert.equal((await post('move',{ root:'files',path:'تجربة/' + updated,toRoot:'other',toPath:'' })).status,200)
  assert.equal(await fs.readFile(path.join(second,updated),'utf8'),'محتوى جديد')
  assert.equal((await post('trash',{ root:'other',path:updated })).status,200)
  const entries = await (await request('trash')).json()
  assert.equal(entries[0].name,updated)
  assert.equal((await post('restore',{root:'other',id:entries[0].id})).status,200)
  assert.equal(await fs.readFile(path.join(second,updated),'utf8'),'محتوى جديد')
  assert.deepEqual(await (await request('trash')).json(),[])
})

test('upload resumes from recorded bytes and downloads match SHA-256', async (t) => {
  const { source, request, post } = await start(t)
  const size = 9 * chunkSize + 337
  const one = Buffer.alloc(chunkSize,0x16)
  const last = Buffer.alloc(337,0x95)
  const expected = createHash('sha256')
  const job = { id:randomUUID(),root:'files',path:'',name:'اختبار.bin',size }
  assert.deepEqual(await (await post('upload/start',job)).json(),{ offset:0,complete:false })
  const part = (position,body) => request('upload/part?id=' + job.id + '&offset=' + position,{ method:'PUT',body })
  assert.equal((await part(1,one)).status,409)
  assert.equal((await fs.readdir(source)).includes(job.name),false)
  for (let index = 0; index < 9; index++) {
    assert.equal((await (await part(index * chunkSize,one)).json()).offset,(index + 1) * chunkSize)
    expected.update(one)
    if (index === 3) assert.equal((await (await post('upload/start',job)).json()).offset,4 * chunkSize)
  }
  assert.equal((await (await part(9 * chunkSize,last)).json()).offset,size)
  expected.update(last)
  assert.equal((await (await post('upload/finish',{id:job.id})).json()).complete,true)
  assert.equal((await (await post('upload/finish',{id:job.id})).json()).complete,true)
  const remote = await request('file?root=files&download&path=' + encodeURIComponent(job.name))
  const actual = createHash('sha256')
  for await (const bytes of remote.body) actual.update(bytes)
  assert.equal(actual.digest('hex'),expected.digest('hex'))
})

test('byte ranges and conditional resume work above 4 GiB without reading the whole file', async (t) => {
  const { source, request } = await start(t)
  const file = await fs.open(path.join(source,'long.mp4'),'w')
  const marker = Buffer.from('original bytes at >4GiB')
  const position = 4294967296 + 512
  await file.write(marker,0,marker.length,position)
  await file.close()
  const head = await request('file?root=files&path=long.mp4',{ method:'HEAD' })
  assert.equal(Number(head.headers.get('content-length')),position + marker.length)
  const remote = await request('file?root=files&path=long.mp4',{
    headers:{ Range:'bytes=' + position + '-', 'If-Range':head.headers.get('etag') },
  })
  assert.equal(remote.status,206)
  assert.equal(digest(Buffer.from(await remote.arrayBuffer())),digest(marker))
  assert.equal((await request('file?root=files&path=long.mp4',{ headers:{ Range:'bytes=' + (position + 900) + '-' }})).status,416)
})

test('disk views include fixed and removable devices, reject writes, and allow Windows-readable paths', async (t) => {
  const read = diskCatalog(true,async () => [
    {base:'C:\\',kind:'Fixed',label:'System'}, {base:'F:\\',kind:'Removable',label:'USB'},
    {base:'Z:\\',kind:'Network',label:'Network'}, {base:'C:\\not-a-root',kind:'Fixed'},
  ])
  const disks = await read()
  assert.deepEqual([...disks.keys()],['disk-c','disk-f'])
  assert.equal(disks.get('disk-f').writable,false)
  const fixture = await folders(t)
  fixture.roots[0].volume = true
  const old = path.join(fixture.source,'AppData')
  await fs.mkdir(old)
  await fs.writeFile(path.join(old,'notes.txt'),'example')
  const files = await makeFiles(fixture)
  assert.equal((await files.roots())[0].volume,true)
  assert.equal((await files.list('files','AppData'))[0].name,'notes.txt')
  await assert.rejects(files.mutate('mkdir',{root:'files',path:'',name:'hello'}),{status:403})
})

test('remote desktop pairing is one-use and a locked heartbeat keeps the stream alive', async (t) => {
  const fixture = fileURLToPath(new URL('../desktop/fixture.mjs',import.meta.url))
  const { request, address, runtime } = await start(t,{
    configure: async (paths) => {
      const state = path.join(paths.runtime,'authorized-devices')
      await makePairingCode(state,{ fixedCode:'1234567890', trustOnPair:true })
      return {demo:true,desktop:{binary:process.execPath,args:[fixture,'-',path.join(paths.runtime,'desktop-input.jsonl')],state,test:true}}
    },
  })
  const headers = (key) => key ? { 'X-Desktop-Key':key } : {}
  const json = (action,body,key) => request(action,{
    method:'POST', body:JSON.stringify(body), headers:{'Content-Type':'application/json',...headers(key)},
  })
  assert.equal((await request('desktop/screens')).status,403)
  assert.equal((await json('desktop/pair',{code:'1234567891'})).status,403)
  const claimed = await (await json('desktop/pair',{code:'1234567890'})).json()
  assert.equal(claimed.key.length,43)
  assert.equal((await json('desktop/pair',{code:'1234567890'})).status,403)
  const desktop = await (await request('desktop/screens',{headers:headers(claimed.key)})).json()
  assert.equal(desktop[0].width,1280)
  const controller = new AbortController()
  t.after(() => controller.abort())
  const frames = await fetch(address + '/api/desktop/stream?monitor=0&quality=1',{
    signal:controller.signal,headers:{'X-Private-Remote-Control':'1',...headers(claimed.key)},
  })
  assert.equal(frames.status,200)
  const ticket = frames.headers.get('x-desktop-session')
  const reader = frames.body.getReader()
  let collected = Buffer.alloc(0)
  while (collected.length < 8) collected = Buffer.concat([collected, Buffer.from((await reader.read()).value)])
  assert.equal(collected.readUInt32BE(0),0)
  assert.equal(collected.readUInt32BE(4),0)
  assert.equal((await json('desktop/input',{session:ticket,events:[{op:'unsupported'}]},claimed.key)).status,400)
  assert.equal((await json('desktop/input',{session:'unrelated',events:[{op:'left-up'}]},claimed.key)).status,409)
  assert.equal((await json('desktop/input',{session:ticket,events:[{op:'move',x:0.5,y:0.4},{op:'key',key:65,mod:2}]},claimed.key)).status,200)
  while (collected.length < 24) collected = Buffer.concat([collected, Buffer.from((await reader.read()).value)])
  assert.ok(collected.includes(Buffer.from('private-server-test-frame')))
  const log = await fs.readFile(path.join(runtime,'desktop-input.jsonl'),'utf8')
  assert.match(log,/"key":65/)
  controller.abort()
})

test('Google Drive session resumes Windows chunks and returns a direct URL for Android', async (t) => {
  const fixture = await folders(t)
  const files = await makeFiles(fixture)
  const credentials = path.join(fixture.runtime,'mock-drive.json')
  await fs.writeFile(credentials, JSON.stringify({ clientId:'test-id',clientSecret:'mock-value',refreshToken:'mock-value' }))
  const session = 'https://www.googleapis.com/upload/drive/v3/files?uploadType=resumable&upload_id=mock'
  assert.throws(() => driveSession('https://example.net/upload/drive/v3/files?upload_id=mock'))
  const total = chunkSize + 9
  await fs.writeFile(path.join(fixture.source,'clip.mp4'),Buffer.alloc(total,0x13))
  let uploads = 0
  let expectedOffset = 0
  let fileId
  const trace = []
  function json(data, status = 200) { return new Response(JSON.stringify(data),{ status }) }
  const network = async (url, request) => {
    if (url.includes('oauth2.googleapis.com')) return json({access_token:'mock',expires_in:3600})
    if (url.includes('generateIds')) return json({ids:['drive-item-' + (++uploads)]})
    if (url.includes('/files/drive-item')) return json({},404)
    if (url.endsWith('uploadType=resumable&fields=id,size')) {
      fileId = JSON.parse(request.body).id
      expectedOffset = 0
      return new Response('',{ headers:{Location:session} })
    }
    assert.equal(url,session)
    if (request.headers['Content-Range'].startsWith('bytes */')) {
      return new Response(null,{status:308,headers:expectedOffset ? {Range:'bytes=0-' + (expectedOffset - 1)} : {} })
    }
    const bytes = request.body
    assert.equal(request.headers['Content-Range'],'bytes ' + expectedOffset + '-' + (expectedOffset + bytes.length - 1) + '/' + total)
    expectedOffset += bytes.length
    trace.push(bytes.length)
    if (expectedOffset === total) return json({id:fileId,size:String(total)},201)
    return new Response(null,{status:308,headers:{Range:'bytes=0-' + (expectedOffset - 1)} })
  }
  const drive = makeDrive({config:{...fixture,driveCredentials:credentials},files,network})
  assert.equal(await drive.ready(),true)
  const phone = await drive.phone({id:randomUUID(),name:'phone.zip',size:100})
  assert.equal(phone.session,session)
  assert.equal(phone.offset,0)
  const item = await files.resolve('files','clip.mp4')
  const job = {id:randomUUID(),name:'clip.mp4',root:'files',path:'clip.mp4',size:total,version:files.version(item.stat)}
  assert.deepEqual(await drive.laptop(job),{offset:chunkSize,complete:false})
  assert.deepEqual(await drive.laptop(job),{offset:total,complete:true})
  assert.deepEqual(await drive.laptop(job),{offset:total,complete:true})
  assert.deepEqual(trace,[chunkSize,9])
})
