// SPDX-License-Identifier: Apache-2.0
// Google Santa Tracker Web, Copyright 2020 Google LLC. Desktop disco for Android TV.
const fs = require('node:fs')
const path = require('node:path')
const crypto = require('node:crypto')
const assert = require('node:assert/strict')
const sharp = require('sharp')
const {path: root, revision: web} = require('./web-source.cjs')(process.argv[2])
const main = path.resolve(__dirname, '../santa-tracker/src/main')
const scene = 'static/scenes/modvil/'
const folder = scene + 'img/modules/disco/'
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
  const html = read(scene + 'index.html').toString().split('<modvil-module id="disco"')[1].split('</modvil-module>')[0]
  assert(html.includes('parts="static-png,loop,scroll,cards"'))
  const cards = Array.from(html.matchAll(/<santa-card id="(\w+)"/g), m => m[1])
  assert.deepEqual(cards, ['codeboogie', 'jamband', 'wrapbattle'])
  const strings = read('static/src/strings/scenes.js').toString()
  const colors = read('static/src/elements/santa-card.js').toString()
  const dorf = 'assets/dorf/'
  const image = sharp(read(folder + '0.png'))
  const {width, height} = await image.metadata()
  assert.deepEqual([width, height], [2880, 2600])
  output(dorf + 'disco_0.webp', await image.resize(1920, 1728, {fit: 'fill'}).webp({lossless: true}).toBuffer())
  for (const layer of [1,2]) {
    const data = read(folder + layer + '.json')
    const {w,h,ip,op,fr} = JSON.parse(data)
    assert.deepEqual([w,h,ip,op,fr], [1440,1300,0,layer === 1 ? 30 : 90,30])
    output(dorf + 'disco_' + layer + '.json', data)
  }
  // Match the centred repeat-x strip, with a partial tile on each edge.
  const tile = await sharp(read(folder + 'divider.svg')).flatten({background: '#eee'}).png().toBuffer()
  const divider = await sharp({create: {width: 1600, height: 72, channels: 3, background: '#eee'}})
    .composite([-1366, 78, 1522].map(left => ({input: tile, left, top: 0})))
    .webp({lossless: true}).toBuffer()
  output(dorf + 'disco_divider.webp', divider)
  for (const key of cards) {
    assert(strings.includes("'" + key + "': _msg" + '`' + "scene_" + (key === "wrapbattle" ? "wrap" : key) + '`'))
    assert(colors.includes(key + ": '#" + ({codeboogie:'f8c328', jamband:'6bb4fd', wrapbattle:'2a57ad'})[key] + "'"))
    const data = read('static/img/card/' + key + '.json')
    const {w,h,ip,op,fr} = JSON.parse(data)
    assert.deepEqual([w,h,ip,op,fr], [1024,800,0,12,24])
    output(dorf + key + '.json', data)
    output(dorf + key + '_preview.png', read('static/img/scenes/' + key + '_2x.png'))
  }
  const klang = read('static/third_party/lib/klang/config.js').toString()
  for (const [id, label] of [[14890, 'kick'], [14898, 'ambience']]) {
    const matches = fs.readdirSync(path.join(root, 'static/audio')).filter(
      name => name.startsWith(id + '_') && name.includes('_village_amb_disco_') && name.endsWith('.mp3'))
    assert.equal(matches.length, 1)
    assert(klang.includes(matches[0].slice(0, -4)))
    output('res/raw/disco_' + label + '.mp3', read('static/audio/' + matches[0]))
  }
  for (const [file, bytes] of files) fs.writeFileSync(path.join(main, file), bytes)
  fs.writeFileSync(path.join(main, 'assets/legal/disco-sources.json'), JSON.stringify({web, sha256, generated}, null, 2) + '\n')
}
convert().catch(e => { console.error(e); process.exitCode = 1 })
