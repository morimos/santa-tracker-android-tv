// SPDX-License-Identifier: Apache-2.0
// Google Santa Tracker Snow Dodgeball, Copyright 2025 Google LLC.
// Native TV importer © 2026 Christmas Village TV contributors.
const fs = require('node:fs')
const path = require('node:path')
const crypto = require('node:crypto')
const assert = require('node:assert/strict')
const sharp = require('sharp')
const {path: root, revision: web} = require('./web-source.cjs')(process.argv[2])
const main = path.resolve(__dirname, '../santa-tracker/src/main')
const scene = 'static/scenes/snowdodgeball/'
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
  // Audit the entire scene, including the two pointer-based tutorial images.
  // TV demonstrates the controls with the same animated elves as the game.
  for (const file of fs.readdirSync(path.join(root,scene), {recursive:true}).sort()) {
    if (/\.(js|html|css|jpg)$/.test(file) || file.startsWith('img/click-')) read(scene + file)
  }
  const rules = read(scene + 'js/constants.js').toString()
  assert.match(rules,/DODGE_DISTANCE:\s*70,/)
  assert.match(rules,/SNOWBALL_COUNT:\s*5,/)
  assert.match(rules,/DAMAGE_PER_HIT:\s*20,/)
  assert.match(rules,/FRIENDLY_FIRE:\s*false/)
  const destination = 'assets/snowdodgeball/'
  for (const team of ['a','b']) {
    for (const direction of ['front','back','side']) {
      const file = 'players/' + team + '/' + direction + '.json'
      const raw = read(scene + 'img/' + file)
      const animation = JSON.parse(raw)
      assert.ok(animation.ip === 0 && animation.op >= 71 && !animation.assets.some(a => a.p))
      if (team === 'a') {
        // Blue elves are byte-for-byte identical to Build and Bolt.
        assert.ok(raw.equals(fs.readFileSync(path.join(main,'assets/bolt',file))))
      } else output(destination + file, raw)
    }
  }
  for (const color of ['blue','red']) {
    for (const alive of [true,false]) {
      const name = 'gift_' + color + '_' + alive + '.png'
      output(destination + name, read(scene + 'img/' + name))
    }
  }
  const ball = sharp(read(scene + 'img/snowball.svg'), {density:288})
  output(destination + 'snowball.webp',await ball.webp({lossless:true}).toBuffer())
  const klang = read('static/third_party/lib/klang/config.js').toString()
  for (const name of ['snowball_throw','snowball_hit']) assert.ok(klang.includes('"name":"' + name + '"'))
  // Shared Snowball Storm effects and village game music, with no second copies.
  const files = fs.readdirSync(path.join(root,'static/audio'))
  for (const [id,name] of Object.entries({
    12888:'snow_hit1',12887:'snow_hit2',12886:'snow_hit3',
    12889:'snow_toss1',12890:'snow_toss2',13612:'rail_game',13613:'rail_end'
  })) {
    const matches = files.filter(f => f.startsWith(id + '_') && f.endsWith('.ogg'))
    assert.equal(matches.length,1)
    const raw = read('static/audio/' + matches[0])
    const file = 'res/raw/' + name + '.ogg'
    assert.equal(digest(raw),digest(fs.readFileSync(path.join(main,file))))
  }
  for (const [name,data] of outputs) {
    const dest = path.join(main,name)
    fs.mkdirSync(path.dirname(dest),{recursive:true})
    fs.writeFileSync(dest,data)
  }
  fs.writeFileSync(path.join(main,'assets/legal/snowdodgeball-sources.json'),
    JSON.stringify({web,sha256,generated},null,2) + '\n')
  console.log(Object.keys(sha256).length,'inputs,',outputs.size,'outputs')
}
run().catch(error => { console.error(error); process.exitCode = 1 })
