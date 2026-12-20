// SPDX-License-Identifier: Apache-2.0
// Optional offline importer. Read only the pinned Web checkout, never execute its scripts.
const fs = require('node:fs')
const path = require('node:path')
const crypto = require('node:crypto')
const sharp = require('sharp')
const {path: web, revision} = require('./web-source.cjs')(process.argv[2])
const root = path.join(__dirname, '../santa-tracker/src/main')
const check = process.argv.includes('--check')
const sha256 = {}
const generated = {}
const hash = data => crypto.createHash('sha256').update(data).digest('hex')

function read(name) {
  const data = fs.readFileSync(path.join(web, name))
  sha256[name] = hash(data)
  return data
}

function write(name, data, record = true) {
  if (record) generated[name] = hash(data)
  const target = path.join(root, name)
  if (check) {
    if (!fs.readFileSync(target).equals(data)) throw Error('Mismatch: ' + name)
  } else {
    fs.mkdirSync(path.dirname(target), {recursive: true})
    fs.writeFileSync(target, data)
  }
}

function raster(data, w, h) {
  return sharp(data, {density: 192}).resize(w, h, {fit: 'contain', background: '#00000000'})
    .webp({lossless: true}).toBuffer()
}

async function main() {
  for (const name of [
    'static/entrypoint.js', 'static/src/core/config.js', 'prod/src/remote-config-defaults.js',
    'static/scenes/modvil/index.html', 'static/scenes/modvil/elements/modvil-module.js', 'static/src/elements/santa-card.js',
    'static/scenes/modvil/sass/play.scss', 'static/src/elements/santa-button.scss',
    'static/src/elements/santa-chrome.scss',
    'static/src/elements/santa-cardnav.js', 'static/src/elements/santa-cardnav.scss',
    'static/src/elements/santa-card-player.js', 'static/scenes/modvil/sass/newtoday.scss'
  ]) read(name)

  write('assets/dorf/santa-menu.png', read('static/img/santa-menu.png'))
  const dir = 'static/img/featured'
  for (const file of fs.readdirSync(path.join(web, dir)).sort()) {
    if (!file.endsWith('.svg') || ['holidayslopes.svg', 'snowflake.svg'].includes(file)) continue
    const name = file.slice(0, -4)
    write('assets/dorf/featured/' + name + '.webp', await raster(read(dir + '/' + file), 96, 96))
  }

  read('static/scenes/modvil/elements/modvil-village.js')
  read('static/scenes/modvil/elements/modvil-village.scss')
  const weather = read('static/src/elements/santa-weather.js').toString()
  const clouds = [...weather.matchAll(/'(PHN2Zy[A-Za-z0-9+/=]+)'/g)]
  if (clouds.length !== 3) throw Error('Expected three embedded SVG clouds')
  for (const [i, match] of clouds.entries()) {
    write('assets/dorf/cloud_' + i + '.webp', await raster(Buffer.from(match[1], 'base64'), 300, 180))
  }

  read('static/third_party/lib/klang/config.js')
  read('static/src/elements/santa-interlude.js')
  read('static/src/elements/santa-interlude.scss')
  write('assets/dorf/interlude.json', read('static/img/interlude/loader.json'))
  const sounds = {
    village_transition_in: 14796, village_transition_out: 14795,
    village_ambience: 14804, movies_ambience: 14949, transit_ambience: 14803,
    village_skier2: 14906, village_skier3: 14905,
    village_surprise1: 14894, village_surprise2: 14896, village_surprise3: 14895
  }
  const clips = fs.readdirSync(path.join(web, 'static/audio'))
  for (const [name, id] of Object.entries(sounds)) {
    const matches = clips.filter(file => file.startsWith(id + '_') && file.endsWith('.mp3'))
    if (matches.length !== 1) throw Error('Expected one MP3 for ' + id)
    write('res/raw/' + name + '.mp3', read('static/audio/' + matches[0]))
  }

  write('assets/legal/village-details-sources.json',
    Buffer.from(JSON.stringify({web: revision, sha256, generated}, null, 2) + '\n'), false)
}
main().catch(error => { console.error(error); process.exitCode = 1 })
