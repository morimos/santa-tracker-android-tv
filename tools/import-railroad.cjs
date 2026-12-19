// Apache-2.0. Android TV adaptation of Santa Tracker Web railroad, © Google LLC.
// Input is read-only. Uses three@0.158.0, draco3dgltf@1.5.6 three-mesh-bvh@0.6.8 and sharp@0.35.6 on the build host.
const fs = require('node:fs'), path = require('node:path'), crypto = require('node:crypto')
const T = require('three')
const {GLTFLoader} = require('three/examples/jsm/loaders/GLTFLoader.js')
const {OBJLoader} = require('three/examples/jsm/loaders/OBJLoader.js')
const {MeshBVH} = require('three-mesh-bvh')
const {path: web, revision} = require('./web-source.cjs')(process.argv[2])
const scene = 'static/scenes/railroad/'
const main = path.resolve(__dirname, '../santa-tracker/src/main')
const outputDir = path.join(main,'assets/railroad')
const sources = {}
function original(name) {
  const b = fs.readFileSync(path.join(web,name))
  sources[name] = crypto.createHash('sha256').update(b).digest('hex')
  return b
}
async function loadWorkshop() {
  const d = await require('draco3dgltf').createDecoderModule({})
  const loader = new GLTFLoader().setDRACOLoader({
    preload() {},
    decodeDracoFile(buffer, done, attributes) {
      const decoder = new d.Decoder(), mesh = new d.Mesh()
      const geo = new T.BufferGeometry()
      function read(Type, n, fill) {
        const bytes = n*4, ptr = d._malloc(bytes)
        try {
          if (!fill(bytes,ptr)) throw Error('Draco array')
          return new Type(d.HEAPU8.buffer,ptr,n).slice()
        } finally { d._free(ptr) }
      }
      try {
        const status = decoder.DecodeArrayToMesh(new Int8Array(buffer),buffer.byteLength,mesh)
        if (!status.ok()) throw Error(status.error_msg())
        for (const [k,v] of Object.entries(attributes)) {
          if (!['position','normal','uv'].includes(k)) continue
          const a = decoder.GetAttributeByUniqueId(mesh,v), width = a.num_components()
          const array = read(Float32Array,mesh.num_points()*width,
            (n,p) => decoder.GetAttributeDataArrayForAllPoints(mesh,a,d.DT_FLOAT32,n,p))
          geo.setAttribute(k,new T.BufferAttribute(array,width))
        }
        geo.setIndex(new T.BufferAttribute(read(Uint32Array,mesh.num_faces()*3,
          (n,p) => decoder.GetTrianglesUInt32Array(mesh,n,p)),1))
        done(geo)
      } finally { d.destroy(mesh); d.destroy(decoder) }
    }
  })
  const raw = original(scene+'models/toy-shop.glb')
  return loader.parseAsync(raw.buffer.slice(raw.byteOffset,raw.byteOffset+raw.length),'')
}

const hz = 30, steps = 60*hz
async function convert() {
  const {scene:root, animations, cameras:[camera]} = await loadWorkshop()
  const mixer = new T.AnimationMixer(root), moving = new Set()
  for (const clip of animations) {
    mixer.clipAction(clip).play()
    for (const track of clip.tracks) moving.add(T.PropertyBinding.parseTrackName(track.name).nodeName)
  }
  camera.fov = 50; camera.aspect = 16/9; camera.near = .1; camera.far = 2000
  camera.updateProjectionMatrix()
  mixer.setTime(0)
  root.updateMatrixWorld(true)
  const origin = root.getObjectByName('PresentThrowPosition')
  const elves = [], objects = [], groups = [null]
  root.traverse(o => {
    if (o.userData.sprite) elves.push(o)
    if (!o.isMesh) return
    let pivot = o
    while (pivot && !moving.has(pivot.name)) pivot = pivot.parent
    if (!groups.includes(pivot)) groups.push(pivot)
    const group = groups.indexOf(pivot)
    const world = o.matrixWorld.clone()
    const rel = pivot ? pivot.matrixWorld.clone().invert().multiply(world) : world
    const g = o.geometry
    if (g.boundingSphere === null) g.computeBoundingSphere()
    const sphere = g.boundingSphere.clone().applyMatrix4(rel)
    const obj = {o,group,rel,sphere,visible:new Set()}
    objects.push(obj)
    if (!g.boundsTree) g.boundsTree = new MeshBVH(g)
  })
  elves.sort((a,b) => Number(a.name==='PlayerElf')-Number(b.name==='PlayerElf'))
  if (elves.length!==21 || elves.at(-1).name !== 'PlayerElf') throw Error('sprite count')
  const gift = new OBJLoader().parse(original(scene+'models/gift.obj').toString())
  gift.rotation.y = Math.PI/2; gift.scale.setScalar(.0015)
  gift.updateMatrixWorld(true)
  const slots = groups.length
  console.log('objects',objects.length,'groups',groups.map(o=>o?.name),'elf positions',elves.length)
  // Record world transforms including nested parents. Sample on the original timeline,
  // then interpolate on Android. No frames of the rendered scene are stored.
  const stride = 16*(slots+1)+4*elves.length
  const frames = new Float32Array(stride*(steps+1))
  const pos = new T.Vector3(), eye = new T.Vector3(), dir = new T.Vector3()
  const point = new T.Vector3(), scale = new T.Vector3()
  const ray = new T.Ray(), inv = new T.Matrix4(), local = new T.Ray(), hit = new T.Vector3()
  const frustum = new T.Frustum(), vp = new T.Matrix4(), sphere = new T.Sphere()
  const visibility = new Uint32Array(steps+1)
  const checks = elves.map(()=>[])
  function occluded(to, meshes) {
    const range = eye.distanceTo(to)
    ray.set(eye,dir.subVectors(to,eye).normalize())
    for(const o of meshes) {
      const geo = o.geometry
      sphere.copy(geo.boundingSphere).applyMatrix4(o.matrixWorld)
      if(!ray.intersectsSphere(sphere)) continue
      inv.copy(o.matrixWorld).invert()
      local.copy(ray).applyMatrix4(inv)
      const collision=geo.boundsTree.raycastFirst(local,T.DoubleSide)
      if(collision && hit.copy(collision.point).applyMatrix4(o.matrixWorld).distanceTo(eye)<range-.04) return true
    }
    return false
  }
  for(let f=0;f<=steps;f++) {
    mixer.setTime(f/hz)
    root.updateMatrixWorld(true)
    const base = f*stride, slice = Math.floor(f/8)
    camera.matrixWorldInverse.toArray(frames,base)
    origin.matrixWorld.toArray(frames,base+16)
    for(let i=1;i<slots;i++) groups[i].matrixWorld.toArray(frames,base+16*(i+1))
    vp.multiplyMatrices(camera.projectionMatrix,camera.matrixWorldInverse)
    frustum.setFromProjectionMatrix(vp)
    eye.setFromMatrixPosition(camera.matrixWorld)
    const candidates = []
    for(const obj of objects) {
      sphere.copy(obj.sphere)
      if(obj.group) sphere.applyMatrix4(groups[obj.group].matrixWorld)
      sphere.radius += .3
      if (!frustum.intersectsSphere(sphere)) continue
      candidates.push(obj.o)
      for(let j=slice-1;j<=slice+1;j++) obj.visible.add(j)
    }
    elves.forEach((elf,i) => {
      pos.setFromMatrixPosition(elf.matrixWorld)
      scale.setFromMatrixScale(elf.matrixWorld)
      frames.set([pos.x,pos.y,pos.z,scale.y],base+16*(slots+1)+4*i)
      point.copy(pos).applyMatrix4(vp)
      if(i===20 || Math.abs(point.x)>.985 || Math.abs(point.y)>.98 || point.z>=1 || point.z<0) return
      // Only offer elves that are visible. Test the torso, then check the head if necessary.
      if (occluded(pos,candidates) && occluded(pos.addScaledVector(dir.set(0,1,0),scale.y*.23),candidates)) return
      checks[i].push(f)
      visibility[f] |= 1<<i
    })
  }
  console.log('visible windows',checks.map(a=>[a[0]/hz,a.at(-1)/hz,a.length/hz].map(x=>x.toFixed(1)).join('/')))
  console.log('start mask',visibility[0])
  if(!visibility[0]) throw Error('No target to start train')
  // Adjacent visible objects are drawn in a single indexed draw. Keep all geometry.
  objects.sort((a,b) => a.group-b.group ||
    (a.visible.values().next().value??1e6)-(b.visible.values().next().value??1e6) ||
    a.visible.size-b.visible.size)
  const giftGroup = slots
  gift.children.forEach((o,i) => objects.push({o,group:giftGroup,rel:o.matrixWorld,box:i===4}))
  const vertexCount = objects.reduce((n,x)=>n+x.o.geometry.attributes.position.count,0)
  const vertices = Buffer.alloc(vertexCount*20), indices = []
  let vertex = 0
  for(const item of objects) {
    const {o,rel,group,box} = item
    const g=o.geometry, a=g.attributes, mat=o.material
    const normal = new T.Matrix3().getNormalMatrix(rel)
    const color = group===giftGroup?new T.Color(0xf9d231):mat.color.clone()
    const sky = mat.name==='M_Sky', toon = group===giftGroup || mat.name.startsWith('Toon')
    const reverse = rel.determinant()<0
    const rgb = color.getHex()
    item.first=indices.length
    const n = g.index?.count ?? a.position.count
    for(let i=0;i<n;i++) indices.push(vertex+(g.index?g.index.getX(i):i))
    if(reverse) for(let j=item.first;j<indices.length;j+=3) {
      const t=indices[j]; indices[j]=indices[j+1]; indices[j+1]=t
    }
    item.count=n
    for(let i=0;i<a.position.count;i++) {
      const offset=vertex++*20
      pos.fromBufferAttribute(a.position,i).applyMatrix4(rel)
      dir.fromBufferAttribute(a.normal,i).applyNormalMatrix(normal)
      vertices.writeFloatLE(pos.x,offset); vertices.writeFloatLE(pos.y,offset+4)
      vertices.writeFloatLE(pos.z,offset+8)
      for(let k=0;k<3;k++) vertices.writeInt8(Math.round(dir.getComponent(k)*127),offset+12+k)
      vertices[offset+15]=box?3:sky?2:toon?1:0
      const shade = sky?new T.Color(0x6faadd).lerp(new T.Color(0xe6f3e0),
        Math.min(1,Math.max(0,a.uv.getX(i)/.03))).getHex():rgb
      vertices.writeUInt32BE((shade*256+255)>>>0,offset+16)
    }
  }
  const commands = [], sizes = []
  for(let slice=0;slice<=Math.floor(steps/8);slice++) {
    const batches=[]
    for(const obj of objects) {
      if(obj.group!==giftGroup&&!obj.visible.has(slice)) continue
      const last=batches.at(-1)
      if(last && last[0]===obj.group && last[1]+last[2]===obj.first) last[2]+=obj.count
      else batches.push([obj.group,obj.first,obj.count])
    }
    commands.push(batches.length,...batches.flat())
    sizes.push([batches.length,batches.reduce((n,b)=>n+b[2]/3,0)])
  }
  console.log('vertices',vertexCount,'draws and triangles avg/max', [0,1].map(k=>[
    Math.round(sizes.reduce((a,b)=>a+b[k],0)/sizes.length),Math.max(...sizes.map(s=>s[k]))]))
  const spriteInfo = elves.flatMap(o=>[+(o.userData.sprite.assetUrl.match(/Elf(\d)/)?.[1]||0),o.rotation.y])
  const header = [0x54524149,hz,steps,slots,elves.length,vertexCount,indices.length,commands.length]
  fs.mkdirSync(outputDir,{recursive:true})
  const bytes = array=>Buffer.from(array.buffer)
  const model = Buffer.concat([bytes(new Int32Array(header)),bytes(new Float32Array(spriteInfo)),
    bytes(frames),bytes(visibility),bytes(new Int32Array(commands)),vertices,bytes(new Uint32Array(indices))])
  fs.writeFileSync(path.join(outputDir,'workshop.bin'),model)
  for(const name of fs.readdirSync(path.join(web,scene,'img')).sort()) {
    if(name.endsWith('.png')) fs.writeFileSync(path.join(outputDir,name),original(scene+'img/'+name))
  }
  for(const name of ['pause','gameover']) {
    await require('sharp')(original('static/img/overlay/'+name+'.svg'),{density:144})
      .resize(736).png().toFile(path.join(outputDir,name+'.png'))
  }
  for(const [id,key] of Object.entries({463:'score',471:'ambient',13612:'game',13613:'end',13628:'hurry'})) {
    const name=fs.readdirSync(path.join(web,'static/audio')).find(x=>x.startsWith(id+'_')&&x.endsWith('.ogg'))
    fs.writeFileSync(path.join(main,'res/raw/rail_'+key+'.ogg'),original('static/audio/'+name))
  }
  for(const item of ['index.js','index.scss','js/scene.js','js/level.js','js/game.js','js/present.js',
    'js/systems/present-system.js','../_shared/js/scoreboard.js','../../third_party/lib/klang/config.js'])
    original(path.normalize(scene+item))
  const generated = {}
  const outputs = Object.keys(sources).filter(n=>n.startsWith(scene+'img/') && n.endsWith('.png'))
    .map(n=>'assets/railroad/'+path.basename(n))
  outputs.push('assets/railroad/workshop.bin','assets/railroad/pause.png','assets/railroad/gameover.png')
  for(const key of ['score','ambient','game','end','hurry']) outputs.push('res/raw/rail_'+key+'.ogg')
  for(const key of outputs.sort()) {
    generated[key] = crypto.createHash('sha256').update(fs.readFileSync(path.join(main,key))).digest('hex')
  }
  fs.writeFileSync(path.join(main,'assets/legal/railroad-sources.json'),JSON.stringify({
    web:revision,sha256:sources,
    generated},null,2)+'\n')
}
convert().catch(e=>{console.error(e);process.exitCode=1})
