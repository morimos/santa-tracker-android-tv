// SPDX-License-Identifier: Apache-2.0
// Santa's Canvas, Copyright 2017 Google Inc. All rights reserved.
// Rasterize the pinned artwork for Android without evaluating any upstream code.
const fs = require('node:fs')
const path = require('node:path')
const crypto = require('node:crypto')
const assert = require('node:assert/strict')
const sharp = require('sharp')
const {path: root, revision: web} = require('./web-source.cjs')(process.argv[2])
const main = path.resolve(__dirname, '../santa-tracker/src/main')
const scene = 'static/scenes/santascanvas/'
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
const html = read(scene + 'index.html').toString().replace(/<!--[\s\S]*?-->/g, '')
const js = read(scene + 'js/constants.js').toString()
const matrix = {}
for (const [, id, spec] of js.matchAll(/'(#[a-f0-9]{6})':\s*\{([^}]+)\}/g)) {
  matrix[id] = Object.fromEntries([...spec.matchAll(/'(\w+)':\s*'(#[a-f0-9]{6})'/g)].map(m => m.slice(1)))
}
const colors = [...new Set([...html.matchAll(/data-colorpicker-color="(#[a-f0-9]{6})"/g)].map(m => m[1]))]
const tools = [...html.matchAll(/data-tool="([^"]+)"/g)].map(m => m[1]).filter(x => !['snowglobe', 'eraser-mobile'].includes(x))
assert.equal(new Set(tools).size, 258)
assert.equal(colors.length, 20)
const rows = [['colors', ...colors], ['tools', ...tools]]
const images = new Map()

// Each frame can be decoded separately from the packed bytes. Keep original
// logical dimensions even when resizing artwork for the TV memory budget.
function frame(id, data, size, w, h) {
  assert(!images.has(id), id)
  images.set(id, {data, size, w, h})
}
function image(id, file, size = 144, w, h) {
  frame(id, read(scene + 'img/' + file), size, w, h)
}
function template(id, name, size, multicolor = false, tint = '#ffffff') {
  const script = read(scene + 'js/tools/images/image-' + name + '.js').toString()
  const source = script.match(/var data = '(.*)';/)[1]
  const width = Number(script.match(/this\.width = ([\d.]+)/)?.[1])
  const height = Number(script.match(/this\.height = ([\d.]+)/)?.[1])
  for (const [index, color] of (multicolor ? colors : [tint]).entries()) {
    const svg = source.replace(/' \+ (color|(?:complementColors|colors)\.\w+) \+ '/g, (_, key) => {
      if (key === 'color') return color
      const palette = key.startsWith('complement') ? matrix[color].complement : color
      const shade = matrix[palette][key.split('.')[1]]
      assert(shade, key)
      return shade
    })
    assert(!svg.includes("' + "))
    frame(multicolor ? id + ':' + index : id, Buffer.from(svg), size, width, height)
  }
}

async function generate() {
  const scenePath = path.join(root, scene)
  for (const dir of ['js', 'js/tools']) {
    for (const f of fs.readdirSync(path.join(scenePath, dir)).sort()) {
      if (f.endsWith('.js')) read(scene + dir + '/' + f)
    }
  }
  for (const [, id, src, width, height] of html.matchAll(/<img id="([^"]+)" src="img\/([^"]+)"[^>]*?width="([\d.]+)" height="([\d.]+)"/g)) {
    if (!/^(sticker-|scene-|roller-|texture-|sprinkle\d)/.test(id)) continue
    const limit = id.startsWith('scene-') ? 1600 : Math.max(128, Math.min(544, Math.round(Math.max(+width, +height) * 1.3)))
    image(id, src, limit, +width, +height)
  }
  for (const id of tools) {
    const type = id.split('-')[0], suffix = id.substring(type.length + 1)
    switch (type) {
      case 'stamp': template(id, 'item-' + suffix, 204, true); break
      case 'shape': template(id, id, 268); break
      case 'roller': image('icon-' + id, 'tools/roller/tool_roller_' + suffix + '.svg'); break
      case 'scene': image('icon-' + id, 'tools/scenes/tool_scene_' + suffix + '.png', 230); break
      case 'spray': image('icon-' + id, 'tools/spray/' + (suffix === 'color' ? 'tool_spray_color.svg' : suffix + '/tool.svg')); break
      case 'sticker': assert(images.has(id), id); break
      case 'eraser': break
      default: image('icon-' + id, 'tools/' + id + '/tool.svg')
    }
  }
  for (const name of ['drawing', 'stamp', 'explosion', 'roller', 'shapes', 'sticker', 'scene', 'eraser']) {
    image('tab-' + name, 'tools/tool_' + name + '.svg')
  }
  for (const name of ['undo', 'redo', 'snow', 'save', 'trash', 'rotate_clock', 'check']) {
    image(name, 'icons/' + name + '.svg', 90)
  }
  for (const type of ['pencil', 'paintbrush', 'crayon', 'spray']) template('texture-' + type, 'texture-' + type, 156)
  const particles = []
  for (const [, name, body] of js.matchAll(/(\w+)_SPRAY_CONFIG: (\{[\s\S]+?\n  \}),/g)) {
    const type = name.toLowerCase()
    const tool = 'spray-' + type + (['sprinkle','ornament','snowflake'].includes(type) ? 's' : '')
    assert(tools.includes(tool))
    const config = JSON.parse(body.replace(/\/\/[^\n]*/g, '').replace(/'/g, '"')
      .replace(/(\w+)\s*:/g, '"$1":').replace(/,\s*([}\]])/g, '$1'))
    for (const entry of config.images) {
      let id = entry.elemId
      if (entry.name) {
        const key = entry.name.substring(6)
        const stamp = 'stamp-' + key + ':' + colors.indexOf(entry.color)
        id = images.has(stamp) ? stamp : key + entry.color
        if (!images.has(id)) template(id, 'item-' + key, 115, false, entry.color)
      } else if (type !== 'sprinkle') {
        const folder = 'tools/spray/' + tool.substring(6) + '/texture/'
        const tag = [...html.matchAll(/<img [^>]+>/g)].map(m => m[0])
          .find(s => s.includes('id="' + id + '"') && s.includes(folder))
        assert(tag, type + ' ' + id)
        id = tool + ':' + id
        if (!images.has(id)) image(id, tag.match(/src="img\/([^"]+)"/)[1], 132,
          Number(tag.match(/width="([\d.]+)"/)[1]), Number(tag.match(/height="([\d.]+)"/)[1]))
      }
      assert(images.has(id))
      particles.push([tool, id, config.maxOffset || 0, config.density || 1, entry.sizeFactor || 1,
        (config.noRotate || entry.noRotate) ? 0 : 1, 1 + (entry.frequencyFactor || 0)])
    }
  }
  output('assets/canvas/sprays.tsv', Buffer.from(particles.map(row => row.join('\t')).join('\n') + '\n'))

  let length = 0
  const frames = []
  for (const [id, {data, size, w, h}] of images) {
    const {width, height, format} = await sharp(data).metadata()
    const density = format === 'svg' ? Math.min(2400, Math.ceil(72 * size / Math.max(width, height))) : 72
    const bytes = await sharp(data, {density}).resize(size, size, {fit:'inside'})
      .webp(id.startsWith('scene-') ? {quality: 94} : {lossless: true}).toBuffer()
    rows.push([id, length, bytes.length, w || width, h || height])
    length += bytes.length
    frames.push(bytes)
  }
  output('assets/canvas/art.bin', Buffer.concat(frames))
  output('assets/canvas/catalog.tsv', Buffer.from(rows.map(row => row.join('\t')).join('\n') + '\n'))
  read('static/third_party/lib/klang/config.js')
  const audio = fs.readdirSync(path.join(root, 'static/audio'))
  const clips = {
    color:12774, click:12779, stamp:12782, size:12783, roller:12785, release:12786,
    marker:12793, neon:12795, undo:12797, brush:12830, rotate:12831, reset:12839,
    sticker:12844, shape:12855, snow:12860, crayon:12865, spray:12869, bell:12870,
    lights:12871, rope:12872, string:12873, tinsel:12761, livingroom:12801,
    gingerbread:12802, night:12803, winter:12804, air:12805, underwater:12806,
    beach:12807, iceberg:12808, dock:12809, airport:12810
  }
  for (const [name, id] of Object.entries(clips)) {
    const file = audio.find(f => f.startsWith(id + '_') && f.endsWith('.ogg'))
    output('res/raw/canvas_' + name + '.ogg', read('static/audio/' + file))
  }
  outputs.set('assets/legal/santascanvas-sources.json', JSON.stringify({web, sha256, generated}, null, 2) + '\n')
  for (const [name, data] of outputs) {
    const dest = path.join(main, name)
    fs.mkdirSync(path.dirname(dest), {recursive: true})
    fs.writeFileSync(dest, data)
  }
  console.log(images.size, 'frames,', length, 'bytes,', Object.keys(sha256).length, 'sources')
}
generate().catch(error => { console.error(error); process.exitCode = 1 })
