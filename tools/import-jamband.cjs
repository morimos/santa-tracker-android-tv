// SPDX-License-Identifier: Apache-2.0
// Google Santa Tracker Jam Band, Copyright 2015 Google Inc. All rights reserved.
// Copyright 2020 Google LLC. Native TV importer © 2026 Christmas Village TV contributors.
const fs = require('node:fs')
const path = require('node:path')
const crypto = require('node:crypto')
const assert = require('node:assert/strict')
const sharp = require('sharp')
const sass = require('sass')
const { chromium } = require('playwright')
const {path: root, revision: web} = require('./web-source.cjs')(process.argv[2])
const main = path.resolve(__dirname, '../santa-tracker/src/main')
const scene = 'static/scenes/jamband/'
const sha256 = {}, generated = {}, outputs = new Map()
const digest = data => crypto.createHash('sha256').update(data).digest('hex')
function read(name) {
  const data = fs.readFileSync(path.join(root, name))
  sha256[name] = digest(data)
  return data
}
function output(name, data) {
  generated[name] = digest(data)
  outputs.set(name,data)
}
const source = name => read(scene+name).toString()
const players = ['bass','drums','bell','boombox','guitar','rap','sax','synth','tamb','xylo']

// Use just the original part order and CSS keyframes. Do not execute game scripts.
// Store local matrix tracks per body part so nested instruments can rotate with
// their parent, and parts with different periods can loop independently.
async function poses(html) {
  const browser = await chromium.launch({executablePath:process.env.CHROMIUM || undefined})
  try {
    const page = await browser.newPage({javaScriptEnabled:false,offline:true})
    const parts = html.split('<div id="drawer-scrollable" class="Drawer-instruments">')[1]
      .split('<div class="Drawer-arrow-wrapper')[0].trim()
    assert.equal(parts.replace(/<div class="[\w -]+">|<\/div>|\s/g,''),'')
    const css = sass.compileString("$name: 'module-jamband';\n"+source('sass/_instruments.scss'),
      {logger:sass.Logger.silent}).css
    await page.setContent('<!doctype html><meta http-equiv="Content-Security-Policy" content="default-src \'none\';style-src \'unsafe-inline\'">' +
      '<style>body{font-size:1px}' + css + '</style><div id="module-jamband"><div class="Stage">'+parts+'</div></div>')
    return await page.evaluate(names => {
      const result = []
      for (const name of names) {
        const node = document.querySelector('.Instrument-'+name)
        node.classList.remove('Instrument--small')
        const layers = [...node.querySelectorAll('div')].filter(e => getComputedStyle(e).backgroundImage !== 'none')
        const style = getComputedStyle(node)
        const tree = layers.map(e => ({
          name:e.className.split(' ').pop().toLowerCase(),
          parent:layers.indexOf(e.parentElement), tracks:[]
        }))
        for (const state of ['waiting','playing playing-0','playing playing-1']) {
          node.classList.remove('waiting','playing','playing-0','playing-1')
          // Force a fresh animation timeline for the next pattern.
          node.getAnimations({subtree:true})
          node.classList.add(...state.split(' '))
          for (const [i,e] of layers.entries()) {
            const anim = e.getAnimations()[0]
            const samples = []
            tree[i].tracks.push(samples)
            if (!anim) continue
            anim.pause()
            const st = getComputedStyle(e)
            const [x,y] = st.transformOrigin.split(' ').map(parseFloat)
            const frames = Math.round(anim.effect.getTiming().duration * .03)
            for (let frame=0;frame<frames;frame++) {
              anim.currentTime = 12000 + frame * 1000/30
              const matrix = st.transform === 'none' ? new DOMMatrix() : new DOMMatrix(st.transform)
              const m = new DOMMatrix().translate(x,y).multiply(matrix).translate(-x,-y)
              samples.push(m.a,m.c,m.e,m.b,m.d,m.f)
            }
          }
        }
        result.push({width:parseFloat(style.width),left:parseFloat(style.marginLeft),tree})
      }
      return result
    },players)
  } finally { await browser.close() }
}

async function run() {
  for (const file of fs.readdirSync(path.join(root,scene),{recursive:true}).sort()) {
    if (/\.(js|html|scss)$/.test(file)) read(scene+file)
  }
  const html = source('index.html')
  const spots = [...html.matchAll(/data-pattern="(\d)" data-volume="([.\d]+)"/g)]
  assert.deepEqual(spots.map(m => [+m[1],+m[2]]),[[0,.6],[1,.8],[0,1],[1,.8],[0,.6],[1,1]])
  assert.match(source('js/audio.js'),/this\._bpm = 120;/)
  assert.deepEqual([...source('js/instruments.js').matchAll(/new app\.Instrument\(\d, '(\w+)'/g)]
    .map(m => m[1].toLowerCase()),players)
  const cast = await poses(html)
  const images = ['background-mountains','background-trees','stage','stage-arrow','crowd1','crowd2','icons/random']
  for (const file of fs.readdirSync(path.join(root,scene,'img/lights')).sort()) {
    if (file.endsWith('.svg')) images.push('lights/'+file.slice(0,-4))
  }
  // The atlas is a stream of lossless WebP records, followed by little-endian
  // float tracks. The small text index also records hierarchy and frame counts.
  const chunks = [], index = []
  let offset = 0
  async function image(name) {
    const high = name.startsWith('instruments/') || name === 'icons/random'
    const svg = read(scene+'img/'+name+'.svg')
    const bitmap = await sharp(svg,{density:high?96:72}).webp({lossless:true}).toBuffer()
    chunks.push(bitmap)
    index.push(['i',name.split('/').pop(),offset,bitmap.length])
    offset += bitmap.length
  }
  for (const name of images) await image(name)
  for (const [id,player] of cast.entries()) {
    assert(player.tree.length >= 4 && player.tree.length <= 8)
    index.push(['p',players[id],player.width,player.left])
    for (const layer of player.tree) {
      await image('instruments/'+layer.name)
      index.push(['a',layer.name,layer.parent,offset,...layer.tracks.map(t=>t.length/6)])
      const values = layer.tracks.flat()
      const data = Buffer.alloc(values.length*4)
      values.forEach((value,i) => {
        assert(Number.isFinite(value))
        data.writeFloatLE(value,i*4)
      })
      chunks.push(data)
      offset += data.length
    }
  }
  output('assets/jam/art.bin',Buffer.concat(chunks))
  output('assets/jam/catalog.tsv',Buffer.from(index.map(row=>row.join('\t')+'\n').join('')))

  const config = read('static/third_party/lib/klang/config.js').toString()
  const sounds = fs.readdirSync(path.join(root,'static/audio')).sort()
  function copy(pattern,name) {
    const files = sounds.filter(f=>pattern.test(f))
    assert.equal(files.length,1,pattern.toString())
    output('res/raw/jam_'+name+'.ogg',read('static/audio/'+files[0]))
  }
  for (const name of players) {
    for (const pattern of [1,2]) {
      const label = name+'_L'+pattern
      const seconds = name === 'drums' || name === 'bell' || label === 'boombox_L1' ? 8 : 16
      assert.match(config,new RegExp('"editorName":"'+label+'"[^}]*"loop_end":'+seconds+'\\b','i'))
      copy(new RegExp('^54\\d\\d_\\w+_'+label+'\\.ogg$','i'),name+pattern)
    }
    copy(new RegExp('_sfx_jamband_preview_'+name+'\\.ogg$'),name+'_preview')
  }
  copy(/_sfx_jamband_crowd_loop\.ogg$/,'crowd')
  for (const [name,data] of outputs) {
    const dest = path.join(main,name)
    fs.mkdirSync(path.dirname(dest),{recursive:true})
    fs.writeFileSync(dest,data)
  }
  fs.writeFileSync(path.join(main,'assets/legal/jamband-sources.json'),
    JSON.stringify({web,sha256,generated},null,2)+'\n')
  console.log(Object.keys(sha256).length,'inputs,',outputs.size,'outputs,',
    index.filter(i=>i[0]==='i').length,'images,',offset,'art bytes')
}
run().catch(error=>{console.error(error);process.exitCode=1})
