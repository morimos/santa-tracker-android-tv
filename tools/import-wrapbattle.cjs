// SPDX-License-Identifier: Apache-2.0
// Google Santa Tracker Wrap Battle, Copyright 2016 Google Inc. All rights reserved.
// Copyright 2020 Google LLC. Native TV adaptation, Copyright 2026 Christmas Village TV contributors.
const fs = require('node:fs')
const path = require('node:path')
const crypto = require('node:crypto')
const assert = require('node:assert/strict')
const sharp = require('sharp')
const {path: root, revision: web} = require('./web-source.cjs')(process.argv[2])
const main = path.resolve(__dirname, '../santa-tracker/src/main')
const scene = 'static/scenes/wrapbattle/'
const sha256 = {}, generated = {}, outputs = new Map()
const digest = data => crypto.createHash('sha256').update(data).digest('hex')
function read(name) {
  const data = fs.readFileSync(path.join(root,name))
  sha256[name] = digest(data)
  return data
}
function output(name,data) {
  generated[name] = digest(data)
  outputs.set(name,data)
}

// Parse a restricted data literal without executing scripts. The source repeats
// some phrases with an arithmetic offset, for example beat: 20 + 31.5.
function charts() {
  const src = read(scene + 'js/levels.js').toString().split('app.Levels = ')[1]
  const {combos, levels} = JSON.parse(src.replace(/\/\/[^\n]*/g,'')
    .replace(/\b([a-zA-Z]+):/g,'"$1":')
    .replace(/app\.Constants\.DIRECTIONS\.(\w+)/g,'"$1"')
    .replace(/([\d.]+) \+ ([\d.]+)/g,(_,a,b) => String(Number(a) + Number(b)))
    .replace(/,\s*([\]}])/g,'$1').replace(/;\s*$/,''))
  const sequence = read(scene + 'js/sequencer.js').toString()
  const tempi = JSON.parse(sequence.match(/const TRACK_TEMPO = (\[[\d, ]+\])/)[1])
  assert.deepEqual(tempi,[80,87,110,140])
  assert.equal(combos.length,30)
  assert.equal(levels.length,4)
  const directions = {LEFT:1, UP:2, DOWN:4, RIGHT:8}
  const out = []
  levels.forEach(({length,startDelay,track},index) => {
    const notes = []
    track.forEach((chunk,id) => {
      const phrase = chunk.comboIndex === undefined ? null : combos[chunk.comboIndex].arrows
      const events = phrase || [chunk]
      events.forEach((arrow,i) => {
        const mask = arrow.directions.reduce((acc,d) => {
          assert(Object.hasOwn(directions,d))
          return acc | directions[d]
        },0)
        const beat = chunk.beat + (phrase ? arrow.beat : 0) + startDelay
        notes.push([beat,mask,arrow.length || 0,phrase ? id : -1,
          Number(!!phrase && i === events.length-1)])
      })
    })
    // Keep the two coincident single-key pairs in level one for scoring.
    notes.sort((a,b) => a[0]-b[0])
    assert.equal(notes.length,[68,108,76,89][index])
    out.push(['track',tempi[index],startDelay+length,notes.length].join(' '))
    for (const note of notes) out.push(note.join(' '))
  })
  output('assets/battle/levels.txt',Buffer.from(out.join('\n')+'\n'))
}

// Fit the original 9600 px strips into GPU texture limits. Trim the same
// transparent margins on all frames of a pose, keeping a stable anchor.
async function poses() {
  const rows = []
  for (const who of ['boy','girl']) {
    const path = 'img/steps/' + who + '/'
    for (const file of fs.readdirSync(root + '/' + scene + path).sort()) {
      assert(/^[a-z0-9_]+_0\.png$/.test(file))
      const name = who + '_' + file.slice(0,-6)
      const png = read(scene + path + file)
      const {data,info} = await sharp(png).ensureAlpha().raw().toBuffer({resolveWithObject:true})
      assert.deepEqual([info.width,info.height,info.channels],[9600,300,4])
      let left = 400, right = 0, top = 300, bottom = 0
      for (let y=0; y<300; ++y) {
        for (let x=0; x<9600; ++x) if (data[(y*9600+x)*4+3]) {
          left = Math.min(left,x%400)
          right = Math.max(right,x%400+1)
          top = Math.min(top,y)
          bottom = Math.max(bottom,y+1)
        }
      }
      const w = right-left, h = bottom-top
      const raw = {width:w*6,height:h*4,channels:4}
      const sheet = Buffer.alloc(raw.width*raw.height*4)
      for (let frame=0; frame<24; ++frame) {
        for (let i=0; i<h; ++i) {
          const start = ((top+i)*9600+frame*400+left)*4
          const dest = ((Math.floor(frame/6)*h+i)*raw.width+frame%6*w)*4
          data.copy(sheet,dest,start,start+w*4)
        }
      }
      const atlas = await sharp(sheet,{raw})
        .resize(Math.round(w*.625)*6,Math.round(h*.625)*4,{fit:'fill'})
        .webp({lossless:true}).toBuffer()
      output('assets/battle/' + name + '.webp',atlas)
      rows.push([name,left,top,w,h].join(' '))
    }
  }
  assert.equal(rows.length,18)
  output('assets/battle/poses.txt',Buffer.from(rows.join('\n')+'\n'))
}

async function run() {
  for (const file of fs.readdirSync(path.join(root,scene),{recursive:true}).sort()) {
    if (/\.(js|html|scss)$/.test(file)) read(scene + file)
  }
  charts()
  await poses()
  const html = read(scene+'index.html').toString()
  const images = Array.from(html.matchAll(/'img\/([^']+\.(?:png|svg))'/g),m => m[1])
  for (const file of [...images, 'loading.svg']) {
    if (file.startsWith('steps/')) continue
    const name = path.parse(file).name
    const data = read(scene+'img/'+file)
    const converted = name === 'crowd-background' ? await sharp(data).resize(1625).png().toBuffer()
      : file.endsWith('.svg') ? await sharp(data,{density:108}).png().toBuffer() : data
    output('assets/battle/'+name+'.png',converted)
  }
  const config = read('static/third_party/lib/klang/config.js').toString()
  const clips = {
    689:'miss',10238:'wrap3',10239:'wrap2',10240:'wrap1',
    10409:'exit',10410:'enter',10429:'angry3',10430:'angry2',10431:'angry1',
    10432:'transition',10466:'spin',
    10438:'main1',10433:'main2',10439:'main3',10465:'main4',
    10437:'mega1',10434:'mega2',10440:'mega3',10435:'mega4',
    10441:'hold1',10450:'hold2',10451:'hold3',10452:'hold4'
  }
  const shots = [10415,10416,10417,10418,10419,10420,10421,10422,10424,
    10425,10426,10427,10428,10449,10448,10447,10444,10423]
  shots.forEach((id,i) => clips[id]='hit'+(i+1))
  const audio = fs.readdirSync(path.join(root,'static/audio')).sort()
  for (const [id,label] of Object.entries(clips)) {
    assert(config.includes('"file_id":"'+id+'"'))
    const matches = audio.filter(f => f.startsWith(id+'_') && f.endsWith('.ogg'))
    assert.equal(matches.length,1)
    output('res/raw/battle_'+label+'.ogg',read('static/audio/'+matches[0]))
  }
  for (const [key,data] of outputs) {
    const dest = path.join(main,key)
    fs.mkdirSync(path.dirname(dest),{recursive:true})
    fs.writeFileSync(dest,data)
  }
  fs.writeFileSync(path.join(main,'assets/legal/wrapbattle-sources.json'),
    JSON.stringify({web,sha256,generated},null,2) + '\n')
  console.log(Object.keys(sha256).length,'inputs,',outputs.size,'outputs')
}
run().catch(error => { console.error(error); process.exitCode = 1 })
