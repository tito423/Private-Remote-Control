import test from 'node:test'
import assert from 'node:assert/strict'
import { EventEmitter } from 'node:events'
import { DEFAULT_WAIT_MS, makeLongPoll, waitMs } from '../long-poll.mjs'

function fakeResponse() {
  const response = new EventEmitter()
  response.destroyed = false
  response.close = () => {
    response.destroyed = true
    response.emit('close')
  }
  return response
}

test('waitMs parses whole seconds in 1..240 and falls back to 18 s default', () => {
  const parse = (query) => waitMs(new URL('https://laptop.tailnet.ts.net/' + query))
  assert.equal(DEFAULT_WAIT_MS, 18_000)
  assert.equal(parse(''), 18_000)
  assert.equal(parse('?wait='), 18_000)
  assert.equal(parse('?wait=0'), 18_000)
  assert.equal(parse('?wait=241'), 18_000)
  assert.equal(parse('?wait=-5'), 18_000)
  assert.equal(parse('?wait=10.5'), 18_000)
  assert.equal(parse('?wait=10s'), 18_000)
  assert.equal(parse('?wait=+10'), 18_000)
  assert.equal(parse('?wait=1e2'), 18_000)
  assert.equal(parse('?wait=abc'), 18_000)
  assert.equal(parse('?wait=%2010'), 18_000)
  assert.equal(parse('?wait=1'), 1_000)
  assert.equal(parse('?wait=18'), 18_000)
  assert.equal(parse('?wait=240'), 240_000)
})

test('makeLongPoll resolves on timeout', async () => {
  const poll = makeLongPoll()
  const res = fakeResponse()
  const started = Date.now()
  await poll.wait('dev-1', res, 40)
  assert.ok(Date.now() - started >= 30)
  assert.equal(res.listenerCount('close'), 0)
})

test('makeLongPoll wakes only the targeted device and wakeAll wakes all', async () => {
  const poll = makeLongPoll()
  const resA = fakeResponse()
  const resB = fakeResponse()
  let doneA = false
  let doneB = false
  const waitA = poll.wait('a', resA, 5_000).then(() => { doneA = true })
  const waitB = poll.wait('b', resB, 5_000).then(() => { doneB = true })
  poll.wake('a')
  await waitA
  assert.equal(doneA, true)
  assert.equal(doneB, false)
  poll.wakeAll()
  await waitB
  assert.equal(doneB, true)
  assert.equal(resA.listenerCount('close'), 0)
  assert.equal(resB.listenerCount('close'), 0)
})

test('makeLongPoll replaces an older waiter with 409 and keeps the newer waiter alive', async () => {
  const poll = makeLongPoll()
  const oldRes = fakeResponse()
  const newRes = fakeResponse()
  let newDone = false

  const oldWait = poll.wait('dev-1', oldRes, 5_000)
  const newWait = poll.wait('dev-1', newRes, 5_000).then(() => { newDone = true })

  await assert.rejects(oldWait, (error) => error.status === 409)
  assert.equal(oldRes.listenerCount('close'), 0)
  assert.equal(newDone, false)

  // Closing the old response after replacement must not remove the new waiter.
  oldRes.close()
  await new Promise((resolve) => setTimeout(resolve, 20))
  assert.equal(newDone, false)

  poll.wake('dev-1')
  await newWait
  assert.equal(newDone, true)
  assert.equal(newRes.listenerCount('close'), 0)
})

test('makeLongPoll cleans up on response close and ignores destroyed responses', async () => {
  const poll = makeLongPoll()
  const res = fakeResponse()
  const waiting = poll.wait('dev-1', res, 5_000)
  assert.equal(res.listenerCount('close'), 1)
  res.close()
  await waiting
  assert.equal(res.listenerCount('close'), 0)

  const destroyed = fakeResponse()
  destroyed.destroyed = true
  await poll.wait('dev-1', destroyed, 5_000)
  assert.equal(destroyed.listenerCount('close'), 0)
})
