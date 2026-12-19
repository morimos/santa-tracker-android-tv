// SPDX-License-Identifier: Apache-2.0
// Google Santa Tracker Web, Copyright 2020 Google LLC. Desktop wrapping for Android TV.
const fs = require('node:fs')
const path = require('node:path')
const crypto = require('node:crypto')
const assert = require('node:assert/strict')
const sharp = require('sharp')
const {path: root, revision: web} = require('./web-source.cjs')(process.argv[2])
const main = path.resolve(__dirname, '../santa-tracker/src/main')
const scene = 'static/scenes/modvil/'
const folder = scene + 'img/modules/wrapping/'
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
  const html = read(scene + 'index.html').toString().split('<modvil-module id="wrapping"')[1].split('</modvil-module>')[0]
  assert(html.includes('parts="static-svg,loop,scroll,static-svg,cards"'))
  const cards = Array.from(html.matchAll(/<santa-card id="(\w+)"/g), m => m[1])
  assert.deepEqual(cards, ['elfski', 'seasonofgiving', 'racer'])
  const cues = read(scene + 'animationSoundTriggers.js').toString()
  const block = cues.split('wrapping: {')[1].split('gym: {')[0]
  const events = Array.from(block.matchAll(/sound:\s*"village_wrapping_(\w+)",\s*time:\s*([\d.]+),/g),
    m => [m[1],Number(m[2])])
  assert.deepEqual(events, [
    ['elfslide',35], ['package1',25], ['package1',38], ['package2',53], ['package2',63],
    ['package2',68], ['package2',88], ['package1',95], ['elfslide',110], ['press',33.5]
  ])
  const strings = read('static/src/strings/scenes.js').toString()
  const colors = read('static/src/elements/santa-card.js').toString()
  const dorf = 'assets/dorf/'
  for (const layer of [0,3]) {
    const svg = read(folder + layer + '.svg')
    const {width,height} = await sharp(svg).metadata()
    assert.deepEqual([width,height], [1440,1300])
    output(dorf + 'wrapping_' + layer + '.webp', await sharp(svg, {density:144})
      .resize(1920,1728,{fit:'fill'}).webp({lossless:true}).toBuffer())
  }
  for (const layer of [1,2]) {
    const data = read(folder + layer + '.json')
    const {w,h,ip,op,fr} = JSON.parse(data)
    assert.deepEqual([w,h,ip,op,fr], [1440,1300,0,layer === 1 ? 124 : 72,24])
    output(dorf + 'wrapping_' + layer + '.json', data)
  }
  // Match the centred repeat-x strip, with a partial tile on each edge.
  const tile = await sharp(read(folder + 'divider.svg')).flatten({background: '#eee'}).png().toBuffer()
  const divider = await sharp({create: {width: 1600, height: 72, channels: 3, background: '#eee'}})
    .composite([-1366, 78, 1522].map(left => ({input: tile, left, top: 0})))
    .webp({lossless: true}).toBuffer()
  output(dorf + 'wrapping_divider.webp', divider)
  for (const key of cards) {
    assert(strings.includes("'" + key + "': _msg" + '`' + "scene_" + key + '`'))
    assert(colors.includes(key + ": '#" + ({elfski:'1b69c1', seasonofgiving:'32a658', racer:'2a57ad'})[key] + "'"))
    const data = read('static/img/card/' + key + '.json')
    const {w,h,ip,op,fr} = JSON.parse(data)
    assert.deepEqual([w,h,ip,op,fr], [1024,800,0,12,24])
    output(dorf + key + '.json', data)
    output(dorf + key + '_preview.png', read('static/img/scenes/' + key + '_2x.png'))
  }
  read('static/third_party/lib/klang/config.js')
  for (const [id, label] of [[14817,'ambience'], [14818,'elfslide'], [14819,'package2'],
      [14820,'package1'], [14821,'press']]) {
    const matches = fs.readdirSync(path.join(root, 'static/audio')).filter(
      name => name.startsWith(id + '_') && name.includes('_village_wrapping_') && name.endsWith('.mp3'))
    assert.equal(matches.length, 1)
    output('res/raw/wrapping_' + label + '.mp3', read('static/audio/' + matches[0]))
  }
  for (const [file, bytes] of files) fs.writeFileSync(path.join(main, file), bytes)
  fs.writeFileSync(path.join(main, 'assets/legal/wrapping-sources.json'), JSON.stringify({web, sha256, generated}, null, 2) + '\n')
}
convert().catch(e => { console.error(e); process.exitCode = 1 })
