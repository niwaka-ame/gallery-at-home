// Rebuild the included assets from a local copy of the collection.
const fs=require('node:fs'),p=require('node:path'),sharp=require('sharp'),crypto=require('node:crypto'),assert=require('node:assert/strict');
const source=p.resolve(process.argv[2]),project=p.resolve(__dirname,'..','app/src/main');
const input=JSON.parse(fs.readFileSync(p.join(source,'catalogue.json'),'utf8'));
const file=(f)=>p.join(project,'assets',f);
const thumbs=p.join(__dirname,'../build/thumbs');
fs.mkdirSync(thumbs,{recursive:true});
const meta=new Map(require('./commons.json').map(v=>[v.id,v]));
const R=(title,desc,cover,ids)=>({title,desc,cover,ids});
const rooms=input.rooms.map(r=>R(r.title,r.description,r.cover_id,r.sections.flatMap(s=>s.works)));
const groups=[rooms,...['featured_artists','genres','museums'].map(k=>input[k].map(g=>R(g.artist||g.genre||g.title,(g.city?g.city+'  ·  ':'')+g.introduction,g.cover_id,g.works)))];
const works=input.works.map(v=>{
 const m=meta.get(v.id)||{};
 const take=(...keys)=>Object.fromEntries(keys.map(k=>[k,v[k]||'']));
 return {...take('id','artist','title','date','medium','looking_note','room_no','room','section','genre','museum','museum_name','city','accession_number','record_url','image_source_url','rights','rights_url','photographer','credit_line','image_source','record_source','checked_on'),
    w:m.cw||v.preview_width_px,h:m.ch||v.preview_height_px,bytes:m.bytes||0,
    web:v.web_image_url.split('?utm_')[0],large:v.large_image_url};
});
const day=input.works.filter(v=>v.day_in_paint_position).sort((a,b)=>a.day_in_paint_position-b.day_in_paint_position).map(v=>v.id);
const all=rooms.flatMap(v=>v.ids),hero='AIC-1933.443';
groups.push([R('Highlights','One painting from each room. A short walk through the whole gallery.',input.highlights[0],input.highlights),
 R('A Day in Paint','Follow the light from early morning to night in forty-eight paintings.',day[0],day),
 R('All paintings','Explore every room in the order the paintings are hung.',hero,all)]);
const ids=new Set(works.map(a=>a.id));
assert.equal(ids.size,1450);assert.equal(all.length,1450);assert.deepEqual(new Set(all),ids);assert.equal(day.length,48);
for(const g of groups.flat())assert(ids.has(g.cover)&&g.ids.every(id=>ids.has(id))&&g.ids.length===new Set(g.ids).size);
assert(!works.some(v=>v.museum==='KHM'||!v.title||!v.artist||!v.large.startsWith('https://')||!v.web.startsWith('https://')));
assert(works.filter(a=>a.image_source==='Wikimedia Commons').every(a=>a.bytes>0));
fs.writeFileSync(file('collection.json'),JSON.stringify({hero,works,groups}));
console.log(groups.map(g=>g.length),works.length);
let next=0;
async function build(){
 while(next<works.length){
 const i=next++,v=input.works[i],src=fs.readFileSync(p.join(source,v.preview_file));
 assert.equal(crypto.createHash('sha256').update(src).digest('hex'),v.preview_sha256);
 await sharp(src).resize(512,342,{fit:'inside',withoutEnlargement:true}).webp({quality:80,effort:4}).toFile(p.join(thumbs,v.id+'.webp'));
 if(v.id===hero)fs.writeFileSync(file('cover.jpg'),src);
 }
}
sharp.concurrency(1);
Promise.all(Array.from({length:5},build)).then(()=>console.log('Thumbnails finished')).catch(e=>{console.error(e);process.exit(1)});
