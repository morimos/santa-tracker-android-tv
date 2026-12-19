// SPDX-License-Identifier: Apache-2.0
// Google Santa Tracker Jetpack, Copyright 2015 Google Inc. All rights reserved.
// Copyright 2020 Google LLC. Native TV importer © 2026 Christmas Village TV contributors.
const fs = require('node:fs')
const path = require('node:path')
const crypto = require('node:crypto')
const assert = require('node:assert/strict')
const sharp = require('sharp')
const {path: root, revision: web} = require('./web-source.cjs')(process.argv[2])
const main = path.resolve(__dirname, '../santa-tracker/src/main')
const scene = 'static/scenes/jetpack/'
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

async function run() {
  // Native code follows these rules and Sprite CSS. Never run upstream scripts.
  for (const file of fs.readdirSync(path.join(root,scene),{recursive:true}).sort()) {
    if (/\.(js|html|scss)$/.test(file)) read(scene + file)
  }
  read('static/scenes/_shared/js/scoreboard.js')
  read('static/scenes/_shared/js/utils.js')
  const rules = read(scene + 'js/constants.js').toString()
  assert.match(rules,/TOTAL_LEVELS:\s*10,/)
  assert.match(rules,/INITIAL_COUNTDOWN:\s*60,/)
  assert.match(rules,/LEVEL_DURATION:\s*21,/)

  // CSS references clouds.png, despite the singular filename in the preload list.
  for (const name of ['birds','clock','clouds','danger','fire','goal','items','player']) {
    output('assets/jetpack/' + name + '.png',read(scene + 'img/' + name + '.png'))
  }
  for (const [name,width] of Object.entries({
    levelclouds:3200, loading:850, 'player-hit':450, 'player-overlay':450
  })) {
    const svg = read(scene + 'img/' + name + '.svg')
    output('assets/jetpack/' + name + '.png',await sharp(svg,{density:300}).resize(width).png().toBuffer())
  }

  // Map Klang events to their local Ogg recordings. Verify shared copies rather
  // than bundling more copies of the music and the three smaller pickup sounds.
  read('static/third_party/lib/klang/config.js')
  const audio = fs.readdirSync(path.join(root,'static/audio')).sort()
  for (const [id,name] of Object.entries({
    583:'jetpack_out',584:'jetpack_in',590:'jetpack_engine',591:'jetpack_wind',
    5912:'jetpack_hit3',5913:'jetpack_hit2',5914:'jetpack_hit1',5915:'jetpack_clock',
    13612:'rail_game',13613:'rail_end',13628:'rail_hurry',13626:'jetpack_present',
    13623:'snow_pick1',13624:'pb_goal',13625:'snow_pick2'
  })) {
    const matches = audio.filter(f => f.startsWith(id + '_') && f.endsWith('.ogg'))
    assert.equal(matches.length,1)
    const raw = read('static/audio/' + matches[0])
    const file = 'res/raw/' + name + '.ogg'
    if (name.startsWith('jetpack_')) output(file,raw)
    else assert.equal(digest(raw),digest(fs.readFileSync(path.join(main,file))))
  }
  for (const [key,data] of outputs) {
    const dest = path.join(main,key)
    fs.mkdirSync(path.dirname(dest),{recursive:true})
    fs.writeFileSync(dest,data)
  }
  fs.writeFileSync(path.join(main,'assets/legal/jetpack-sources.json'),
    JSON.stringify({web,sha256,generated},null,2) + '\n')
  console.log(Object.keys(sha256).length,'inputs,',outputs.size,'outputs')
}
run().catch(error => { console.error(error); process.exitCode = 1 })
