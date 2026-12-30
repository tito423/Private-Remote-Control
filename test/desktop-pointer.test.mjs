import { test } from 'node:test'
import { execFileSync } from 'node:child_process'
import { access, mkdtemp, rm } from 'node:fs/promises'
import os from 'node:os'
import path from 'node:path'
import { cleanEvents, streamView } from '../desktop/desktop.mjs'
import assert from 'node:assert/strict'

const pointer = 'android/src/app/privateserver/mobile/DesktopPointer.java'
const fixtures = 'test/desktop-pointer'

test('Android pointer geometry preserves physical pixel centers and fractional screen movement', async (t) => {
  const java = (tool) => process.env.JAVA_HOME ? path.join(process.env.JAVA_HOME,'bin',tool) : tool
  const dir = await mkdtemp(path.join(os.tmpdir(),'desktop-pointer-java-'))
  t.after(() => rm(dir,{ recursive:true, force:true }))
  try {
    execFileSync(java('javac'),['-d',dir,pointer,'android/src/app/privateserver/mobile/StreamRegion.java',path.join(fixtures,'PointerMath.java')])
  } catch (error) {
    if (error.code === 'ENOENT') return t.skip('JDK unavailable')
    throw error
  }
  execFileSync(java('java'),['-cp',dir,'app.privateserver.mobile.PointerMath'])
})

test('Windows pointer mapping rounds and applies both positive and negative monitor offsets', async (t) => {
  if (process.platform !== 'win32') return t.skip('Windows .NET Framework required')
  const csc = path.join(process.env.WINDIR,'Microsoft.NET/Framework64/v4.0.30319/csc.exe')
  try { await access(csc) } catch { return t.skip('Windows .NET Framework compiler unavailable') }
  const dir = await mkdtemp(path.join(os.tmpdir(),'desktop-pointer-win-'))
  t.after(() => rm(dir,{ recursive:true, force:true }))
  const binary = path.join(dir,'mapping.exe')
  execFileSync('powershell.exe', ['-NoProfile', '-ExecutionPolicy', 'Bypass', '-File', 'desktop/build.ps1',
    '-OutputPath', binary, '-TestSource', path.join(fixtures, 'WindowsPointerMath.cs'), '-TestEntry', 'WindowsPointerMath'],
  { stdio: 'inherit' })
  execFileSync(binary)
})

test('desktop transport preserves fractional coordinates and button order', () => {
  const events = [
    {op:'move',x:0.507832344238,y:0.0000132143238}, {op:'left-down'},
    {op:'move',x:1,y:0}, {op:'left-up'},
  ]
  assert.deepEqual(cleanEvents(events),events)
  assert.throws(() => cleanEvents([{op:'move',x:Infinity,y:0}]))
})

test('desktop wheel transport preserves both axes and still accepts vertical-only events', () => {
  const events = [
    {op:'move',x:0.3,y:0.7}, {op:'wheel',delta:3},
    {op:'wheel',delta:0,deltaX:12}, {op:'wheel',delta:-12,deltaX:-4},
  ]
  assert.deepEqual(cleanEvents(events),events)
  for (const deltaX of [-13,13,0.5,'1',null,Infinity]) {
    assert.throws(() => cleanEvents([{op:'wheel',delta:0,deltaX}]), {status:400})
  }
})

test('a zoom view is accepted only inside the monitor and the whole monitor means no view', () => {
  assert.deepEqual(streamView({ x: 0.25, y: 0.5, width: 0.2, height: 0.5 }), { x: 0.25, y: 0.5, width: 0.2, height: 0.5 })
  assert.equal(streamView({ x: 0, y: 0, width: 1, height: 1 }), null)
  for (const bad of [
    { x: 0.9, y: 0, width: 0.2, height: 0.2 }, { x: -0.1, y: 0, width: 0.2, height: 0.2 },
    { x: '0.1', y: 0, width: 0.2, height: 0.2 }, { x: 0, y: 0, width: NaN, height: 0.2 }, { x: 0, y: 0 },
  ]) assert.throws(() => streamView(bad), { status: 400 })
})
