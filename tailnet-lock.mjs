import { execFile } from 'node:child_process'
import { randomUUID } from 'node:crypto'
import { isIP } from 'node:net'
import path from 'node:path'
import { promisify } from 'node:util'
import { failure } from './files.mjs'
import { DEFAULT_WAIT_MS, makeLongPoll } from './long-poll.mjs'

const nodeKeyPattern = /^nodekey:[0-9a-f]{64}$/
const signingKeyPattern = /^tlpub:[0-9a-f]{64}$/
const exec = promisify(execFile)

export function installedTailscaleBinary() {
  return path.join(process.env.ProgramFiles || 'C:\\Program Files', 'Tailscale', 'tailscale.exe')
}

async function runTailscale(args) {
  const program = installedTailscaleBinary()
  const { stdout } = await exec(program, args, { shell: false, windowsHide: true, timeout: 8000, maxBuffer: 2 * 1024 * 1024 })
  return stdout
}

function parseStatus(output) {
  const status = JSON.parse(output)
  const key = status?.PublicKey
  if (status?.Enabled !== true || typeof key !== 'string' || !signingKeyPattern.test(key) ||
      !Array.isArray(status.TrustedKeys) || !status.TrustedKeys.some((entry) =>
        entry?.Key === key || (typeof entry?.Public === 'string' && `tlpub:${entry.Public}` === key))) return null

  const peers = new Map()
  for (const peer of Array.isArray(status.FilteredPeers) ? status.FilteredPeers : []) {
    if (typeof peer?.NodeKey !== 'string' || !nodeKeyPattern.test(peer.NodeKey)) continue
    const name = peer.Name || peer.DNSName
    peers.set(peer.NodeKey, {
      name: typeof name === 'string' && name ? name.replace(/\.$/, '').slice(0, 253) : peer.NodeKey.slice(0, 16),
      os: typeof peer.OS === 'string' ? peer.OS.slice(0, 64) : '',
      nodeKey: peer.NodeKey,
      tailscaleIPs: Array.isArray(peer.TailscaleIPs) ? peer.TailscaleIPs.filter((ip) => typeof ip === 'string' && isIP(ip)) : [],
    })
  }
  return { key, peers }
}

export function makeTailnetLock({ audit, run = runTailscale, enabled }) {
  let state = null
  let refreshing = null
  const signing = new Set()
  const signed = new Set()
  const polls = makeLongPoll()
  const serverId = randomUUID()
  let revision = 0
  let lastSnapshot = JSON.stringify(pending())

  const cursor = () => serverId + ':' + revision

  function notifyIfChanged() {
    const snapshot = JSON.stringify(pending())
    if (snapshot === lastSnapshot) return
    lastSnapshot = snapshot
    revision++
    polls.wakeAll()
  }

  function refresh() {
    if (!enabled) return Promise.resolve(null)
    if (refreshing) return refreshing
    refreshing = (async () => {
      let next = null
      try { next = parseStatus(await run(['lock', 'status', '--json'])) } catch {}
      if (next) for (const nodeKey of signed) if (!next.peers.has(nodeKey)) signed.delete(nodeKey)
      state = next
      notifyIfChanged()
      return next
    })().finally(() => { refreshing = null })
    return refreshing
  }

  function pending() {
    return { canSign: state !== null, peers: state ? [...state.peers.values()].filter((peer) => !signed.has(peer.nodeKey)) : [] }
  }

  function invalidate(deviceId) {
    polls.wake(deviceId)
  }

  async function read(deviceId, after, response, ms = DEFAULT_WAIT_MS) {
    if (after === cursor() && !response.destroyed) {
      await polls.wait(deviceId, response, ms)
    }
    if (response.destroyed) return null
    return { cursor: cursor(), ...pending() }
  }

  async function sign(nodeKey, approver, authorize = async () => {}) {
    if (typeof nodeKey !== 'string' || !nodeKeyPattern.test(nodeKey)) throw failure(400, 'مفتاح الجهاز غير صالح.')
    if (signing.has(nodeKey) || signed.has(nodeKey)) throw failure(409, 'التوقيع ده اتطلب بالفعل.')
    signing.add(nodeKey)
    try {
      const current = await refresh()
      const peer = current?.peers.get(nodeKey)
      if (!peer) throw failure(409, 'الجهاز ده مش مستني توقيع من اللاب ده.')
      await authorize()
      try { await run(['lock', 'sign', nodeKey, current.key]) }
      catch { throw failure(502, 'تيل سكيل ما أكدش التوقيع.') }
      signed.add(nodeKey)
      notifyIfChanged()
      audit.log('security', 'info', 'تمت الموافقة على توقيع جهاز في تيل سكيل.', {
        action: 'tailnet-sign', ...approver, peerName: peer.name, nodeKeyPrefix: nodeKey.slice(0, 16),
      })
      return { ok: true }
    } finally {
      signing.delete(nodeKey)
    }
  }

  function watch() {
    if (!enabled) return () => {}
    void refresh()
    const timer = setInterval(refresh, 10_000)
    timer.unref()
    return () => {
      clearInterval(timer)
      polls.wakeAll()
    }
  }

  return { pending, read, sign, invalidate, watch }
}
