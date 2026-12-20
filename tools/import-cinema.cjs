// SPDX-License-Identifier: Apache-2.0
// The three local shows use existing poster art and music. Only the fire needs a new sound.
const fs = require('node:fs')
const path = require('node:path')
const crypto = require('node:crypto')
const {path: web, revision} = require('./web-source.cjs')(process.argv.slice(2).find(arg => arg !== '--check'))
const root = path.join(__dirname, '../santa-tracker/src/main')
const input = 'static/audio/13742_62cfc6b90b41d59d1ab88c1a1c56ca3c_fireplace_loop.mp3'
const output = 'res/raw/cinema_fireplace.mp3'
const audio = fs.readFileSync(path.join(web, input))
const digest = crypto.createHash('sha256').update(audio).digest('hex')
const manifest = {web: revision, sha256: {[input]: digest}, generated: {[output]: digest}}
for (const [file, contents] of [
  [output, audio],
  ['assets/legal/cinema-sources.json', Buffer.from(JSON.stringify(manifest, null, 2) + '\n')]
]) {
  const target = path.join(root, file)
  if (process.argv.includes('--check')) {
    if (!fs.readFileSync(target).equals(contents)) throw Error('Mismatch: ' + file)
  } else fs.writeFileSync(target, contents)
}
