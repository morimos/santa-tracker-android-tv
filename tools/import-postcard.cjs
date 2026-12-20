// SPDX-License-Identifier: Apache-2.0
// Postcard, Copyright 2015 Google Inc. All rights reserved. Copyright 2020 Google LLC.
// Extract the two independent belts from the approved Web tree without running the scene.
const fs = require('node:fs')
const path = require('node:path')
const crypto = require('node:crypto')
const assert = require('node:assert/strict')
const sharp = require('sharp')
const {path: root, revision: web} = require('./web-source.cjs')(process.argv[2])
const main = path.resolve(__dirname, '../santa-tracker/src/main')
const scene = 'static/scenes/postcard/'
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

async function png(source, width, height) {
  const data = read(source)
  const meta = await sharp(data).metadata()
  assert.deepEqual([meta.format, meta.width, meta.height], ['png', width, height], source)
  return data
}

async function pictures() {
  const html = read(scene + 'index.html').toString()
  const constants = read(scene + 'js/constants.js').toString()
  for (const [key, expected] of Object.entries({BACKGROUND_COUNT: 8, FOREGROUND_COUNT: 8,
    SCREEN_WIDTH: 850, SCREEN_HEIGHT: 500, SMALL_SCREEN_WIDTH: 140, SMALL_CHARACTER_HEIGHT: 118})) {
    assert.equal(Number(constants.match(new RegExp(key + ': (\\d+)'))?.[1]), expected, key)
  }
  for (const file of ['js/scene.js', 'js/slider.js', 'js/picker.js', 'js/controls.js',
    'postcard-scene.scss', 'sass/_environment.scss', 'sass/_message.scss']) read(scene + file)
  for (const [name, prefix] of [['background', 'bg'], ['foreground', 'fg']]) {
    const horizontal = prefix === 'bg'
    const css = read(scene + 'sass/_' + name + '.scss').toString()
    assert(css.includes(horizontal ? 'background-position: -850px * $number' :
      'background-position: 0 -500px * $number'))
    assert(css.includes('500ms ease'))
    const sheet = await png(scene + 'img/' + prefix + 's.png',
      horizontal ? 6800 : 850, horizontal ? 500 : 4150)
    // The last 150 rows of fgs.png are outside the eight Web viewports.
    for (let i = 0; i < 8; ++i) {
      assert(html.includes('class="' + prefix + (i + 1) + '"'))
      assert(css.includes('@include ' + prefix + '(' + i + ')'))
      const crop = {left: horizontal ? i * 850 : 0, top: horizontal ? 0 : i * 500, width: 850, height: 500}
      output('assets/postcard/' + prefix + i + '.png', await sharp(sheet).extract(crop).png().toBuffer())
    }
  }
  for (const [file, width, height] of [['bgs-small', 1120, 140], ['fgs-small', 200, 944], ['sprite', 660, 401]]) {
    const name = file + '.png'
    output('assets/postcard/' + name, await png(scene + 'img/' + name, width, height))
  }
}

function sounds() {
  const klang = read('static/third_party/lib/klang/config.js').toString()
  const audio = fs.readdirSync(path.join(root, 'static/audio'))
  function recording(id) {
    const matches = audio.filter(f => f.startsWith(id + '_') && f.endsWith('.ogg'))
    assert.equal(matches.length, 1, 'Expected one Ogg file for ' + id)
    assert(klang.includes('"id":"' + id + '","url":"' + matches[0].slice(0, -4) + '"'))
    return read('static/audio/' + matches[0])
  }
  // sm_change_fg indexes the sounds array by foreground number, not by audio file ID.
  const voices = [794, 791, 790, 793, 788, 789, 792, 795]
  const order = klang.match(/"VllE":\{[^}]*?var sounds = \[([^\]]+)\]/)[1]
  const ids = order.split(', ').map(key => {
    const source = klang.split('"' + key.slice(3) + '":{"file_id":"')[1]
    return Number(source.split('"', 1)[0])
  })
  assert.deepEqual(ids, voices)
  for (const [label, numbers] of Object.entries({voice: voices, bg: [797, 798, 799], fg: [800, 801, 802]})) {
    numbers.forEach((id, i) => output('res/raw/postcard_' + label + i + '.ogg', recording(id)))
  }
  output('res/raw/postcard_factory.ogg', recording(761))
  assert.equal(digest(recording(13622)), digest(fs.readFileSync(path.join(main, 'res/raw/maker_music.ogg'))))
}

async function run() {
  await pictures()
  sounds()
  fs.mkdirSync(path.join(main, 'assets/postcard'), {recursive: true})
  for (const [key, data] of files) fs.writeFileSync(path.join(main, key), data)
  fs.writeFileSync(path.join(main, 'assets/legal/postcard-sources.json'),
    JSON.stringify({web, sha256, generated}, null, 2) + '\n')
}
run().catch(error => { console.error(error); process.exitCode = 1 })
