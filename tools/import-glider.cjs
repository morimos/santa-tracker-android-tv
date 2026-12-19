// SPDX-License-Identifier: Apache-2.0
// Google Santa Tracker Glider, Copyright 2015 Google Inc. All rights reserved.
// Copyright 2020 Google LLC. Native TV importer © 2026 Christmas Village TV contributors.
const fs = require('node:fs')
const path = require('node:path')
const crypto = require('node:crypto')
const assert = require('node:assert/strict')
const sharp = require('sharp')
const {path: root, revision: web} = require('./web-source.cjs')(process.argv[2])
const main = path.resolve(__dirname, '../santa-tracker/src/main')
const scene = 'static/scenes/glider/'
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

async function raster(key, width, height) {
  const svg = read(scene + 'img/' + key + '.svg')
  const data = await sharp(svg, {density: width > 2000 ? 72 : 180})
    .resize(width, height, {fit: 'contain', background: '#00000000'})
    .webp({lossless:true}).toBuffer()
  output('assets/glider/' + key + '.webp', data)
}

// The game uses different rectangles for house artwork, collision bounds and
// chimney hits. Preserve all three, including house 24 omitted from preload.
async function buildings(rules) {
  const css = read(scene + 'sass/_buildings.scss').toString()
  const source = rules.match(/BUILDINGS:\s*(\[[\s\S]*?\]),\s*CHIMNEY_TYPES/)[1]
  const houses = JSON.parse(source.replace(/\/\/[^\n]*/g,'').replace(/(\w+):/g,'"$1":'))
  assert.equal(houses.length, 26)
  const rows = []
  for (const [i, h] of houses.entries()) {
    const block = css.split('.building-' + (i + 1) + ' {')[1]
    const image = block.match(/url\(img\/([\w-]+)\.svg\)/)[1]
    const expected = i < 24 ? 'hit-house-' + String(i+1).padStart(2,'0') : 'hit-tree-' + (i-23)
    assert.equal(image, expected)
    const width = Number(block.match(/width: ([\d.]+)em/)[1])
    const height = Number(block.match(/height: ([\d.]+)em/)[1])
    // Four hitboxes differ from the visible building height in this revision.
    assert.equal(height - h.height - h.ygap, ({5:5,6:-1,7:1,20:5})[i+1] ?? 0)
    const row = [image, width, height, h.width, h.height, h.xgap, h.ygap]
    for (const c of h.chimneys) {
      assert([100,200,300].includes(c.type))
      row.push(c.type, c.xpos, c.ypos)
    }
    rows.push(row.join('\t'))
    await raster(image, Math.round(width * 13), Math.round(height * 13))
  }
  output('assets/glider/buildings.tsv', Buffer.from(rows.join('\n') + '\n'))
}

async function run() {
  for (const file of fs.readdirSync(path.join(root,scene),{recursive:true}).sort()) {
    if (/\.(js|html|scss)$/.test(file)) read(scene + file)
  }
  read('static/scenes/_shared/js/scoreboard.js')
  read('static/scenes/_shared/js/utils.js')
  const rules = read(scene + 'js/constants.js').toString()
  assert.match(rules,/TOTAL_LEVELS:\s*10,/)
  assert.match(rules,/INITIAL_COUNTDOWN:\s*60,/)
  assert.match(rules,/LEVEL_DURATION:\s*14,/)
  assert.match(rules,/PRESENT_GRAVITY:\s*200,/)
  assert.match(rules,/TIME_BETWEEN_PRESENTS:\s*0\.5,/)
  await buildings(rules)
  for (const [key, width] of Object.entries({
    loading: 405, 'glider-sprite': 800, 'stars-tile': 2400, 'bg-mountains': 3900,
    'bg-tile-trees': 1470, cloud: 288, 'hit-beam': 179, 'hit-box': 179,
    'orb-time-back': 120, 'orb-time-front': 120, 'treat-candy': 120,
    'points-100': 144, 'points-200': 144, 'points-300': 144
  })) await raster(key,width)
  for (let i=1; i<=8; ++i) await raster('present-0' + i, 50, 50)

  read('static/third_party/lib/klang/config.js')
  const audio = fs.readdirSync(path.join(root,'static/audio')).sort()
  for (const [id,name] of Object.entries({
    5968:'glider_wind', 5969:'glider_drop',
    5912:'jetpack_hit3', 5913:'jetpack_hit2', 5914:'jetpack_hit1', 5915:'jetpack_clock',
    13612:'rail_game', 13613:'rail_end', 13628:'rail_hurry',
    13623:'snow_pick1', 13624:'pb_goal', 13625:'snow_pick2'
  })) {
    const matches = audio.filter(f => f.startsWith(id + '_') && f.endsWith('.ogg'))
    assert.equal(matches.length,1)
    const raw = read('static/audio/' + matches[0])
    const file = 'res/raw/' + name + '.ogg'
    if (name.startsWith('glider_')) output(file,raw)
    else assert.equal(digest(raw),digest(fs.readFileSync(path.join(main,file))))
  }
  for (const [key,data] of outputs) {
    const dest = path.join(main,key)
    fs.mkdirSync(path.dirname(dest),{recursive:true})
    fs.writeFileSync(dest,data)
  }
  fs.writeFileSync(path.join(main,'assets/legal/glider-sources.json'),
    JSON.stringify({web,sha256,generated},null,2) + '\n')
  console.log(Object.keys(sha256).length,'inputs,',outputs.size,'outputs')
}
run().catch(error => { console.error(error); process.exitCode = 1 })
