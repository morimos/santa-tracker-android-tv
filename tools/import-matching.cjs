// SPDX-License-Identifier: Apache-2.0
// Google Santa Tracker Matching, Copyright 2015 Google Inc. All rights reserved.
// Copyright 2020 Google LLC. Native TV importer © 2026 Christmas Village TV contributors.
const fs = require('node:fs')
const path = require('node:path')
const crypto = require('node:crypto')
const assert = require('node:assert/strict')
const sharp = require('sharp')
const {path: root, revision: web} = require('./web-source.cjs')(process.argv[2])
const main = path.resolve(__dirname, '../santa-tracker/src/main')
const scene = 'static/scenes/matching/'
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

// Parse data only. The Web game pops the shuffled cards in reverse order.
function boards() {
  const model = read(scene + 'js/level_model.js').toString()
  function table(name) {
    return JSON.parse(model.split('this.' + name + ' = ')[1].split(';')[0].replaceAll("'", '"'))
  }
  const doors = table('DOORS_LEVEL_MAP')
  const choices = table('PATTERNS_LEVEL_MAP')
  const patterns = new Map(Array.from(model.matchAll(/(\w+): (\[[\d,\s]+\])/g), m => [m[1],JSON.parse(m[2])]))
  assert.equal(patterns.size, 8)
  assert.equal(choices.length, 10)
  assert.deepEqual(doors.map(row => row.length), [4,6,8,10,12,12,12,12,12,12])
  const rows = doors.map((row, i) => {
    const options = choices[i].map(name => {
      if (name === 'random') return name
      const pairs = row.map(index => patterns.get(name)[index]).reverse()
      assert.deepEqual(pairs.slice().sort(), row.map((_, j) => Math.floor(j/2)))
      return name + '=' + pairs.join('')
    })
    return [row.join(','),...options].join('\t')
  })
  output('assets/matching/levels.tsv', Buffer.from(rows.join('\n') + '\n'))
}

async function convert() {
  for (const file of fs.readdirSync(path.join(root, scene), {recursive:true}).sort()) {
    if (/\.(js|html|scss)$/.test(file)) read(scene + file)
  }
  for (const file of ['js/scoreboard.js','js/levelup.js','sass/_levelup.scss','js/gameover.js']) {
    read('static/scenes/_shared/' + file)
  }
  // LAST_LEVEL in constants.js is stale. Both finishLevel and the scoreboard use ten.
  const game = read(scene + 'js/game.js').toString()
  assert.match(game, /this\.levelModel\.get\(\) === 10/)
  assert.match(game, /new Scoreboard\(.*?, 10\)/)
  assert.match(game, /levelCards\.pop\(\)/)
  const rules = read(scene + 'js/constants.js').toString()
  for (const [key,value] of Object.entries({DOOR_COUNT:12, INITIAL_COUNTDOWN:30,
    SCORE_MATCH:50, SCORE_LEVEL_UP:500, LEVEL_CAP_DURATION:15, SLIDING_DOOR_DURATION:400})) {
    assert(rules.includes(key + ': ' + value + ','))
  }
  boards()

  for (const [name, dimensions] of Object.entries({
    house:[1280,805], 'sprite-doors':[1030,432], mountains:[2654,462], 'cloud.min':[145,87]
  })) {
    const image = sharp(read(scene + 'img/' + name + '.svg'))
    const {width,height} = await image.metadata()
    assert.deepEqual([width,height], dimensions, name)
    output('assets/matching/' + name + '.webp', await image.webp({lossless:true}).toBuffer())
  }
  for (const side of ['left','right']) {
    const file = 'trees-' + side + '.png'
    output('assets/matching/' + file, read(scene + 'img/' + file))
  }
  const klang = read('static/third_party/lib/klang/config.js').toString()
  for (const event of ['m_door_open','m_door_close','m_match','m_mismatch','m_level_up']) {
    assert(klang.includes('"' + event + '":'))
  }
  const audio = fs.readdirSync(path.join(root,'static/audio'))
  // m_mismatch points at FX_Wrong (689), already bundled for Wrap Battle.
  for (const [id,name] of Object.entries({
    687:'matching_close', 688:'matching_match', 689:'battle_miss',
    690:'matching_open3', 691:'matching_open2', 692:'matching_open1',
    726:'gum_close', 843:'gum_open', 13612:'rail_game', 13613:'rail_end',
    13627:'gum_level', 13628:'rail_hurry'
  })) {
    const matches = audio.filter(f => f.startsWith(id + '_') && f.endsWith('.ogg'))
    assert.equal(matches.length, 1)
    const raw = read('static/audio/' + matches[0])
    const file = 'res/raw/' + name + '.ogg'
    if (name.startsWith('matching_')) output(file, raw)
    else assert.equal(digest(raw), digest(fs.readFileSync(path.join(main, file))))
  }
  for (const [file, bytes] of files) {
    const dest = path.join(main, file)
    fs.mkdirSync(path.dirname(dest), {recursive:true})
    fs.writeFileSync(dest,bytes)
  }
  fs.writeFileSync(path.join(main, 'assets/legal/matching-sources.json'),
    JSON.stringify({web, sha256, generated}, null, 2) + '\n')
  console.log(Object.keys(sha256).length,'inputs,',files.size,'outputs')
}
convert().catch(e => { console.error(e); process.exitCode = 1 })
