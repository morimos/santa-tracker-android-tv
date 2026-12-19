// Apache 2.0. TV adaptation of Santa Tracker Web elfmaker © 2020 Google LLC.
// Node 24, sharp 0.35.6. Source input is read only and pinned before evaluation.
const fs=require('node:fs'),path=require('node:path'),vm=require('node:vm')
const crypto=require('node:crypto'),sharp=require('sharp')
const {path: root, revision} = require('./web-source.cjs')(process.argv[2])
const scene='static/scenes/elfmaker/'
const main=path.resolve(__dirname,'../santa-tracker/src/main')
const dir=path.join(main,'assets/maker')
const sha256={}, generated={}
const hash=b=>crypto.createHash('sha256').update(b).digest('hex')
function read(name) {
  const b=fs.readFileSync(path.join(root,name))
  sha256[name]=hash(b)
  return b
}
function write(file,b) {
  fs.writeFileSync(file,b)
  generated[path.relative(main,file)]=hash(b)
}
const source=read(scene+'defs.js').toString()
const app=read(scene+'index.js').toString()
if(sha256[scene+'defs.js']!=='50468465b67b867ac08a101b3b302dd326b13f9f424d6c5a542dc8acf511af11' ||
   sha256[scene+'index.js']!=='16214bd7c375170fd3d6609e2f6050c484ec51b66e2340c95ef1433b95e156c4') {
  throw Error('Unexpected elfmaker version. Compare the source before importing.')
}
// Evaluate only the pinned local templates. No web runtime is embedded in the APK.
const defs=vm.runInNewContext(source.replace(/import .*?;/,'const svg=String.raw;').replaceAll('export ','')+
  '\n({options,colors,bodyTypes,head,baseSvgDefs,baseSvgStyle,drawElf,categories})', {},{timeout:1000})
const motion=vm.runInNewContext(app.slice(app.indexOf('const defaultStep'),app.indexOf('const applyStep'))+
  '\n({defaultStep,moves})',{}, {timeout:1000})
const names=['body','suit','hair','glasses','ears','hats','accessories','backgrounds']
const modes=['skin','color','hair','glasses','color','color','color',null]
const config={names,colors:defs.colors,palettes:modes.map(m=>defs.options[m]||[]),
  counts:names.map(n=>defs.categories[n]?.length??0), bodies:defs.bodyTypes, ...motion, layers:{}}
const chunks=[]
let size=0
function add(key,buf,x=0,y=0,scale=1) {
  config.layers[key]=[size,buf.length,x,y,scale]
  chunks.push(buf);size+=buf.length
}
async function layer(key,markup,style='') {
  if(!markup.trim()) return
  const svg='<svg xmlns="http://www.w3.org/2000/svg" width="640" height="1020" viewBox="-55 -50 320 510">'+
    defs.baseSvgDefs+'<style>'+defs.baseSvgStyle+style+'</style>'+markup+'</svg>'
  // Keep the original SVG origin when trimming transparent margins from each layer.
  const {data,info}=await sharp(Buffer.from(svg)).ensureAlpha().trim({threshold:1})
    .webp({lossless:true,effort:3}).toBuffer({resolveWithObject:true})
  if(info.width==640 && info.height==1020) throw Error('Empty or clipped layer '+key)
  add(key,data,-55-info.trimOffsetLeft/2,-50-info.trimOffsetTop/2,2)
}
async function convert() {
  console.log(config.names,config.counts,Object.keys(motion.moves))
  fs.mkdirSync(dir,{recursive:true})
  const pose=defs.drawElf({body:0})
  const eyes=defs.head.match(/<g transform="translate\(113.62[\s\S]+?<\/g>/)[0]
  await layer('eyes',eyes)
  await layer('shoes',pose.split('<!-- feet and buckles -->')[1].split('</g>')[0])
  for(const [i,tone] of defs.options.skin.entries()) {
    await layer('face'+i,defs.head.replace(eyes,''),'.skin{fill:'+defs.colors[tone][0]+'}')
  }
  for(const [i,tone] of defs.options.color.entries()) {
    const body=pose.split('class="suit">')[1].split('</g>')[0]
    await layer('suit'+i,'<g class="suit">'+body+'</g>','.suit{fill:'+defs.colors[tone][0]+'}')
  }
  for(const [cat,name] of names.entries()) {
    const icon=read(scene+'img/btn_'+name+'.svg')
    add('icon'+cat,await sharp(icon,{density:240}).resize(142,142,{fit:'contain',background:'#0000'}).png().toBuffer())
    if(cat<2||cat===7) continue
    for(const [i,svg] of defs.categories[name].entries()) {
      if(!svg) continue
      await Promise.all(config.palettes[cat].map((c,j)=>{
        const palette=defs.colors[c]
        const fill=palette.map((v,k)=>'.'+name+(k||'')+'{fill:'+v+'}').join('')+
          '.glasses-stroke{fill:none;stroke:'+palette[0]+';stroke-width:5px}'
        return layer([cat,i,j].join('_'),'<g class="'+name+'">'+svg+'</g>',fill)
      }))
    }
  }
  const tray=read(scene+'img/tray_lg.svg')
  add('tray',await sharp(tray,{density:216}).resize(312).png().toBuffer())
  for(const [i,file] of defs.categories.backgrounds.entries()) {
    const b=read(scene+file)
    write(path.join(dir,'bg'+i+'.png'),b)
    add('thumb'+i,await sharp(b).resize(224,260,{fit:'cover'}).webp({lossless:true}).toBuffer())
  }
  for(const file of ['index.html','elfmaker.scss', ...['maker-chooser','maker-control','maker-photo']
    .flatMap(n=>['elements/'+n+'.js','elements/'+n+'.scss']),'elements/maker-elf.js']) read(scene+file)
  read('static/third_party/lib/klang/config.js')
  const tracks={music:13622,type:13655,color:13656,item1:13657,item2:13658,item3:13659,
    shutter:13660,close:13661,reaction1:13668,reaction2:13671,reaction3:13672,reaction4:13673}
  for(const [key,id] of Object.entries(tracks)) {
    const file=fs.readdirSync(path.join(root,'static/audio')).find(x=>x.startsWith(id+'_')&&x.endsWith('.ogg'))
    write(path.join(main,'res/raw/maker_'+key+'.ogg'),read('static/audio/'+file))
  }
  write(path.join(dir,'layers.bin'),Buffer.concat(chunks))
  write(path.join(dir,'catalog.json'),JSON.stringify(config))
  fs.writeFileSync(path.join(main,'assets/legal/elfmaker-sources.json'),JSON.stringify({
    web:revision,sha256,generated},null,2)+'\n')
  console.log(chunks.length,'layers',size,'bytes')
}
convert().catch(e=>{console.error(e);process.exitCode=1})
