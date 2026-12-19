// SPDX-License-Identifier: Apache-2.0
// Google Santa Tracker Racer, Copyright 2015 Google Inc. All rights reserved.
// Copyright 2020 Google LLC. Native TV importer © 2026 Christmas Village TV contributors.
const fs = require('node:fs')
const path = require('node:path')
const crypto = require('node:crypto')
const assert = require('node:assert/strict')
const sharp = require('sharp')
const {path: root, revision: web} = require('./web-source.cjs')(process.argv[2])
const main = path.resolve(__dirname, '../santa-tracker/src/main')
const scene = 'static/scenes/racer/'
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
  // Native code follows these rules and canvas coordinates. Never run upstream scripts.
  for (const file of fs.readdirSync(path.join(root,scene),{recursive:true}).sort()) {
    if (/\.(js|html|scss)$/.test(file)) read(scene + file)
  }
  read('static/scenes/_shared/js/scoreboard.js')
  const rules = read(scene + 'js/constants.js').toString()
  assert.match(rules,/TOTAL_LEVELS:\s*10\b/)
  assert.match(rules,/INITIAL_COUNTDOWN:\s*30,/)
  assert.match(rules,/LEVEL_UP_SCORE:\s*500,/)
  assert.match(rules,/PRESENT_HIT_SCORE:\s*100,/)

  // TreeRock renders all three scenery variants from tree.png. The separate
  // rock.png and tracks.png are preloaded by the page but never drawn.
  for (const name of ['reindeer','santa-sleigh','surround','tree','present']) {
    output('assets/racer/' + name + '.png',read(scene + 'img/' + name + '.png'))
  }
  const svg = read(scene + 'img/loading.svg')
  output('assets/racer/loading.png',await sharp(svg,{density:192}).resize(760).png().toBuffer())

  // Map Klang events to their local Ogg recordings. Verify shared copies rather
  // than bundling more copies of the music and the level-up cue.
  read('static/third_party/lib/klang/config.js')
  const audio = fs.readdirSync(path.join(root,'static/audio')).sort()
  for (const [id,name] of Object.entries({
    729:'racer_crash1',730:'racer_crash2',731:'racer_crash3',
    732:'racer_pickup1',733:'racer_pickup2',734:'racer_pickup3',735:'racer_brake',
    736:'racer_voice1',737:'racer_voice2',738:'racer_voice3',739:'racer_ride',
    13612:'rail_game',13613:'rail_end',13628:'rail_hurry',13627:'gum_level'
  })) {
    const matches = audio.filter(f => f.startsWith(id + '_') && f.endsWith('.ogg'))
    assert.equal(matches.length,1)
    const raw = read('static/audio/' + matches[0])
    const file = 'res/raw/' + name + '.ogg'
    if (name.startsWith('racer_')) output(file,raw)
    else assert.equal(digest(raw),digest(fs.readFileSync(path.join(main,file))))
  }
  for (const [key,data] of outputs) {
    const dest = path.join(main,key)
    fs.mkdirSync(path.dirname(dest),{recursive:true})
    fs.writeFileSync(dest,data)
  }
  fs.writeFileSync(path.join(main,'assets/legal/racer-sources.json'),
    JSON.stringify({web,sha256,generated},null,2) + '\n')
  console.log(Object.keys(sha256).length,'inputs,',outputs.size,'outputs')
}
run().catch(error => { console.error(error); process.exitCode = 1 })
