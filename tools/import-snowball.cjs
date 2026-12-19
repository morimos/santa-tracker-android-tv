// SPDX-License-Identifier: Apache-2.0
// Google Santa Tracker Snowball Storm, Copyright 2020 Google LLC.
// Convert the approved scene to local assets and sample the rig for OpenGL ES.
const fs = require('node:fs')
const path = require('node:path')
const {pathToFileURL} = require('node:url')
const crypto = require('node:crypto')
const assert = require('node:assert/strict')
const sharp = require('sharp')
const {path: root, revision: web} = require('./web-source.cjs')(process.argv[2])
const main = path.resolve(__dirname, '../santa-tracker/src/main')
const scene = 'static/scenes/snowball/'
const manifest = path.join(main,'assets/legal/snowball-sources.json')
const sha256 = {}, generated = {}, outputs = new Map()
const hash = data => crypto.createHash('sha256').update(data).digest('hex')
function read(name) {
  const data = fs.readFileSync(path.join(root,name))
  sha256[name] = hash(data)
  return data
}
const source = name => read(scene+name)
const asset = (key,data) => outputs.set('assets/snowball/'+key,data)

// One shared UV/index buffer, followed by signed 16-bit positions for each pose.
// No Web code or run-time rigging library is shipped to the TV.
async function poses() {
  // Three dispatches a resource progress event even for a self-contained data URI.
  globalThis.ProgressEvent ??= class extends Event {
    constructor(type, data) { super(type); Object.assign(this,data) }
  }
  const {GLTFLoader} = await import(pathToFileURL(require.resolve('three/addons/loaders/GLTFLoader.js')))
  const {AnimationMixer,Vector3,LoopOnce} = await import(pathToFileURL(
    path.join(path.dirname(require.resolve('three')),'three.module.js')))
  const doc = JSON.parse(source('models/elf-animated.gltf'))
  const bin = source('models/elf-animated.bin')
  assert.deepEqual(doc.buffers,[{uri:'elf-animated.bin',byteLength:bin.length}])
  assert.deepEqual(doc.images,[{uri:'elf-tidy.png'}])
  // The scene generates a different outfit per elf from UV coordinates.
  source('models/elf-tidy.png')
  delete doc.materials[0].pbrMetallicRoughness.baseColorTexture
  delete doc.images
  delete doc.textures
  doc.buffers[0].uri = 'data:application/octet-stream;base64,'+bin.toString('base64')
  const gltf = await new GLTFLoader().parseAsync(JSON.stringify(doc),'')
  const mesh = gltf.scene.getObjectByName('Elf')
  assert(mesh.isSkinnedMesh)
  const {index,attributes:{uv}} = mesh.geometry
  const names = ['idle','running','throw','fall_down_1','fall_down_2','fall_down_3',
    'fall_down_1_idle','fall_down_2_idle','fall_down_3_idle']
  const chunks = []
  function short(value) {
    const b = Buffer.alloc(2)
    b.writeUInt16LE(value)
    chunks.push(b)
  }
  short(uv.count)
  short(index.count)
  for (let i=0;i<index.count;i++) short(index.getX(i))
  for (let i=0;i<uv.count;i++) {
    short(Math.round(Math.max(0,uv.getX(i))*65535))
    short(Math.round(uv.getY(i)*65535))
  }
  const point = new Vector3()
  for (const name of names) {
    const clip = gltf.animations.find(c=>c.name === 'elf_rig_'+name)
    assert(clip)
    const mixer = new AnimationMixer(gltf.scene)
    const action = mixer.clipAction(clip)
    action.clampWhenFinished = true
    action.setLoop(LoopOnce,1).play()
    const steps = Math.round(clip.duration*24)
    const stride = name === 'idle' ? 4 : 1
    short(Math.floor(steps/stride)+1)
    short(24/stride)
    for (let frame=0;frame<=steps;frame+=stride) {
      mixer.setTime(Math.min(clip.duration,frame/24))
      gltf.scene.updateMatrixWorld(true)
      const data = Buffer.alloc(uv.count*6)
      for (let v=0;v<uv.count;v++) {
        mesh.getVertexPosition(v,point).applyMatrix4(mesh.matrixWorld)
        data.writeInt16LE(Math.round(point.x*2048),v*6)
        data.writeInt16LE(Math.round(point.y*2048),v*6+2)
        data.writeInt16LE(Math.round(point.z*2048),v*6+4)
      }
      chunks.push(data)
    }
    mixer.stopAllAction()
  }
  return Buffer.concat(chunks)
}

async function run() {
  const html = source('index.html').toString()
  const css = source('index.scss').toString()
  source('index.js')
  for (const file of fs.globSync('js/**/*.js',{cwd:path.join(root,scene)}).sort()) {
    if (!file.includes('/network/') && !file.endsWith('network-system.js') && !file.endsWith('network-level.js'))
      source(file)
  }
  const config = source('js/snowball-game.js').toString()
  const rows = ['QUICK','ARENA'].map(mode=>{
    const block = config.split(mode+': {')[1].split('\n  }')[0]
    return ['maximumPlayers','initialPlayers','treeDensity','unitWidth','unitHeight','dropInterval'].map(k=>{
      const value = block.match(new RegExp('\\n    '+k+': ([\\d. *]+),'))[1]
      const n = value.split('*').map(Number).reduce((a,b)=>a*b)
      assert(Number.isFinite(n))
      return n
    }).join(' ')
  })
  assert.deepEqual(rows,['25 12 0.1 32 32 300','100 25 0.15 64 64 625'])
  asset('modes.txt',rows.join('\n')+'\n')
  assert(html.includes('snowball_mode_quick'))
  for (const name of ['sleigh','parachute-button','parachute','powerup-1','shield-gift','item-frame','snowball','tiles'])
    asset(name+'.png',source('img/'+name+'.png'))
  const cloud = Buffer.from(css.match(/url\(data:image\/svg\+xml;base64,([A-Za-z0-9+/=]+)\)/)[1],'base64')
  for (const [file,svg,width] of [['cloud',cloud,720],['arrival',source('img/elves-parachuting.svg'),640]])
    asset(file+'.webp',await sharp(svg,{density:180}).resize({width}).webp({lossless:true}).toBuffer())
  asset('elf.bin',await poses())
  // Pause and trophy already ship under assets/railroad.
  read('static/src/elements/santa-overlay.scss')
  const lose = read('static/img/overlay/gameover-lose.svg')
  asset('lose.webp',await sharp(lose,{density:144}).resize({width:580}).webp({lossless:true}).toBuffer())
  read('static/third_party/lib/klang/config.js')
  const sounds = fs.readdirSync(path.join(root,'static/audio'))
  // The middle pickup sound (13624) already ships as pb_goal.
  for (const [key,ids] of Object.entries({frozen:[12885,12884,12883],hit:[12888,12887,12886],
    toss:[12889,12890],pick:[13623,13625]})) {
    ids.forEach((id,i)=>{
      const matches = sounds.filter(f=>f.startsWith(id+'_') && f.endsWith('.ogg'))
      assert.equal(matches.length,1)
      outputs.set('res/raw/snow_'+key+(i+1)+'.ogg',read('static/audio/'+matches[0]))
    })
  }
  if (fs.existsSync(manifest)) {
    const saved = JSON.parse(fs.readFileSync(manifest))
    assert.equal(saved.web,web)
    assert.deepEqual(sha256,saved.sha256)
  }
  for (const [file,data] of outputs) {
    const out = path.join(main,file)
    fs.mkdirSync(path.dirname(out),{recursive:true})
    fs.writeFileSync(out,data)
    generated[file] = hash(data)
  }
  fs.writeFileSync(manifest, JSON.stringify({web,sha256,generated},null,2)+'\n')
}
run().catch(e=>{ console.error(e); process.exitCode=1 })
