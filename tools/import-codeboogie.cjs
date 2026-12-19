// SPDX-License-Identifier: Apache-2.0
// Google Santa Tracker Code Boogie. Copyright 2015 Google Inc. All rights reserved.
// Copyright 2020 Google LLC. Offline conversion of scene data for native Android TV.
const fs = require('node:fs')
const path = require('node:path')
const crypto = require('node:crypto')
const assert = require('node:assert/strict')
const sharp = require('sharp')
const {path: root, revision: web} = require('./web-source.cjs')(process.argv[2])
const main = path.resolve(__dirname, '../santa-tracker/src/main')
const scene = 'static/scenes/codeboogie/'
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
const source = name => read(scene+name).toString()
const steps = ['LEFT_ARM','RIGHT_ARM','LEFT_FOOT','RIGHT_FOOT','JUMP','SPLIT','SHAKE']
const files = ['point-left','point-right','step-left','step-right','jump','splits','hip-shake']
const codes = 'ABCDEFG'
const sprites = Object.fromEntries([...source('js/step.js').matchAll(/(\w+): '(\w+)'/g)].map(m=>[m[1],m[2]]))

function classes() {
  // Extract literal data only. Do not execute scene scripts or Blockly.
  const text = source('js/levels.js')
  const levels = text.split('const danceClasses = [')[1].split('new app.DanceLevel({').slice(1)
  assert.equal(levels.length,9)
  const rows = levels.map((level,i) => {
    const bpm = +level.match(/bpm: (\d+)/)[1]
    const stage = +level.match(/stage: 'stage(\d)'/)[1]
    assert.equal(stage,1+Math.floor(i/3))
    assert.equal(stage-1,+level.match(/track: (\d)/)[1])
    assert.equal(bpm,110+stage*10)
    const ideal = +level.match(/idealBlockCount: (\d+)/)[1]
    const finish = sprites[level.match(/specialMove: app.Step.(\w+)/)[1]]
    const sequence = [...level.match(/steps: \[([^\]]+)\]/)[1].matchAll(/app.Step.(\w+)/g)]
      .map(m => codes[steps.indexOf(m[1])]).join('')
    assert.equal(sequence.length,[2,4,8,8,8,8,8,8,16][i])
    const tools = [...level.matchAll(/miniBlockXml\('(\w+)'\)/g)].map(m=>{
      if (m[1]==='controls_repeat') return 'R'
      const n = steps.findIndex(step=>'dance_'+sprites[step]===m[1])
      assert(n>=0)
      return codes[n]
    }).join('')
    assert([...sequence].every(c=>tools.includes(c)))
    const start = level.includes('startBlocks:') ? 'R2(AB)' : '-'
    if (start!=='-') assert.match(level,/TIMES: '2'[\s\S]+blockXml\('dance_pointLeft'[\s\S]+blockXml\('dance_pointRight'/)
    assert(finish)
    return [stage,bpm,ideal,level.includes('longerIntro: true')?4:2,finish,sequence,tools,start].join('\t')
  })
  assert.match(source('js/dance_level.js'),/FREESTYLE_STEP_LIMIT = 32/)
  assert.match(source('js/blocks.js'),/optionNumberRange\(2, 6\)/)
  output('assets/boogie/levels.tsv',Buffer.from(rows.join('\n')+'\n'))
}

const index = [], images = []
let offset = 0
async function pack(key,image,x=0,y=0) {
  const {data,info} = await image.webp({lossless:true,effort:3}).toBuffer({resolveWithObject:true})
  assert(info.width<=2048 && info.height<=2048)
  index.push([key,offset,data.length,info.width,info.height,x,y].join('\t'))
  images.push(data)
  offset += data.length
}

async function actors() {
  const text = source('js/animation_data.js')
  const meta = JSON.parse(text.slice(text.indexOf('return {')+7,text.lastIndexOf('};\n};')+1))
  assert.match(source('js/animation.js'),/framesPerSprite = 24/)
  const used = [...steps,'WATCH','IDLE','FAIL','HIPHOP','FLOSS','PONY'].map(s=>sprites[s])
  for (const [id,f] of Object.entries(meta)) {
    if (!used.includes(id.split('_')[0])) continue
    for (const color of ['red','green']) {
      if (color==='green' && id.startsWith('fail_')) continue
      const png = read(scene+'img/steps/'+color+'/'+id+'.png')
      const {data,info} = await sharp(png).ensureAlpha().raw().toBuffer({resolveWithObject:true})
      // Repack each 1x24 strip into a GPU-friendly 6x4 sheet without resampling.
      const count = info.width/f.width
      assert([8,12,24].includes(count) && f.height===info.height && info.channels===4)
      const width = f.width*6, height = Math.ceil(count/6)*f.height
      const buffer = Buffer.alloc(width*height*4)
      for (let i=0;i<count;i++) {
        for (let y=0;y<f.height;y++) {
          const start = (i*f.width+y*info.width)*4
          const at = ((i%6)*f.width+(Math.floor(i/6)*f.height+y)*width)*4
          data.copy(buffer,at,start,start+f.width*4)
        }
      }
      await pack(color+'/'+id,sharp(buffer,{raw:{width,height,channels:4}}),f.offsetX-576,f.offsetY-499)
    }
  }
}

async function artwork() {
  const svg = name=>sharp(read(scene+'img/'+name+'.svg'),{density:144})
  for (const name of ['mode-class','mode-freestyle']) await pack(name,svg('choose-mode/'+name).resize(480))
  for (let i=1;i<=3;i++) await pack('stage'+i,svg('stages/stage'+i).resize(1000,900))
  for (let i=1;i<=9;i++) await pack('light'+i,svg('lights/disco_'+i).resize(500,450))
  for (const name of ['ceiling','ceiling-light','ceiling-light--red','ceiling-light--green']) {
    await pack(name,svg('lights/'+name).resize(660))
  }
  for (const [n,name] of files.entries()) {
    await pack('block'+codes[n],svg('block-'+name).resize(108))
    await pack('tile'+codes[n],svg('icons_'+name+'-white').resize(126))
  }
  await pack('blockR',svg('block-repeat').resize(96))
  const html = source('index.html')
  for (const key of ['success','failure']) {
    const element = html.match(new RegExp('<symbol id="result-'+key+'"[^]*?</symbol>'))[0]
    const node = element.replace(' xmlns="http://www.w3.org/2000/svg"','').replace('<symbol','<svg xmlns="http://www.w3.org/2000/svg"').replace('</symbol>','</svg>')
    await pack(key,sharp(Buffer.from(node),{density:144}).resize(360))
  }
}

function audio() {
  read('static/third_party/lib/klang/config.js')
  const names = fs.readdirSync(path.join(root,'static/audio'))
  const clips = {
    8036:'dance1',8037:'idle1',8038:'idle2',8039:'dance2',8040:'idle3',8041:'dance3',
    8065:'count4',8066:'count3',8067:'count2',8068:'count1',8074:'fail',8075:'win'
  }
  for(let i=1;i<=5;i++) {
    clips[8074-i] = 'hit'+i
    clips[8081-i] = 'miss'+i
  }
  for (const [id,key] of Object.entries(clips)) {
    const found = names.filter(f=>f.startsWith(id+'_') && f.endsWith('.ogg'))
    assert.equal(found.length,1)
    output('res/raw/boogie_'+key+'.ogg',read('static/audio/'+found[0]))
  }
}

async function run() {
  for (const file of fs.readdirSync(path.join(root,scene),{recursive:true}).sort()) {
    if (/^(js\/[^/]+\.js|sass\/[^/]+\.scss|codeboogie-scene\.scss)$/.test(file)) read(scene+file)
  }
  classes()
  await artwork()
  await actors()
  output('assets/boogie/index.tsv',Buffer.from(index.join('\n')+'\n'))
  output('assets/boogie/art.bin',Buffer.concat(images))
  audio()
  for (const [key,data] of outputs) {
    const dest = path.join(main,key)
    fs.mkdirSync(path.dirname(dest),{recursive:true})
    fs.writeFileSync(dest,data)
  }
  fs.writeFileSync(path.join(main,'assets/legal/codeboogie-sources.json'),
    JSON.stringify({web,sha256,generated},null,2)+'\n')
  console.log(Object.keys(sha256).length,'inputs,',outputs.size,'outputs,',index.length,'images')
}
run().catch(error=>{console.error(error);process.exitCode=1})
