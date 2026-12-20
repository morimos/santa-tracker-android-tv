// SPDX-License-Identifier: Apache-2.0
// Copy the approved menu_over recordings without evaluating any Web scripts.
const fs = require('node:fs')
const path = require('node:path')
const crypto = require('node:crypto')
const check = process.argv.includes('--check')
const directory = process.argv.slice(2).find(arg => arg !== '--check')
const {path: web, revision} = require('./web-source.cjs')(directory)
const root = path.join(__dirname, '../santa-tracker/src/main')
const sha256 = {}
const generated = {}
const hash = data => crypto.createHash('sha256').update(data).digest('hex')

function read(name) {
  const data = fs.readFileSync(path.join(web, name))
  sha256[name] = hash(data)
  return data
}

function write(name, data) {
  const target = path.join(root, name)
  if (check) {
    if (!fs.readFileSync(target).equals(data)) throw Error('Mismatch: ' + name)
  } else {
    fs.mkdirSync(path.dirname(target), {recursive: true})
    fs.writeFileSync(target, data)
  }
}

// Klang matches the exact scene ID against the editor name. File names often
// differ. The "build" and "snowflake" cues have no matching TV scene.
const clips = {
  generic: 14830, boatload: 14893, codeboogie: 14852, codelab: 14847,
  elfmaker: 14891, elfski: 14882, glider: 14880, gumball: 14844,
  jamband: 14850, jetpack: 14851, mercator: 14832, penguindash: 14846,
  presentbounce: 14843, presentdrop: 14892, racer: 14883, runner: 14835,
  santascanvas: 14876, santasearch: 14837, santaselfie: 14870, seasonofgiving: 14875,
  snowball: 14849, snowbox: 14834, speedsketch: 14874, traditions: 14897,
  translations: 14878, wrapbattle: 14845
}

read('static/src/elements/santa-card.js')
const config = read('static/third_party/lib/klang/config.js').toString()
const audio = fs.readdirSync(path.join(web, 'static/audio'))
for (const [scene, id] of Object.entries(clips)) {
  if (!config.includes(`"file_id":"${id}","editorName":"menu_${scene}_over"`)) {
    throw Error('Unexpected menu_over mapping: ' + scene)
  }
  const matches = audio.filter(file => file.startsWith(id + '_') && file.endsWith('.mp3'))
  if (matches.length !== 1) throw Error('Expected one MP3 for ' + id)
  const data = read('static/audio/' + matches[0])
  const name = 'res/raw/village_focus_' + scene + '.mp3'
  generated[name] = hash(data)
  write(name, data)
}

write('assets/legal/village-focus-sources.json',
  Buffer.from(JSON.stringify({web: revision, sha256, generated}, null, 2) + '\n'))
