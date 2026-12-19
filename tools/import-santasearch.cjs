// SPDX-License-Identifier: Apache-2.0
// Google Santa Tracker Santa Search, Copyright 2015 Google Inc. All rights reserved.
// Copyright 2020 Google LLC. Native Android TV map and sprite conversion.
// Chromium is only an offline SVG rasterizer. No Web scene script is executed.
const fs = require('node:fs')
const path = require('node:path')
const crypto = require('node:crypto')
const assert = require('node:assert/strict')
const sharp = require('sharp')
const { chromium } = require('playwright')
const {path: root, revision: web} = require('./web-source.cjs')(process.argv[2])
const main = path.resolve(__dirname, '../santa-tracker/src/main')
const scene = 'static/scenes/santasearch/'
const width = 5120, height = 2880, tileW = 512, tileH = 480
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
const constants = read(scene + 'js/constants.js').toString()
const maps = Array.from(html.matchAll(/data-map="(\w+)"/g), m => m[1])
const characters = JSON.parse(constants.match(/CHARACTERS: (\[.+?\])/)[1].replace(/'/g, '"'))
const n = Number(constants.match(/SPAWN_COUNT: (\d+)/)[1])
assert.deepEqual(maps, ['museum', 'secretlab', 'mountains', 'beach'])
assert.equal(n, 6)
assert.equal(characters.length, 6)

function pack(name) {
  let offset = 0
  const frames = [], lines = []
  return {
    add(id, bytes, x, y, w, h) {
      lines.push([id, offset, bytes.length, x, y, w, h].join('\t'))
      frames.push(bytes)
      offset += bytes.length
    },
    finish() {
      output('assets/search/' + name + '.bin', Buffer.concat(frames))
      output('assets/search/' + name + '.tsv', Buffer.from(lines.join('\n') + '\n'))
      console.log(name, frames.length, 'frames', offset, 'bytes')
    }
  }
}

async function sprites() {
  const ui = pack('ui')
  async function add(id, file, size) {
    const data = read(scene + 'img/' + file + '.svg')
    const meta = await sharp(data).metadata()
    const density = Math.ceil(72 * size / Math.max(meta.width, meta.height))
    const {data: bytes, info} = await sharp(data, {density}).resize(size, size, {fit:'inside'})
      .webp({lossless:true}).toBuffer({resolveWithObject:true})
    ui.add(id, bytes, 0, 0, info.width, info.height)
  }
  for (const id of maps) await add(id, 'choose-map/' + id, 400)
  for (const item of ['magnifying-glass','characters-left','characters-right','santa']) {
    await add('cover-' + item, 'choose-map/' + item, 360)
  }
  for (const id of characters) {
    await add(id, id, 240)
    await add(id + '-shadow', id + '-shadow', 240)
  }
  for (const [id,size] of Object.entries({'title-background':1180,check:68,gameover:675,loading:320,zoom:145})) {
    await add(id, id, size)
  }
  ui.finish()
}

// Rasterize in one software canvas. Browser compositor screenshots can vary
// with tile boundaries and partial repaints, even with identical SVG input.
async function snapshot(page, clip = {x:0, y:0, width, height}) {
  const png = await page.evaluate(async ({x,y,width,height}) => {
    const svg = new XMLSerializer().serializeToString(document.querySelector('svg'))
    const image = new Image()
    image.src = 'data:image/svg+xml;charset=utf-8,' + encodeURIComponent(svg)
    await image.decode()
    const canvas = document.createElement('canvas')
    canvas.width = width
    canvas.height = height
    const ctx = canvas.getContext('2d', {alpha:false, willReadFrequently:true})
    ctx.fillStyle = 'white'
    ctx.fillRect(0,0,width,height)
    ctx.drawImage(image,-x,-y)
    return canvas.toDataURL('image/png').split(',')[1]
  }, clip)
  return Buffer.from(png, 'base64')
}

// Preserve foreground scenery (including masks and clipping) by extracting
// only pixels that visibly change when one exact SVG group is switched on.
async function map(page, name, expected) {
  const data = read(scene + 'img/maps/' + name + '.svg').toString()
  assert(!/<script|<foreignObject|\son\w+\s*=|<!DOCTYPE/i.test(data))
  const out = pack(name)
  const ids = characters.flatMap(c => Array.from({length:n}, (_, i) =>
    c.replace('-', '').toUpperCase() + '-' + (i+1)))
  const spots = await page.evaluate(({data, ids, width, height, name}) => {
    const svg = new DOMParser().parseFromString(data, 'image/svg+xml').documentElement
    if (svg.localName !== 'svg') throw new Error('Invalid map SVG')
    svg.setAttribute('width', width)
    svg.setAttribute('height', height)
    document.body.replaceChildren(document.importNode(svg, true))
    const spots = []
    for (const id of ids) {
      const group = document.getElementById(id)
      if (!group) continue
      // This layer also contains two distant decorations near (877,220).
      // Keep them on the mountain, outside Santa's target rectangle.
      if (name === 'mountains' && id === 'SANTA-6') {
        const figure = group.children[1]
        for (const child of [...group.children]) if (child !== figure) group.before(child)
      }
      // The first child repeats MRSCLAUS-5 at a completely separate position.
      if (name === 'mountains' && id === 'MRSCLAUS-6') group.firstElementChild.remove()
      // The kiosk wall otherwise completely hides Mrs Claus. Keep her clip and
      // coordinates, but insert her after that wall and before the foreground.
      if (name === 'beach' && id === 'MRSCLAUS-5') {
        const wall = document.querySelector('#layout rect[x="538.17"][height="79.81"]')
        wall.after(group)
      }
      const {left, top, right, bottom} = group.getBoundingClientRect()
      const x = Math.max(0, Math.floor(left)-6), y = Math.max(0, Math.floor(top)-6)
      const w = Math.min(width, Math.ceil(right)+6)-x, h = Math.min(height, Math.ceil(bottom)+6)-y
      spots.push({id, x, y, width:w, height:h})
    }
    for (const {id} of spots) document.getElementById(id).style.display = 'none'
    return spots
  }, {data, ids, width, height, name})
  assert.equal(spots.length, expected)
  const bg = await snapshot(page)
  const rgb = await sharp(bg).removeAlpha().raw().toBuffer()
  assert.equal(rgb.length, width*height*3)
  const raw = {width, height, channels:3}
  const base = () => sharp(rgb, {raw})
  out.add('base', await base().resize(1600,900).webp({quality:95}).toBuffer(), 0,0,width,height)
  // Two pixels of bleed on each side eliminate seams when scaling adjacent tiles.
  for (let row=0; row<height/tileH; ++row) {
    for (let col=0; col<width/tileW; ++col) {
      const x = Math.max(0,col*tileW-2), y = Math.max(0,row*tileH-2)
      const w = Math.min(width,(col+1)*tileW+2)-x, h = Math.min(height,(row+1)*tileH+2)-y
      const bytes = await base().extract({left:x,top:y,width:w,height:h}).webp({quality:95}).toBuffer()
      out.add('tile-' + (row*10+col), bytes, x, y, w, h)
    }
  }
  let previous = null
  for (const {id, x, y, width:w, height:h} of spots) {
    assert(w > 0 && h > 0 && w < 500 && h < 500, [name,id,x,y,w,h].join(' '))
    if (previous) await page.evaluate(prev => { document.getElementById(prev).style.display = 'none' }, previous)
    const clip = {x,y,width:w,height:h}
    const under = await sharp(await snapshot(page,clip)).removeAlpha().raw().toBuffer()
    await page.evaluate(id => { document.getElementById(id).style.display = 'inline' }, id)
    previous = id
    const png = await snapshot(page,clip)
    const pixels = await sharp(png).ensureAlpha().raw().toBuffer()
    let count = 0, left=w, top=h, right=0, bottom=0
    for (let r=0; r<h; ++r) {
      let at = r*w*3, dst = r*w*4
      for (let col=0; col<w; ++col, at+=3, dst+=4) {
        if (Math.max(...[0,1,2].map(c => Math.abs(pixels[dst+c]-under[at+c]))) <= 3) {
          pixels[dst+3] = 0
        } else {
          count++
          left = Math.min(left,col); top = Math.min(top,r)
          right = Math.max(right,col); bottom = Math.max(bottom,r)
        }
      }
    }
    assert(count > 120, name + ' missing ' + id)
    const crop = {left, top, width:right-left+1, height:bottom-top+1}
    const bytes = await sharp(pixels,{raw:{width:w,height:h,channels:4}})
      .extract(crop).webp({lossless:true}).toBuffer()
    out.add(id,bytes,x+left,y+top,crop.width,crop.height)
  }
  out.finish()
}

async function generate() {
  for (const folder of ['js', 'scss']) {
    for (const name of fs.readdirSync(path.join(root, scene, folder)).sort()) {
      if (/\.(js|scss)$/.test(name)) read(scene + folder + '/' + name)
    }
  }
  read(scene + 'santasearch-scene.scss')
  read('static/third_party/lib/klang/config.js')
  const audio = fs.readdirSync(path.join(root, 'static/audio'))
  for (const [id, prefix] of Object.entries({music:8096, penguin:8120, pegman:8121, reindeer:8122,
      santa:8123, gingerbread:8124, mrs:8125, hint:8126})) {
    const file = audio.find(f => f.startsWith(prefix + '_') && f.endsWith('.ogg'))
    output('res/raw/search_' + id + '.ogg', read('static/audio/' + file))
  }
  const browser = await chromium.launch({args:['--disable-gpu']})
  try {
    const page = await browser.newPage({viewport:{width,height}, deviceScaleFactor:1, serviceWorkers:'block'})
    await page.route('**/*', route => route.abort())
    await page.setContent('<!doctype html><meta http-equiv="Content-Security-Policy" ' +
      'content="default-src \'none\'; img-src data:; style-src \'unsafe-inline\'">' +
      '<style>body{margin:0;overflow:hidden}svg{display:block}</style><body></body>')
    for (const [i,name] of maps.entries()) await map(page,name,[33,35,36,36][i])
  } finally { await browser.close() }
  await sprites()
  outputs.set('assets/legal/santasearch-sources.json', JSON.stringify({web, sha256, generated}, null, 2) + '\n')
  for (const [name,data] of outputs) {
    const dest = path.join(main,name)
    fs.mkdirSync(path.dirname(dest), {recursive:true})
    fs.writeFileSync(dest,data)
  }
}
generate().catch(error => { console.error(error); process.exitCode = 1 })
