import { execFileSync } from 'node:child_process'
import { mkdtemp, rm } from 'node:fs/promises'
import os from 'node:os'
import path from 'node:path'
import { test } from 'node:test'

test('Android clipboard remembers only successful text and image sends', async (t) => {
  const directory = await mkdtemp(path.join(os.tmpdir(), 'prc-clipboard-java-'))
  t.after(() => rm(directory, { recursive: true, force: true }))
  const java = (name) => process.env.JAVA_HOME ? path.join(process.env.JAVA_HOME, 'bin', name) : name
  try {
    execFileSync(java('javac'), ['-d', directory, 'android/src/app/privateserver/mobile/ClipboardDelivery.java',
      'test/android-clipboard/ClipboardDeliveryTest.java'])
  } catch (error) {
    if (error.code === 'ENOENT') return t.skip('JDK unavailable')
    throw error
  }
  execFileSync(java('java'), ['-cp', directory, 'app.privateserver.mobile.ClipboardDeliveryTest'])
})
