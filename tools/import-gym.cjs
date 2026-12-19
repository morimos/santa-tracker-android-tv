// SPDX-License-Identifier: Apache-2.0
// Google Santa Tracker Web, Copyright 2020 Google LLC. Desktop Reindeer Gym for Android TV.
const fs = require('node:fs')
const path = require('node:path')
const crypto = require('node:crypto')
const assert = require('node:assert/strict')
const sharp = require('sharp')
const {path: root, revision: web} = require('./web-source.cjs')(process.argv[2])
const main = path.resolve(__dirname, '../santa-tracker/src/main')
const scene = 'static/scenes/modvil/'
const folder = scene + 'img/modules/gym/'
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
  const html = read(scene + 'index.html').toString().split('<modvil-module id="gym"')[1].split('</modvil-module>')[0]
  assert(html.includes('parts="static-png,loop,loop,cards"'))
  const cards = Array.from(html.matchAll(/<santa-card id="(\w+)"/g), m => m[1])
  assert.deepEqual(cards, ['mercator', 'glider', 'runner'])
  const strings = read('static/src/strings/scenes.js').toString()
  const colors = read('static/src/elements/santa-card.js').toString()
  const dorf = 'assets/dorf/'
  const image = sharp(read(folder + '0.png'))
  const {width, height} = await image.metadata()
  assert.deepEqual([width, height], [2880, 2600])
  output(dorf + 'gym_0.webp', await image.resize(1920, 1728, {fit: 'fill'}).webp({lossless: true}).toBuffer())
  for (const layer of [1,2]) {
    const data = read(folder + layer + '.json')
    const {w,h,ip,op,fr} = JSON.parse(data)
    assert.deepEqual([w,h,ip,op,fr], [1440,1300,0,layer === 1 ? 16 : 72,30])
    output(dorf + 'gym_' + layer + '.json', data)
  }
  // Match the centred repeat-x strip, with a partial tile on each edge.
  const tile = await sharp(read(folder + 'divider.svg')).flatten({background: '#eee'}).png().toBuffer()
  const divider = await sharp({create: {width: 1600, height: 72, channels: 3, background: '#eee'}})
    .composite([-1366, 78, 1522].map(left => ({input: tile, left, top: 0})))
    .webp({lossless: true}).toBuffer()
  output(dorf + 'gym_divider.webp', divider)
  for (const key of cards) {
    assert(strings.includes("'" + key + "': _msg" + '`' + "scene_" + key + '`'))
    assert(colors.includes(key + ": '#" + ({mercator:'bf8f68', glider:'7f54fa', runner:'d92626'})[key] + "'"))
    const data = read('static/img/card/' + key + '.json')
    const {w,h,ip,op,fr} = JSON.parse(data)
    assert.deepEqual([w,h,ip,op,fr], [1024,800,0,key === 'runner' ? 20 : 12,24])
    output(dorf + key + '.json', data)
    output(dorf + key + '_preview.png', read(key === 'glider' ?
      'prod/images/og/glider.png' : 'static/img/scenes/' + key + '_2x.png'))
  }
  const klang = read('static/third_party/lib/klang/config.js').toString()
  const trigger = read(scene + 'animationSoundTriggers.js').toString()
  assert(/gym:\s*\{\s*1:\s*\[\s*\{\s*sound: "village_gym_pushup",\s*time: 1,/.test(trigger))
  assert(klang.includes('village_gym_pushup') && klang.includes('pushupCount % 3'))
  for (const [id, label] of [[14899, 'ambience'], [14900, 'grunt4'], [14901, 'grunt3'],
                            [14902, 'grunt2'], [14903, 'grunt1']]) {
    const matches = fs.readdirSync(path.join(root, 'static/audio')).filter(
      name => name.startsWith(id + '_') && name.includes('village_') &&
        name.includes('reindeertraining') && name.endsWith('.mp3'))
    assert.equal(matches.length, 1)
    assert(klang.includes(matches[0].slice(0, -4)))
    output('res/raw/gym_' + label + '.mp3', read('static/audio/' + matches[0]))
  }
  for (const [file, bytes] of files) fs.writeFileSync(path.join(main, file), bytes)
  fs.writeFileSync(path.join(main, 'assets/legal/gym-sources.json'), JSON.stringify({web, sha256, generated}, null, 2) + '\n')
}
convert().catch(e => { console.error(e); process.exitCode = 1 })
