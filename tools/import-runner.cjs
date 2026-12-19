// SPDX-License-Identifier: Apache-2.0
// Google Santa Tracker Runner, Copyright 2015 Google Inc. All rights reserved.
// Copyright 2020 Google LLC. Native TV importer © 2026 Christmas Village TV contributors.
const fs = require('node:fs')
const path = require('node:path')
const crypto = require('node:crypto')
const assert = require('node:assert/strict')
const sharp = require('sharp')
const {path: root, revision: web} = require('./web-source.cjs')(process.argv[2])
const main = path.resolve(__dirname, '../santa-tracker/src/main')
const scene = 'static/scenes/runner/'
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
  // Keep the game and sprite measurements auditable. Never run upstream scripts.
  for (const file of fs.readdirSync(path.join(root, scene), {recursive:true}).sort()) {
    if (/\.(js|html|scss)$/.test(file)) read(scene + file)
  }
  for (const name of ['random','coordinator','gameover','scoreboard']) {
    read('static/scenes/_shared/js/' + name + '.js')
  }
  const rules = read(scene + 'js/constants.js').toString()
  assert.match(rules,/INITIAL_COUNTDOWN:\s*120,/)
  assert.match(rules,/GAME_BASE_SPEED:\s*350,/)
  assert.match(rules,/GAME_LEVEL_SPEED:\s*\[1, 1\.3, 1\.6, 1\.9\]/)
  assert.match(rules,/MAGNET_DURATION_SEC:\s*20,/)
  const sheets = {
    hero:[9 * 275,170], 'hero-slide':[4 * 275,170], 'hero-jump-01':[275,170],
    'hero-crash':[275,190], finish:[600,380], trashcan:[412,128],
    present1:[120,34], present2:[88,25]
  }
  for (const file of fs.readdirSync(path.join(root,scene,'img')).sort()) {
    // Desktop uses the PNG ceiling, no portrait extension or unused logo.
    if (['ceiling-repeating.svg','building-brick.svg','logo.svg'].includes(file)) continue
    const raw = read(scene + 'img/' + file)
    if (file.endsWith('.png')) {
      output('assets/runner/' + file, raw)
      continue
    }
    assert.ok(file.endsWith('.svg'))
    const name = path.basename(file,'.svg')
    const image = sharp(raw)
    const {width,height} = await image.metadata()
    if (sheets[name]) assert.deepEqual([width,height],sheets[name],name)
    if (name.startsWith('orb-')) image.resize(60,60)
    if (name === 'hero-crash') image.extract({top:0,left:0,width:275,height:170})
    output('assets/runner/' + name + '.webp', await image.webp({lossless:true}).toBuffer())
  }
  assert.equal(outputs.size,67)
  const klang = read('static/third_party/lib/klang/config.js').toString()
  assert.ok(klang.includes('"runner_hit":"GU5W"') && klang.includes('"GU5W":{"vars":["dk0G"]') &&
    klang.includes('"dk0G":{"name":"sfx_jetpack_hit"'))
  const files = fs.readdirSync(path.join(root,'static/audio'))
  for (const [id,name] of Object.entries({
    6064:'runner_present',6065:'runner_jump2',6066:'runner_jump1',
    5912:'jetpack_hit3',5913:'jetpack_hit2',5914:'jetpack_hit1',
    13612:'rail_game',13613:'rail_end',13628:'rail_hurry'
  })) {
    const matches = files.filter(f => f.startsWith(id + '_') && f.endsWith('.ogg'))
    assert.equal(matches.length,1)
    const raw = read('static/audio/' + matches[0])
    const file = 'res/raw/' + name + '.ogg'
    if (name.startsWith('runner_')) output(file,raw)
    else assert.equal(digest(raw),digest(fs.readFileSync(path.join(main,file))))
  }
  for (const [name,data] of outputs) {
    const dest = path.join(main,name)
    fs.mkdirSync(path.dirname(dest),{recursive:true})
    fs.writeFileSync(dest,data)
  }
  fs.writeFileSync(path.join(main,'assets/legal/runner-sources.json'),
    JSON.stringify({web,sha256,generated},null,2) + '\n')
  console.log(Object.keys(sha256).length,'inputs,',outputs.size,'outputs')
}
run().catch(error => { console.error(error); process.exitCode = 1 })
