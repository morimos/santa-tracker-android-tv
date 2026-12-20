// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
// Google Santa Tracker Web, Copyright 2020 Google LLC. Images under CC BY 4.0.
const assert = require('node:assert/strict')
const crypto = require('node:crypto')
const fs = require('node:fs')
const path = require('node:path')
const sharp = require('sharp')
const {path: root, revision: web} = require('./web-source.cjs')(process.argv[2])
const main = path.resolve(__dirname, '../tracker/src/main')
const sha256 = {}, generated = {}, files = new Map()
const digest = data => crypto.createHash('sha256').update(data).digest('hex')

function read(name) {
  const data = fs.readFileSync(path.join(root, name))
  sha256[name] = digest(data)
  return data
}

function output(name, data) {
  const file = 'assets/tracker/map/' + name
  generated[file] = digest(data)
  files.set(file, data)
}

async function rasterize(name) {
  const svg = read('static/img/sleigh/' + name + '.svg')
  // The unmasked south-facing set has a square canvas. Every other direction
  // uses 125.9 x 103, including the five empty background SVGs with no viewBox.
  const box = name === 'effects' ? '0 0 165 165'
    : name.startsWith('sleigh-s-') ? '-293 385 24 24' : '0 0 125.9 103'
  const [, , w, h] = box.split(' ').map(Number)
  const width = 300, height = Math.round(width * h / w)
  const empty = /^sleigh-(n|ne|e|w|nw)-back$/.test(name)
  let image
  if (empty) {
    assert.equal(svg.toString().trim(), '<svg xmlns="http://www.w3.org/2000/svg"/>')
    image = sharp({create: {width, height, channels: 4, background: '#00000000'}})
  } else {
    assert.equal(svg.toString().match(/<svg[^>]*viewBox="([^"]+)"/)?.[1], box, name)
    // Sample at four times the final width. Never trim a layer in isolation.
    image = sharp(svg, {density: Math.round(72 * width * 4 / w)}).resize(width, height, {fit: 'fill'})
  }
  const bytes = await image.webp({lossless: true}).toBuffer()
  const alpha = (await sharp(bytes).stats()).channels[3]
  assert(alpha && alpha.min === 0 && (alpha.max === 0) === empty, name)
  output(name + '.webp', bytes)
}

async function convert() {
  const license = path.resolve(__dirname, '../santa-tracker/src/main/assets/legal/Google-Santa-Tracker-Web.txt')
  assert(read('LICENSE').equals(fs.readFileSync(license)), 'Review the Web license before importing')
  read('static/src/deps/mapstyles.json')
  read('static/scenes/modvil/index.html')
  read('static/scenes/modvil/index.scss')
  const divider = read('static/scenes/modvil/img/divider-tracker.svg')
  const strip = await sharp(divider).png().toBuffer()
  const dimensions = await sharp(strip).metadata()
  assert.deepEqual([dimensions.width, dimensions.height], [1444, 72])
  output('divider-tracker.png', strip)
  for (const name of ['modvil-tracker.js', 'modvil-tracker.scss', 'maputils.js',
    'modvil-tracker-stats.js', 'modvil-tracker-stats.scss', 'modvil-tracker-photos.js']) {
    read('static/scenes/modvil/elements/' + name)
  }
  read('static/src/elements/santa-santa.js')
  read('static/src/elements/santa-santa.scss')
  for (const name of ['marker.png', 'northpole.png', 'default0.png', 'default1.png', 'default2.png', 'default3.png']) {
    output(name, read('static/img/tracker/' + name))
  }
  for (const name of ['chimney0.gif', 'chimney1.gif']) {
    const bytes = read('static/img/sleigh/' + name)
    const {width, height, pages, delay, loop} = await sharp(bytes).metadata()
    assert.deepEqual([width, height, pages, loop], [383, 333, 36, 0])
    assert.deepEqual(delay, Array(36).fill(80))
    output(name, bytes)
  }
  for (const direction of ['n', 'ne', 'e', 'se', 's', 'sw', 'w', 'nw']) {
    for (const layer of ['back', 'santa', 'front']) {
      await rasterize('sleigh-' + direction + '-' + layer)
    }
  }
  await rasterize('effects')
  const manifest = {
    source: 'https://github.com/google/santa-tracker-web',
    web,
    credit: 'Google Santa Tracker Web, Copyright 2020 Google LLC',
    artworkLicense: 'CC-BY-4.0',
    artworkLicenseUrl: 'https://creativecommons.org/licenses/by/4.0/',
    codeLicense: 'Apache-2.0',
    changes: [
      'Copied marker.png, northpole.png, the four default illustrations and both animated chimney GIFs unchanged.',
      'Rasterized the 24 unmasked sleigh layers and effects.svg as transparent lossless WebP.',
      'Preserved the original canvases, including five empty back layers, at 300 pixels wide.',
      'Used the map style, tracker and sleigh code as references for the native offline TV display.',
      'Rasterized the village tracker divider at its original 1444 by 72 size for the embedded map.',
    ],
    renderer: {sharp: sharp.versions.sharp, vips: sharp.versions.vips, rsvg: sharp.versions.rsvg},
    sha256, generated,
  }
  fs.mkdirSync(path.join(main, 'assets/tracker/map'), {recursive: true})
  for (const [file, bytes] of files) fs.writeFileSync(path.join(main, file), bytes)
  fs.writeFileSync(path.join(main, 'assets/legal/tracker-map.json'), JSON.stringify(manifest, null, 2) + '\n')
}

convert().catch(e => { console.error(e); process.exitCode = 1 })
