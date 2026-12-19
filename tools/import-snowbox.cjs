// SPDX-License-Identifier: Apache-2.0
// Google Santa Tracker Snowbox, Copyright 2020 Google LLC.
// Convert the pinned Web resources without executing third-party scene or library code.
const fs = require('node:fs')
const path = require('node:path')
const crypto = require('node:crypto')
const assert = require('node:assert/strict')
const {path: root, revision: web} = require('./web-source.cjs')(process.argv[2])
const main = path.resolve(__dirname, '../santa-tracker/src/main')
const scene = 'static/scenes/snowbox/'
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

// Flatten the original OBJ face, normal and UV indices into an ES 2.0 triangle list.
// Attribute 9 identifies the fixed material (gift ribbons or tree trunk).
function mesh(name, file) {
  const raw = read(scene + 'models/' + file + '.obj').toString()
  const v = [null], vt = [null], vn = [null], list = []
  let group
  for (const line of raw.split('\n')) {
    const [tag, ...args] = line.trim().split(/\s+/)
    if (tag === 'o') group = args[0]
    if (tag === 'v') v.push(args.map(Number))
    if (tag === 'vt') vt.push(args.map(Number))
    if (tag === 'vn') vn.push(args.map(Number))
    if (tag === 'f') {
      assert([3,4].includes(args.length))
      const fixed = (name === 'tree' && group === 'Boole') || (name === 'gift' && group !== 'box')
      for (let i = 2; i < args.length; ++i) {
        for (const ref of [args[0],args[i-1],args[i]]) {
          const [p, t, n] = ref.split('/').map(Number)
          list.push(...v[p], ...vn[n], vt[t][0], 1 - vt[t][1], +fixed)
        }
      }
    }
  }
  assert(list.length && list.length % 27 === 0)
  const data = Buffer.alloc(list.length * 4)
  const mountain = file.startsWith('mountain/')
  const center = [0,1,2].map(axis => {
    const values = v.slice(1).map(p => p[axis])
    if (name === 'mount' && axis === 1) return Math.max(...values)
    if (mountain || (name === 'snowman' && axis === 0)) return 0
    return (Math.min(...values) + Math.max(...values)) / 2
  })
  list.forEach((value,i) => {
    const axis = i % 9
    assert(Number.isFinite(value))
    data.writeFloatLE(axis < 3 ? (value - center[axis]) / (mountain ? 20 : 198.8005) : value, i * 4)
  })
  output('assets/snowbox/' + name + '.bin', data)
}

const shapes = {cube:'1_cube', tree:'pine-tree', gift:'gift', snowman:'snowman',
  arch:'arch', sphere:'4_sphere', pyramid:'pyramid', prism:'prism'}
for (const file of fs.readdirSync(path.join(root, scene), {recursive:true}).sort()) {
  if (/\.(js|html|scss)$/.test(file)) read(scene + file)
}
for (const [name, file] of Object.entries(shapes)) {
  mesh(name, file)
  output('assets/snowbox/' + name + '.png', read(scene + 'img/' + name + '.png'))
}
for (const key of ['mount','board','tree','rock_01','rock_02']) {
  mesh(key === 'tree' ? 'pine' : key, 'mountain/' + key)
}
for (const file of ['models/mountain/mount','models/mountain/board','models/snowman',
  ...['xneg','xpos','yneg','ypos','zneg','zpos'].map(f => 'img/skybox_v09/' + f)]) {
  output('assets/snowbox/' + path.basename(file) + '.jpg', read(scene + file + '.jpg'))
}
read('static/third_party/lib/klang/config.js')
const audio = fs.readdirSync(path.join(root,'static/audio'))
const clips = {music:14779, zoom_in:14629, zoom_out:14630, hover:14640, colors:14642, size:14643,
  cancel:14647, select:14649, impact:14704, save:14783, saved:14782}
for (const [name, id] of Object.entries(clips)) {
  const matches = audio.filter(f => f.startsWith(id + '_') && f.includes('snowbox') && f.endsWith('.ogg'))
  assert.equal(matches.length, 1)
  output('res/raw/snowbox_' + name + '.ogg', read('static/audio/' + matches[0]))
}
for (const [key, data] of outputs) {
  const dest = path.join(main, key)
  fs.mkdirSync(path.dirname(dest), {recursive:true})
  fs.writeFileSync(dest, data)
}
fs.writeFileSync(path.join(main,'assets/legal/snowbox-sources.json'),
  JSON.stringify({web, sha256, generated}, null, 2) + '\n')
console.log(Object.keys(sha256).length, 'inputs,', outputs.size, 'outputs')
