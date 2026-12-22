// SPDX-License-Identifier: Apache-2.0
// Optional offline asset compiler for the TV village. Node + Playwright, Sass and Sharp.
// Input is a clean Google Santa Tracker Web checkout. No browser is shipped in the APK.
// SCSS and artwork © Google LLC. See assets/legal for licenses and change notices.
const fs = require('node:fs'), path = require('node:path');
const crypto = require('node:crypto'), assert = require('node:assert/strict');
const sharp = require('sharp'), {chromium} = require('playwright');
const bannersOnly = process.argv[3] === '--banners-only';
assert(process.argv.length <= 3 || (bannersOnly && process.argv.length === 4),
  'Usage: node tools/import-village.cjs WEB [--banners-only]');
const {path: web, revision: rev} = require('./web-source.cjs')(process.argv[2]);
const main = path.resolve(__dirname, '../santa-tracker/src/main');
const scene = 'static/scenes/modvil/', files = {}, output = {};
const pinned = JSON.parse(fs.readFileSync(path.join(main,'assets/legal/village-sources.json'),'utf8'));
assert.equal(pinned.rev, rev);
for (const [file, digest] of Object.entries(pinned.sourceSHA256)) {
  assert.equal(hashFile(file), digest, 'Unexpected source: '+file);
}
function hashFile(file) {
  return crypto.createHash('sha256').update(fs.readFileSync(path.join(web,file))).digest('hex');
}
const hash = data => crypto.createHash('sha256').update(data).digest('hex');
function read(key) {
  const b = fs.readFileSync(path.join(web,key));
  files[key] = hash(b);
  return b;
}
function write(key,bytes) {
  const pathname = path.join(main,key);
  fs.mkdirSync(path.dirname(pathname),{recursive:true});
  fs.writeFileSync(pathname,bytes);
  output[key]=hash(bytes);
}
const dataUri = k => 'data:image/svg+xml;base64,'+read(scene+'img/'+k+'.svg').toString('base64');
const village = k => dataUri('village/'+k);
const texture = async (id,png) => write('assets/dorf/'+id+'.webp',await sharp(png).webp({lossless:true}).toBuffer());
const mod = k => read(scene+'img/modules/'+k);
async function run(browser) {
  const page = await browser.newPage({viewport:{width:1600,height:1050},deviceScaleFactor:1.2});
  await page.route('**/*',r=>r.abort());
  if (bannersOnly) {
    // Keep every other input and output exactly as recorded by the full import.
    for (const asset of ['res/font/lobster.ttf','assets/dorf/sky.webp','assets/dorf/layer3.webp','assets/dorf/layer4.webp']) {
      assert.equal(hash(fs.readFileSync(path.join(main,asset))),pinned.androidSHA256[asset],
        'Unexpected banner input: '+asset);
    }
    Object.assign(files,pinned.sourceSHA256);
    Object.assign(output,pinned.androidSHA256);
    return writeBanners(page);
  }
  const sass = require('sass');
  const css = ['layer2','layer3','layer4'].map(id=>read(scene+'sass/'+id+'.scss').toString()).join('\n')
    .replace(/(?:url|_rel)\(["']?(?:\.\.\/)?img\/village\/([\w-]+)\.svg["']?\)/g,(_,name)=>'url('+village(name)+')');
  const markup = read(scene+'elements/modvil-village.js').toString().match(/<div class="village">[\s\S]*?(?=<header>)/)[0];
  const baseCss = '.village>div{position:absolute;inset:0;background:center bottom/2040px auto no-repeat;overflow:hidden}'+
    [1,2,3,4].map(n=>'.layer'+n+'{background-image:url('+village(n)+')}').join('\n');
  await page.setContent('<style>body{margin:0}'+baseCss+sass.compileString(css,{logger:sass.Logger.silent}).css+'</style>'+markup);
  // Read computed positions and CSS keyframe transforms, preserving the original drawing order.
  const sprites = await page.evaluate(()=>{
    document.getAnimations().forEach(a=>{a.pause();a.currentTime=0});
    const result=[];
    for (const e of document.querySelectorAll('.village>div>div, .layer4>div>div')){
      const s=getComputedStyle(e);
      const name=e.className;
      if(s.backgroundImage==='none' && name!=='elf-glitch')continue;
      let x=0,y=0;
      for(let node=e;node;node=node.offsetParent){x+=node.offsetLeft;y+=node.offsetTop}
      const a=e.getAnimations()[0];
      const frames=a?.effect.getKeyframes().map(k=>{
        const m=new DOMMatrix(k.transform);
        return [k.offset,m.e,m.f,Math.atan2(m.b,m.a)*180/Math.PI,Math.hypot(m.a,m.b)].map(n=>Math.round(n*10000)/10000);
      }) || [];
      result.push({name,x,y,w:e.offsetWidth,h:e.offsetHeight,layer:+e.closest('.layer2,.layer3,.layer4').className.slice(-1),
        duration:a?.effect.getTiming().duration||0,delay:a?.effect.getTiming().delay||0,ease:s.animationTimingFunction==='ease-in-out',frames});
    }
    return result;
  });
  assert.equal(sprites.length,18);
  write('assets/dorf/motion.json',JSON.stringify(sprites));
  const names={'elf-glitch':'elf-glitch-front','peekaboo-elf':'tree-elf','peekaboo-tree':'tree'};
  const grab=async (id,w,h,style)=>{
    await page.setViewportSize({width:w,height:h});
    await page.setContent('<style>body{margin:0}div{width:100%;height:100%;'+style+'}</style><div></div>');
    await page.evaluate(async()=>{for(const i of document.images)await i.decode()});
    const png=await page.screenshot({omitBackground:true});
    await texture(id,png);
  };
  // Only the two still layers behind the skiers are merged.
  await grab('sky',1600,1050,'background:url('+village(2)+') center bottom/2040px auto no-repeat,url('+village(1)+') center bottom/2040px auto no-repeat');
  for(const n of [3,4]) await grab('layer'+n,1600,1050,'background:url('+village(n)+') center bottom/2040px auto no-repeat');
  for(const {name,w,h} of [...sprites,{name:'elfchair-wheel',w:30,h:30}]){
    await grab(name,w,h,'background:url('+village(names[name]||name)+') center/contain no-repeat');
  }
  for(const [name,file] of [['divider','village/divider'],['movies_divider','modules/movies/divider'],
      ['hub_divider','modules/transithub/divider'],['science_divider','modules/sciencelab/divider'],
      ['toy_divider','modules/toymaking/divider'],['kitchen_divider','modules/kitchen/divider']]){
    await grab(name,1600,72,'background:#eee url('+dataUri(file)+') center/auto 72px repeat-x');
  }
  await grab('ornament',450,250,'background:url('+dataUri('ornament')+') center/contain no-repeat');
  write('assets/dorf/family.png',read(scene+'img/family-icon.png'));
  const films=['likealight','yulelog','penguinproof'];
  // Track card order, motion, color and sound cues without evaluating the web app.
  const villageHtml=read(scene+'index.html').toString();
  read(scene+'elements/maputils.js');
  const lab=villageHtml.match(/<modvil-module id="sciencelab"[^>]*>([\s\S]*?)<\/modvil-module>/)[1];
  const scienceCards=Array.from(lab.matchAll(/<santa-card id="(\w+)"/g),m=>m[1]);
  assert.deepEqual(scienceCards,['codelab','gumball','railroad']);
  const workshop=villageHtml.match(/<modvil-module id="toymaking"[^>]*>([\s\S]*?)<\/modvil-module>/)[1];
  const toyCards=Array.from(workshop.matchAll(/<santa-card id="(\w+)"/g),m=>m[1]);
  assert.deepEqual(toyCards,['presentbounce','elfexpress','snowball']);
  const kitchen=villageHtml.match(/<modvil-module id="kitchen" color="#fdb0ca" parts="static-png,loop,static-png,cards,static-png">([\s\S]*?)<\/modvil-module>/)[1];
  const kitchenCards=Array.from(kitchen.matchAll(/<santa-card id="(\w+)"/g),m=>m[1]);
  assert.deepEqual(kitchenCards,['traditions','translations','buildandbolt']);
  const kitchenLabels=['scene_traditions','scene_translations','scene_build'];
  const titles=read('static/src/strings/scenes.js').toString();
  kitchenCards.forEach((card,i)=>assert(titles.includes("'"+card+"': _msg`"+kitchenLabels[i]+"`")));
  for(const file of ['index.scss','elements/modvil-module.js','elements/modvil-module.scss','animationSoundTriggers.js']){
    read(scene+file);
  }
  for(const file of ['santa-card.js','santa-card.scss','santa-card-player.js'])read('static/src/elements/'+file);
  read('static/third_party/lib/klang/config.js');
  await grab('sciencelab_0',1600,1440,'background:#3499ff url('+dataUri('modules/sciencelab/0')+') center/cover no-repeat');
  for(const i of [1,2])write('assets/dorf/sciencelab_'+i+'.json',mod('sciencelab/'+i+'.json'));
  // Two static layers sit behind the scroll animation. Keep the foreground above the cards.
  const background = await sharp(mod('toymaking/0.png')).ensureAlpha()
    .composite([{input:mod('toymaking/1.png')}]).png().toBuffer();
  for(const [name,bytes] of [['toymaking_0',background],['toymaking_4',mod('toymaking/4.png')]]){
    const raster = await sharp(bytes).resize(1920,1728,{fit:'cover',position:'centre'}).png().toBuffer();
    if (name==='toymaking_4') {
      // The top 840 logical pixels are empty. Save nearly 8 MB when decoded on a 1080p TV.
      const blank = await sharp(raster).extract({left:0,top:0,width:1920,height:1008}).extractChannel('alpha').raw().toBuffer();
      assert(!blank.some(Boolean));
      await texture(name,await sharp(raster).extract({left:0,top:1008,width:1920,height:720}).png().toBuffer());
    } else await texture(name,raster);
  }
  write('assets/dorf/toymaking_2.json',mod('toymaking/2.json'));
  // The desktop kitchen uses a loop between layers 0 and 2, then a static foreground.
  // Do not load the unused 4.json animation. Verify every omitted scanline is clear.
  for (const [layer, y, height] of [[0,0,1440],[2,480,780],[4,680,760]]) {
    const raster = await sharp(mod('kitchen/'+layer+'.png')).resize(1920,1728,{fit:'cover',position:'centre'}).png().toBuffer();
    const area = {left:0, top:y*1.2, width:1920, height:height*1.2};
    if (layer) {
      const alpha=await sharp(raster).extractChannel('alpha').raw().toBuffer();
      assert(!alpha.subarray(0,area.top*area.width).some(Boolean));
      assert(!alpha.subarray((area.top+area.height)*area.width).some(Boolean));
    }
    await texture('kitchen_'+layer,await sharp(raster).extract(area).png().toBuffer());
  }
  const loop=mod('kitchen/1.json');
  const {ip,op,fr}=JSON.parse(loop);
  assert.deepEqual([ip,op,fr],[0,168,24]);
  write('assets/dorf/kitchen_1.json',loop);
  for(const key of ['codelab','gumball',...toyCards,...kitchenCards]){
    write('assets/dorf/'+key+'_preview.png',read('static/img/scenes/'+key+'_2x.png'));
  }
  // The social preview artwork has no embedded player branding.
  for(const key of films) write('assets/dorf/'+key+'.png',read('prod/images/og/'+key+'.png'));
  write('assets/dorf/storybook.png',read('static/img/scenes/storybook_2x.png'));
  for(const key of ['elfmaker','santaselfie',...scienceCards,...toyCards,...kitchenCards])write('assets/dorf/'+key+'.json',read('static/img/card/'+key+'.json'));
  for(const name of ['movies','transithub','greenhouse']){
    for(const file of fs.readdirSync(path.join(web,scene+'img/modules/'+name))){
      if(!/^\d+\.(png|json)$/.test(file))continue;
      const bytes=mod(name+'/'+file);
      const key='assets/dorf/'+name+'_'+file;
      if(file.endsWith('png'))write(key,await sharp(bytes).resize(1920).png({compressionLevel:9}).toBuffer());
      else write(key,bytes);
    }
  }
  const sounds={village_music:13662,village_tap:842,village_fountain:14885,village_skier:14904,village_bike:14907,
    science_drip:14801,science_ambience:14802,
    toy_ambience:14805,toy_jump1:14823,toy_jump3:14824,toy_jump2:14825,toy_snowman:14826,
    kitchen_ambience:14810,kitchen_fire:14815};
  const audio=fs.readdirSync(path.join(web,'static/audio'));
  for(const [key,prefix] of Object.entries(sounds)){
    const file=audio.find(s=>s.startsWith(prefix+'_')&&s.endsWith('.mp3'));
    write('res/raw/'+key+'.mp3',read('static/audio/'+file));
  }
  const de=JSON.parse(read('_messages/de.json'));
  const ids=['santatracker','village_explore','play','featured','scene_family',...toyCards.map(k=>'scene_'+k),...kitchenLabels];
  write('assets/dorf/de.json',JSON.stringify(Object.fromEntries(ids.map(k=>[k,de[k].message]))));
  for (const name of ['sans','lobster'])output['res/font/'+name+'.ttf']=hash(fs.readFileSync(path.join(main,'res/font/'+name+'.ttf')));
  await writeBanners(page);
}
async function writeBanners(page) {
  const debugSHA256 = {};
  for (const [locale,title] of [['','Christmas Village'],['-de','Weihnachtsdorf']]) {
    const banner = 'res/drawable'+locale+'-xhdpi/tv_banner.png';
    write(banner,await renderBanner(page,title,'TV'));
    const debug = await renderBanner(page,title,'TV · TEST');
    const debugFile = path.resolve(main,'../debug',banner);
    fs.mkdirSync(path.dirname(debugFile),{recursive:true});
    fs.writeFileSync(debugFile,debug);
    debugSHA256[banner] = hash(debug);
  }
  write('assets/legal/village-sources.json',JSON.stringify({
    rev,sourceSHA256:files,androidSHA256:output,debugSHA256
  },null,2)+'\n');
}
async function renderBanner(page,title,label) {
  const font='data:font/ttf;base64,'+fs.readFileSync(path.join(main,'res/font/lobster.ttf')).toString('base64');
  await page.setViewportSize({width:320,height:180});
  const layers=['layer4','layer3','sky'].map(name=>'url(data:image/webp;base64,'+
    fs.readFileSync(path.join(main,'assets/dorf/'+name+'.webp')).toString('base64')+') center top/320px 210px no-repeat').join(',');
  await page.setContent('<style>@font-face{font-family:Lobster;src:url('+font+')}body{margin:0;text-align:center;color:white;background:'+layers+',linear-gradient(#00bde7,#fff6c2)}'+
    'h1{font:35px Lobster;text-shadow:0 2px 3px #085482;transform:rotate(-3deg);margin:17px 0 7px}b{background:#ff0160;padding:4px 11px;font:700 13px sans-serif;border-radius:22px}</style>'+
    '<h1>'+title+'</h1><b>'+label+'</b>');
  await page.evaluate(()=>document.fonts.ready);
  return page.screenshot({scale:'css'});
}
(async()=>{
  const browser=await chromium.launch({executablePath:process.env.CHROMIUM || undefined});
  try {await run(browser)}finally{await browser.close()}
})().catch(err=>{console.error(err);process.exitCode=1});
