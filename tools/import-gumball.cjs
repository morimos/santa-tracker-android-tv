// SPDX-License-Identifier: Apache-2.0
// Google Santa Tracker Gumball, Copyright 2015 Google Inc. All rights reserved.
// Copyright 2020 Google LLC. Adapted for local import into a native Android TV game.
const fs = require('node:fs')
const path = require('node:path')
const crypto = require('node:crypto')
const assert = require('node:assert/strict')
const sharp = require('sharp')
const sass = require('sass')
const { chromium } = require('playwright')
const root = fs.realpathSync(process.argv[2])
const main = path.resolve(__dirname, '../santa-tracker/src/main')
const scene = 'static/scenes/gumball/'
const web = '2b5ecb5a7d11615a5bfcb6decbcccc38d9e98bc5'
const manifest = 'assets/legal/gumball-sources.json'
const sha256 = {}, generated = {}
const hash = data => crypto.createHash('sha256').update(data).digest('hex')
function read(name) {
  const data = fs.readFileSync(path.join(root,name))
  sha256[name] = hash(data)
  return data
}
const source = name => read(scene+name).toString()
function write(file,data) {
  const out = path.join(main,file)
  fs.mkdirSync(path.dirname(out),{recursive:true})
  fs.writeFileSync(out,data)
  generated[file] = hash(data)
}
const asset = (key,data) => write('assets/gumball/'+key,data)

// Extract the active sequence without running the original JavaScript.
// Boards 9 and 11 are defined in the Web tree but absent from the level list.
function levels() {
  const js = source('js/constants.js')
  assert.equal(sha256[scene+'js/constants.js'],'50f7a36f68a556c67c0c83db23f10992d3a04fc7dcc0ac82b1b56f36fef813ff')
  const rows = []
  const used = new Set()
  for (const [,name,balls] of js.matchAll(/board: '(\w+)',\s*balls: \[([^\]]+)\]/g)) {
    const xs = Array.from(balls.matchAll(/\{x: (-?\d+)\}/g), m=>Number(m[1]))
    assert(xs.length && xs.length<=10)
    used.add(name)
    rows.push([name,...xs].join(' '))
  }
  assert.equal(rows.length,17)
  assert.equal(used.size,10)
  rows.push('')
  for (const [,name,data] of js.matchAll(/(\w+): \{\s*sticks: \[([\s\S]*?)\n +\]/g)) {
    if (!used.delete(name)) continue
    for (const [line] of data.matchAll(/\[-?\d+, -?\d+, \d+, -?\d+, (?:true|false)\]/g)) {
      rows.push([name,...JSON.parse(line)].join(' '))
    }
  }
  assert.equal(used.size,0)
  return rows.join('\n')+'\n'
}

async function run() {
  const html = source('index.html')
  assert.equal(sha256[scene+'index.html'],'0ccfcfeb169edff0966222b93c41fe9c1b76c816d21e0ba08f405d8397d5cabf')
  const data = levels()
  for (const f of fs.globSync('js/*.js',{cwd:path.join(root,scene)}).sort()) source(f)
  for (const name of ['js/scoreboard.js','js/levelup.js','sass/_levelup.scss']) read('static/scenes/_shared/'+name)
  read('static/third_party/lib/klang/config.js')
  const audio = {511:'goal',512:'bounce3',513:'bounce2',514:'bounce1',515:'factory',
    516:'fall',517:'turn3',518:'turn2',519:'turn1',520:'roll',522:'drop',726:'close',843:'open',13627:'level'}
  const clips = {}
  const sounds = fs.readdirSync(path.join(root,'static/audio'))
  for (const [id,label] of Object.entries(audio)) {
    const name = sounds.filter(s=>s.startsWith(id+'_') && s.endsWith('.ogg'))
    assert.equal(name.length,1,id)
    clips[label] = read('static/audio/'+name[0])
  }

  // Render only the fixed factory layers. No game code runs during import.
  const layout = html.slice(html.indexOf('<div id="module-gumball">'),html.indexOf('<script'))
  const styles = source('gumball-scene.scss').replace(/@import "\.\.\/_shared\/sass\/levelup";/,'')
    .replace(/@import "sass\/(\w+)";/g,(_,name)=>source('sass/_'+name+'.scss'))
  const images = {}
  const css = sass.compileString(styles,{logger:sass.Logger.silent}).css
    .replace(/url\(["']?img\/([\w.-]+)["']?\)/g,(_,name)=>{
      const bytes = images[name] = read(scene+'img/'+name)
      const mime = name.endsWith('.png')?'png':'svg+xml'
      return 'url(data:image/'+mime+';base64,'+bytes.toString('base64')+')'
    })
  const pin = path.join(main,manifest)
  if (fs.existsSync(pin)) {
    const saved = JSON.parse(fs.readFileSync(pin))
    assert.equal(saved.web,web)
    assert.deepEqual(sha256,saved.sha256)
  }
  const browser = await chromium.launch({executablePath:process.env.CHROMIUM || undefined})
  try {
    const page = await browser.newPage({viewport:{width:1600,height:900},deviceScaleFactor:1.2,javaScriptEnabled:false})
    await page.route('**/*',route=>route.abort())
    await page.setContent('<style>'+css+
      '#module-gumball :is(.gearBig,.gearSmall,.gameboard,.ceiling-pipe,.bottomPipe-panel){display:none}</style>'+layout)
    await page.locator('.floor').waitFor()
    const png = await page.screenshot()
    asset('factory.webp',await sharp(png).webp({lossless:true}).toBuffer())
  } finally { await browser.close() }
  const layers = {board:1365,cane:100,'cane-shadow':100,sphere:76,panel:680,
    toppipe:254,'toppipe-hand':68,wheelbig:484,wheelsmall:316}
  for (const [name,width] of Object.entries(layers)) {
    const svg = images[name+'.svg']
    assert(svg,name)
    asset(name+'.png',await sharp(svg,{density:192}).resize(width).png().toBuffer())
  }
  asset('levels.txt',data)
  for (const [name,bytes] of Object.entries(clips)) write('res/raw/gum_'+name+'.ogg',bytes)
  write(manifest,JSON.stringify({web,sha256,generated},null,2)+'\n')
}
run().catch(e=>{ console.error(e); process.exitCode=1 })
