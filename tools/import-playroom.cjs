// SPDX-License-Identifier: Apache-2.0
// Google Santa Tracker Web, Copyright 2020 Google LLC. Android village room for TV.
const fs = require('node:fs')
const path = require('node:path')
const crypto = require('node:crypto')
const assert = require('node:assert/strict')
const sharp = require('sharp')
const {path: root, revision: web} = require('./web-source.cjs')(process.argv[2])
const main = path.resolve(__dirname, '../santa-tracker/src/main')
const scene = 'static/scenes/modvil/'
const folder = scene + 'img/modules/android/'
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
  const html = read(scene + 'index.html').toString()
  assert(html.includes('main.insertBefore(node, villageElement.nextElementSibling)'))
  assert(html.includes('id="android" color="#9b643d" parts="static-png,loop,static-png,loop"'))
  const triggers = read(scene + 'animationSoundTriggers.js').toString().split('android: {')[1]
  assert(/1:\s*\[\s*\{\s*sound: "village_android_laugh",\s*time: 40/.test(triggers))
  read(scene + 'elements/modvil-module.scss')
  read(scene + 'elements/modvil-module.js')
  const dorf = 'assets/dorf/'
  for (const layer of [0,2]) {
    const png = sharp(read(folder + layer + '.png'))
    const {width,height} = await png.metadata()
    assert.deepEqual([width,height], [2880, layer === 0 ? 2600 : 2106])
    output(dorf + 'playroom_' + layer + '.webp',
      await png.resize(1600,1440,{fit:'cover',position:'centre'}).webp({lossless:true}).toBuffer())
  }
  for (const layer of [1,3]) {
    const data = read(folder + layer + '.json')
    const {w,h,ip,op,fr} = JSON.parse(data)
    assert.deepEqual([w,h,ip,op,fr], [1548,1300,0,96,24])
    output(dorf + 'playroom_' + layer + '.json', data)
  }
  const tile = await sharp(read(folder + 'divider.svg')).flatten({background: '#eee'}).png().toBuffer()
  output(dorf + 'playroom_divider.webp', await sharp({create: {width:1600,height:72,channels:3,background:'#eee'}})
    .composite([-1366,78,1522].map(left => ({input:tile,left,top:0}))).webp({lossless:true}).toBuffer())
  const cards = ['boatload','matching','postcard','latlong']
  const titles = read('static/src/strings/scenes.js').toString()
  for (const id of cards) assert(titles.includes("'" + id + "': _msg" + '`scene_' + id + '`'))
  assert(read('static/src/elements/santa-card.js').toString().includes("boatload: '#57c4e9'"))
  output(dorf + 'boatload.json', read('static/img/card/boatload.json'))
  for (const id of ['matching','postcard']) output(dorf + id + '.png',read('static/img/scenes/' + id + '_2x.png'))
  // The coordinate game has no standalone menu illustration at this revision.
  const loading = read('static/scenes/latlong/img/loading.svg')
  output(dorf + 'latlong.png', await sharp(loading,{density:192}).resize(832,624,{fit:'contain',
    background:'#2268af'}).flatten({background:'#2268af'}).png().toBuffer())
  for (const [label, prefix] of [['ambience',14806],['laugh',14807]]) {
    const names = fs.readdirSync(path.join(root,'static/audio')).filter(n=>n.startsWith(prefix+'_') && n.endsWith('.mp3'))
    assert.equal(names.length,1)
    output('res/raw/playroom_' + label + '.mp3',read('static/audio/'+names[0]))
  }
  for (const [file, bytes] of files) fs.writeFileSync(path.join(main,file),bytes)
  fs.writeFileSync(path.join(main,'assets/legal/playroom-sources.json'),JSON.stringify({web,sha256,generated},null,2)+'\n')
}
convert().catch(e=>{ console.error(e); process.exitCode=1 })
