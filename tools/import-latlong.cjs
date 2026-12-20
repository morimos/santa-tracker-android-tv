// SPDX-License-Identifier: Apache-2.0
// Google Santa Tracker Present Delivery, Copyright 2015 Google Inc. All rights reserved.
// Copyright 2020 Google LLC. Native TV importer © 2026 Christmas Village TV contributors.
const fs = require('node:fs')
const path = require('node:path')
const crypto = require('node:crypto')
const assert = require('node:assert/strict')
const sharp = require('sharp')
const {path: root, revision: web} = require('./web-source.cjs')(process.argv[2])
const main = path.resolve(__dirname, '../santa-tracker/src/main')
const scene = 'static/scenes/latlong/'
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
  // Verify the source data without running any scene scripts.
  for (const file of fs.readdirSync(path.join(root, scene), {recursive: true}).sort()) {
    if (/\.(js|html|scss)$/.test(file)) read(scene + file)
  }
  for (const name of ['pools', 'gameover', 'levelup', 'scoreboard']) {
    read('static/scenes/_shared/js/' + name + '.js')
  }
  read('static/scenes/_shared/sass/_levelup.scss')
  const rules = read(scene + 'js/constants.js').toString()
  for (const [key, value] of Object.entries({
    LEVEL_COUNT: 5, INITIAL_COUNTDOWN: 60, TIME_PER_LEVEL: 20, COUNTDOWN_FLASH: 10,
    PRESENT_SCORE: 10, MATCH_TIME: 3, MISS_TIME: -6, PRESENT_SPAWN_WIDTH: 152,
    PRESENT_WIDTH: 130, BELT_CYCLE_DISTANCE: '240 * 5', PRESENTS_PER_LEVEL: '[2, 4, 8, 16, 50]',
    BELT_SPEED_PER_LEVEL: '[0, 32, 50, 64, 96]'
  })) assert.equal(rules.split(key + ': ')[1].split(/,?\s*(?:\/\/|\n)/)[0], String(value), key)
  const html = read(scene + 'index.html').toString()
  assert.deepEqual(Array.from(html.matchAll(/data-color="(\w+)"/g), m => m[1]),
    ['red', 'green', 'blue', 'pink', 'cyan'])
  assert.equal(Array.from(html.matchAll(/data-number="(\d+)"/g), m => m[1]).join(''), '12345'.repeat(5))
  assert.match(read(scene + 'js/present.js').toString(), /2500 - 900 \* speed \/ 100/)

  const map = read(scene + 'img/map.jpg')
  const {width, height} = await sharp(map).metadata()
  assert.deepEqual([width, height], [1920, 1065])
  output('assets/latlong/map.jpg', map)
  // Rasterize the SVGs at double size. The native renderer crops the two original sprite sheets.
  for (const name of ['belt', 'elf-fire', 'elfs', 'loading', 'marker-colors',
                      'present-ribbon', 'present-shadow', 'present-tag']) {
    const image = sharp(read(scene + 'img/' + name + '.svg'), {density: 144})
    const meta = await image.metadata()
    if (name === 'elfs') assert.deepEqual([meta.width, meta.height], [208, 1446])
    if (name === 'elf-fire') assert.deepEqual([meta.width, meta.height], [162, 196])
    if (name === 'belt') assert.deepEqual([meta.width, meta.height], [480, 40])
    output('assets/latlong/' + name + '.webp', await image.webp({lossless: true}).toBuffer())
  }

  const klang = read('static/third_party/lib/klang/config.js').toString()
  for (const event of ['over', 'success', 'failure', 'jetpack', 'start', 'conveyor_speed', 'game_over']) {
    assert.ok(klang.includes('"latlong_' + event + '":'), event)
  }
  const audio = fs.readdirSync(path.join(root, 'static/audio'))
  for (const [id, name] of Object.entries({
    5134: 'latlong_over', 5742: 'latlong_conveyor', 6059: 'latlong_jetpack', 6060: 'latlong_success',
    689: 'battle_miss', 726: 'gum_close', 843: 'gum_open',
    13612: 'rail_game', 13613: 'rail_end', 13628: 'rail_hurry'
  })) {
    const matches = audio.filter(f => f.startsWith(id + '_') && f.endsWith('.ogg'))
    assert.equal(matches.length, 1)
    const data = read('static/audio/' + matches[0])
    const file = 'res/raw/' + name + '.ogg'
    if (name.startsWith('latlong_')) output(file, data)
    else assert.equal(digest(data), digest(fs.readFileSync(path.join(main, file))), name)
  }
  for (const [file, bytes] of outputs) {
    const target = path.join(main, file)
    fs.mkdirSync(path.dirname(target), {recursive: true})
    fs.writeFileSync(target, bytes)
  }
  fs.writeFileSync(path.join(main, 'assets/legal/latlong-sources.json'),
    JSON.stringify({web, sha256, generated}, null, 2) + '\n')
  console.log(Object.keys(sha256).length, 'inputs,', outputs.size, 'outputs')
}

convert().catch(e => { console.error(e); process.exitCode = 1 })
