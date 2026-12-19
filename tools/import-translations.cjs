// SPDX-License-Identifier: Apache-2.0
// Translations, Copyright 2015 Google Inc. All rights reserved. Copyright 2020 Google LLC.
// Extract original layers, phrases and recordings without executing the Web scene.
const fs = require('node:fs')
const path = require('node:path')
const crypto = require('node:crypto')
const assert = require('node:assert/strict')
const sharp = require('sharp')
const {path: root, revision: web} = require('./web-source.cjs')(process.argv[2])
const main = path.resolve(__dirname, '../santa-tracker/src/main')
const scene = 'static/scenes/translations/'
const shared = 'static/scenes/_shared/'
const sha256 = {}, generated = {}, files = new Map()
const hash = data => crypto.createHash('sha256').update(data).digest('hex')

function read(key) {
  const data = fs.readFileSync(path.join(root, key))
  sha256[key] = hash(data)
  return data
}
function output(key, data) {
  generated[key] = hash(data)
  files.set(key, data)
}
async function image(name, svg, width) {
  const png = await sharp(Buffer.from(svg), {density: 144}).resize(width).png().toBuffer()
  output('assets/translations/' + name + '.png', png)
}

const html = read(scene + 'index.html').toString()
const js = read(scene + 'js/constants.js').toString()
const klang = read('static/third_party/lib/klang/config.js').toString()
const audioFiles = fs.readdirSync(path.join(root, 'static/audio'))
function recording(id) {
  const matches = audioFiles.filter(f => f.startsWith(id + '_') && f.endsWith('.ogg'))
  assert.equal(matches.length, 1)
  return read('static/audio/' + matches[0])
}

async function phrases() {
  const lists = Array.from(html.matchAll(/<select [^>]+>([\s\S]+?)<\/select>/g), m =>
    Array.from(m[1].matchAll(/<option value="([^"]+)" msgid="([^"]+)"/g), option => {
      assert.equal(option[2], option[1] + '_language_name')
      return option[1]
    }))
  const languages = lists[0]
  assert.equal(lists.length, 2)
  assert.equal(new Set(languages).size, 25)
  assert.deepEqual(languages, lists[1])
  const clips = {santaclaus: 6043, hohoho: 6041, happynewyear: 6040, seasonsgreetings: 6039}
  const blocks = js.split('PHRASES: [')[1].split('\n  ]')[0].split(/\n    \{\s*\n/).slice(1)
  assert.equal(blocks.length, 4)
  const rows = [languages.join('\t')]
  for (const [i, block] of blocks.entries()) {
    const data = Object.fromEntries(Array.from(block.matchAll(/^      '([\w-]+)': '(.+)'[,]?$/gm),
      m => [m[1], m[2].replaceAll("\\'", "'")]))
    assert.deepEqual(Object.keys(data).sort(), [...languages, 'elvish_klang_event'].sort())
    const event = data.elvish_klang_event
    const clip = clips[event.replace(/^translations_elf_/, '')]
    assert(clip && klang.includes('"' + event + '":'))
    assert(audioFiles.some(f => f.startsWith(clip + '_') && f.endsWith('_' + event + '.ogg')))
    output('res/raw/translation_elf_' + i + '.ogg', recording(clip))
    await image('elf_' + i, data.elvish, 540)
    // The elvish column uses a stable cue name instead of embedding markup in text.
    data.elvish = event
    const values = languages.map(code => data[code])
    assert(values.every(value => value && !/[\\\n\t<>]/.test(value)))
    rows.push(values.join('\t'))
  }
  output('assets/translations/phrases.tsv', Buffer.from(rows.join('\n') + '\n'))
  assert.equal(hash(recording(13622)), hash(fs.readFileSync(path.join(main, 'res/raw/maker_music.ogg'))))
}

async function layers() {
  const layers = html.match(/<svg[\s\S]+?<\/svg>/g)
  assert.equal(layers.length, 6)
  const [room, elves, desk, speaker, waves, arrows] = layers
  // Keep the 1600 x 900 desktop view. The original anchor is at y = 450 + 375.
  const crop = await sharp(Buffer.from(room)).extract({left: 500, top: 835, width: 1600, height: 900})
    .png().toBuffer()
  output('assets/translations/room.png', crop)
  await image('desk', desk, 1388)
  await image('arrows', arrows, 32)
  await image('waves', waves, 184)
  // Preserve the original coordinates and inherited fill for each blinking pair of eyes.
  const eyes = elves.match(/<path id="elf[12]-eyes"[^>]+\/>/g)
  assert.equal(eyes.length, 2)
  assert(elves.includes('<g fill="#332e2e"><path id="elf1-eyes"') &&
    elves.includes('<g fill="#332e2e"><path id="elf2-eyes"'))
  await image('elves', elves.replace(eyes[0], '').replace(eyes[1], ''), 902)
  for (const [i, eye] of eyes.entries()) {
    const y = i === 0 ? 111 : 185
    const x = i === 0 ? 80 : 310
    await image('eyes_' + i, '<svg xmlns="http://www.w3.org/2000/svg" width="64" height="24" viewBox="' +
      x + ' ' + y + ' 64 24"><g fill="#332e2e">' + eye + '</g></svg>', 128)
  }
  const dots = speaker.match(/<ellipse id="google-home-[^>]+\/>/g)
  assert.equal(dots.length, 4)
  await image('speaker', dots.reduce((svg, dot) => svg.replace(dot, ''), speaker), 250)
  for (const [name, pattern] of [['warm', /-red|-green/], ['cool', /-yellow|-blue/]]) {
    await image(name, speaker.slice(0, speaker.indexOf('>') + 1) +
      dots.filter(dot => pattern.test(dot)).join('') + '</svg>', 250)
  }
  for (const key of ['dropdown-arrow', 'dropdown-arrow-active']) {
    await image(key, read(scene + 'img/' + key + '.svg'), 48)
  }
  for (const key of ['arrow-key-left', 'arrow-key-right', 'shuffle', 'play']) {
    await image(key, read(shared + 'img/button/' + key + '.svg'), 120)
  }
}

async function run() {
  for (const key of ['js/scene.js', 'translations-scene.scss', 'sass/_elves.scss', 'sass/_google-home.scss'])
    read(scene + key)
  for (const key of ['_button.scss', '_penner-easing.scss']) read(shared + 'sass/' + key)
  await phrases()
  await layers()
  fs.mkdirSync(path.join(main, 'assets/translations'), {recursive: true})
  for (const [key, data] of files) fs.writeFileSync(path.join(main, key), data)
  fs.writeFileSync(path.join(main, 'assets/legal/translations-sources.json'),
    JSON.stringify({web, sha256, generated}, null, 2) + '\n')
}
run().catch(error => { console.error(error); process.exitCode = 1 })
