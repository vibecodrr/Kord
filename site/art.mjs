// Original voxel illustration. Run with Node to rebuild the static SVG asset.
import { writeFileSync } from 'node:fs';
let seed = 10419;
function roll() { seed = (Math.imul(seed, 1664525) + 1013904223) >>> 0; return seed / 2 ** 32; }
const pick = list => list[Math.floor(roll() * list.length)];
const svg = [`<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 720 620" fill="none">
<defs>
  <radialGradient id="air"><stop stop-color="#37eaca" stop-opacity=".32"/><stop offset="1" stop-color="#39e6d1" stop-opacity="0"/></radialGradient>
  <radialGradient id="halo"><stop stop-color="#d9fffd"/><stop offset=".16" stop-color="#44ffe3" stop-opacity=".87"/><stop offset="1" stop-color="#27efd3" stop-opacity="0"/></radialGradient>
  <linearGradient id="face" x2=".58" y2="1"><stop stop-color="#248882"/><stop offset=".55" stop-color="#115557"/><stop offset="1" stop-color="#12283c"/></linearGradient>
  <linearGradient id="rim" x2=".35" y2="1"><stop stop-color="#defffa"/><stop offset=".45" stop-color="#63ffe3"/><stop offset="1" stop-color="#16b9a3"/></linearGradient>
  <linearGradient id="edge" x2=".4" y2="1"><stop stop-color="#4dddc8"/><stop offset=".35" stop-color="#0b7a79"/><stop offset=".9" stop-color="#10304a"/></linearGradient>
  <filter id="blur" x="-60%" y="-60%" width="220%" height="220%"><feGaussianBlur stdDeviation="10"/></filter>
  <g id="shield">
    <path id="outline" d="M0 34H40V17H84V0H156V17H200V34H240V152H220V188H199V213H174V234H148V251H126V264H114V251H92V234H66V213H41V188H20V152H0Z"/>
  </g>
  <path id="k" d="M72 74H101V115H116V100H131V85H146V70H180V94H163V110H148V126H134V140H148V155H163V170H179V194H145V180H130V165H115V150H101V193H72Z"/>
  <path id="star" d="M-1-7H1V-2H2V-1H7V1H2V2H1V7H-1V2H-2V1H-7V-1H-2V-2H-1Z"/>
</defs>
<ellipse cx="380" cy="266" rx="328" ry="264" fill="url(#air)"/>`];
const put = s => svg.push(s);
function rect(x,y,w,h,c,extra='') {put(`<rect x="${x}" y="${y}" width="${w}" height="${h}" fill="${c}" ${extra}/>`);}
function path(d,c) { put(`<path d="${d}" fill="${c}"/>`); }
const rock = [
  ['#4a567d','#32405c','#1e2a42'], ['#526589','#394668','#23314d'],
  ['#455873','#2e3954','#182338'], ['#495b80','#364868','#1f2c49']
];
const grass = [
  ['#36cdab','#189888','#0e5a5a'],['#3aebc0','#22b6a0','#156c6c'],
  ['#42dcad','#1aa48b','#0e7070'],['#27b99e','#197e75','#15505a']
];
const leaves = [
  ['#73e6bb','#3aab91','#207a70'],['#39b59b','#1f827d','#175363'],
  ['#23847e','#1a676a','#114453'],['#275c68','#174753','#132f46']
];
function cube(x,y,w,h,colors,texture=false) {
  const [t,l,r]=colors, d=w/2;
  put(`<g transform="translate(${x} ${y})">`);
  path(`M0 0l-${w} -${d}v${h+0.5}l${w} ${d}Z`,l);
  path(`M0 0l${w} -${d}v${h+0.5}L-.4 ${h+.5}V0Z`,r);
  path(`M0 .5L-${w} -${d} 0 -${w} ${w} -${d}Z`,t);
  if (texture) {
    for(let j=0;j<3;j++) {
      const xx=pick([0,1,2,3,4])*4, yy=pick([0,1,2,3,4])*4;
      put(`<path transform="matrix(1 -.5 -1 -.5 0 0)" d="M${xx} ${yy}h5v5h-5Z" fill="${pick(['#e8fffa','#051830'])}" opacity=".14"/>`);
    }
  }
  put('</g>');
}
function tree(x,y,size) {
  put(`<g transform="translate(${x} ${y}) scale(${size})">`);
  cube(0,-23,11,30,['#574d57','#45364e','#2d2c42']);
  for (const [index,w] of [43,36,27,20,10].entries()) {
    const Y=-18-index*23;
    cube(0,Y-16,w,20,leaves[Math.max(0,3-index)]);
    if (index<3) {
      cube(-w/2,Y-17,w/2,26,leaves[3-index]);
      cube(w/2,Y-17,w/2,24,leaves[3-index]);
    }
  }
  put('</g>');
}
function sparkle(x,y,scale) {
  put(`<use href="#star" fill="#a0fff2" transform="translate(${x} ${y}) scale(${scale})"/>`);
}
for(let i=0;i<100;i++) {
  const x=40+Math.round(roll()*640), y=35+Math.round(roll()*470), r=pick([1,2,3]);
  rect(x,y,r,r,pick(['#88ffe2','#7e9dbf','#8bf3f1']),`opacity="${pick([.2,.35,.55,.85])}"`);
}
for(const [x,y,k] of [[78,247,1],[222,81,.9],[586,99,1.15],[648,284,.73],[196,178,.66],[566,255,.94],[497,45,.82],[321,31,.48],[85,436,.72],[628,478,.58]]) sparkle(x,y,k);
for (const [x,y,s] of [[135,188,1],[596,170,.88],[667,367,.62],[86,316,.52],[161,462,.66],[567,504,.6],[240,564,.46]]) {
  put(`<g transform="translate(${x} ${y}) scale(${s})">`);
  cube(0,0,23,24,pick(rock)); cube(0,-3,23,6,pick(grass),true);
  if(s>.8) {cube(0,-22,9,11,leaves[0]);cube(0,-27,5,8,leaves[1]);}
  cube(-25,41,7,8,pick(rock));
  put('</g>');
}
const tiles=[];
for(let a=-5;a<=5;a++)for(let b=-5;b<=5;b++) {
  const radius=Math.hypot(a,b);
  if(radius>5.15+roll()*.95) continue;
  let y=373+(a+b)*12;
  const x=364+(a-b)*24;
  const raised = (a+b<0 || radius>4) && radius>3.6 ? Math.floor(roll()*3) : 0;
  tiles.push({x,y:y-18*raised,level:a+b,a,b,radius,raised});
}
tiles.sort((a,b)=>a.level-b.level);
function island() {
  for(const {x,y,a,b,radius,raised} of tiles) {
    const depth= Math.round(1.75+roll()*2.3+raised*.75+Math.max(0,4.8-radius)*.55);
    for(let i=depth-1;i>=0;i--){
      if(i>0 && a<3 && b<3 && radius<3) continue;
      cube(x,y+25*i,24,26,pick(rock));
      if(i>0 && roll()<.38) {
        put(`<g transform="translate(${x-24} ${y+25*i-12}) skewY(26.565)">`);
        const color=pick(['#141f36','#4a6380','#54dbc6','#255669']);
        rect(3,5,6,5,color);rect(12,12,5,5,color);put('</g>');
      }
    }
    let pale=radius<2.1;
    cube(x,y-2,24,7,pale?['#81fbe0','#2ecdc0','#179497']:pick(grass),true);
    if (radius>3 && roll()<.35) {
      for(let n=0;n<4;n++) {
        const h=5+Math.round(roll()*12);
        rect(x-11+n*6,y-14-h,4,h,pick(['#97ffd6','#28b191','#59dfae']));
      }
    }
    if(a===-5&&b===1)tree(x,y-14,1.14);
    if(a===1&&b===-5)tree(x,y-14,1.18);
    if(a===3&&b===-4)tree(x,y-14,.68);
    if(a===-3&&b===4)tree(x,y-14,.78);
    if((a===5&&b===-1)||(a===0&&b===5)){
      cube(x,y-25,13,18,pick(rock));
      cube(x,y-33,9,12,['#e1fff6','#81ffe7','#4edcca']);
      put(`<circle cx="${x}" cy="${y-34}" r="33" fill="url(#halo)" opacity=".7"/>`);
    }
  }
}
island();
put(`<ellipse cx="365" cy="366" rx="161" ry="59" fill="url(#halo)"/>
<ellipse cx="365" cy="363" rx="113" ry="39" stroke="#a4ffee" stroke-width="2" opacity=".7"/>
<ellipse cx="365" cy="363" rx="78" ry="26" stroke="#edffff" stroke-width="3"/>
<g transform="matrix(1 .105 0 1 232 56)">
<use href="#shield" fill="#58ffe1" filter="url(#blur)" opacity=".7"/>
<use href="#shield" x="26" y="-14" fill="#91fff0"/>`);
for(let i=24;i>0;i-=2)put(`<use href="#shield" x="${i}" y="-${i*.5}" fill="url(#edge)"/>`);
put(`<use href="#shield" fill="url(#rim)" stroke="#d3fff9" stroke-width="3"/>
<use href="#shield" fill="#133848" transform="translate(14.4 16) scale(.88)"/>
<use href="#shield" fill="url(#face)" stroke="#2eb39d" stroke-width="3" transform="translate(22.8 25) scale(.81)"/>
<path d="M120 26v210l-9-8H98v-14H77v-17H56v-19H39v-29H23V53h32V39h36V26Z" fill="#71ffe3" opacity=".1"/>
<use href="#k" x="5" y="7" fill="#073a43"/><use href="#k" fill="#63fddc" filter="url(#blur)"/>
<use href="#k" y="4" fill="#36cdae"/><use href="#k" fill="#ebfff8"/>
</g>`);
for (const [x,y,s] of [[234,126,1.4],[481,188,1.12],[290,306,.75],[463,277,.65],[400,372,.95]]) sparkle(x,y,s);
for (const [x,y,s] of [[200,246,8],[531,245,7],[262,332,5],[494,306,4],[415,347,5],[316,357,4],[212,282,4],[548,213,3]]) rect(x,y,s,s,'#a5ffe3');
put('</svg>');
writeFileSync(new URL('./public/island.svg',import.meta.url),svg.join('\n')+'\n');
