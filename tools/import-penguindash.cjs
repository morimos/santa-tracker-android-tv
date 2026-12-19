// SPDX-License-Identifier: Apache-2.0
// Google Santa Tracker Penguin Dash, Copyright 2015 Google Inc. All rights reserved.
// Extract data and sprites from the pinned checkout. Do not execute scene or engine code.
const fs = require('node:fs')
const path = require('node:path')
const crypto = require('node:crypto')
const assert = require('node:assert/strict')
const sharp = require('sharp')
const {path: root, revision: web} = require('./web-source.cjs')(process.argv[2])
const main = path.resolve(__dirname, '../santa-tracker/src/main')
const scene = 'static/scenes/penguindash/'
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

function levels() {
  const rules = read(scene + 'js/constants.js').toString()
  assert.match(rules, /TOTAL_LEVELS:\s*10,/)
  const js = read(scene + 'js/config/levels.js').toString()
  // The five older layouts after the active levels are unused by the original game.
  const source = js.slice(js.indexOf('app.config.Levels = [') + 20, js.indexOf('// Old, Level'))
    .replace(/\/\/[^\n]*/g, '').replace(/'([A-Za-z0-9_+\-]+)'/g,'"$1"')
    .replace(/(\w+)\s*:/g,'"$1":').replace(/,\s*([}\]])/g,'$1').replace(/,\s*$/,'')
  const levels = JSON.parse(source + ']')
  assert.equal(levels.length, 10)
  const lines = []
  for (const items of levels) {
    assert.equal(items.filter(item => item.g === 'finish').length,1)
    assert.equal(items.filter(item => item.t === 'start').length,1)
    lines.push('level')
    for (const {x,y,t,g,r,f,c} of items) {
      assert(['snow','ice','moving','obstacle','scenery','character','finish'].includes(g))
      assert(/^[a-z0-9_]+$/.test(t))
      assert([x,y,+(r || 0)].every(Number.isInteger))
      assert(['x','y',undefined].includes(f))
      const row = [g,t,x,y,+(r || 0),f || '-']
      if (g === 'moving') {
        assert(['x','y'].includes(c.axis))
        assert(Number.isInteger(+c.movement))
        row.push(c.axis,+c.movement,c.duration || 2000)
      }
      lines.push(row.join(' '))
    }
  }
  output('assets/penguin/levels.txt',Buffer.from(lines.join('\n') + '\n'))
}

// Repack tall vertical animation strips as grids below 2048 px without resizing frames.
async function grid(file, frameHeight, columns) {
  const png = read(scene + 'img/sprite-' + file + '.png')
  const {data, info: {width, height}} = await sharp(png).ensureAlpha().raw().toBuffer({resolveWithObject:true})
  const count = height / frameHeight
  assert(Number.isInteger(count))
  const raw = {width:width*columns, height:Math.ceil(count/columns)*frameHeight, channels:4}
  assert(Math.max(raw.width,raw.height) <= 2048)
  const image = Buffer.alloc(raw.width*raw.height*4)
  for (let y=0; y<height; y++) {
    const frame = Math.floor(y / frameHeight)
    const ty = Math.floor(frame/columns)*frameHeight + y%frameHeight
    const tx = (frame%columns)*width
    data.copy(image,(ty*raw.width + tx)*4,y*width*4,(y+1)*width*4)
  }
  output('assets/penguin/' + file + '.png',await sharp(image,{raw}).png().toBuffer())
}

async function run() {
  for (const file of fs.readdirSync(path.join(root,scene),{recursive:true}).sort()) {
    if (/\.(js|html|scss)$/.test(file)) read(scene + file)
  }
  levels()
  const names = ['start','finish','celebrate','pole','tree1','tree2','coal1','coal2','coal3']
  for (let i=1;i<=6;i++) names.push('present' + i)
  for (let i=1;i<=5;i++) {
    for (const type of ['ice','snow']) names.push(type+i,type+i+'-shadow')
  }
  for (const name of names) {
    output('assets/penguin/' + name + '.png',read(scene+'img/element-'+name+'.png'))
  }
  for (const name of ['angels','iceberg','sm_iceberg','snowman','dust']) {
    output('assets/penguin/' + name + '.png',read(scene+'img/sprite-'+name+'.png'))
  }
  output('assets/penguin/shadow.png',read(scene+'img/penguin-shadow.png'))
  for (const name of ['duck','walrus','green_elf','orange_elf']) await grid(name,202,4)
  await grid('penguin',108,4)
  await grid('wave1',100,6)
  await grid('wave2',100,6)

  // The scene uses the shared in-game music, level bell, cheers and three pickup sounds.
  read('static/third_party/lib/klang/config.js')
  const audio = fs.readdirSync(path.join(root,'static/audio')).sort()
  const clips = {
    10381:'penguin_fast3',10382:'penguin_fast2',10383:'penguin_fast1',10384:'penguin_glide',
    10405:'penguin_freeze',10412:'penguin_hit3',10413:'penguin_hit2',10414:'penguin_hit1',
    10454:'penguin_fall',10461:'penguin_restart',10462:'express_cheer',
    13612:'rail_game',13613:'rail_end',13623:'snow_pick1',13624:'pb_goal',13625:'snow_pick2',13627:'gum_level'
  }
  for (const [id,name] of Object.entries(clips)) {
    const matches = audio.filter(f => f.startsWith(id + '_') && f.endsWith('.ogg'))
    assert.equal(matches.length,1)
    const raw = read('static/audio/' + matches[0])
    const file = 'res/raw/' + name + '.ogg'
    if (name.startsWith('penguin_')) output(file,raw)
    else assert.equal(digest(raw),digest(fs.readFileSync(path.join(main,file))))
  }
  for (const [key,data] of outputs) {
    const dest = path.join(main,key)
    fs.mkdirSync(path.dirname(dest),{recursive:true})
    fs.writeFileSync(dest,data)
  }
  fs.writeFileSync(path.join(main,'assets/legal/penguindash-sources.json'),
    JSON.stringify({web,sha256,generated},null,2) + '\n')
  console.log(Object.keys(sha256).length,'inputs,',outputs.size,'outputs')
}
run().catch(error => { console.error(error); process.exitCode = 1 })
