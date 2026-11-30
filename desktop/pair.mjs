import path from 'node:path'
import { fileURLToPath } from 'node:url'
import { makePairingCode } from './desktop.mjs'

const state = path.resolve(fileURLToPath(new URL('../runtime/desktop/auth',import.meta.url)))
const code = await makePairingCode(state)
process.stdout.write(code)
