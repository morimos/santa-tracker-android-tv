// SPDX-License-Identifier: Apache-2.0
// Google Santa Tracker Speed Sketch, Copyright 2015 Google Inc. All rights reserved.
// Copyright 2020 Google LLC. Native TV importer © 2026 Christmas Village TV contributors.
const fs = require('node:fs')
const path = require('node:path')
const crypto = require('node:crypto')
const assert = require('node:assert/strict')
const sharp = require('sharp')
const {path: root, revision: web} = require('./web-source.cjs')(process.argv[2])
const main = path.resolve(__dirname, '../santa-tracker/src/main')
const scene = 'static/scenes/speedsketch/'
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
  // Extract only local data. The Web recognition service and client configuration stay out.
  const source = read(scene + 'js/constants.js').toString()
  const words = JSON.parse(source.match(/WORDS:\s*(\[[^\]]+\])/)[1])
  assert.equal(new Set(words).size, 31)
  assert.match(source, /TOTAL_LEVELS:\s*4,/)
  assert.match(source, /INITIAL_COUNTDOWN:\s*30,/)
  const sizes = {
    'speedsketch-background': 1920, 'splashscreen-image': 580, robby: 480,
    'speech-bubble': 440, whiteboard: 1320, eraser: 144, pens: 118,
    'tag-recognized': 90, 'tag-not-recognized': 90, elf: 360, pen: 136, 'clear-btn': 72
  }
  for (const word of words) sizes['drawings/' + word.replaceAll(' ', '-')] = 252
  const files = fs.readdirSync(path.join(root, scene), {recursive:true}).sort()
  for (const file of files) {
    if (/\.(js|html|scss)$/.test(file)) read(scene + file)
  }
  for (const [name, size] of Object.entries(sizes)) {
    const data = read(scene + 'img/' + name + '.svg')
    const png = await sharp(data,{density:144}).resize(size,size,{fit:'inside'}).png().toBuffer()
    output('assets/sketch/' + name + '.png', png)
  }
  // Other effects are already present in Code Lab, Elf Express and Gumball Tilt.
  read('static/third_party/lib/klang/config.js')
  const audio = fs.readdirSync(path.join(root,'static/audio')).sort()
  for (const [id, file] of Object.entries({5801:'code_trash.mp3',10462:'express_cheer.ogg',
      13627:'gum_level.ogg',12793:'sketch_marker.ogg'})) {
    const matches = audio.filter(f => f.startsWith(id + '_') && f.endsWith(path.extname(file)))
    assert.equal(matches.length, 1)
    const raw = read('static/audio/' + matches[0])
    if (file.startsWith('sketch_')) output('res/raw/' + file, raw)
    else assert.equal(digest(raw),digest(fs.readFileSync(path.join(main,'res/raw',file))))
  }
  for (const [key, data] of outputs) {
    const dest = path.join(main, key)
    fs.mkdirSync(path.dirname(dest), {recursive:true})
    fs.writeFileSync(dest, data)
  }
  fs.writeFileSync(path.join(main,'assets/legal/speedsketch-sources.json'),
    JSON.stringify({web, sha256, generated}, null, 2) + '\n')
  console.log(Object.keys(sha256).length, 'inputs,', outputs.size, 'outputs')
}
run().catch(error => { console.error(error); process.exitCode = 1 })
