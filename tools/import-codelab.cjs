// SPDX-License-Identifier: Apache-2.0
// Google Santa Tracker Code Lab, Copyright 2015 Google Inc. All rights reserved.
// Copyright 2020 Google LLC. Adapted for offline import and native TV rendering.
// Parse the pinned scene as data. No browser, Blockly runtime or Web code is run.
const assert = require('node:assert/strict')
const crypto = require('node:crypto')
const fs = require('node:fs')
const path = require('node:path')
const sharp = require('sharp')
const root = fs.realpathSync(process.argv[2])
const main = path.resolve(__dirname, '../santa-tracker/src/main')
const scene = 'static/scenes/codelab/'
const web = '2b5ecb5a7d11615a5bfcb6decbcccc38d9e98bc5'
const sha256 = {}, generated = {}
const hash = data => crypto.createHash('sha256').update(data).digest('hex')
function read(name) {
  const data = fs.readFileSync(path.join(root, name))
  sha256[name] = hash(data)
  return data
}
function write(file, data) {
  const out = path.join(main, file)
  fs.mkdirSync(path.dirname(out), {recursive:true})
  fs.writeFileSync(out, data)
  generated[file] = hash(data)
}
const asset = (key, data) => write('assets/codelab/' + key, data)
const source = name => read(scene+name).toString()
function levels() {
  const definition = source('js/levels.js')
  const map = source('js/map.js')
  assert.equal(sha256[scene+'js/levels.js'],'cf4d3124e9b1ea6b7b49c008e66dad724ff004d047db909b4404ad4b9ea2fcc2')
  assert.equal(sha256[scene+'js/map.js'],'9de84fe207e7307544a555e571487f84667f56f12ee213eee7db7f634832384b')
  const tiles = Array.from(map.matchAll(/^ *'([ TSAXY]{8})'/gm), m => m[1].replace(/[ X]/g,'.'))
  const bounds = [1]
  for (const step of map.matchAll(/LEVEL_BOUNDS\[0\] \+ (\d+)\)/g)) bounds.unshift(bounds[0]+Number(step[1]))
  assert.equal(bounds.length,12)
  const names = {maze_moveNorth:'N', maze_moveSouth:'S', maze_moveWest:'W', maze_moveEast:'E',
    controls_repeat:'R', controls_jump:'J'}
  function kinds(str) {
    return Array.from(str.matchAll(/'((?:maze|controls)_\w+)'/g), m => {
      assert(names[m[1]])
      return names[m[1]]
    }).join('')
  }
  const lines = []
  for (const m of definition.matchAll(/new app\.MazeLevel\(\{([\s\S]*?)\}\)\);/g)) {
    const data = m[1]
    const get = re => data.match(re)[1]
    const top = bounds[Number(get(/LEVEL_BOUNDS\[(\d+)\]/))]
    const xy = data.match(/\{x: (\d+), y: (\d+)\}/)
    const required = kinds(get(/requiredBlocks:\s*\[([^\]]*)\]/))
    const toolbox = kinds(get(/toolbox:([\s\S]+)/))
    const initial = kinds(data.match(/startBlocks:([\s\S]*?)toolbox:/)?.[1] || '')
    assert(['','N','RN'].includes(initial))
    // Each header precedes the 12 playable rows plus one decorative row at either edge.
    const cells = tiles.slice(top-1,top+13)
    assert.equal(cells.length,14)
    lines.push([get(/playerX: (\d+)/),get(/playerY: (\d+)/),xy[1],xy[2],
      get(/idealBlockCount: (\d+)/),required,toolbox,initial || '-'].join(' '),...cells)
  }
  assert.equal(lines.length,180)
  return lines.join('\n')+'\n'
}

async function run() {
  const layout = source('index.html')
  assert.equal(sha256[scene+'index.html'],'fc788ad5d0a0a4310fb3da5ddaa4d393aa240f8885c55fad1942f8d1c5ff293b')
  const data = levels()
  for (const f of fs.globSync(['js/*.js','sass/*.scss','codelab-scene.scss'],{cwd:path.join(root,scene)}).sort()) source(f)
  read('static/third_party/lib/klang/config.js')
  const de = JSON.parse(read('_messages/de.json'))
  const messages = {}
  for (const [k,v] of Object.entries(de)) {
    if(k.startsWith('codelab-') && !k.includes('mwc-promo')) messages[k.slice(8)] = v.message
  }
  async function raster(name, text, w, h) {
    const [, , vw, vh] = text.match(/viewBox="([^"]+)"/)[1].split(/\s+/).map(Number)
    if (!w) w = Math.round(h*vw/vh)
    if (!h) h = Math.round(w*vh/vw)
    const b = await sharp(Buffer.from(text),{density:192}).resize(w,h,{fit:'fill'}).png().toBuffer()
    asset(name+'.png', b)
  }
  const symbols = {}
  for (const m of layout.matchAll(/<symbol id="([^"]+)" view[Bb]ox="([^"]+)"[^>]*>([\s\S]*?)<\/symbol>/g)) {
    symbols[m[1]] = '<svg xmlns="http://www.w3.org/2000/svg" xmlns:xlink="http://www.w3.org/1999/xlink" viewBox="'+m[2]+'">'+m[3]+'</svg>'
  }
  const markup = Array.from(layout.matchAll(/<svg xmlns="http:[\s\S]*?<\/svg>/g), m => m[0])
  assert.equal(markup.length,4)
  const files = {tree:302,arrow:137,yeti:294,sled:548,present:122}
  const actions = {N:'north',S:'south',W:'west',E:'east',R:'repeat',J:'jump'}
  const clips = {fail:5764,huh:5765,walk:5766,success:5767,place:5768,pickup:5769,trash:5801,connect:5832}
  const sounds = fs.readdirSync(path.join(root,'static/audio'))
  for (const [key,id] of Object.entries(clips)) {
    const clip = sounds.find(s=>s.startsWith(id+'_') && s.endsWith('.mp3'))
    clips[key] = read('static/audio/'+clip)
  }
  for(const name of Object.values(actions)) read(scene+'img/block-'+name+'.svg')
  for(const name of ['jump.svg','puzzle-1.png','puzzle-2.png']) read(scene+'img/'+name)
  const manifest = 'assets/legal/codelab-sources.json'
  const pin = path.join(main,manifest)
  if (fs.existsSync(pin)) assert.deepEqual(sha256, JSON.parse(fs.readFileSync(pin)).sha256)
  asset('levels.txt',data)
  asset('de.json',JSON.stringify(messages,null,2)+'\n')
  for(const [name,width] of Object.entries(files)) await raster(name,symbols['maze-'+name],width)
  for(const name of ['trees','puzzle','success','failure','final']) {
    await raster('result-'+name,symbols['result-'+name],undefined,480)
  }
  await raster('trash',markup[0],76,76)
  await raster('walk',markup[1],122,1120)
  await raster('victory',markup[2],140)
  await raster('lost',markup[3],118)
  await raster('jump',source('img/jump.svg'),134,2670)
  for(const [key,name] of Object.entries(actions)) await raster('block-'+key,source('img/block-'+name+'.svg'),undefined,88)
  for(const n of [1,2]) asset('puzzle-'+n+'.png',read(scene+'img/puzzle-'+n+'.png'))
  for(const [name,bytes] of Object.entries(clips)) write('res/raw/code_'+name+'.mp3',bytes)
  write(manifest, JSON.stringify({web,sha256,generated},null,2)+'\n')
}
run().catch(e=>{ console.error(e); process.exitCode=1 })
