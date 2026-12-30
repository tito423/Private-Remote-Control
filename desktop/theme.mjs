import { taskError } from './tasks.mjs'

export function makeTheme(run, testMode) {
  let fixture = { apps: 'light', system: 'dark' }

  return {
    get: () => testMode ? { ...fixture } : run('theme-get'),
    set(body) {
      const { mode } = body
      if (!['dark', 'light', 'toggle'].includes(mode)) throw taskError('invalid')
      if (!testMode) return run('theme-set', { mode })
      const next = mode === 'toggle' ? (fixture.apps === 'dark' ? 'light' : 'dark') : mode
      fixture = { apps: next, system: next }
      return { ok: true, ...fixture }
    },
  }
}
