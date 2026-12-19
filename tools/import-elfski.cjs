// SPDX-License-Identifier: Apache-2.0
// Google Santa Tracker Elf Ski, Copyright 2017 Google Inc. All rights reserved.
// Data conversion only. No engine, scene code, tutorial video or remote fetch at runtime.
const fs = require('node:fs')
const path = require('node:path')
const crypto = require('node:crypto')
const assert = require('node:assert/strict')
const sharp = require('sharp')
const {path: root, revision: web} = require('./web-source.cjs')(process.argv[2])
const main = path.resolve(__dirname, '../santa-tracker/src/main')
const scene = 'static/scenes/elfski/'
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

// Flatten indexed geometry to position/normal/UV triangles, preserving the original coordinates.
function mesh(name,indices,positions,normals,uvs) {
  assert.equal(indices.length % 3,0)
  assert.equal(positions.length,normals.length)
  assert.equal(positions.length * 2,uvs.length * 3)
  const data = Buffer.alloc(indices.length * 32)
  indices.forEach((v,i) => {
    assert(Number.isInteger(v) && v >= 0 && v*3 < positions.length)
    const vertex = [...positions.slice(v*3,v*3+3),...normals.slice(v*3,v*3+3),...uvs.slice(v*2,v*2+2)]
    vertex.forEach((n,j) => {
      assert(Number.isFinite(n))
      data.writeFloatLE(n,i*32+j*4)
    })
  })
  output('assets/ski/' + name + '.bin',data)
}

function elf() {
  const gltf = JSON.parse(read(scene + 'models/elf-ski.gltf'))
  const buffer = read(scene + 'models/elf-ski.bin')
  assert.equal(gltf.buffers[0].uri,'elf-ski.bin')
  assert.equal(gltf.buffers[0].byteLength,buffer.length)
  assert.equal(gltf.images[0].uri,'elf-tidy.png')
  assert.equal(gltf.meshes.length,1)
  assert.equal(gltf.meshes[0].primitives.length,1)
  const primitive = gltf.meshes[0].primitives[0]
  function accessor(id,dimensions) {
    const a = gltf.accessors[id], view = gltf.bufferViews[a.bufferView]
    const size = dimensions === 1 ? 2 : 4
    assert.equal(a.componentType,dimensions === 1 ? 5123 : 5126)
    assert.equal(view.buffer,0)
    assert.equal(view.byteLength,a.count*dimensions*size)
    return Array.from({length:a.count*dimensions},(_,i) => {
      const offset = (a.byteOffset || 0) + view.byteOffset + i * size
      return size === 2 ? buffer.readUInt16LE(offset) : buffer.readFloatLE(offset)
    })
  }
  const {POSITION,NORMAL,TEXCOORD_0} = primitive.attributes
  mesh('elf',accessor(primitive.indices,1),accessor(POSITION,3),accessor(NORMAL,3),accessor(TEXCOORD_0,2))
}

function present() {
  const source = read(scene + 'js/three/present.js').toString()
  function array(key,length) {
    const start = source.indexOf('const ' + key + ' = new THREE.BufferAttribute')
    assert(start >= 0)
    const values = JSON.parse(source.slice(source.indexOf('[',start),source.indexOf(']',start)+1))
    assert.equal(values.length,length)
    return values
  }
  mesh('present',array('indices',36),array('positions',72),array('normals',72),array('uvs',48))
}

async function run() {
  for (const file of fs.readdirSync(path.join(root,scene),{recursive:true}).sort()) {
    if (file !== 'js/noise.js' && /\.(js|html|scss)$/.test(file)) read(scene + file)
  }
  elf()
  present()
  // The scene's noise.js is a symlink. Read its approved repository target explicitly.
  // Public domain, Stefan Gustavson. Optimizations by Peter Eastman, JS by Joseph Gentle.
  const source = read('static/third_party/lib/noise/noise.js').toString()
  const permutation = JSON.parse(source.match(/var p = (\[[\d,\s]+\])/)[1])
  assert.equal(permutation.length,256)
  assert.equal(new Set(permutation).size,256)
  assert(permutation.every(n => Number.isInteger(n) && n >= 0 && n <= 255))
  output('assets/ski/noise.bin',Buffer.from(permutation))
  output('assets/ski/elf.png',read(scene+'models/elf-tidy.png'))
  output('assets/ski/tiles.png',read(scene+'img/tiles.png'))
  for (const [file,width] of Object.entries({loading:560,gameover:560,logo:90})) {
    const svg = read(scene + 'img/' + file + '.svg')
    output('assets/ski/' + file + '.png',await sharp(svg,{density:192}).resize(width).png().toBuffer())
  }
  read('static/third_party/lib/klang/config.js')
  const audio = fs.readdirSync(path.join(root,'static/audio')).sort()
  const clips = {
    5912:'jetpack_hit3',5913:'jetpack_hit2',5914:'jetpack_hit1',12891:'ski_loop',
    13612:'rail_game',13613:'rail_end',13623:'snow_pick1',13624:'pb_goal',13625:'snow_pick2'
  }
  for (const [id,name] of Object.entries(clips)) {
    const matches = audio.filter(f => f.startsWith(id + '_') && f.endsWith('.ogg'))
    assert.equal(matches.length,1)
    const raw = read('static/audio/' + matches[0])
    const file = 'res/raw/' + name + '.ogg'
    if (name.startsWith('ski_')) output(file,raw)
    else assert.equal(digest(raw),digest(fs.readFileSync(path.join(main,file))))
  }
  for (const [key,data] of outputs) {
    const dest = path.join(main,key)
    fs.mkdirSync(path.dirname(dest),{recursive:true})
    fs.writeFileSync(dest,data)
  }
  fs.writeFileSync(path.join(main,'assets/legal/elfski-sources.json'),
    JSON.stringify({web,sha256,generated},null,2) + '\n')
  console.log(Object.keys(sha256).length,'inputs,',outputs.size,'outputs')
}
run().catch(error => { console.error(error); process.exitCode = 1 })
