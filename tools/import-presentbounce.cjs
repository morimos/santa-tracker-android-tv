// SPDX-License-Identifier: Apache-2.0
// Google Santa Tracker Present Bounce, Copyright 2015 Google Inc. and 2020 Google LLC.
// Adapted for local import into a native Android TV game.
const fs = require('node:fs')
const path = require('node:path')
const crypto = require('node:crypto')
const assert = require('node:assert/strict')
const sharp = require('sharp')
const sass = require('sass')
const { chromium } = require('playwright')
const root = fs.realpathSync(process.argv[2])
const main = path.resolve(__dirname, '../santa-tracker/src/main')
const scene = 'static/scenes/presentbounce/'
const web = '2b5ecb5a7d11615a5bfcb6decbcccc38d9e98bc5'
const manifest = 'assets/legal/presentbounce-sources.json'
const sha256 = {}, generated = {}, outputs = new Map()
const hash = data => crypto.createHash('sha256').update(data).digest('hex')
function read(name) {
  const data = fs.readFileSync(path.join(root,name))
  sha256[name] = hash(data)
  return data
}
const source = name => read(scene+name).toString()
const asset = (key,data) => outputs.set('assets/presentbounce/'+key,data)

// Extract the declarative subset without evaluating any Web game code.
function levels() {
  const js = source('js/config/levels.js')
  assert.equal(sha256[scene+'js/config/levels.js'],'6ee76a47a9e94b5c952d3324b3513348501496298097316a1105d8914ab45202')
  const rows = js.split(/\/\/ level \d+\s/).slice(1).map(block=>{
    const objects = [...block.matchAll(/style: app.config.Styles.(\w+),\s*(?:objectType:[^,]+,\s*)?relX: ([\d.]+),\s*relY: ([\d.]+)(?:,\s*rotation: ([-\d +]+))?/g)]
    const [gift,pipe,target,...beams] = objects
    assert.match(gift[1],/^present(Ball|Square)$/)
    assert.equal(pipe[1],'dropper')
    assert.equal(target[1],'target')
    assert.equal(objects.length,block.match(/relX:/g).length)
    const xy = m=>[+m[2]*1600,+m[3]*900].map(n=>Number(n.toFixed(3)))
    const count = key=>block.split('style: app.config.Styles.'+key).length-1
    return [gift[1],...xy(gift),...xy(pipe),...xy(target),count('conveyorBelt'),count('spring'),
      ...beams.flatMap(b=>[b[1],...xy(b),b[4].split('+').reduce((n,v)=>n+Number(v),0)])].join(' ')
  })
  assert.equal(rows.length,10)
  return rows.join('\n')+'\n'
}

async function run() {
  const html = source('index.html')
  const templates = source('js/config/styles.js')
  assert.equal(sha256[scene+'index.html'],'a63a671977d575003f29fd4c090ec8e79ed859322d71e49fad75b70f82cfd653')
  assert.equal(sha256[scene+'js/config/styles.js'],'714e17bcd638b125c1e603a9cb761cf3bf81443047b5d76d8f995570e73c4b79')
  asset('levels.txt',levels())
  for (const f of fs.globSync(['js/*.js','js/config/*.js','js/world/*.js','sass/*.scss'],{cwd:path.join(root,scene)}).sort()) source(f)
  for (const f of ['js/scoreboard.js','js/levelup.js','sass/_levelup.scss']) read('static/scenes/_shared/'+f)
  read('static/third_party/lib/klang/config.js')
  const sounds = fs.readdirSync(path.join(root,'static/audio'))
  // The game music, end, level-up, pickup and place clips are shared with other activities.
  for (const [id,label] of Object.entries({8054:'wall4',8055:'wall3',8056:'wall2',8057:'wall1',
    8058:'spring2',8059:'spring1',8082:'button',8083:'belt',8176:'fall',8177:'error',
    8178:'reverse',8180:'bounce',13624:'goal'})) {
    const matches = sounds.filter(s=>s.startsWith(id+'_') && s.endsWith('.ogg'))
    assert.equal(matches.length,1,id)
    outputs.set('res/raw/pb_'+label+'.ogg',read('static/audio/'+matches[0]))
  }
  // Rasterize the original SVG layers separately so Android can move and rotate them.
  async function raster(name,svg,width) {
    const pixels = sharp(Buffer.from(svg),{density:216}).resize(width*2)
    asset(name+'.webp',await pixels.webp({lossless:true}).toBuffer())
  }
  for (const [name,width] of Object.entries({'pipe-part':196,'target-part':200,tray_lg_top:204,tray_lg_bottom:204})) {
    await raster(name,source('img/'+name+'.svg'),width)
  }
  const styles = Object.fromEntries([...templates.matchAll(/^  (\w+): \{([\s\S]*?)^  \}/gm)]
    .map(([,name,body])=>[name,body.match(/<svg[\s\S]*?<\/svg>/g)]))
  for (const name of Object.keys(styles).filter(name=>name.includes('Beam'))) {
    await raster(name,styles[name][0],name.startsWith('angled')?395:320)
  }
  await raster('button',styles.dropper[0],131)
  await raster('pipe',styles.dropper[1],196)
  await raster('target',styles.target[0],200)
  await raster('springTop',styles.spring[0],75)
  await raster('spring',styles.spring[1],75)
  await raster('rotate',styles.spring[2],36)
  const [red,belt,green] = styles.conveyorBelt
  await raster('wheelLeft',red,64)
  await raster('wheelRight',green,64)
  // 48 SVG units per complete dash cycle. Animate the wheels independently.
  for(let i=0;i<12;i++) {
    await raster('track'+i,belt.replaceAll('stroke-dasharray','stroke-dashoffset="'+(-4*i)+'" stroke-dasharray'),390)
  }
  const colors = [...source('sass/_present.scss').matchAll(/present-theme\((\d), (#[A-F\d]+), (#[A-F\d]+)\);/g)]
  assert.equal(colors.length,4)
  for (const [,i,fill,cross] of colors) for (const shape of ['Ball','Square']) {
    const key='present'+shape
    // The exported SVG has literal fills in place of the old Sass class hooks.
    const svg=styles[key][0].replaceAll('#DA4737',fill).replaceAll('#F0B31D',cross)
    await raster(key+i,svg,50)
  }
  // The two animated controls are rendered on Android. Only the static wall is captured here.
  const layout = html.slice(html.indexOf('<div id="module-presentbounce">'),html.indexOf('<div class="presentbounce-scene-viewport'))
  const stylesheets = source('presentbounce-scene.scss').replace(/@import "([^"]+)";/g,
    (_,file)=>['sass/bg','sass/wall-pipes'].includes(file)?source(file.replace('sass/','sass/_')+'.scss'):'')
  const css = sass.compileString(stylesheets,{logger:sass.Logger.silent}).css
  const pin = path.join(main,manifest)
  if (fs.existsSync(pin)) {
    const saved = JSON.parse(fs.readFileSync(pin))
    assert.equal(saved.web,web)
    assert.deepEqual(sha256,saved.sha256)
  }
  const browser = await chromium.launch({executablePath:process.env.CHROMIUM || undefined})
  try {
    const page = await browser.newPage({viewport:{width:1920,height:1080},javaScriptEnabled:false})
    await page.route('**/*',route=>route.abort())
    await page.setContent('<style>'+css+'</style>'+layout+'</div></div>')
    await page.locator('.wall-decoration--top').waitFor()
    asset('wall.webp',await sharp(await page.screenshot()).webp({lossless:true}).toBuffer())
  } finally { await browser.close() }
  for(const [file,data] of outputs) {
    const out=path.join(main,file)
    fs.mkdirSync(path.dirname(out),{recursive:true})
    fs.writeFileSync(out,data)
    generated[file]=hash(data)
  }
  fs.writeFileSync(pin,JSON.stringify({web,sha256,generated},null,2)+'\n')
}
run().catch(e=>{ console.error(e); process.exitCode=1 })
