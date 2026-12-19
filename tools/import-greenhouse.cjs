// SPDX-License-Identifier: Apache-2.0
// Google Santa Tracker Web, Copyright 2020 Google LLC. Desktop greenhouse for Android TV.
const fs = require('node:fs')
const path = require('node:path')
const crypto = require('node:crypto')
const assert = require('node:assert/strict')
const sharp = require('sharp')
const {path: root, revision: web} = require('./web-source.cjs')(process.argv[2])
const main = path.resolve(__dirname, '../santa-tracker/src/main')
const scene = 'static/scenes/modvil/'
const folder = scene + 'img/modules/greenhouse/'
const sha256 = {}, generated = {}, files = new Map()
const digest = data => crypto.createHash('sha256').update(data).digest('hex')

function read(name) {
  const data = fs.readFileSync(path.join(root, name))
  sha256[name] = digest(data)
  return data
}
function output(name, data) {
  generated[name] = digest(data)
  files.set(name, data)
}

async function convert() {
  const html = read(scene + 'index.html').toString().split('<modvil-module id="greenhouse"')[1].split('</modvil-module>')[0]
  assert(html.includes('parts="static-png,loop,scroll,static-png,cards"'))
  const cards = Array.from(html.matchAll(/<santa-card id="(\w+)"/g), m => m[1])
  assert.deepEqual(cards, ['jetpack', 'santasearch', 'penguindash'])
  const cues = read(scene + 'animationSoundTriggers.js').toString()
  assert.match(cues, /greenhouse:\s*\{\s*2:\s*\[\s*\{\s*sound:\s*"village_greenhouse_swing",\s*time:\s*25,/)
  read('static/src/strings/scenes.js')
  read('static/src/elements/santa-card.js')
  const dorf = 'assets/dorf/'
  // Both screens use the same artwork. Only import-village writes the demo layers.
  for (const layer of ['0.png', '1.json', '2.json', '3.png']) {
    const data = read(folder + layer)
    const existing = fs.readFileSync(path.join(main, dorf + 'greenhouse_' + layer))
    if (layer.endsWith('.json')) {
      const {w,h,ip,op,fr} = JSON.parse(data)
      assert.deepEqual([w,h,ip,op,fr], [1440,1300,0,layer === '1.json' ? 120 : 73,24])
      assert(data.equals(existing), 'Refresh the shared village layers first')
    } else {
      const image = await sharp(existing).metadata()
      assert.equal(image.width, 1920)
    }
  }
  // Match the centred repeat-x strip, with a partial tile on each edge.
  const tile = await sharp(read(folder + 'divider.svg')).flatten({background: '#eee'}).png().toBuffer()
  const divider = await sharp({create: {width: 1600, height: 72, channels: 3, background: '#eee'}})
    .composite([-1366, 78, 1522].map(left => ({input: tile, left, top: 0})))
    .webp({lossless: true}).toBuffer()
  output(dorf + 'greenhouse_divider.webp', divider)
  for (const key of cards) {
    output(dorf + key + '.json', read('static/img/card/' + key + '.json'))
    output(dorf + key + '_preview.png', read('static/img/scenes/' + key + '_2x.png'))
  }
  for (const [id, label] of [[14829, 'ambience'], [14828, 'swing']]) {
    const matches = fs.readdirSync(path.join(root, 'static/audio')).filter(
      name => name.startsWith(id + '_') && name.includes('_village_greenhouse_') && name.endsWith('.mp3'))
    assert.equal(matches.length, 1)
    output('res/raw/greenhouse_' + label + '.mp3', read('static/audio/' + matches[0]))
  }
  for (const [file, bytes] of files) fs.writeFileSync(path.join(main, file), bytes)
  fs.writeFileSync(path.join(main, 'assets/legal/greenhouse-sources.json'), JSON.stringify({web, sha256, generated}, null, 2) + '\n')
}
convert().catch(e => { console.error(e); process.exitCode = 1 })
