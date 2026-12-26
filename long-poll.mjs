import { failure } from './files.mjs'

const MS_PER_SECOND = 1_000
// Installed app versions omit ?wait=; keep the historical 18 s hold so they behave unchanged.
const DEFAULT_WAIT_SECONDS = 18
const MIN_WAIT_SECONDS = 1
// The Android app treats a request open for five minutes as dead, so every reply must come before that.
const MAX_WAIT_SECONDS = 240

export const DEFAULT_WAIT_MS = DEFAULT_WAIT_SECONDS * MS_PER_SECOND

export function waitMs(url) {
  const raw = url.searchParams.get('wait')
  if (raw === null || !/^\d+$/.test(raw)) return DEFAULT_WAIT_MS
  const seconds = Number(raw)
  if (seconds < MIN_WAIT_SECONDS || seconds > MAX_WAIT_SECONDS) return DEFAULT_WAIT_MS
  return seconds * MS_PER_SECOND
}

export function makeLongPoll() {
  const waiters = new Map()

  function wait(deviceId, response, ms = DEFAULT_WAIT_MS) {
    if (response.destroyed) return Promise.resolve()
    return new Promise((resolve, reject) => {
      let settled = false
      const entry = {
        finish(error) {
          if (settled) return
          settled = true
          clearTimeout(timer)
          response.off('close', onClose)
          if (waiters.get(deviceId) === entry) waiters.delete(deviceId)
          if (error) reject(error)
          else resolve()
        },
      }
      const onClose = () => entry.finish()
      const timer = setTimeout(() => entry.finish(), ms)
      timer.unref()
      const previous = waiters.get(deviceId)
      // Install the new waiter first so finishing the old one cannot delete it from the map.
      waiters.set(deviceId, entry)
      response.once('close', onClose)
      if (previous) previous.finish(failure(409, 'تم استبدال طلب التنبيهات بطلب أحدث.'))
    })
  }

  function wake(deviceId) {
    waiters.get(deviceId)?.finish()
  }

  function wakeAll() {
    for (const entry of [...waiters.values()]) entry.finish()
  }

  return { wait, wake, wakeAll }
}
