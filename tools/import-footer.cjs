// SPDX-License-Identifier: Apache-2.0
// Google Santa Tracker Web, Copyright 2020 Google LLC. Desktop village finale for Android TV.
const fs = require('node:fs')
const path = require('node:path')
const crypto = require('node:crypto')
const assert = require('node:assert/strict')
const sharp = require('sharp')
const {path: root, revision: web} = require('./web-source.cjs')(process.argv[2])
const main = path.resolve(__dirname, '../santa-tracker/src/main')
const scene = 'static/scenes/modvil/'
const folder = scene + 'img/modules/footer/'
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

async function convert() {
  const html = read(scene + 'index.html').toString().split('<modvil-module id="footer"')[1].split('</modvil-module>')[0]
  assert(html.includes('parts="static-svg,cards" no-divider'))
  const cards = Array.from(html.matchAll(/<santa-card id="(\w+)"/g), m => m[1])
  assert.deepEqual(cards, ['snowdodgeball', 'presentdrop'])
  const strings = read('static/src/strings/scenes.js').toString()
  const colors = read('static/src/elements/santa-card.js').toString()
  const dorf = 'assets/dorf/'

  const image = sharp(read(folder + '0.svg'), {density: 96})
  const {width, height} = await image.metadata()
  assert.deepEqual([width, height], [1920, 1333])
  output(dorf + 'footer_0.webp', await image.webp({lossless: true}).toBuffer())
  for (const key of cards) {
    assert(strings.includes("'" + key + "': _msg" + '`' + "scene_" + key + '`'))
    assert(colors.includes(key + ": '#" + ({snowdodgeball:'f8c328', presentdrop:'2c84db'})[key] + "'"))
    const data = read('static/img/card/' + key + '.json')
    const {w,h,ip,op,fr} = JSON.parse(data)
    assert.deepEqual([w,h,ip], [1024,800,0])
    assert.deepEqual([Math.round(op),Math.round(fr)], key === 'snowdodgeball' ? [13,30] : [12,24])
    output(dorf + key + '.json', data)
  }
  // The Snow Dodgeball card only ships as a Lottie composition in this revision.
  output(dorf + 'presentdrop_preview.png', read('static/img/scenes/presentdrop_2x.png'))
  for (const [file, bytes] of files) fs.writeFileSync(path.join(main, file), bytes)
  fs.writeFileSync(path.join(main, 'assets/legal/footer-sources.json'), JSON.stringify({web, sha256, generated}, null, 2) + '\n')
}
convert().catch(e => { console.error(e); process.exitCode = 1 })
