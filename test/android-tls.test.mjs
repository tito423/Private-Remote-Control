import { test } from 'node:test'
import { execFileSync } from 'node:child_process'
import { randomBytes } from 'node:crypto'
import { mkdtemp, rm } from 'node:fs/promises'
import os from 'node:os'
import path from 'node:path'

test('Android certificate pin keeps hostname and certificate-chain validation', async (t) => {
  const jdk = (tool) => process.env.JAVA_HOME ? path.join(process.env.JAVA_HOME, 'bin', tool) : tool
  const dir = await mkdtemp(path.join(os.tmpdir(), 'private-server-tls-'))
  t.after(() => rm(dir, { recursive: true, force: true }))
  const env = { ...process.env, PRIVATE_SERVER_TLS_TEST_PW: randomBytes(18).toString('base64url') }
  const options = { env, windowsHide: true, stdio: 'pipe' }
  const pass = ['-storepass:env', 'PRIVATE_SERVER_TLS_TEST_PW']
  const type = ['-storetype', 'PKCS12']
  const server = path.join(dir, 'server.p12')
  const other = path.join(dir, 'other.p12')
  const cert = path.join(dir, 'server.cer')
  const trust = path.join(dir, 'trust.p12')
  try {
    for (const store of [server, other]) {
      execFileSync(jdk('keytool'), ['-genkeypair', '-alias', 'test', '-keyalg', 'EC', '-dname', 'CN=localhost',
        '-ext', 'SAN=dns:localhost', '-ext', 'BC=ca:true', '-validity', '1', '-keystore', store, ...type, ...pass], options)
    }
  } catch (error) {
    if (error.code === 'ENOENT') return t.skip('JDK unavailable')
    throw error
  }
  execFileSync(jdk('keytool'), ['-exportcert', '-alias', 'test', '-file', cert, '-keystore', server, ...type, ...pass], options)
  execFileSync(jdk('keytool'), ['-importcert', '-noprompt', '-alias', 'test', '-file', cert, '-keystore', trust, ...type, ...pass], options)
  execFileSync(jdk('javac'), ['-d', dir, 'android/src/app/privateserver/mobile/ServerTls.java',
    'test/android-tls/ServerTlsProbe.java'], options)
  execFileSync(jdk('java'), ['-cp', dir, 'app.privateserver.mobile.ServerTlsProbe', server, other, trust], options)
})
