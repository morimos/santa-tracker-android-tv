// SPDX-License-Identifier: Apache-2.0
// Google Santa Tracker Build & Bolt, Copyright 2020 Google LLC.
// Convert the pinned Web resources to a small offline TV kit without executing upstream JS.
const fs = require('node:fs')
const path = require('node:path')
const crypto = require('node:crypto')
const assert = require('node:assert/strict')
const sharp = require('sharp')
const {path: root, revision: web} = require('./web-source.cjs')(process.argv[2])
const main = path.resolve(__dirname, '../santa-tracker/src/main')
const scene = 'static/scenes/buildandbolt/'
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
function levels(js) {
  // Parse only literal objects, arrays, numbers, simple strings and the four constant references.
  const source = js.slice(js.indexOf('Levels = [') + 9, js.lastIndexOf('];') + 1)
    .replace(/\/\/[^\n]*/g, '').replace(/Constants\.TOY_TYPES\.(CAR|TEDDY|ROCKET|ROBOT)/g,
      (_, key) => JSON.stringify(key.toLowerCase()))
    .replace(/'([a-z-]+)'/g, '"$1"').replace(/(\w+)\s*:/g, '"$1":')
    .replace(/:\s*\.(\d+)/g, ':0.$1').replace(/,\s*([}\]])/g, '$1')
  const rows = [], data = JSON.parse(source)
  assert.equal(data.length, 10)
  const row = (...args) => {
    assert(args.every(x => typeof x === 'string' || Number.isFinite(x)))
    rows.push(args.join(' '))
  }
  for (const level of data) {
    row('level', level.toyType, level.toysCapacity, level.time, level.hurryUpMusicTime,
      ...level.players.flatMap(p => [p.startPos.x, p.startPos.y]))
    for (const {type, config: c} of level.entities) {
      const {x, y} = c.startPos || c
      switch (type) {
        case 'pit': case 'ice': case 'wall': row(type, x, y, c.width, c.height); break
        case 'platform': case 'penguin':
          row(type, x, y, c.width ?? 1, c.height ?? 1, +c.isVertical, c.movementLength, c.stepSize)
          break
        case 'fence':
          c.cells.forEach((line, dy) => line.forEach((cell, dx) => {
            for (const edge of ['left', 'top', 'right', 'bottom']) {
              if (cell[edge]) row('fence', x + dx, y + dy, edge)
            }
          }))
          break
        case 'table': row(type, x, y, +c.isSideView, c.tableType, c.part); break
        case 'present-box':
          row('box', x, y, c.playerId, +c.isSideView, +!!c.isMiddle, +!!c.flipped)
          break
        default: throw Error('Unknown Build & Bolt entity ' + type)
      }
    }
  }
  output('assets/bolt/levels.txt', Buffer.from(rows.join('\n') + '\n'))
}

async function run() {
  const files = fs.readdirSync(path.join(root, scene), {recursive: true}).sort()
  for (const file of files) {
    if (!/\.(?:json|svg|png|js|html|scss)$/.test(file)) continue
    const data = read(scene + file)
    if (file === 'js/config/levels.js') levels(data.toString())
    if (!file.startsWith('img/')) continue
    const name = file.slice(4)
    if (/keyboard|hand_instruction|\/player\.svg|penguin\.svg/.test(name)) continue
    if (name.endsWith('.svg')) {
      const size = name.startsWith('world-') ? 2400 : name.startsWith('player-selection') ? 640 :
        name.startsWith('players/') || name.startsWith('instructions/') ? 380 :
        name.startsWith('tables/') ? 336 : 192
      const png = await sharp(data,{density:144}).resize(size).png().toBuffer()
      output('assets/bolt/' + name.replace(/\.svg$/, '.png'), png)
    } else output('assets/bolt/' + name, data)
  }
  read('static/third_party/lib/klang/config.js')
  const audio = fs.readdirSync(path.join(root, 'static/audio')).sort()
  const clips = {
    music: 14858, tutorial: 14863, hurry: 14939, win: 14869, run: 14908,
    penguin1: 14909, penguin2: 14910, penguin3: 14911, penguin4: 14912, pick: 14914,
    fall1: 14920, fall2: 14921, fall3: 14922, fall4: 14923, complete: 14924, gift: 14927,
    thud: 14929, spawn: 14930, bump1: 14931, bump2: 14932, bump3: 14933,
    bump4: 14934, bump5: 14935, start: 14941, make: 14946, ice: 14950,
    level: 14952, count: 14955, go: 14957
  }
  for (const [name, id] of Object.entries(clips)) {
    const matches = audio.filter(f => f.startsWith(id + '_') && f.includes('_buildandbolt_') && f.endsWith('.ogg'))
    assert.equal(matches.length, 1)
    output('res/raw/bolt_' + name + '.ogg', read('static/audio/' + matches[0]))
  }
  assert(outputs.has('assets/bolt/levels.txt'))
  for (const [key, data] of outputs) {
    const dest = path.join(main, key)
    fs.mkdirSync(path.dirname(dest), {recursive: true})
    fs.writeFileSync(dest, data)
  }
  fs.writeFileSync(path.join(main,'assets/legal/buildandbolt-sources.json'),
    JSON.stringify({web, sha256, generated}, null, 2) + '\n')
  console.log(Object.keys(sha256).length, 'inputs,', outputs.size, 'outputs')
}
run().catch(error => { console.error(error); process.exitCode = 1 })
