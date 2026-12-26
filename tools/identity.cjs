const sharp=require('sharp'),path=require('path');
const folder=path.join(__dirname,'../app/src/main'),res=folder+'/res/drawable-nodpi/';
const logo='<path fill="#f1cc8b" d="M0 11h11v46H0zm21-11h11v68H21zM42 11h11v46H42z"/>';
async function make(){
 const symbol='<svg width="384" height="384" xmlns="http://www.w3.org/2000/svg"><rect width="384" height="384" rx="64" fill="#101919"/><g transform="translate(86 56) scale(4)">'+logo+'</g></svg>';
 await sharp(Buffer.from(symbol)).png().toFile(res+'icon.png');
 const scrim='<svg width="640" height="360" xmlns="http://www.w3.org/2000/svg"><defs><linearGradient id="g"><stop offset=".04" stop-color="#0b1616"/><stop offset=".48" stop-color="#0b1616" stop-opacity=".83"/><stop offset="1" stop-color="#0b1616" stop-opacity=".08"/></linearGradient></defs><rect width="640" height="360" fill="url(#g)"/><g transform="translate(49 54) scale(.78)">'+logo+'</g><g font-family="DejaVu Serif" font-size="68" fill="#fff8ea"><text x="42" y="193">Gallery</text><text x="42" y="270" font-style="italic" fill="#f3d299">at Home</text></g></svg>';
 const art=await sharp(folder+'/assets/cover.jpg').resize(640,360).composite([{input:Buffer.from(scrim)}]).png().toBuffer();
 await sharp(art).resize(320,180).png().toFile(res+'banner.png');
}
make();
