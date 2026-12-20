// SPDX-License-Identifier: Apache-2.0
// Google Santa Tracker Boatload, Copyright 2015 Google Inc. All rights reserved.
// Copyright 2020 Google LLC. Native TV importer © 2026 Christmas Village TV contributors.
const fs = require('node:fs')
const path = require('node:path')
const crypto = require('node:crypto')
const assert = require('node:assert/strict')
const sharp = require('sharp')
const {path: root, revision: web} = require('./web-source.cjs')(process.argv[2])
const main = path.resolve(__dirname, '../santa-tracker/src/main')
const scene = 'static/scenes/boatload/'
const sha256 = {}, generated = {}, outputs = new Map()
const digest = data => crypto.createHash('sha256').update(data).digest('hex')

function read(name) {
  const data = fs.readFileSync(path.join(root, name))
  sha256[name] = digest(data)
  return data
}
function output(name, data) {
  generated[name] = digest(data)
  outputs.set(name, data)
}

async function convert() {
  // The scene and its styles are references only. Never run upstream scripts.
  for (const file of fs.readdirSync(path.join(root, scene), {recursive: true}).sort()) {
    if (/\.(js|html|scss)$/.test(file)) read(scene + file)
  }
  for (const name of ['coordinator', 'scoreboard', 'pools', 'gameover']) {
    read('static/scenes/_shared/js/' + name + '.js')
  }
  const rules = read(scene + 'js/constants.js').toString()
  for (const [key, value] of Object.entries({
    INITIAL_COUNTDOWN: 60, TOTAL_LEVELS: 10, LEVEL_DURATION: 21, TIME_PER_BOAT: 2,
    SCORE_BOAT: 50, TIME_BETWEEN_PRESENTS: 0.5, BOAT_X: 850, PRESENT_END_X: 830
  })) assert.ok(rules.includes(key + ': ' + value + ','), key)
  assert.match(read(scene + 'js/boat.js').toString(), /Math\.pow\(2, Math\.min\(3, hitNumber\)\)/)
  assert.match(read(scene + 'js/present.js').toString(), /this\.velocity \* delta \/ 3/)

  // Use only images visible in the desktop styles. The ropes are CSS rectangles
  // and the three present palettes come from inline SVG and _presents.scss.
  const styles = ['boats', 'icebergs', 'environment', 'player'].map(name =>
    read(scene + 'sass/_' + name + '.scss').toString()).join('\n')
  const images = Array.from(styles.matchAll(/url\(img\/([\w.-]+)\)/g), match => match[1]).sort()
  assert.equal(new Set(images).size, 16)
  for (const file of images) {
    const data = read(scene + 'img/' + file)
    if (file === 'rail.png') {
      assert.deepEqual([data.readUInt32BE(16), data.readUInt32BE(20)], [63, 20])
      output('assets/boatload/' + file, data)
      continue
    }
    assert.ok(file.endsWith('.svg'))
    const raster = sharp(data, {density: 144})
    output('assets/boatload/' + file.replace(/\.svg$/, '.webp'), await raster.webp({lossless: true}).toBuffer())
  }

  // bl_shoot plays the two Shoot variants. The separate GiftFlying clip (466)
  // is in the preload group but is never used by this scene.
  const klang = read('static/third_party/lib/klang/config.js').toString()
  for (const event of ['game_start', 'game_stop', 'shoot', 'rope_stretch',
                       'score_red', 'score_yellow', 'hit_water', 'hit_ice']) {
    assert.ok(klang.includes('"bl_' + event + '":'), event)
  }
  const audio = fs.readdirSync(path.join(root, 'static/audio'))
  for (const [id, name] of Object.entries({
    463: 'rail_score', 464: 'boatload_yellow', 465: 'boatload_water', 467: 'boatload_ice',
    468: 'boatload_shoot2', 469: 'boatload_shoot1', 470: 'boatload_rope', 471: 'rail_ambient',
    13612: 'rail_game', 13613: 'rail_end', 13628: 'rail_hurry'
  })) {
    const matches = audio.filter(f => f.startsWith(id + '_') && f.endsWith('.ogg'))
    assert.equal(matches.length, 1)
    const data = read('static/audio/' + matches[0])
    const file = 'res/raw/' + name + '.ogg'
    if (name.startsWith('rail_')) assert.equal(digest(data), digest(fs.readFileSync(path.join(main, file))))
    else output(file, data)
  }
  for (const [name, data] of outputs) {
    const dest = path.join(main, name)
    fs.mkdirSync(path.dirname(dest), {recursive: true})
    fs.writeFileSync(dest, data)
  }
  fs.writeFileSync(path.join(main, 'assets/legal/boatload-sources.json'),
    JSON.stringify({web, sha256, generated}, null, 2) + '\n')
  console.log(Object.keys(sha256).length, 'inputs,', outputs.size, 'outputs')
}

convert().catch(error => { console.error(error); process.exitCode = 1 })
