import path from 'node:path'
import { makeAuth } from '../auth.mjs'
import { protectLocalState, readLocalConfig } from '../config.mjs'

const filename = path.resolve(process.argv[2])
const config = await readLocalConfig(filename)
await protectLocalState(filename, config)
const auth = makeAuth({ state: config.desktop.state })
const identity = await auth.ensureServerIdentity()

if (process.argv[3] === '--pair') {
  // The setup script captures this pipe and presents the code in a local dialog.
  if (process.stdout.isTTY) throw new Error('Open the pairing dialog with scripts/setup.ps1.')
  const { code } = await auth.createAdminPairingCode()
  process.stdout.write(JSON.stringify({ code, fingerprint: identity.shortFingerprint }))
}
