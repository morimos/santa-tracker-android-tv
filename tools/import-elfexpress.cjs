// SPDX-License-Identifier: Apache-2.0
// Google Santa Tracker Elf Express, Copyright 2020 Google LLC.
// Repackage the reviewed artwork, sound cues and wave definitions for Android TV.
const fs = require('node:fs')
const path = require('node:path')
const crypto = require('node:crypto')
const assert = require('node:assert/strict')
const sharp = require('sharp')
const {path: root, revision: web} = require('./web-source.cjs')(process.argv[2])
const main = path.resolve(__dirname, '../santa-tracker/src/main')
const scene = 'static/scenes/elfexpress/'
const pin = path.join(main,'assets/legal/elfexpress-sources.json')
const sha256 = {}, generated = {}, outputs = new Map()
const hash = data => crypto.createHash('sha256').update(data).digest('hex')
function read(name) {
  const data = fs.readFileSync(path.join(root,name))
  sha256[name] = hash(data)
  return data
}

// Read only literal values. Never run the Web game's JavaScript.
function waves(js) {
  const fields = ('wave floors startFloors flowCount flowGap speedUpCount speedUpGap burstSize burstGap pairs '+
    'snowballs gusts gustMul sameCatProb fullSpreadPairRatio splitPairProb preseedCount teeter peakSize farPairRatio').split(' ')
  const block = js.split('export const WAVES = [')[1].split('export const SLEIGHS')[0]
  const rows = block.split(/^  \{$/m).slice(1).map((text,index) => {
    const values = Object.fromEntries([...text.matchAll(/^    (\w+): ([0-9.]+),/gm)].map(m=>[m[1],Number(m[2])]))
    assert.equal(values.wave,index+1)
    assert.equal(values.pulses,1)
    const row = fields.map(key=>values[key])
    assert(row.every(Number.isFinite))
    return row.join(' ')
  })
  assert.equal(rows.length,8)
  return rows.join('\n')+'\n'
}

async function run() {
  outputs.set('assets/elfexpress/waves.txt', waves(read(scene+'constants.js').toString()))
  for (const file of ['index.html','index.css','index.js','renderer.js','snowman.js']) read(scene+file)
  const files = fs.readdirSync(path.join(root,scene,'img')).filter(f=>f.endsWith('.svg')).sort()
  assert.equal(files.length,81)
  for (const file of files) {
    const key = file.slice(0,-4)
    const size = key.endsWith('-bg') ? {height:1400} : key.startsWith('chute-') ? {width:460} :
      /^elf-[1-6]/.test(key) ? {height:270} : key.startsWith('reindeer') ? {height:240} :
      key.startsWith('snowman-') ? {height:180} : {width:144}
    const data = await sharp(read(scene+'img/'+file),{density:180}).resize(size).webp({lossless:true}).toBuffer()
    outputs.set('assets/elfexpress/'+key+'.webp',data)
  }
  read('static/third_party/lib/klang/config.js')
  const sounds = fs.readdirSync(path.join(root,'static/audio'))
  for (const [key,id] of Object.entries({miss1:694,miss2:695,pick1:697,pick2:698,pick3:699,cheer:10462})) {
    const matches = sounds.filter(f=>f.startsWith(id+'_') && f.endsWith('.ogg'))
    assert.equal(matches.length,1)
    outputs.set('res/raw/express_'+key+'.ogg',read('static/audio/'+matches[0]))
  }
  if (fs.existsSync(pin)) {
    const saved = JSON.parse(fs.readFileSync(pin))
    assert.equal(saved.web,web)
    assert.deepEqual(sha256,saved.sha256)
  }
  for (const [file,data] of outputs) {
    const out = path.join(main,file)
    fs.mkdirSync(path.dirname(out),{recursive:true})
    fs.writeFileSync(out,data)
    generated[file] = hash(data)
  }
  fs.writeFileSync(pin,JSON.stringify({web,sha256,generated},null,2)+'\n')
}
run().catch(e=>{ console.error(e); process.exitCode=1 })
