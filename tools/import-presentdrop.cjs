// SPDX-License-Identifier: Apache-2.0
// Google Santa Tracker Present Drop, Copyright 2015 Google Inc. All rights reserved.
// Copyright 2020 Google LLC. Native TV importer © 2026 Christmas Village TV contributors.
const fs = require('node:fs')
const path = require('node:path')
const crypto = require('node:crypto')
const assert = require('node:assert/strict')
const {path: root, revision: web} = require('./web-source.cjs')(process.argv[2])
const main = path.resolve(__dirname, '../santa-tracker/src/main')
const scene = 'static/scenes/presentdrop/'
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

function run() {
  // Keep the game and sprite measurements auditable. Never run upstream scripts.
  for (const file of fs.readdirSync(path.join(root, scene), {recursive:true}).sort()) {
    if (/\.(js|html|scss)$/.test(file)) read(scene + file)
  }
  for (const name of ['pools','gameover','scoreboard']) {
    read('static/scenes/_shared/js/' + name + '.js')
  }
  const rules = read(scene + 'js/constants.js').toString()
  assert.match(rules,/INITIAL_COUNTDOWN:\s*60,/)
  assert.match(rules,/TOTAL_LEVELS:\s*10,/)
  assert.match(rules,/TIME_BETWEEN_PRESENTS:\s*0\.5,/)
  assert.match(rules,/LEVEL_DURATION:\s*21,/)
  assert.match(read(scene + 'js/game.js').toString(),/this\.scoreboard\.addTime\(1\)/)
  // Native drawing uses the original desktop rectangles. Keep all seven sheets intact.
  for (const [name,size] of Object.entries({
    chimneys:[400,260], environment:[550,420], 'level-bg':[4 * 890,490],
    'level-fg':[4 * 932,361], mountains:[886,196], 'player-rails':[40,60], player:[281,227]
  })) {
    const raw = read(scene + 'img/' + name + '.png')
    assert.deepEqual([raw.readUInt32BE(16),raw.readUInt32BE(20)],size,name)
    output('assets/presentdrop/' + name + '.png',raw)
  }
  // The pd_ namespace also contains unrelated effects. Follow the actual Klang events.
  const klang = read('static/third_party/lib/klang/config.js').toString()
  for (const event of ['pd_item_drop','pd_item_miss','pd_player_present_pickup',
                       'pd_pull_start','pd_pull_stop','pd_player_level_up']) {
    assert.ok(klang.includes('"' + event + '":'),event)
  }
  const files = fs.readdirSync(path.join(root,'static/audio'))
  for (const [id,name] of Object.entries({
    694:'express_miss1',695:'express_miss2',696:'presentdrop_drop',
    697:'express_pick1',698:'express_pick2',699:'express_pick3',703:'presentdrop_pull',
    13612:'rail_game',13613:'rail_end',13627:'gum_level',13628:'rail_hurry'
  })) {
    const matches = files.filter(f => f.startsWith(id + '_') && f.endsWith('.ogg'))
    assert.equal(matches.length,1)
    const raw = read('static/audio/' + matches[0])
    const file = 'res/raw/' + name + '.ogg'
    if (name.startsWith('presentdrop_')) output(file,raw)
    else assert.equal(digest(raw),digest(fs.readFileSync(path.join(main,file))))
  }
  for (const [name,data] of outputs) {
    const dest = path.join(main,name)
    fs.mkdirSync(path.dirname(dest),{recursive:true})
    fs.writeFileSync(dest,data)
  }
  fs.writeFileSync(path.join(main,'assets/legal/presentdrop-sources.json'),
    JSON.stringify({web,sha256,generated},null,2) + '\n')
  console.log(Object.keys(sha256).length,'inputs,',outputs.size,'outputs')
}
run()
