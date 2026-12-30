import { test } from 'node:test'
import { execFileSync } from 'node:child_process'
import { mkdtemp, rm } from 'node:fs/promises'
import os from 'node:os'
import path from 'node:path'

test('laptop shell launches keep PowerShell commands intact and within the Windows argument limit', async (t) => {
  const java = (tool) => process.env.JAVA_HOME ? path.join(process.env.JAVA_HOME, 'bin', tool) : tool
  const dir = await mkdtemp(path.join(os.tmpdir(), 'shell-command-java-'))
  t.after(() => rm(dir, { recursive: true, force: true }))
  try {
    execFileSync(java('javac'), ['-encoding', 'UTF-8', '-d', dir, 'android/src/app/privateserver/mobile/ShellCommand.java',
      'test/shell-command/ShellCommandCheck.java'])
  } catch (error) {
    if (error.code === 'ENOENT') return t.skip('JDK unavailable')
    throw error
  }
  execFileSync(java('java'), ['-cp', dir, 'app.privateserver.mobile.ShellCommandCheck'])
})
