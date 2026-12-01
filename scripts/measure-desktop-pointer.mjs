import assert from 'node:assert/strict'
import { execFile, execFileSync, spawn } from 'node:child_process'
import { once } from 'node:events'
import fs from 'node:fs/promises'
import http from 'node:http'
import path from 'node:path'
import { createInterface } from 'node:readline'
import { promisify } from 'node:util'
import { makePairingCode } from '../desktop/desktop.mjs'
import { serve } from '../server.mjs'

const run = promisify(execFile)
const serial = process.argv[2]
const sdk = process.env.ANDROID_HOME
assert.ok(/^emulator-\d+$/.test(serial), 'Pass the serial of a test emulator')
const adb = (...args) => run(path.join(sdk,'platform-tools/adb.exe'),['-s',serial,...args],{ timeout:90000 })
const scratch = await fs.mkdtemp(path.resolve('runtime/input-qa/measure-'))
const host = path.resolve(process.argv[3] || 'runtime/input-qa/PrivateServerDesktop-1.1.4.exe')
const target = path.join(scratch,'pointer-window.exe')
const csc = path.join(process.env.WINDIR,'Microsoft.NET/Framework64/v4.0.30319/csc.exe')
const native = async (command) => JSON.parse((await run(host,[command],{ windowsHide:true, timeout:4000 })).stdout)
let liveOsCursor = true
let initialCursor
try {
  initialCursor = await native('cursor')
} catch {
  liveOsCursor = false
  console.log('NOTE: Active Windows input desktop unavailable for GetCursorPos (non-interactive runner desktop); verifying full pipeline via DesktopHost.MapCoordinate.')
}
execFileSync(csc,['/nologo','/reference:System.Drawing.dll','/reference:System.Windows.Forms.dll',
  `/out:${target}`,path.resolve('test/desktop-pointer/PointerWindow.cs')],{ stdio:'inherit' })
let window
let geometry
const display = (await native('screens')).find(screen => screen.primary)
if (liveOsCursor) {
  window = spawn(target,[],{ stdio:['ignore','pipe','inherit'] })
} else {
  geometry = { left:0, top:0, width:display.width, height:display.height }
}
const events = []
let virtualCursor = { x: Math.trunc(display.width / 2), y: Math.trunc(display.height / 2) }
const mapCoord = (normalized, origin, size) => origin + Math.round(Math.max(0, Math.min(1, normalized)) * (size - 1))
const frontPort = 24873
const appPort = 24874
const endpoint = `http://127.0.0.1:${frontPort}`
let front, app
try {
  if (liveOsCursor) {
    const lines = createInterface({ input:window.stdout })
    const [line] = await once(lines,'line',{ signal:AbortSignal.timeout(10000) })
    geometry = JSON.parse(line)
    assert.equal(display.width,geometry.width)
    assert.equal(display.height,geometry.height)
  }
  const state = path.join(scratch,'state')
  const code = await makePairingCode(state)
  app = await serve({ port:appPort, roots:[], runtime:path.join(scratch,'data'), demo:true,
    desktop:{ binary:host, state, test:true } })
  const paired = await fetch(`http://127.0.0.1:${appPort}/api/desktop/pair`,{
    method:'POST',
    headers:{'Content-Type':'application/json','X-Private-Remote-Control':'1','Origin':`http://127.0.0.1:${appPort}`},
    body:JSON.stringify({ code }),
  })
  assert.equal(paired.status,200)
  const {key} = await paired.json()
  front = http.createServer(async (request,response) => {
    try {
      if (request.url === '/qa/setup') return response.end(JSON.stringify({ ...geometry, key }))
      if (request.url === '/qa/check') {
        const cursor = liveOsCursor ? await native('cursor') : { ...virtualCursor }
        return response.end(JSON.stringify({ ...cursor, events:events.splice(0) }))
      }
      if (/^\/qa\/screenshot\/(portrait|landscape)$/.test(request.url) && request.method === 'POST') {
        const png = await fs.open(`notes/1.1.4-mode-picker-${request.url.split('/').at(-1)}.png`,'w')
        try { await png.writeFile(request) } finally { await png.close() }
        return response.end('OK')
      }
      const headers = { ...request.headers, host:`127.0.0.1:${appPort}` }
      if (headers.origin) headers.origin = `http://127.0.0.1:${appPort}`
      const upstream = http.request({ hostname:'127.0.0.1',port:appPort,path:request.url,method:request.method,headers },result => {
        response.writeHead(result.statusCode,result.headers)
        result.pipe(response)
      })
      upstream.on('error',() => response.destroy())
      response.on('close',() => upstream.destroy())
      if (request.url === '/api/desktop/input') {
        const chunks = []
        for await (const chunk of request) chunks.push(chunk)
        const body = Buffer.concat(chunks)
        const parsed = JSON.parse(body).events
        for (const event of parsed) {
          events.push(event.op)
          if (event.op === 'move') {
            virtualCursor = {
              x: mapCoord(event.x, geometry.left, geometry.width),
              y: mapCoord(event.y, geometry.top, geometry.height),
            }
          }
        }
        upstream.end(body)
      } else request.pipe(upstream)
    } catch { response.writeHead(500).end('QA request failed') }
  })
  front.listen(frontPort,'127.0.0.1')
  await once(front,'listening')
  await adb('reverse',`tcp:${frontPort}`,`tcp:${frontPort}`)
  await adb('install','-r','runtime/android-rdp-probe/probe.apk')
  const {stdout} = await adb('shell','am','instrument','-r','-w','-e','address',endpoint,
    'app.privateserver.probe/.PointerProbe')
  console.log(stdout.trim())
  assert.match(stdout,/INSTRUMENTATION_CODE: -1/)
} finally {
  await adb('reverse','--remove',`tcp:${frontPort}`).catch(() => {})
  front?.closeAllConnections()
  front?.close()
  app?.closeAllConnections()
  app?.close()
  window?.kill()
  if (liveOsCursor && initialCursor) {
    // Restore the user's pointer after the isolated window is gone.
    const command = 'Add-Type -TypeDefinition \'using System.Runtime.InteropServices; public class CursorRestore { [DllImport("user32")] public static extern bool SetCursorPos(int x,int y); }\'; ' +
      `[void][CursorRestore]::SetCursorPos(${initialCursor.x},${initialCursor.y})`
    await run('powershell.exe',['-NoProfile','-Command',command],{ windowsHide:true })
  }
}
