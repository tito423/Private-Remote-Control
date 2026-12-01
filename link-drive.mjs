import http from 'node:http'
import fs from 'node:fs/promises'
import path from 'node:path'
import { createHash, randomBytes } from 'node:crypto'
import { spawn } from 'node:child_process'
import { credentialsFile, scope, tokenRequest } from './drive.mjs'

if (process.platform !== 'win32' || !process.argv[2]) throw new Error('Select a Google OAuth Desktop client JSON file.')
const client = JSON.parse(await fs.readFile(process.argv[2], 'utf8')).installed
if (!client?.client_id?.endsWith('.apps.googleusercontent.com') || typeof client.client_secret !== 'string') {
  throw new Error('Select a Google OAuth Desktop client JSON file.')
}
const verifier = randomBytes(48).toString('base64url')
const state = randomBytes(32).toString('base64url')
const challenge = createHash('sha256').update(verifier).digest('base64url')
const destination = credentialsFile()
let callback, timer
let processing = false

const server = http.createServer(async (request, response) => {
  if (request.method !== 'GET' || processing || request.headers.host !== '127.0.0.1:' + server.address().port) {
    response.writeHead(404).end()
    return
  }
  const url = new URL(request.url, callback)
  if (url.pathname !== '/' || url.searchParams.get('state') !== state) {
    response.writeHead(404).end()
    return
  }
  processing = true
  response.setHeader('Content-Type', 'text/html; charset=utf-8')
  response.setHeader('Cache-Control', 'no-store')
  response.setHeader('Referrer-Policy', 'no-referrer')
  let success = false
  try {
    const code = url.searchParams.get('code')
    if (!code) throw new Error('Consent declined')
    const result = await tokenRequest({
      code, code_verifier: verifier, grant_type: 'authorization_code', redirect_uri: callback,
      client_id: client.client_id, client_secret: client.client_secret,
    })
    if (!result.refresh_token || !result.scope?.split(' ').includes(scope)) throw new Error('Drive consent missing')
    await fs.mkdir(path.dirname(destination), { recursive: true })
    const temp = destination + '.' + randomBytes(12).toString('hex') + '.next'
    const saved = { clientId: client.client_id, clientSecret: client.client_secret, refreshToken: result.refresh_token }
    await fs.writeFile(temp, JSON.stringify(saved), { mode: 0o600, flag: 'wx' })
    try { await fs.rename(temp, destination) }
    finally { await fs.unlink(temp).catch(() => {}) }
    success = true
    console.log('Google Drive linked. Refresh the Drive tab in Private Remote Control.')
  } catch {
    process.exitCode = 1
    console.error('Google Drive authorization did not complete.')
  }
  const caption = success ? 'جوجل درايف اتربط. ارجع لتطبيق Private Remote Control واضغط تحديث.' : 'ربط جوجل درايف ماكملش.'
  response.end('<!doctype html><html lang="ar" dir="rtl"><meta charset="utf-8"><title>Private Remote Control</title><h1>' + caption + '</h1></html>')
  clearTimeout(timer)
  server.close()
})

await new Promise((resolve, reject) => {
  server.once('error', reject)
  server.listen(0, '127.0.0.1', resolve)
})
callback = 'http://127.0.0.1:' + server.address().port + '/'
const authorize = new URL('https://accounts.google.com/o/oauth2/v2/auth')
authorize.search = new URLSearchParams({
  client_id: client.client_id, redirect_uri: callback, response_type: 'code', scope, state,
  code_challenge: challenge, code_challenge_method: 'S256', access_type: 'offline', prompt: 'consent',
}).toString()
const browser = spawn('rundll32.exe', ['url.dll,FileProtocolHandler', authorize.href], { windowsHide: true, stdio: 'ignore' })
browser.on('error', () => { console.error('Could not open the Google consent page.'); server.close(); clearTimeout(timer); process.exitCode = 1 })
timer = setTimeout(() => {
  if (processing) return
  console.error('Google consent timed out.')
  server.close()
  process.exitCode = 1
}, 10 * 60 * 1000)
