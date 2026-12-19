// SPDX-License-Identifier: Apache-2.0
// Google Santa Tracker Season of Giving, Copyright 2015 Google Inc. All rights reserved.
// Copyright 2020 Google LLC. Offline art conversion for native TV controls.
// Only read the pinned source. No remote links, organization badges or branded print artwork.
const fs = require('node:fs')
const path = require('node:path')
const crypto = require('node:crypto')
const assert = require('node:assert/strict')
const sharp = require('sharp')
const {path: root, revision: web} = require('./web-source.cjs')(process.argv[2])
const main = path.resolve(__dirname, '../santa-tracker/src/main')
const scene = 'static/scenes/seasonofgiving/'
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

const html = read(scene + 'index.html').toString()
const groups = Array.from(html.matchAll(/class="ornament-item [^"]+" data-org="([\w-]+)"/g), m => m[1])
const pens = Array.from(html.matchAll(/data-color="([^"]+)" class="Tool Tool-crayon--([\w-]+)"/g),
  ([,color,name]) => [name,color])
assert.deepEqual(groups, ['khan-academy','libraries-without-borders','code','donors-choose','pratham-books'])
assert.equal(pens.length, 12)
const rows = [['guides', ...groups], ['pens', ...pens.map(p => p[0])], ['colors', ...pens.map(p => p[1])]]
const frames = []
let offset = 0

async function add(id, source, maxSize) {
  const data = read(scene + 'img/' + source + '.svg')
  const meta = await sharp(data).metadata()
  const density = Math.max(72, Math.ceil(72 * maxSize / Math.max(meta.width,meta.height)))
  const {data: bytes, info} = await sharp(data,{density})
    .resize(maxSize,maxSize,{fit:'inside'}).webp({lossless:true}).toBuffer({resolveWithObject:true})
  rows.push([id,offset,bytes.length,info.width,info.height])
  frames.push(bytes)
  offset += bytes.length
}

async function generate() {
  for (const dir of ['js', 'sass']) {
    for (const file of fs.readdirSync(path.join(root,scene,dir)).sort()) {
      if (/\.(js|scss)$/.test(file)) read(scene + dir + '/' + file)
    }
  }
  read(scene + 'seasonofgiving-scene.scss')
  for (const id of groups) {
    await add(id, 'color-guide--'+id, 960)
    await add('hover-'+id, 'ornament/'+id+'-hover', 330)
  }
  for (const [name] of pens) await add(name, 'tools/'+(name === 'eraser' ? name : 'crayon-'+name), 126)
  for (const [name,size] of Object.entries({
    'season-of-giving-bg':1600,'ornament-hook':320,'intro-ornament':950,
    'intro-elf-left':440,'intro-elf-right':330,'footer-elf':585,'download-ornament':1000,
    'tools/header':400,'tools/slider-size-bg':310,
    'icons/show-all':70,'icons/download':70,'icons/reset':70,'icons/prev':70,'icons/next':70
  })) await add(name, name, size)
  output('assets/giving/art.bin', Buffer.concat(frames))
  output('assets/giving/catalog.tsv', Buffer.from(rows.map(row => row.join('\t')).join('\n') + '\n'))
  read('static/third_party/lib/klang/config.js')
  const files = fs.readdirSync(path.join(root,'static/audio'))
  for (const [name,id] of Object.entries({size:6061,eraser:6062,crayon:6063,selfie_click:5735,maker_music:13622})) {
    const file = files.find(f => f.startsWith(id+'_') && f.endsWith('.ogg'))
    const bytes = read('static/audio/'+file)
    if (name === 'selfie_click' || name === 'maker_music') {
      assert(bytes.equals(fs.readFileSync(path.join(main,'res/raw/'+name+'.ogg'))),name)
    } else output('res/raw/giving_'+name+'.ogg', bytes)
  }
  outputs.set('assets/legal/seasonofgiving-sources.json', JSON.stringify({web, sha256, generated},null,2) + '\n')
  for (const [name,data] of outputs) {
    const dest = path.join(main,name)
    fs.mkdirSync(path.dirname(dest), {recursive:true})
    fs.writeFileSync(dest,data)
  }
  console.log(offset,'bytes,',frames.length,'art frames,',Object.keys(sha256).length,'source hashes')
}
generate().catch(error => { console.error(error); process.exitCode = 1 })
