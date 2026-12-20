// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
// Google Santa Tracker Web, Copyright 2026 Google LLC. Images under CC BY 4.0.
const assert = require('node:assert/strict')
const crypto = require('node:crypto')
const fs = require('node:fs')
const path = require('node:path')
const sharp = require('sharp')
const check = process.argv.includes('--check')
const {path: root, revision: web} = require('./web-source.cjs')(process.argv.slice(2).find(arg => arg !== '--check'))
const repo = path.resolve(__dirname, '..')
const main = path.join(repo, 'tracker/src/main')
const images = 'static/img/postcards/'
const scene = 'static/scenes/modvil/elements/'
const folder = 'assets/tracker/postcards/'
const sha256 = {}, generated = {}, files = new Map()
const digest = data => crypto.createHash('sha256').update(data).digest('hex')

function read(name) {
  const data = fs.readFileSync(path.join(root, name))
  sha256[name] = digest(data)
  return data
}

function output(name, data) {
  const file = folder + name
  assert(!files.has(file), 'Duplicate postcard output ' + name)
  generated[file] = digest(data)
  files.set(file, data)
}

// Read the pinned registry as data only. The Web application is never executed.
function registry() {
  const source = read(scene + 'postcards-data.js').toString('utf8')
  const ids = new Set()
  for (const block of source.split('\n  },')) {
    const id = block.match(/^    id: '([a-z0-9_-]+)',/m)?.[1]
    if (!id) continue
    assert(!ids.has(id), 'Duplicate registry entry ' + id)
    assert(block.includes('frontSmallUrl: _static`img/postcards/' + id + '_1200.webp`'), id)
    assert(block.includes('getMessage: () => _msg`postcard_note_' + id + '`'), id)
    ids.add(id)
  }
  assert.equal(ids.size, 301, 'Review the Google postcard registry before updating the importer')
  return ids
}

async function convert() {
  const license = path.join(repo, 'santa-tracker/src/main/assets/legal/Google-Santa-Tracker-Web.txt')
  assert(read('LICENSE').equals(fs.readFileSync(license)), 'Review the Web license before importing')
  const ids = registry()
  for (const name of ['modvil-tracker.js', 'modvil-tracker-mailbox.js', 'modvil-tracker-mailbox.scss',
    'modvil-tracker-postcard.js', 'modvil-tracker-postcard.scss']) read(scene + name)

  const source = 'tools/route/postcards.tsv'
  const index = fs.readFileSync(path.join(repo, source))
  const rows = index.toString('utf8').trimEnd().split('\n')
  assert.equal(rows.shift(), 'id\tcity\tregion\tpostcard')
  assert(rows.length > 0)
  const itinerary = fs.readFileSync(path.join(repo, 'tools/route/stops.tsv'), 'utf8').trimEnd().split('\n')
  const order = new Map(itinerary.slice(1).map((row, i) => {
    const [, id, city, , region] = row.split('\t')
    return [[id, city, region].join('\t'), i]
  }))
  let previous = -1
  output('index.tsv', index)
  for (const row of rows) {
    const parts = row.split('\t')
    assert.equal(parts.length, 4)
    const stop = order.get(parts.slice(0, 3).join('\t'))
    assert(stop > previous, 'Expected a unique route stop in travel order: ' + row)
    previous = stop
    const id = parts[3]
    assert(ids.delete(id), 'Unknown or duplicate postcard ID: ' + id)
    const bytes = read(images + id + '_1200.webp')
    const {format, width, height} = await sharp(bytes).metadata()
    assert(format === 'webp' && width === 1200 && [896, 900].includes(height), id)
    output(id + '.webp', bytes)
  }
  for (const name of ['mailbox.png', 'postcard_postmark.png']) output(name, read(images + name))

  // The stamp is a perforated paper frame. Its Web overlay is a separate image.
  for (const name of ['postcard_stamp', 'sticker_cookie', 'sticker_santa', 'sticker_reindeer',
    'sticker_sleigh', 'sticker_presents']) {
    const svg = read(images + name + '.svg')
    assert(!/<(?:image|script|text)\b|\bhref\s*=/i.test(svg.toString()), name)
    const bytes = await sharp(svg, {density: 144}).png().toBuffer()
    const alpha = (await sharp(bytes).stats()).channels[3]
    assert(alpha && alpha.min === 0 && alpha.max === 255, name)
    output(name + '.png', bytes)
  }

  const manifest = {
    source: 'https://github.com/google/santa-tracker-web', web,
    credit: 'Google Santa Tracker Web, Copyright 2026 Google LLC',
    artworkLicense: 'CC-BY-4.0',
    artworkLicenseUrl: 'https://creativecommons.org/licenses/by/4.0/',
    codeLicense: 'Apache-2.0',
    index: {
      source, sourceSHA256: digest(index), postcards: rows.length,
      credit: 'Christmas Village TV contributors, 2026. GeoNames IDs and place data under CC BY 4.0.',
      geonames: 'https://www.geonames.org/',
    },
    changes: [
      'Matched Google postcard IDs to the community itinerary. Copied the reviewed index unchanged.',
      'Copied the selected 1200-pixel WebP illustrations under their postcard IDs, plus the mailbox and postmark PNGs.',
      'Rasterized the unbranded stamp frame and five sticker SVGs to transparent PNGs at twice their original dimensions.',
      'Used the registry, mailbox and postcard components as references for the native offline TV interface.',
    ],
    renderer: {sharp: sharp.versions.sharp, vips: sharp.versions.vips, rsvg: sharp.versions.rsvg},
    sha256, generated,
  }
  files.set('assets/legal/tracker-postcards.json', Buffer.from(JSON.stringify(manifest, null, 2) + '\n'))
  if (!check) fs.mkdirSync(path.join(main, folder), {recursive: true})
  for (const [file, bytes] of files) {
    const target = path.join(main, file)
    if (check) assert(fs.readFileSync(target).equals(bytes), 'Unexpected bytes in ' + file)
    else fs.writeFileSync(target, bytes)
  }
  console.log(check ? 'Verified' : 'Wrote', rows.length, 'postcards, index, shared artwork and manifest.')
}

convert().catch(e => { console.error(e); process.exitCode = 1 })
