// Apache-2.0. Google Santa Tracker Web, © 2020 Google LLC. Native Android TV conversion.
// Node 24 and sharp 0.35.6. Read only the local copy. No JS from the source is executed.
const fs=require('node:fs'),path=require('node:path')
const sharp=require('sharp'),crypto=require('node:crypto')
const {path: root, revision} = require('./web-source.cjs')(process.argv[2])
const scene='static/scenes/storybook/'
const main=path.resolve(__dirname,'../santa-tracker/src/main')
const sha256={},generated={}
const hash=data=>crypto.createHash('sha256').update(data).digest('hex')
function read(name) {
  const b=fs.readFileSync(path.join(root,name))
  sha256[name]=hash(b)
  return b
}
function write(file,b) {
  const dest=path.join(main,file)
  fs.mkdirSync(path.dirname(dest),{recursive:true})
  fs.writeFileSync(dest,b)
  generated[file]=hash(b)
}
const book=(name,b)=>write('assets/storybook/'+name,b)
async function run(){
  const source=read(scene+'js/model.js').toString()
  for (const f of fs.globSync(['index.*','js/**/*.js','scss/**/*.scss'],{cwd:path.join(root,scene)}).sort()) read(scene+f)
  if(sha256[scene+'js/model.js']!=='bed262a7de0c702c6b1133203575efa15b1ab992a7b59b85ea258a9a94442af7' ||
     sha256[scene+'js/storybook.js']!=='3d1192884c2ec84b68fe7a748bd7f294af970a02a58ed5068a4b907bcea3647d')
    throw Error('Review changed page and sound mapping before import.')
  const messages=JSON.parse(read('_messages/de.json'))
  const pages=Array.from(source.matchAll(/text:\s*\[([^\]]+)\]/g),m=>
    Array.from(m[1].matchAll(/_msg\x60(\w+)\x60/g),key=>{
      const text=messages[key[1]].message
      if(!text || /[\r\n]/.test(text)) throw Error(key[1])
      return text
    }))
  if(pages.length!==22 || pages.flat().length!==32 || pages.some(x=>!x.length)) throw Error('Incomplete book')
  book('de.txt',Buffer.from(pages.map(page=>page.join('\n')).join('\n\n')+'\n'))
  // The desktop shader uses the padded square JPEGs. Keep every compressed byte.
  for(let i=1;i<=pages.length;i++){
    const name='chapter-'+i+'.jpg',b=read(scene+'img/desktop/'+name)
    const m=await sharp(b).metadata()
    if(m.width!==2048 || m.height!==2048) throw Error(name)
    book(name,b)
  }
  book('transition.json',read(scene+'img/transition.json'))
  for (const [file,names] of [['nav',['prev','next']],['slider',['thumb']]]) {
    const css=read(scene+'scss/components/'+file+'.scss').toString()
    const matches=Array.from(css.matchAll(/data:image\/svg\+xml,([^"]+)"/g))
    for (const [i,name] of names.entries()){
      const svg=Buffer.from(decodeURIComponent(matches[i][1]))
      book(name+'.png',await sharp(svg,{density:144}).png().toBuffer())
    }
  }
  read('static/third_party/lib/klang/config.js')
  const files=fs.readdirSync(path.join(root,'static/audio'))
  for(const [id,title] of [[14971,'lullaby'],[14972,'music'],[14973,'transition']]){
    const f=files.find(x=>x.startsWith(id+'_') && x.endsWith('.ogg'))
    write('res/raw/ollie_'+title+'.ogg',read('static/audio/'+f))
  }
  fs.writeFileSync(path.join(main,'assets/legal/storybook-sources.json'),JSON.stringify({
    web:revision,sha256,generated},null,2)+'\n')
  console.log(pages.length,'pages,',pages.flat().length,'texts,',Object.keys(sha256).length,'sources,',Object.keys(generated).length,'outputs')
}
run().catch(e=>{console.error(e);process.exitCode=1})
