import fs from 'node:fs/promises'
import path from 'node:path'
import {
  createHash,
  createPublicKey,
  generateKeyPairSync,
  randomBytes,
  randomInt,
  randomUUID,
  timingSafeEqual,
  verify as cryptoVerify,
} from 'node:crypto'
import { failure } from './files.mjs'
import { protectPath, whileHeld } from './audit.mjs'

const hashHex = (content) => createHash('sha256').update(content).digest('hex')

function equalHex64(first, second) {
  if (typeof first !== 'string' || typeof second !== 'string') return false
  if (first.length !== 64 || second.length !== 64) return false
  return timingSafeEqual(Buffer.from(first, 'utf8'), Buffer.from(second, 'utf8'))
}

export function formatShortFingerprint(hex) {
  const clean = String(hex ?? '').replace(/[^a-fA-F0-9]/g, '').toUpperCase().slice(0, 16)
  return clean.match(/.{1,4}/g)?.join('-') ?? ''
}

export function computePairingFingerprint(serverSpkiDer, clientSpkiDer, code) {
  const h = createHash('sha256')
    .update(serverSpkiDer)
    .update(Buffer.from(':'))
    .update(clientSpkiDer)
    .update(Buffer.from(':'))
    .update(String(code))
    .digest('hex')
  return formatShortFingerprint(h)
}

async function readJsonFile(filename, fallback) {
  try {
    return JSON.parse(await whileHeld(() => fs.readFile(filename, 'utf8')))
  } catch (error) {
    if (error.code === 'ENOENT') return fallback
    throw error
  }
}

async function saveJsonFile(filename, data) {
  await fs.mkdir(path.dirname(filename), { recursive: true })
  const holding = filename + '.' + randomUUID() + '.next'
  await fs.writeFile(holding, JSON.stringify(data, null, 2), { flag: 'wx', mode: 0o600 })
  try {
    await whileHeld(() => fs.rename(holding, filename))
  } finally {
    await fs.unlink(holding).catch(() => {})
  }
  await protectPath(filename)
}

function normalizeDevice(raw) {
  if (!raw || typeof raw !== 'object') return null
  const until = Number(raw.until) || 0
  // Legacy migrated device from 1.1.3-1.1.5: { digest, until }
  if (!raw.id && typeof raw.digest === 'string') {
    const id = 'legacy-' + hashHex('legacy-id:' + raw.digest).slice(0, 12)
    const fp = hashHex('legacy-fp:' + raw.digest)
    return {
      id,
      digest: raw.digest,
      publicKey: null,
      keyAlgorithm: 'legacy-bearer',
      fingerprint: fp,
      shortFingerprint: formatShortFingerprint(fp),
      deviceName: 'جهاز أندرويد (مقترن سابقًا)',
      platform: 'android',
      trusted: false,
      pairedAt: Math.max(0, until - 180 * 24 * 60 * 60 * 1000),
      lastSeen: null,
      until,
      legacy: true,
    }
  }
  if (typeof raw.id !== 'string' || !raw.id) return null
  return {
    id: raw.id,
    digest: typeof raw.digest === 'string' ? raw.digest : null,
    publicKey: typeof raw.publicKey === 'string' ? raw.publicKey : null,
    keyAlgorithm: raw.keyAlgorithm ?? (raw.publicKey ? 'ecdsa-p256' : 'legacy-bearer'),
    fingerprint: typeof raw.fingerprint === 'string' ? raw.fingerprint : '',
    shortFingerprint: raw.shortFingerprint || formatShortFingerprint(raw.fingerprint),
    deviceName: typeof raw.deviceName === 'string' && raw.deviceName.trim() ? raw.deviceName.trim().slice(0, 80) : 'جهاز مقترن',
    platform: ['windows', 'android', 'linux', 'macos', 'ios'].includes(raw.platform) ? raw.platform : 'other',
    trusted: raw.trusted === true,
    pairedAt: Number(raw.pairedAt) || Date.now(),
    lastSeen: raw.lastSeen ? Number(raw.lastSeen) : null,
    until,
    legacy: raw.legacy === true || (!raw.publicKey && Boolean(raw.digest)),
  }
}

export function sanitizeDeviceForAdmin(device) {
  return {
    id: device.id,
    deviceName: device.deviceName,
    platform: device.platform,
    keyAlgorithm: device.keyAlgorithm,
    shortFingerprint: device.shortFingerprint,
    trusted: device.trusted === true,
    pairedAt: device.pairedAt,
    lastSeen: device.lastSeen,
    until: device.until,
    legacy: device.legacy === true,
  }
}

function validateAndCanonicalizePublicKey(pemOrSpkiBase64) {
  if (typeof pemOrSpkiBase64 !== 'string' || pemOrSpkiBase64.length < 32 || pemOrSpkiBase64.length > 4096) {
    throw failure(400, 'مفتاح الجهاز العام غير صالح.')
  }
  let keyObj
  try {
    const trimmed = pemOrSpkiBase64.trim()
    if (trimmed.startsWith('-----BEGIN PUBLIC KEY-----')) {
      keyObj = createPublicKey({ key: trimmed, format: 'pem', type: 'spki' })
    } else {
      const der = Buffer.from(trimmed, 'base64')
      keyObj = createPublicKey({ key: der, format: 'der', type: 'spki' })
    }
  } catch {
    throw failure(400, 'مفتاح الجهاز العام غير صالح.')
  }
  const keyType = keyObj.asymmetricKeyType
  let algorithm
  if (keyType === 'ed25519') {
    algorithm = 'ed25519'
  } else if (keyType === 'ec') {
    const curve = keyObj.asymmetricKeyDetails?.namedCurve
    if (curve !== 'prime256v1' && curve !== 'P-256' && curve !== 'secp256r1') {
      throw failure(400, 'نوع المنحنى غير مدعوم. استخدم P-256 أو Ed25519.')
    }
    algorithm = 'ecdsa-p256'
  } else {
    throw failure(400, 'نوع مفتاح الجهاز غير مدعوم. استخدم ECDSA P-256 أو Ed25519.')
  }
  const spkiDer = keyObj.export({ format: 'der', type: 'spki' })
  const spkiPem = keyObj.export({ format: 'pem', type: 'spki' }).toString('utf8')
  const fingerprint = hashHex(spkiDer)
  return { keyObj, algorithm, spkiDer, spkiPem, fingerprint, shortFingerprint: formatShortFingerprint(fingerprint) }
}

export async function makePairingCode(state, fixedCodeOrOptions) {
  await fs.mkdir(state, { recursive: true })
  await protectPath(state)
  let fixedCode
  let trustOnPair = false
  let ttlMs = 5 * 60 * 1000
  if (typeof fixedCodeOrOptions === 'string') {
    fixedCode = fixedCodeOrOptions
  } else if (fixedCodeOrOptions && typeof fixedCodeOrOptions === 'object') {
    fixedCode = fixedCodeOrOptions.fixedCode
    trustOnPair = fixedCodeOrOptions.trustOnPair === true
    if (Number.isFinite(fixedCodeOrOptions.ttlMs) && fixedCodeOrOptions.ttlMs > 0) {
      ttlMs = fixedCodeOrOptions.ttlMs
    }
  }
  const code = fixedCode ?? String(randomInt(1000000000, 10000000000))
  const salt = randomBytes(24).toString('hex')
  const record = {
    salt,
    digest: hashHex(salt + code),
    createdAt: Date.now(),
    deadline: Date.now() + ttlMs,
    remaining: 5,
    burned: false,
    cooldownUntil: 0,
    trustOnPair,
  }
  await saveJsonFile(path.join(state, 'pair.json'), record)
  return code
}

export function makeAuth({
  state,
  audit,
  maxDevices = () => 10,
  nonceTtlMs = 60_000,
  clockSkewMs = 60_000,
  cooldownMs = 60_000,
  sessionTokenTtlMs = 5 * 60 * 1000,
  onDeviceInvalidated = () => {},
}) {
  const pairFile = path.join(state, 'pair.json')
  const devicesFile = path.join(state, 'devices.json')
  const identityFile = path.join(state, 'server-identity.json')

  const nonces = new Map() // nonce -> { expiresAt }
  const sessionTokens = new Map() // tokenDigest -> { deviceId, expiresAt }
  const keyCache = new Map() // deviceId -> { pem, keyObj, algorithm }
  const lastSeenPersist = new Map() // deviceId -> ts

  let pairingLock = false
  let serverIdentityPromise = null
  let activeAdminCode = null // in-memory only for currently active code created via admin channel
  let lastPairedSummary = null

  async function ensureServerIdentity() {
    if (!serverIdentityPromise) {
      serverIdentityPromise = (async () => {
        await fs.mkdir(state, { recursive: true })
        await protectPath(state)
        let saved = await readJsonFile(identityFile, null)
        if (!saved?.publicKeyPem || !saved?.privateKeyPem) {
          const pair = generateKeyPairSync('ec', { namedCurve: 'prime256v1' })
          saved = {
            algorithm: 'ecdsa-p256',
            publicKeyPem: pair.publicKey.export({ format: 'pem', type: 'spki' }).toString('utf8'),
            privateKeyPem: pair.privateKey.export({ format: 'pem', type: 'pkcs8' }).toString('utf8'),
            createdAt: Date.now(),
          }
          await saveJsonFile(identityFile, saved)
        }
        const pubKey = createPublicKey({ key: saved.publicKeyPem, format: 'pem', type: 'spki' })
        const spkiDer = pubKey.export({ format: 'der', type: 'spki' })
        const fingerprint = hashHex(spkiDer)
        return {
          algorithm: saved.algorithm,
          publicKeyPem: saved.publicKeyPem,
          spkiDer,
          fingerprint,
          shortFingerprint: formatShortFingerprint(fingerprint),
        }
      })()
    }
    return serverIdentityPromise
  }

  function pruneNonces() {
    const now = Date.now()
    for (const [key, entry] of nonces) {
      if (entry.expiresAt <= now) nonces.delete(key)
    }
    while (nonces.size > 2048) {
      const oldest = nonces.keys().next().value
      nonces.delete(oldest)
    }
  }

  function issueNonce() {
    pruneNonces()
    const nonce = randomBytes(32).toString('base64url')
    const expiresAt = Date.now() + nonceTtlMs
    nonces.set(nonce, { expiresAt })
    return { nonce, expiresAt }
  }

  async function issueChallenge() {
    const identity = await ensureServerIdentity()
    const { nonce, expiresAt } = issueNonce()
    return {
      nonce,
      expiresAt,
      serverFingerprint: identity.fingerprint,
      shortServerFingerprint: identity.shortFingerprint,
    }
  }

  async function loadDevices() {
    const raw = await readJsonFile(devicesFile, [])
    if (!Array.isArray(raw)) return []
    const now = Date.now()
    let migrated = false
    const list = []
    for (const entry of raw) {
      const normalized = normalizeDevice(entry)
      if (!normalized || normalized.until <= now) continue
      if (!entry.id) migrated = true
      list.push(normalized)
    }
    if (migrated) {
      await saveJsonFile(devicesFile, list).catch(() => {})
      audit?.log('security', 'info', 'تمت ترقية سجل الأجهزة المقترنة السابق تلقائيًا دون إعادة اقتران.', { count: list.length })
    }
    return list
  }

  async function listDevices() {
    const devices = await loadDevices()
    return devices.map(sanitizeDeviceForAdmin)
  }

  async function getDeviceById(deviceId) {
    if (typeof deviceId !== 'string' || !deviceId) return null
    const devices = await loadDevices()
    return devices.find((d) => d.id === deviceId) ?? null
  }

  function touchLastSeen(deviceId) {
    const now = Date.now()
    const last = lastSeenPersist.get(deviceId) ?? 0
    if (now - last < 30_000) return
    lastSeenPersist.set(deviceId, now)
    loadDevices().then(async (devices) => {
      const target = devices.find((d) => d.id === deviceId)
      if (!target) return
      target.lastSeen = now
      await saveJsonFile(devicesFile, devices)
    }).catch(() => {})
  }

  async function createAdminPairingCode({ trustOnPair = false, ttlMs = 5 * 60 * 1000 } = {}) {
    const identity = await ensureServerIdentity()
    const code = await makePairingCode(state, { trustOnPair: trustOnPair === true, ttlMs })
    const claim = await readJsonFile(pairFile, null)
    activeAdminCode = {
      code,
      expiresAt: claim.deadline,
      remaining: claim.remaining,
      trustOnPair: claim.trustOnPair === true,
    }
    lastPairedSummary = null
    audit?.log('security', 'info', 'تم توليد رمز اقتران مؤقت جديد من اللابتوب.', { trustOnPair: claim.trustOnPair === true })
    return {
      code,
      expiresAt: claim.deadline,
      remaining: claim.remaining,
      trustOnPair: claim.trustOnPair === true,
      serverFingerprint: identity.fingerprint,
      shortServerFingerprint: identity.shortFingerprint,
    }
  }

  async function cancelPairingCode() {
    activeAdminCode = null
    await fs.unlink(pairFile).catch(() => {})
    audit?.log('security', 'info', 'تم إلغاء رمز الاقتران الحالي.')
    return { ok: true }
  }

  async function getPairingStatus() {
    const identity = await ensureServerIdentity()
    const claim = await readJsonFile(pairFile, null)
    const now = Date.now()
    const active = Boolean(claim && !claim.burned && claim.deadline > now && claim.remaining > 0)
    if (!active) activeAdminCode = null
    return {
      active,
      code: active && activeAdminCode?.expiresAt === claim.deadline ? activeAdminCode.code : null,
      expiresAt: claim?.deadline ?? 0,
      remaining: claim?.remaining ?? 0,
      burned: Boolean(claim?.burned),
      cooldownUntil: claim?.cooldownUntil && claim.cooldownUntil > now ? claim.cooldownUntil : 0,
      trustOnPair: Boolean(claim?.trustOnPair),
      serverFingerprint: identity.fingerprint,
      shortServerFingerprint: identity.shortFingerprint,
      lastPaired: lastPairedSummary,
    }
  }

  async function pair(input, { allowLegacyPair = true } = {}) {
    if (!input || typeof input !== 'object') throw failure(400, 'بيانات الاقتران غير صالحة.')
    if (!/^\d{10}$/.test(input.code ?? '')) throw failure(400, 'اكتب رمز الاقتران المكوّن من عشر أرقام.')
    if (pairingLock) throw failure(429, 'في محاولة اقتران شغّالة.')
    pairingLock = true
    try {
      const now = Date.now()
      const claim = await readJsonFile(pairFile, null)
      if (!claim) throw failure(403, 'طلّع رمز اقتران جديد من اللابتوب.')
      if (claim.cooldownUntil && claim.cooldownUntil > now) {
        audit?.log('security', 'warn', 'تم رفض محاولة اقتران أثناء فترة التهدئة بعد محاولات فاشلة.')
        throw failure(429, 'محاولات اقتران خاطئة كتيرة. استنى لحظة وطلّع رمز جديد.')
      }
      if (claim.burned || claim.deadline < now || claim.remaining <= 0) {
        activeAdminCode = null
        throw failure(403, 'طلّع رمز اقتران جديد من اللابتوب.')
      }
      const matches = equalHex64(hashHex(claim.salt + input.code), claim.digest)
      if (!matches) {
        claim.remaining = Math.max(0, (Number(claim.remaining) || 1) - 1)
        if (claim.remaining <= 0) {
          claim.burned = true
          claim.cooldownUntil = now + cooldownMs
          activeAdminCode = null
          audit?.log('security', 'warn', 'تم حرق رمز الاقتران وتفعيل التهدئة بعد 5 محاولات خاطئة.')
        } else {
          audit?.log('security', 'warn', 'محاولة اقتران برمز خاطئ.', { remaining: claim.remaining })
        }
        await saveJsonFile(pairFile, claim)
        if (claim.burned) throw failure(429, 'تم إبطال الرمز بعد محاولات خاطئة. استنى وطلّع رمز جديد.')
        throw failure(403, 'رمز الاقتران غلط.')
      }

      const devices = await loadDevices()
      const limit = maxDevices()
      if (devices.length >= limit) throw failure(409, `وصلت لحد الأجهزة (${limit}). امسح اقتران قديم أو زوّد الحد من اللاب.`)

      const identity = await ensureServerIdentity()
      const deviceName = typeof input.deviceName === 'string' && input.deviceName.trim()
        ? input.deviceName.trim().slice(0, 80)
        : (input.publicKey ? 'جهاز ويندوز' : 'موبايل أندرويد')
      const platform = ['windows', 'android', 'linux', 'macos', 'ios'].includes(input.platform)
        ? input.platform
        : (input.publicKey ? 'windows' : 'android')
      const until = now + 180 * 24 * 60 * 60 * 1000
      // Trust is strictly decided server-side by the owner on the laptop (DECISIONS.md)
      const trusted = claim.trustOnPair === true

      if (input.publicKey) {
        const parsed = validateAndCanonicalizePublicKey(input.publicKey)
        const compareFingerprint = computePairingFingerprint(identity.spkiDer, parsed.spkiDer, input.code)
        const deviceId = randomUUID()
        const record = {
          id: deviceId,
          digest: null,
          publicKey: parsed.spkiPem,
          keyAlgorithm: parsed.algorithm,
          fingerprint: parsed.fingerprint,
          shortFingerprint: parsed.shortFingerprint,
          deviceName,
          platform,
          trusted,
          pairedAt: now,
          lastSeen: now,
          until,
          legacy: false,
        }
        devices.push(record)
        await fs.unlink(pairFile).catch(() => {})
        activeAdminCode = null
        await saveJsonFile(devicesFile, devices)
        lastPairedSummary = {
          deviceId,
          deviceName,
          platform,
          trusted,
          shortFingerprint: parsed.shortFingerprint,
          compareFingerprint,
          pairedAt: now,
        }
        audit?.log('security', 'info', `تم اقتران جهاز جديد: ${deviceName}`, {
          deviceId, platform, trusted, shortFingerprint: parsed.shortFingerprint,
        })
        audit?.emit('device-paired', { device: sanitizeDeviceForAdmin(record), compareFingerprint })
        return {
          deviceId,
          trusted,
          until,
          deviceFingerprint: parsed.fingerprint,
          shortDeviceFingerprint: parsed.shortFingerprint,
          serverFingerprint: identity.fingerprint,
          shortServerFingerprint: identity.shortFingerprint,
          serverPublicKey: identity.publicKeyPem,
          compareFingerprint,
        }
      }

      if (!allowLegacyPair) {
        throw failure(400, 'الاقتران يتطلب مفتاح جهاز غير متماثل.')
      }

      // Backward-compatible Android 1.1.5 pairing (bearer X-Desktop-Key)
      const token = randomBytes(32).toString('base64url')
      const digest = hashHex(token)
      const deviceId = randomUUID()
      const fp = hashHex('legacy-fp:' + digest)
      const record = {
        id: deviceId,
        digest,
        publicKey: null,
        keyAlgorithm: 'legacy-bearer',
        fingerprint: fp,
        shortFingerprint: formatShortFingerprint(fp),
        deviceName,
        platform,
        trusted,
        pairedAt: now,
        lastSeen: now,
        until,
        legacy: true,
      }
      devices.push(record)
      await fs.unlink(pairFile).catch(() => {})
      activeAdminCode = null
      await saveJsonFile(devicesFile, devices)
      lastPairedSummary = {
        deviceId,
        deviceName,
        platform,
        trusted,
        shortFingerprint: record.shortFingerprint,
        compareFingerprint: record.shortFingerprint,
        pairedAt: now,
      }
      audit?.log('security', 'info', `تم اقتران جهاز (وضع توافق 1.1.5): ${deviceName}`, { deviceId, platform, trusted })
      audit?.emit('device-paired', { device: sanitizeDeviceForAdmin(record) })
      return {
        key: token,
        deviceId,
        trusted,
        serverFingerprint: identity.fingerprint,
        shortServerFingerprint: identity.shortFingerprint,
      }
    } finally {
      pairingLock = false
    }
  }

  function getCachedKey(device) {
    const cached = keyCache.get(device.id)
    if (cached && cached.pem === device.publicKey) return cached
    const keyObj = createPublicKey({ key: device.publicKey, format: 'pem', type: 'spki' })
    const entry = { pem: device.publicKey, keyObj, algorithm: device.keyAlgorithm }
    keyCache.set(device.id, entry)
    return entry
  }

  async function verifySignedRequest({ method, pathWithQuery, deviceId, nonce, timestamp, signature, deferNextNonce = false }) {
    if (typeof deviceId !== 'string' || !deviceId
      || typeof nonce !== 'string' || !nonce
      || typeof signature !== 'string' || !signature) {
      throw failure(403, 'توقيع الجهاز مطلوب.')
    }
    const ts = Number(timestamp)
    const now = Date.now()
    if (!Number.isFinite(ts) || Math.abs(now - ts) > clockSkewMs) {
      audit?.log('security', 'warn', 'تم رفض طلب بتوقيت منتهي أو غير صالح.', { deviceId })
      throw failure(403, 'توقيت الطلب غير صالح أو منتهي.')
    }

    // Atomic single-use nonce check (prevents replay attacks)
    const nonceEntry = nonces.get(nonce)
    if (!nonceEntry || nonceEntry.expiresAt <= now) {
      nonces.delete(nonce)
      audit?.log('security', 'warn', 'تم رفض محاولة إعادة استخدام أو nonce منتهي.', { deviceId })
      throw failure(403, 'رمز التحدي منتهي أو مستخدم من قبل.')
    }
    nonces.delete(nonce)

    const device = await getDeviceById(deviceId)
    if (!device || !device.publicKey) {
      audit?.log('security', 'warn', 'تم رفض طلب من جهاز غير مقترن أو ملغي.', { deviceId })
      throw failure(403, 'الجهاز غير مقترن أو تم إلغاء اقترانه.')
    }

    const payload = Buffer.from(`${method.toUpperCase()}\n${pathWithQuery}\n${ts}\n${nonce}\n${deviceId}`, 'utf8')
    let sigBytes
    try {
      sigBytes = Buffer.from(signature, 'base64url')
    } catch {
      throw failure(403, 'توقيع الجهاز غير صالح.')
    }
    if (!sigBytes.length || sigBytes.length > 512) {
      throw failure(403, 'توقيع الجهاز غير صالح.')
    }

    const { keyObj, algorithm } = getCachedKey(device)
    let valid = false
    try {
      if (algorithm === 'ed25519') {
        valid = cryptoVerify(null, payload, keyObj, sigBytes)
      } else {
        // ECDSA P-256: support standard DER (Rfc3279) and 64-byte IEEE P1363
        if (sigBytes.length === 64) {
          valid = cryptoVerify('sha256', payload, { key: keyObj, dsaEncoding: 'ieee-p1363' }, sigBytes)
        }
        if (!valid) {
          valid = cryptoVerify('sha256', payload, { key: keyObj, dsaEncoding: 'der' }, sigBytes)
        }
      }
    } catch {
      valid = false
    }

    if (!valid) {
      audit?.log('security', 'warn', 'فشل التحقق من توقيع الجهاز.', { deviceId: device.id, deviceName: device.deviceName })
      throw failure(403, 'توقيع الجهاز غير صحيح.')
    }

    touchLastSeen(device.id)
    // Long-poll routes issue the next nonce when sending the reply so it has not expired after a long wait.
    const nextNonce = deferNextNonce ? null : issueNonce().nonce
    return { device, nextNonce, legacy: false }
  }

  async function verifyLegacyDesktopKey(value) {
    if (typeof value !== 'string' || !/^[A-Za-z0-9_-]{43}$/.test(value)) {
      throw failure(403, 'اعمل اقتران للموبايل من اللاب.')
    }
    const tokenDigest = hashHex(value)
    const devices = await loadDevices()
    const device = devices.find((d) => d.digest && equalHex64(d.digest, tokenDigest))
    if (!device) {
      throw failure(403, 'اقتران الموبايل انتهى. اربطه من اللاب من جديد.')
    }
    touchLastSeen(device.id)
    return { device, legacy: true }
  }

  function issueSessionToken(device) {
    const raw = randomBytes(32).toString('base64url')
    const digest = hashHex(raw)
    const expiresAt = Date.now() + sessionTokenTtlMs
    sessionTokens.set(digest, { deviceId: device.id, expiresAt })
    return { token: raw, expiresAt }
  }

  async function verifySessionToken(rawToken, deviceIdHeader) {
    if (typeof rawToken !== 'string' || rawToken.length < 32) throw failure(403, 'جلسة الجهاز غير صالحة.')
    if (typeof deviceIdHeader !== 'string' || !deviceIdHeader) throw failure(403, 'معرّف الجهاز مطلوب.')
    const digest = hashHex(rawToken)
    const entry = sessionTokens.get(digest)
    if (!entry || entry.expiresAt <= Date.now()) {
      sessionTokens.delete(digest)
      throw failure(403, 'جلسة الجهاز انتهت.')
    }
    if (entry.deviceId !== deviceIdHeader) {
      throw failure(403, 'جلسة الجهاز غير مطابقة.')
    }
    const device = await getDeviceById(entry.deviceId)
    if (!device) {
      sessionTokens.delete(digest)
      throw failure(403, 'تم إلغاء اقتران الجهاز.')
    }
    touchLastSeen(device.id)
    return { device, legacy: false }
  }

  function purgeDeviceTokens(deviceId) {
    for (const [digest, entry] of sessionTokens) {
      if (entry.deviceId === deviceId) sessionTokens.delete(digest)
    }
  }

  async function setDeviceTrust(deviceId, trusted) {
    const devices = await loadDevices()
    const target = devices.find((d) => d.id === deviceId)
    if (!target) throw failure(404, 'الجهاز غير موجود.')
    const nextTrust = trusted === true
    const wasTrusted = target.trusted === true
    target.trusted = nextTrust
    await saveJsonFile(devicesFile, devices)
    audit?.log('security', 'info', nextTrust ? `تمت إضافة الجهاز للموثوقين: ${target.deviceName}` : `تم إلغاء الثقة عن الجهاز: ${target.deviceName}`, {
      deviceId: target.id, trusted: nextTrust,
    })
    if (wasTrusted && !nextTrust) {
      purgeDeviceTokens(target.id)
      await onDeviceInvalidated(target.id, 'untrusted')
    }
    const clean = sanitizeDeviceForAdmin(target)
    audit?.emit('device-updated', clean)
    return clean
  }

  async function revokeDevice(deviceId) {
    const devices = await loadDevices()
    const target = devices.find((d) => d.id === deviceId)
    if (!target) throw failure(404, 'الجهاز غير موجود.')
    const remaining = devices.filter((d) => d.id !== deviceId)
    await saveJsonFile(devicesFile, remaining)
    keyCache.delete(deviceId)
    purgeDeviceTokens(deviceId)
    await onDeviceInvalidated(deviceId, 'revoked')
    audit?.log('security', 'warn', `تم إلغاء اقتران الجهاز وإنهاء جلساته فورًا: ${target.deviceName}`, { deviceId })
    audit?.emit('device-revoked', { id: deviceId })
    return { ok: true, id: deviceId }
  }

  async function authenticateRequest(request, url, { allowLegacy = false, requireDesktopKeyIfLegacy = false, requireSignature = false, deferNextNonce = false } = {}) {
    const hasSignedHeaders = Boolean(
      request.headers['x-auth-signature']
      || request.headers['x-auth-nonce']
      || request.headers['x-auth-timestamp']
    )
    if (hasSignedHeaders) {
      return verifySignedRequest({
        method: request.method,
        pathWithQuery: url.pathname + url.search,
        deviceId: request.headers['x-device-id'],
        nonce: request.headers['x-auth-nonce'],
        timestamp: request.headers['x-auth-timestamp'],
        signature: request.headers['x-auth-signature'],
        deferNextNonce,
      })
    }
    if (requireSignature) throw failure(403, 'توقيع الجهاز مطلوب.')
    const sessionToken = request.headers['x-device-session']
    if (sessionToken) {
      return verifySessionToken(sessionToken, request.headers['x-device-id'])
    }
    const legacyKey = request.headers['x-desktop-key']
    if (legacyKey && allowLegacy) {
      return verifyLegacyDesktopKey(legacyKey)
    }
    if (allowLegacy && !requireDesktopKeyIfLegacy) {
      return {
        device: {
          id: 'legacy-tailscale',
          deviceName: 'تطبيق أندرويد (1.1.5)',
          platform: 'android',
          trusted: false,
          legacy: true,
        },
        legacy: true,
      }
    }
    throw failure(403, 'مصادقة مفتاح الجهاز مطلوبة.')
  }

  return {
    ensureServerIdentity,
    issueChallenge,
    issueNextNonce: () => issueNonce().nonce,
    createAdminPairingCode,
    cancelPairingCode,
    getPairingStatus,
    pair,
    listDevices,
    getDeviceById,
    setDeviceTrust,
    revokeDevice,
    verifySignedRequest,
    verifyLegacyDesktopKey,
    issueSessionToken,
    authenticateRequest,
    loadDevices,
  }
}
