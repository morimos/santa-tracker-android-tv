// SPDX-License-Identifier: Apache-2.0
// Optional offline importer. Read only the pinned Web checkout, never execute its scripts.
const fs = require('node:fs')
const path = require('node:path')
const crypto = require('node:crypto')
const {path: web, revision} = require('./web-source.cjs')(process.argv[2])
const root = path.join(__dirname, '../santa-tracker/src/main')
const check = process.argv.includes('--check')
const sha256 = {}
const generated = {}
const hash = data => crypto.createHash('sha256').update(data).digest('hex')

function read(name) {
  const data = fs.readFileSync(path.join(web, name))
  sha256[name] = hash(data)
  return data
}

function write(name, data, record = true) {
  if (record) generated[name] = hash(data)
  const target = path.join(root, name)
  if (check) {
    if (!fs.readFileSync(target).equals(data)) throw Error('Mismatch: ' + name)
  } else {
    fs.mkdirSync(path.dirname(target), {recursive: true})
    fs.writeFileSync(target, data)
  }
}

const guide = 'static/scenes/familyguide/'
for (const name of ['index.html', 'js/strings.js', 'js/accordion.js',
  'scss/_hero.scss', 'scss/_accordion.scss', 'scss/_navbar.scss']) read(guide + name)
write('assets/dorf/family-bg.png', read(guide + 'img/family-bg-desktop.png'))
// Eight more illustrations already ship with the village.
for (const name of ['elfmaker', 'santaselfie']) {
  write('assets/dorf/' + name + '_preview.png', read('static/img/scenes/' + name + '_2x.png'))
}
write('assets/legal/family-guide-sources.json',
  Buffer.from(JSON.stringify({web: revision, sha256, generated}, null, 2) + '\n'), false)
