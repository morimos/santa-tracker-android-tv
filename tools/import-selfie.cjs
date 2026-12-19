// Apache-2.0. Santa Tracker Web, © Google LLC. Offline conversion for Android Canvas.
// node tools/import-selfie.cjs /path/to/santa-tracker-web-main (Node 24, sharp 0.35.6)
const fs = require('node:fs'), path = require('node:path')
const sharp = require('sharp'), crypto = require('node:crypto')
const web = path.resolve(process.argv[2]), scene = 'static/scenes/santaselfie/'
const main = path.resolve(__dirname, '../santa-tracker/src/main')
const sha256 = {}, generated = {}
const hash = b => crypto.createHash('sha256').update(b).digest('hex')
function read(name) {
  const b = fs.readFileSync(path.join(web, name))
  sha256[name] = hash(b)
  return b
}
function write(file, b) {
  const dest = path.join(main, file)
  fs.mkdirSync(path.dirname(dest), {recursive:true})
  fs.writeFileSync(dest,b)
  generated[file] = hash(b)
}
async function convert() {
  const files = fs.globSync(['img/**/*.{svg,png}','js/*.js','sass/*.scss','*.scss','*.html'],
    {cwd:path.join(web,scene)}).sort()
  const tools = read(scene+'js/tools.js').toString()
  read(scene+'js/cloth.js')
  if (sha256[scene+'js/tools.js'] !== '61e5e2aed9b6bf96dec780d25f5a807551ee3ce3f17fd7f0afb19424343ae7fa' ||
      sha256[scene+'js/cloth.js'] !== '808c66271ab927266ee505d6351bba703c2ca6d3f1375043e7b6e3bcd3d21186')
    throw Error('Compare changed tools and cloth before regenerating')
  for (const f of files) {
    if (!f.startsWith('img/')) { read(scene+f); continue }
    if (/^img\/(share|loading|pole|icons\/random)\.svg$|shadows\/|sprays\/(triangle|whitedots|wave)/.test(f)) continue
    const buf = read(scene+f)
    const name = f.slice(4).replace(/\.svg$/,'.png')
    // Keep original PNG sprite sheets, alpha masks and the exact spray falloff.
    const data = f.endsWith('.png') ? buf :
      await sharp(buf, {density:f.startsWith('img/background/') ? 84 : 144}).png().toBuffer()
    write('assets/selfie/'+name,data)
  }
  // Extract the literal SVG fragments of the rainbow bottle, without running downloaded code.
  const svg = tools.split('app.CustomSpray.bottleSvg_ = function(color, soldOut) {')[1].split('};')[0]
    .replace("(soldOut ? ' opacity=\".35\"' : '')","''").replace("' + color + '","a0522d")
    .split("'").filter((_,i)=>i%2).join('')
  write('assets/selfie/tools/spray--custom.png',await sharp(Buffer.from(svg),{density:144}).png().toBuffer())
  read('static/third_party/lib/klang/config.js')
  const audio = fs.readdirSync(path.join(web,'static/audio')).sort()
  for (let id=5706;id<=5735;id++) {
    const file = audio.find(x=>x.startsWith(id+'_') && x.endsWith('.ogg'))
    const key = file.split('sfx_selfie_')[1].replace(/^_/,'')
    write('res/raw/selfie_'+key,read('static/audio/'+file))
  }
  for (const [id,key] of [[13612,'rail_game'],[13660,'maker_shutter']]) {
    const original = read('static/audio/'+audio.find(x=>x.startsWith(id+'_') && x.endsWith('.ogg')))
    if (hash(original) !== hash(fs.readFileSync(path.join(main,'res/raw/'+key+'.ogg')))) throw Error(key)
  }
  fs.writeFileSync(path.join(main,'assets/legal/selfie-sources.json'),JSON.stringify({
    web:'2b5ecb5a7d11615a5bfcb6decbcccc38d9e98bc5',sha256,generated},null,2)+'\n')
  console.log(Object.keys(sha256).length,'sources,',Object.keys(generated).length,'generated files')
}
convert().catch(e=>{console.error(e);process.exitCode=1})
