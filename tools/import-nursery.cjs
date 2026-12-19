// SPDX-License-Identifier: Apache-2.0
// Google Santa Tracker Web, Copyright 2020 Google LLC. Desktop nursery for Android TV.
const fs = require('node:fs')
const path = require('node:path')
const crypto = require('node:crypto')
const assert = require('node:assert/strict')
const sharp = require('sharp')
const {path: root, revision: web} = require('./web-source.cjs')(process.argv[2])
const main = path.resolve(__dirname, '../santa-tracker/src/main')
const scene = 'static/scenes/modvil/'
const folder = scene + 'img/modules/nursery/'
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
  const html = read(scene + 'index.html').toString().split('<modvil-module id="nursery"')[1].split('</modvil-module>')[0]
  assert(html.includes('parts="static-png,loop,cards,scroll"'))
  const cards = Array.from(html.matchAll(/<santa-card id="(\w+)"/g), m => m[1])
  assert.deepEqual(cards, ['speedsketch', 'santascanvas', 'snowbox'])
  read(scene + 'animationSoundTriggers.js')
  read('static/src/strings/scenes.js')
  read('static/src/elements/santa-card.js')
  const dorf = 'assets/dorf/'
  output(dorf + 'nursery_0.webp', await sharp(read(folder + '0.png')).resize(1920, 1728).webp({quality: 94}).toBuffer())
  // Match the centred repeat-x strip, with a partial tile on each edge.
  const tile = await sharp(read(folder + 'divider.svg')).flatten({background: '#eee'}).png().toBuffer()
  const divider = await sharp({create: {width: 1600, height: 72, channels: 3, background: '#eee'}})
    .composite([-1366, 78, 1522].map(left => ({input: tile, left, top: 0})))
    .webp({lossless: true}).toBuffer()
  output(dorf + 'nursery_divider.webp', divider)
  for (const [layer, frames] of [[1, 121], [3, 73]]) {
    const data = read(folder + layer + '.json')
    const {w,h,ip,op,fr} = JSON.parse(data)
    assert.deepEqual([w,h,ip,op,fr], [1440,1300,0,frames,24])
    output(dorf + 'nursery_' + layer + '.json', data)
  }
  for (const key of cards) {
    output(dorf + key + '.json', read('static/img/card/' + key + '.json'))
    output(dorf + key + '_preview.png', read('static/img/scenes/' + key + '_2x.png'))
  }
  for (const [id, label] of [[14812, 'ambience'], [14813, 'clap']]) {
    const matches = fs.readdirSync(path.join(root, 'static/audio')).filter(
      name => name.startsWith(id + '_') && name.includes('_village_reindeerdaycare_') && name.endsWith('.mp3'))
    assert.equal(matches.length, 1)
    output('res/raw/nursery_' + label + '.mp3', read('static/audio/' + matches[0]))
  }
  for (const [file, bytes] of files) fs.writeFileSync(path.join(main, file), bytes)
  fs.writeFileSync(path.join(main, 'assets/legal/nursery-sources.json'), JSON.stringify({web, sha256, generated}, null, 2) + '\n')
}
convert().catch(e => { console.error(e); process.exitCode = 1 })
