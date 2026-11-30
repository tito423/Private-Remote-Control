import assert from 'node:assert/strict'
import fs from 'node:fs/promises'
import os from 'node:os'
import path from 'node:path'
import { setTimeout as delay } from 'node:timers/promises'
import { test } from 'node:test'
import { watchWindowsSignInPower } from '../desktop/desktop.mjs'

const windows = { host: [100, 64, 0, 1].join('.'), port: 33489 }

async function until(read, expected) {
  const deadline = Date.now() + 5000
  do {
    const value = await read()
    if (value === expected) return
    await delay(25)
  } while (Date.now() < deadline)
  assert.equal(await read(), expected)
}

test('Windows sign-in power monitor gets only the configured endpoint and stops on parent close', async (t) => {
  const directory = await fs.mkdtemp(path.join(os.tmpdir(), 'desktop-power-'))
  t.after(() => fs.rm(directory, { recursive: true, force: true }))
  const state = path.join(directory, 'state.txt')
  const mock = `
    const fs = require('node:fs');
    const [state, command, host, port] = process.argv.slice(1);
    fs.writeFileSync(state, [command, host, port].join(' '));
    process.stdin.on('end', () => fs.appendFileSync(state, ' stopped'));
    process.stdin.resume();
  `
  const stop = watchWindowsSignInPower({
    binary: process.execPath, args: ['--eval', mock, '--', state], windows,
  })
  t.after(stop)
  const read = () => fs.readFile(state, 'utf8').catch((error) => {
    if (error.code !== 'ENOENT') throw error
    return ''
  })
  await until(read, 'rdp-power ' + windows.host + ' 33489')
  stop()
  stop()
  await until(read, 'rdp-power ' + windows.host + ' 33489 stopped')
})

test('Windows sign-in power monitor rejects unsafe endpoints and reports helper failure', async (t) => {
  const logs = []
  const audit = { log: (...entry) => logs.push(entry) }
  for (const invalid of [undefined, { ...windows, host: '127.0.0.1' }, { ...windows, port: '33489' }]) {
    assert.equal(watchWindowsSignInPower({ binary: process.execPath, windows: invalid, audit }), undefined)
  }
  const stop = watchWindowsSignInPower({
    binary: process.execPath, args: ['--eval', 'process.exit(5)', '--'], windows, audit,
  })
  t.after(stop)
  await until(() => logs.length, 1)
  assert.deepEqual(logs[0].slice(0, 2), ['system', 'warn'])
  assert.equal(JSON.stringify(logs).includes(windows.host), false)
})
