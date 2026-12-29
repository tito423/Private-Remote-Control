import assert from 'node:assert/strict'
import { execFileSync } from 'node:child_process'
import { mkdtemp, rm } from 'node:fs/promises'
import os from 'node:os'
import path from 'node:path'
import { test } from 'node:test'
import { cleanEvents } from '../desktop/desktop.mjs'

test('Android keyboard preserves long mixed Arabic/English multi-line commits and composing state', async (t) => {
  const directory = await mkdtemp(path.join(os.tmpdir(), 'prc-keyboard-java-'))
  t.after(() => rm(directory, { recursive: true, force: true }))
  const java = (name) => process.env.JAVA_HOME ? path.join(process.env.JAVA_HOME, 'bin', name) : name
  try {
    execFileSync(java('javac'), ['-d', directory,
      'android/src/app/privateserver/mobile/DesktopKeyboard.java',
      'test/android-keyboard/DesktopKeyboardTest.java'])
  } catch (error) {
    if (error.code === 'ENOENT') return t.skip('JDK unavailable')
    throw error
  }
  execFileSync(java('java'), ['-cp', directory, 'app.privateserver.mobile.DesktopKeyboardTest'])
})

test('desktop transport preserves long 25-line mixed Arabic/English text chunks without losing newlines', () => {
  const lines = Array.from({ length: 25 }, (_, index) =>
    `${String(index + 1).padStart(2, '0')} PRC-241 keyboard test: مرحبا بالعالم | English text 0123456789`)
  const expected = lines.join('\n')
  assert.equal(expected.length, 1649)

  const events = []
  for (let offset = 0; offset < expected.length; offset += 500) {
    events.push({ op: 'text', text: expected.slice(offset, offset + 500) })
  }
  const cleaned = cleanEvents(events)
  assert.equal(cleaned.length, 4)
  assert.equal(cleaned.map((item) => item.text).join(''), expected)
  assert.ok(JSON.stringify(cleaned).length <= 14000)
})
