import { randomUUID } from 'node:crypto'
import { setTimeout as delay } from 'node:timers/promises'
import { failure } from '../files.mjs'
import { DEFAULT_WAIT_MS, makeLongPoll } from '../long-poll.mjs'
import { answerUacPrompt, readUacSnapshot } from './session-host.mjs'

const isPromptId = (id) => typeof id === 'string' && id.length === 32 && /^[0-9a-f]+$/.test(id)
export const trustedController = (device) => device?.trusted === true && !device.legacy
const eligiblePhone = (device) => trustedController(device) && device.platform === 'android'
const maxJpeg = 150 * 1024
// The phone pops an alert up once, and Yes / No need the picture. Announcing a prompt without it
// leaves the owner looking at an alert with no buttons, so give the picture a moment to arrive.
const PICTURE_WAIT_MS = 2_500

function readImage(item) {
  if (typeof item?.jpeg !== 'string' || item.jpeg.length > Math.ceil(maxJpeg / 3) * 4 ||
      !/^[A-Za-z0-9+/]+={0,2}$/.test(item.jpeg)) return null
  const jpeg = Buffer.from(item.jpeg, 'base64')
  if (jpeg.length < 4 || jpeg.length > maxJpeg || jpeg.readUInt16BE(0) !== 0xffd8 ||
      jpeg.readUInt16BE(jpeg.length - 2) !== 0xffd9) return null
  const label = (value) => typeof value === 'string' ? value.slice(0, 384) : null
  return { jpeg, program: label(item.program), publisher: label(item.publisher) }
}

export function makeUacAlerts({ auth, audit, isViewOnly, submitAnswer = answerUacPrompt, readSnapshot = readUacSnapshot,
  pictureWaitMs = PICTURE_WAIT_MS }) {
  const active = new Map()
  const polls = makeLongPoll()
  const serverId = randomUUID()
  let revision = 0
  let generation
  let processed = 0
  let online = false
  let locked = false
  let viewer
  const recentViewers = []

  function changed() {
    revision++
    polls.wakeAll()
  }

  function auditViewer(prompt, phase, session) {
    audit.log('security', 'info', 'جلسة مشاهدة طلب صلاحية مسؤول على اللاب.', {
      promptId: prompt.id, phase, sessionId: session.id, deviceId: session.deviceId,
    })
  }

  function announce(prompt) {
    clearTimeout(prompt.pictureTimer)
    prompt.announced = true
    changed()
  }

  function stop(id) {
    const prompt = active.get(id)
    if (!prompt) return
    clearTimeout(prompt.pictureTimer)
    if (prompt.viewer) auditViewer(prompt, 'view-stop', prompt.viewer)
    active.delete(id)
    audit.log('security', 'info', 'اتقفل طلب صلاحية مسؤول على اللاب.', { promptId: id, phase: 'stop' })
  }

  async function update(snapshot) {
    if (!isPromptId(snapshot?.generation) || !Array.isArray(snapshot?.events) || snapshot.events.length > 128) return
    const entries = snapshot.events
    if (entries.some((item) => !isPromptId(item?.id) || !['start', 'stop'].includes(item?.phase) ||
        !Number.isSafeInteger(item?.seq) || item.seq < 1)) return
    if (generation !== snapshot.generation || (processed && entries[0]?.seq > processed + 1)) {
      for (const id of active.keys()) stop(id)
      generation = snapshot.generation
      processed = 0
      changed()
    }
    // Read the pairing registry once per batch, and never enqueue a prompt for future pairings.
    const fresh = entries.filter((item) => item.seq > processed)
    const devices = fresh.some((item) => item.phase === 'start') ? await auth.listDevices() : []
    const recipients = devices.filter((device) => eligiblePhone(device) && !isViewOnly(device.id)).map(({ id }) => id)
    const time = (item) => Number.isSafeInteger(item.at) ? item.at : Date.now()
    const stoppedAt = new Map(fresh.filter((item) => item.phase === 'stop').map((item) => [item.id, time(item)]))
    for (const item of fresh) {
      processed = item.seq
      if (item.phase === 'stop') {
        stop(item.id)
      } else if (!active.has(item.id)) {
        const prompt = { id: item.id, recipients: new Set(recipients), controllers: new Set(), viewer: null, announced: false }
        prompt.pictureTimer = setTimeout(announce, pictureWaitMs, prompt)
        prompt.pictureTimer.unref()
        active.set(item.id, prompt)
        audit.log('security', 'info', 'ظهر طلب صلاحية مسؤول على اللاب.', { promptId: item.id, phase: 'start' })
        // The service snapshot can arrive after the user already dismissed the prompt.
        const started = time(item), ended = stoppedAt.get(item.id) ?? Infinity
        for (const prior of recentViewers) {
          if (prior.ended < started || prior.started > ended) continue
          auditViewer(prompt, 'view-start', prior)
          if (prior.inputs.some((at) => started <= at && at <= ended)) recordControl(prompt, prior)
          auditViewer(prompt, 'view-stop', prior)
        }
        if (viewer && viewer.started <= ended) {
          prompt.viewer = viewer
          auditViewer(prompt, 'view-start', viewer)
          if (viewer.inputs.some((at) => started <= at && at <= ended)) recordControl(prompt, viewer)
        }
      }
    }
    // Behind the lock screen no picture can come, so there is nothing to wait for.
    const lockChanged = locked !== (snapshot.locked === true)
    locked = snapshot.locked === true
    if (locked) {
      for (const prompt of active.values()) if (!prompt.announced) announce(prompt)
    }
    const visible = locked ? undefined : active.get(snapshot.image?.id)
    let imageChanged = false
    for (const prompt of active.values()) {
      if (prompt === visible) {
        if (!prompt.image) {
          prompt.image = readImage(snapshot.image)
          if (prompt.image) announce(prompt)
        }
      } else if (prompt.image) {
        prompt.image = null
        imageChanged = true
      }
    }
    const wasOnline = online
    online = true
    if (!wasOnline || fresh.length || imageChanged || lockChanged) changed()
  }

  function setViewer(session, endedSessionId) {
    if (!session && viewer?.id !== endedSessionId) return
    if (viewer?.id === session?.id) return
    if (viewer) {
      viewer.ended = Date.now()
      recentViewers.push(viewer)
      if (recentViewers.length > 64) recentViewers.shift()
      for (const prompt of active.values()) {
        if (prompt.viewer === viewer) auditViewer(prompt, 'view-stop', viewer)
        prompt.viewer = null
      }
    }
    viewer = session ? { ...session, started: Date.now(), inputs: [] } : null
    if (viewer) {
      for (const prompt of active.values()) {
        prompt.viewer = viewer
        auditViewer(prompt, 'view-start', viewer)
      }
    }
  }

  function recordControl(prompt, session) {
    if (prompt.controllers.has(session.id)) return
    prompt.controllers.add(session.id)
    auditViewer(prompt, 'control', session)
  }

  function control(sessionId) {
    if (viewer?.id !== sessionId) return
    viewer.inputs.push(Date.now())
    if (viewer.inputs.length > 128) viewer.inputs.shift()
    for (const prompt of active.values()) {
      if (prompt.viewer === viewer) recordControl(prompt, viewer)
    }
  }

  function invalidate(deviceId) {
    for (const prompt of active.values()) prompt.recipients.delete(deviceId)
    polls.wake(deviceId)
  }

  async function read(device, after, response, ms = DEFAULT_WAIT_MS) {
    function canReceive() {
      return eligiblePhone(device) && !isViewOnly(device.id)
    }
    if (!canReceive()) throw failure(403, 'تنبيهات صلاحية المسؤول للموبايلات الموثوقة في وضع التحكم بس.')
    if (after === serverId + ':' + revision && !response.destroyed) {
      await polls.wait(device.id, response, ms)
    }
    if (response.destroyed) return
    device = await auth.getDeviceById(device.id)
    if (!canReceive()) throw failure(403, 'صلاحية استقبال التنبيهات اتلغت.')
    return {
      cursor: serverId + ':' + revision,
      alerts: online ? [...active.values()].filter((prompt) => prompt.announced && prompt.recipients.has(device.id)).map(({ id, image }) => ({
        id, locked, program: image?.program ?? null, publisher: image?.publisher ?? null,
        image: image ? '/api/desktop/uac-alerts/image?id=' + id : null,
      })) : [],
    }
  }

  function mayOpen(device, id) {
    return online && eligiblePhone(device) && !isViewOnly(device.id) && active.get(id)?.recipients.has(device.id) === true
  }

  function requirePrompt(device, id) {
    if (!isPromptId(id)) throw failure(400, 'رقم طلب صلاحية المسؤول مش صحيح.')
    if (!eligiblePhone(device) || isViewOnly(device.id)) {
      throw failure(403, 'طلبات صلاحية المسؤول للموبايلات الموثوقة في وضع التحكم بس.')
    }
    const prompt = online && active.get(id)
    if (!prompt) throw failure(410, 'طلب صلاحية المسؤول خلص.')
    if (!prompt.recipients.has(device.id)) throw failure(403, 'الطلب مش متاح للموبايل ده.')
    return prompt
  }

  async function image(device, id) {
    const current = await auth.getDeviceById(device.id)
    const prompt = requirePrompt(current, id)
    if (!prompt.image) throw failure(404, 'صورة الطلب مش متاحة.')
    // Recheck at download time, since the last scheduled poll could predate dismissal.
    const { snapshot } = await readSnapshot()
    if (snapshot?.generation !== generation || snapshot?.image?.id !== id ||
        requirePrompt(current, id) !== prompt || !prompt.image) {
      throw failure(410, 'طلب صلاحية المسؤول خلص.')
    }
    return prompt.image.jpeg
  }

  async function answer(device, readBody) {
    let id, choice, result = 'failed'
    try {
      const body = await readBody()
      id = body?.id
      choice = body?.answer
      if (choice !== 'yes' && choice !== 'no') throw failure(400, 'اختار نعم أو لا.')
      const prompt = requirePrompt(await auth.getDeviceById(device.id), id)
      if (locked) throw failure(423, 'افتح قفل اللاب الأول.')
      if (prompt.answering || prompt.answered) throw failure(410, 'طلب صلاحية المسؤول خلص.')
      prompt.answering = true
      try {
        const response = await submitAnswer(id, choice)
        if (response?.result === 'ok') {
          prompt.answered = true
          result = choice === 'yes' ? 'approved' : 'denied'
        } else if (response?.result === 'closed') {
          prompt.answered = true
          result = 'closed'
        }
      } catch {
        // The service checks and consumes the prompt before invoking the button.
      } finally {
        prompt.answering = false
      }
      return { result }
    } catch (error) {
      result = error.status === 410 ? 'closed' : error.status === 403 ? 'forbidden' : 'failed'
      throw error
    } finally {
      audit.log('security', 'info', 'رد على طلب صلاحية مسؤول على اللاب.', {
        phase: 'answer', deviceId: device.id, promptId: isPromptId(id) ? id : null,
        answer: choice === 'yes' || choice === 'no' ? choice : null, result,
      })
    }
  }

  function stopWatching() {
    if (!online) return
    online = false
    for (const prompt of active.values()) prompt.image = null
    changed()
  }

  return { update, read, mayOpen, image, answer, setViewer, control, invalidate, stopWatching }
}

export async function watchUacAlerts(alerts, signal, readSnapshot = readUacSnapshot, {
  staleMs = 5_000,
  pollMs = 600,
  log = null,
} = {}) {
  let lastSuccess = 0
  let reportedOutage = false
  function markFailure(reason, now) {
    if (lastSuccess && now - lastSuccess > staleMs) {
      alerts.stopWatching()
      lastSuccess = 0
    }
    if (!reportedOutage && !signal.aborted) {
      reportedOutage = true
      log?.warn?.('UAC alerts snapshot unavailable: ' + (reason || 'read-failed'))
    }
  }
  while (!signal.aborted) {
    try {
      const reply = await readSnapshot({ signal })
      if (signal.aborted) break
      const snapshot = reply?.snapshot
      if (snapshot) {
        await alerts.update(snapshot)
        lastSuccess = Date.now()
        if (reportedOutage) {
          reportedOutage = false
          log?.log?.('UAC alerts snapshot restored')
        }
      } else {
        markFailure(reply?.refusal ?? 'empty-snapshot', Date.now())
      }
    } catch (error) {
      // A failed local read or registry lookup is retried, with no data sent to devices.
      markFailure(error?.code ?? error?.name ?? 'exception', Date.now())
    }
    try { await delay(pollMs, undefined, { signal, ref: false }) }
    catch { break }
  }
}
