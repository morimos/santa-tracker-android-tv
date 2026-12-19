// SPDX-License-Identifier: Apache-2.0
// Google Santa Tracker Mercator, Copyright 2015 Google Inc. All rights reserved.
// Copyright 2020 Google LLC. Native TV importer © 2026 Christmas Village TV contributors.
const fs = require('node:fs')
const path = require('node:path')
const crypto = require('node:crypto')
const assert = require('node:assert/strict')
const sharp = require('sharp')
const {path: root, revision: web} = require('./web-source.cjs')(process.argv[2])
const main = path.resolve(__dirname, '../santa-tracker/src/main')
const scene = 'static/scenes/mercator/'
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

// Decode the Web game's delta-encoded rings at import time. Keep all coordinates
// in exact 1e-5 degree units so the last level can move them on the sphere.
function ring(encoded) {
  let index = 0, lat = 0, lng = 0
  function delta() {
    let v = 0, shift = 0, b
    do {
      b = encoded.charCodeAt(index++) - 63
      assert(b >= 0 && b <= 63 && shift <= 25)
      v |= (b & 31) << shift
      shift += 5
    } while (b >= 32)
    return (v & 1) ? ~(v >>> 1) : v >>> 1
  }
  const points = []
  while (index < encoded.length) {
    lat += delta()
    lng += delta()
    assert(Math.abs(lat) < 8505113 && Math.abs(lng) <= 18000000)
    points.push(lng, lat)
  }
  const data = Buffer.alloc(2 + points.length * 4)
  data.writeUInt16BE(points.length / 2)
  points.forEach((v, i) => data.writeInt32BE(v, 2 + i * 4))
  return data
}

function levels() {
  const html = read(scene + 'index.html').toString()
  const labels = new Map([...html.matchAll(/data-country="([^"]+)"><i18n-msg msgid="(\w+)"/g)]
    .map(([,name,key]) => [name,key]))
  // Two countries in the world round are absent from the HTML list.
  // Both names already have Google translations in all 46 language packs.
  labels.set('Mongolia', 'trivia_hard_009_answer2')
  labels.set('South Africa', 'trivia_beginner_095_answer1')
  const js = read(scene + 'js/levels.js').toString()
  const data = JSON.parse(js.match(/app\.levels\s*=\s*(\[[\s\S]*\]);\s*$/)[1])
  assert.deepEqual(data.map(x => x.features.length), [3,12,11,17,11,16,18,11,13,33])
  const keys = new Set()
  const chunks = [Buffer.from('MC01'), Buffer.from([data.length])]
  for (const {bounds,features} of data) {
    const viewport = Buffer.alloc(33)
    const {w,n,e,s} = bounds
    assert(w < e && n > s)
    ;[w,n,e,s].forEach((value,i) => viewport.writeDoubleBE(value, i*8))
    viewport.writeUInt8(features.length, 32)
    chunks.push(viewport)
    for (const {geometry,properties} of features) {
      const key = labels.get(properties.name_long)
      assert(key && /^\w+$/.test(key), properties.name_long)
      keys.add(key)
      // Match country.js, which draws the first ring of each MultiPolygon member.
      const paths = geometry.coordinates.map(c => ring(Array.isArray(c) ? c[0] : c))
      const header = Buffer.alloc(key.length + 4)
      header.writeUInt16BE(key.length)
      header.write(key, 2, 'ascii')
      header.writeUInt16BE(paths.length, key.length + 2)
      chunks.push(header, ...paths)
    }
  }
  assert.equal(keys.size, 118)
  output('assets/mercator/levels.bin', Buffer.concat(chunks))
}

async function run() {
  const rules = read(scene + 'js/constants.js').toString()
  for (const [field,n] of Object.entries({
    TOTAL_LEVELS:10, FIRST_LEVEL_VISIBLE_COUNTRIES:3, VISIBLE_COUNTRIES:6,
    GEODESIC_VISIBLE_COUNTRIES:10, HITBOX_SIZE:20, INITIAL_COUNTDOWN:40,
    TIME_PER_LEVEL:50, SCORE_PER_COUNTRY:100
  })) assert.match(rules, new RegExp('\\b' + field + ':\\s*' + n + '\\b'))
  assert.match(rules, /GEODESIC_LEVELS:\s*\[10\]/)
  for (const source of ['js/game.js','js/country.js','js/utils.js','mercator-scene.scss',
    'sass/_map.scss','sass/_country.scss']) read(scene + source)
  for (const source of ['js/scoreboard.js','js/levelup.js','sass/_levelup.scss'])
    read('static/scenes/_shared/' + source)
  levels()
  for (const [name,width,height] of [['bg',1802,1094],['pausescreen',1071,720],['loading',420,420]]) {
    const svg = read(scene + 'img/' + name + '.svg')
    output('assets/mercator/' + name + '.webp', await sharp(svg, {density:144})
      .resize(width,height,{fit:name === 'bg' ? 'fill' : 'cover'}).webp({lossless:true}).toBuffer())
  }

  read('static/third_party/lib/klang/config.js')
  const audio = fs.readdirSync(path.join(root,'static/audio'))
  for (const [id,name] of Object.entries({
    5745:'mercator_success', 5746:'mercator_place', 5747:'mercator_pickup', 5748:'mercator_nextlevel',
    13622:'maker_music', 13612:'rail_game', 13613:'rail_end', 13628:'rail_hurry',
    726:'gum_close', 843:'gum_open'
  })) {
    const matches = audio.filter(f => f.startsWith(id + '_') && f.endsWith('.ogg'))
    assert.equal(matches.length, 1)
    const clip = read('static/audio/' + matches[0])
    const file = 'res/raw/' + name + '.ogg'
    if (name.startsWith('mercator_')) output(file,clip)
    else assert.equal(digest(clip), digest(fs.readFileSync(path.join(main,file))))
  }
  for (const [key,data] of outputs) {
    const dest = path.join(main,key)
    fs.mkdirSync(path.dirname(dest),{recursive:true})
    fs.writeFileSync(dest,data)
  }
  fs.writeFileSync(path.join(main,'assets/legal/mercator-sources.json'),
    JSON.stringify({web,sha256,generated},null,2) + '\n')
  console.log(Object.keys(sha256).length,'inputs,',outputs.size,'outputs')
}
run().catch(error => { console.error(error); process.exitCode = 1 })
