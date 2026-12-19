// SPDX-License-Identifier: Apache-2.0
// Native adaptation of Holiday Traditions. Copyright 2015 Google Inc. All rights reserved.
// Copyright 2020 Google LLC. See assets/legal for image, text and map credits.
// Usage: node tools/import-traditions.cjs WEB ne_50m_admin_0_countries.geojson
const fs = require('node:fs')
const path = require('node:path')
const assert = require('node:assert/strict')
const crypto = require('node:crypto')
const sharp = require('sharp')
const {path: root, revision: web} = require('./web-source.cjs')(process.argv[2])
const main = path.resolve(__dirname, '../santa-tracker/src/main')
const scene = 'static/scenes/traditions/'
const naturalEarth = {
  source: 'https://raw.githubusercontent.com/nvkelso/natural-earth-vector/f1890d9f152c896d250a77557a5751a93d494776/geojson/ne_50m_admin_0_countries.geojson',
  version: '5.1.2',
  sha256: '3e458fc036ad0a66411f2c1e6cac49c5d7bfb81cb1123bc513b22511a2b7fdeb',
  license: 'Public domain. https://www.naturalearthdata.com/about/terms-of-use/'
}
const sha256 = {}, generated = {}, outputs = new Map()
const hash = data => crypto.createHash('sha256').update(data).digest('hex')
function read(key) {
  const data = fs.readFileSync(path.join(root,key))
  sha256[key] = hash(data)
  return data
}
function asset(name,data) {
  const key = 'assets/traditions/' + name
  outputs.set(key,data)
  generated[key] = hash(data)
}

// Keep Google's HTML order for paging and its separate JS order for the two pin strips.
// Parse only the literal geometry table, never execute upstream scripts.
function destinations() {
  const html = read(scene+'index.html').toString()
  const order = Array.from(html.matchAll(/class="traditions-tradition" data-id="([a-z]{2})"/g),m=>m[1])
  const js = read(scene+'js/traditions.js').toString()
  const table = js.split('app.Traditions.COUNTRIES_ = ')[1].split(';')[0]
  const countries = JSON.parse(table.replace(/\/\/[^\n]*/g,'').replaceAll("'",'"'))
  assert.equal(order.length,20)
  assert.equal(new Set(order).size,order.length)
  assert.deepEqual(order.slice().sort(),countries.map(c=>c.country_key).sort())
  const rows = order.map(id=>{
    const index = countries.findIndex(c=>c.country_key===id)
    const {geometry,zoom_limit} = countries[index]
    const {location,viewport:{southwest,northeast}} = geometry
    const values = [index % 10,location.lat,location.lng,southwest.lat,southwest.lng,
      northeast.lat,northeast.lng,zoom_limit || 0]
    assert(values.every(Number.isFinite))
    for (const suffix of ['country_name','tradition']) assert(html.includes('msgid="'+id+'_'+suffix+'"'))
    asset(id+'.png',read(scene+'img/country/'+id+'.png'))
    return [id,...values].join(' ')
  })
  asset('countries.txt',rows.join('\n')+'\n')
}

// Store only the polygon rings and their country codes. Project once at import time
// to Web Mercator with degrees as the unit so a full horizontal wrap is 360.
function land() {
  const bytes = fs.readFileSync(process.argv[3])
  assert.equal(hash(bytes),naturalEarth.sha256,'Unexpected Natural Earth data')
  const features = JSON.parse(bytes).features
  assert.equal(features.length,242)
  const chunks = [Buffer.from('NE50')]
  function count(n) {
    const b = Buffer.alloc(4)
    b.writeUInt32BE(n)
    chunks.push(b)
  }
  count(features.length)
  for (const {geometry,properties} of features) {
    assert(['Polygon','MultiPolygon'].includes(geometry.type))
    const polygons = geometry.type==='Polygon' ? [geometry.coordinates] : geometry.coordinates
    const code = properties.ISO_A2_EH.toLowerCase()
    chunks.push(Buffer.from(code==='gb'?'uk':/^[a-z]{2}$/.test(code)?code:'--','ascii'))
    count(polygons.length)
    for (const polygon of polygons) {
      count(polygon.length)
      for (const ring of polygon) {
        assert.deepEqual(ring[0],ring.at(-1))
        count(ring.length-1)
        const points = Buffer.alloc(8*(ring.length-1))
        for (let i=0;i<ring.length-1;i++) {
          const [lng,lat] = ring[i]
          const angle = Math.max(-85.05112878,Math.min(85.05112878,lat))*Math.PI/180
          points.writeFloatBE(lng,i*8)
          points.writeFloatBE(-Math.asinh(Math.tan(angle))*180/Math.PI,i*8+4)
        }
        chunks.push(points)
      }
    }
  }
  asset('land.bin',Buffer.concat(chunks))
}

async function run() {
  land()
  destinations()
  for (const key of ['index.js','traditions-scene.scss']) read(scene+key)
  for (const key of ['src/deps/mapstyles.json','scenes/_shared/sass/_button.scss',
    'third_party/lib/klang/config.js']) read('static/'+key)
  for (const size of ['small','large']) {
    asset('pins_'+size+'.png',read(scene+'img/pins_'+size+'_2x.png'))
  }
  for (const [name,file] of Object.entries({
    icon:scene+'img/traditions_icon.svg',
    globe:'static/scenes/_shared/img/button/globe.svg',
    previous:'static/scenes/_shared/img/button/arrow-key-left-dark.svg',
    next:'static/scenes/_shared/img/button/arrow-key-right-dark.svg'
  })) asset(name+'.png',await sharp(read(file)).resize(name==='icon'?180:128).png().toBuffer())
  for (const [id,resource] of [[13622,'maker_music.ogg'],[842,'village_tap.mp3']]) {
    const [file] = fs.readdirSync(path.join(root,'static/audio'))
      .filter(f=>f.startsWith(id+'_') && f.endsWith(path.extname(resource)))
    assert.equal(hash(read('static/audio/'+file)),hash(fs.readFileSync(path.join(main,'res/raw/'+resource))))
  }
  fs.mkdirSync(path.join(main,'assets/traditions'),{recursive:true})
  for (const [key,data] of outputs) fs.writeFileSync(path.join(main,key),data)
  fs.writeFileSync(path.join(main,'assets/legal/traditions-sources.json'),
    JSON.stringify({web,naturalEarth,sha256,generated},null,2)+'\n')
}
run().catch(error=>{console.error(error);process.exitCode=1})
