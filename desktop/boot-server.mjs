import fs from 'node:fs/promises'
import path from 'node:path'
import { randomUUID } from 'node:crypto'
import { setTimeout as delay } from 'node:timers/promises'
import { protectPath } from '../audit.mjs'

// Both tasks run under the same limited Windows account. The interactive task
// takes over after any desktop session that started before sign-in has ended.
export async function startScheduledServer({ start, runtime, beforeLogon }) {
  const dir = path.join(runtime, 'server-handoff')
  const marker = path.join(dir, 'boot')
  const request = path.join(dir, 'interactive')
  if (beforeLogon) {
    await fs.mkdir(dir, { recursive: true })
    await protectPath(dir, { strict: true })
    const app = await start()
    const generation = randomUUID()
    try {
      await fs.writeFile(marker, generation)
      let requested = false
      while (!requested || app.hasDesktopWork()) {
        const now = new Date()
        await fs.utimes(marker, now, now)
        requested ||= await fs.readFile(request, 'utf8').catch(() => '') === generation
        if (requested) app.handingOff = true
        await delay(500)
      }
      console.log('Desktop sign-in complete; handing the server to the interactive task.')
    } finally {
      await new Promise((resolve) => app.close(resolve))
      await fs.unlink(marker).catch(() => {})
    }
    return
  }

  let acknowledged
  for (let attempts = 0; ; attempts++) {
    let conflict
    if (!acknowledged) {
      try { return await start() } catch (error) {
        if (error.code !== 'EADDRINUSE') throw error
        conflict = error
      }
    }
    const stats = await fs.stat(marker).catch(() => null)
    if (!stats || Date.now() - stats.mtimeMs > 5000) {
      if (acknowledged) return start()
      if (attempts >= 4) throw conflict
    } else {
      const generation = await fs.readFile(marker, 'utf8').catch(() => '')
      if (/^[0-9a-f-]{36}$/.test(generation) && acknowledged !== generation) {
        await fs.writeFile(request, generation)
        acknowledged = generation
      }
    }
    await delay(500)
  }
}
