'use strict';
const byId = id => document.getElementById(id);
const element = (tag, text, cls) => {
  const el = document.createElement(tag);
  if (text !== undefined) el.textContent = text;
  if (cls) el.className = cls;
  return el;
};
async function data(path) {
  const response = await fetch(path);
  if (!response.ok) throw Error('Could not load ' + path);
  return response.json();
}

const query = byId('searchChecks');
const category = byId('group');
const filter = byId('response');
const checks = byId('checks');
const reset = byId('reset');
const pager = document.querySelector('.pager');
const statusNames = {Block:'Blocks actions',Partial:'Partial',Review:'Review only',Optional:'Optional',Outside:'Outside Kord'};
const normalise = s => s.toLowerCase().replace(/[^a-z0-9]/g,'');
let pageNumber = 1;
let rows = [];
const perPage = 7;
function entry(row) {
  const detail = element('details');
  const heading = element('summary');
  const title = element('span',row.name,'check-name');
  const badge = element('span',statusNames[row.status],'badge ' + row.status);
  const group = element('span',row.group,'check-group');
  heading.append(title,group,badge);
  const info = element('div',undefined,'explanation');
  info.append(element('p',row.description));
  if (row.check !== '—') {
    info.append(element('code',row.check));
    if (row.check === 'PvPBot') {
      const link = element('a','See the demo ↓','accent');
      link.href = '#pvp';
      info.append(link);
    }
    if (row.check === 'Paper Anti-Xray') {
      const link = element('a','Overworld preset ↓','accent');
      link.href = '/downloads/overworld-anti-xray.yml';
      info.append(link);
    }
  }
  detail.append(heading,info);
  return detail;
}
function renderIndex() {
  const q = normalise(query.value.trim());
  const found = rows.filter(row => (!category.value || row.group === category.value)
    && (!filter.value || row.status === filter.value)
    && (!q || [row.name,row.aliases,row.check,row.group].some(field=>normalise(field).includes(q))));
  const pages = Math.ceil(found.length / perPage);
  pageNumber = Math.max(1,Math.min(pageNumber,pages));
  const start = (pageNumber - 1) * perPage;
  const active = Boolean(query.value || category.value || filter.value);
  byId('count').textContent = found.length
    ? `Showing ${start+1}–${Math.min(found.length,start+perPage)} of ${found.length} ${active?'results':'entries'}`
    : 'No matching checks';
  reset.hidden = !active;
  checks.replaceChildren(...found.slice(start,start + perPage).map(entry));
  if (!found.length) checks.append(element('p','Try a different name or clear your filters.','empty'));
  pager.hidden = pages <= 1;
  byId('page').textContent = `Page ${pageNumber} of ${pages}`;
  byId('prev').disabled = pageNumber === 1;
  byId('next').disabled = pageNumber >= pages;
}
function choose(group = '') {
  query.value = '';
  category.value = group;
  filter.value = '';
  pageNumber = 1;
  renderIndex();
}
for (const control of [query,category,filter]) {
  control.addEventListener('input', () => { pageNumber=1; renderIndex(); });
}
reset.addEventListener('click', () => { choose(); query.focus(); });
document.addEventListener('keydown', e => {
  if (e.key === '/' && !e.metaKey && !e.ctrlKey && !e.altKey && !e.target.matches('input,select,textarea')) {
    e.preventDefault();
    query.focus();
    query.select();
  }
});
function turnPage(step) {
  pageNumber += step;
  renderIndex();
  document.querySelector('.filters').scrollIntoView({block:'start'});
  checks.querySelector('summary')?.focus({preventScroll:true});
}
byId('prev').addEventListener('click',()=>turnPage(-1));
byId('next').addEventListener('click',()=>turnPage(1));
data('/checks.json').then(result=>{
  rows = result;
  for (const group of new Set(rows.map(row=>row.group))) category.add(new Option(group,group));
  for (const link of document.querySelectorAll('[data-category]')) {
    link.addEventListener('click',()=>choose(link.dataset.category));
  }
  renderIndex();
}).catch(()=>{
  byId('count').textContent='The index could not load. Please refresh this page.';
});

const edition = byId('edition');
const chart = byId('chart');
const seek = byId('scrubber');
const play = byId('playReplay');
const choices = [...document.querySelectorAll('[data-sample]')];
let samples, scenario = 'bot', timer = null;
const verdicts = {
  NONE:'Allowed · No repeated tracking pattern',
  AIM_REVIEW:'Review · Precise aim without a second signal',
  BOT_REVIEW:'Review · Bot pattern detected, watching for a repeat',
  HOLD:'Melee paused · 30 ticks (1.5 seconds at 20 TPS)',
  RUNNING:'Analysing the next group of attacks…'
};
function svg(tag,attrs) {
  const el = document.createElementNS('http://www.w3.org/2000/svg',tag);
  for (const [key,value] of Object.entries(attrs)) el.setAttribute(key,value);
  chart.append(el);
  return el;
}
function draw() {
  if (!samples) return;
  const rounds = samples[scenario][edition.value];
  const current = Number(seek.value);
  const round = Math.floor((current - 1) / 12);
  const result = rounds[round];
  const n = (current - 1) % 12 + 1;
  const hits = result.hits.slice(0,n);
  byId('window').textContent = `Group ${round+1} / ${rounds.length}`;
  byId('position').textContent = `${current} / ${seek.max}`;
  chart.replaceChildren();
  const x = t => 46 + (t - result.hits[0][0]) / (result.hits[11][0] - result.hits[0][0]) * 442;
  const y = degrees => 86 - degrees * 3;
  for (const angle of [-20,-10,0,10,20]) {
    svg('path',{d:`M46 ${y(angle)}H489`,class:'gridline'});
    svg('text',{x:34,y:y(angle)+5,'text-anchor':'end'}).textContent = angle+'°';
  }
  for (const [tick] of result.hits) svg('path',{d:`M${x(tick)} 14V158`,class:'gridline'});
  for (const channel of [1,2]) {
    const cls = channel === 1 ? 'target' : 'aim';
    const points = hits.map(hit=>[x(hit[0]),y(hit[channel])].join(',')).join(' ');
    svg('polyline',{points,class:cls});
    for (const hit of hits)
      svg('circle',{cx:x(hit[0]),cy:y(hit[channel]),r:channel===1?5:3,class:cls});
  }
  const finished = n === 12;
  for (const [key,val,max] of [['locks',result.aligned,12],['changes',result.moving,11],['timing',result.regular,11]]) {
    byId(key).textContent = finished ? val+' / '+max : '…';
  }
  const state = finished ? result.verdict : 'RUNNING';
  byId('decision').dataset.state = state;
  if (byId('decision').textContent !== verdicts[state]) byId('decision').textContent = verdicts[state];
}
function stop() {
  clearInterval(timer);
  timer = null;
  play.setAttribute('aria-label','Play replay');
  play.querySelector('use').setAttribute('href','#play');
}
function selectReplay(name) {
  stop();
  scenario = name;
  for (const choice of choices) choice.setAttribute('aria-pressed', String(choice.dataset.sample===name));
  seek.max = edition.value === 'java' ? 24 : 36;
  seek.value = seek.max;
  draw();
}
choices.forEach(choice=>choice.addEventListener('click',()=>selectReplay(choice.dataset.sample)));
edition.addEventListener('change',()=>selectReplay(scenario));
seek.addEventListener('input',()=>{ stop(); draw(); });
play.addEventListener('click',()=>{
  if (!samples) return;
  if (timer !== null) { stop(); return; }
  if (seek.value === seek.max) seek.value = 1;
  draw();
  play.setAttribute('aria-label','Pause replay');
  play.querySelector('use').setAttribute('href','#pause');
  let dwell = 0;
  timer = setInterval(()=>{
    if (Number(seek.value) % 12 === 0 && dwell++ < 5) return;
    dwell = 0;
    seek.stepUp();
    draw();
    if (seek.value === seek.max) stop();
  },170);
});
data('/replays.json').then(result=>{ samples=result; selectReplay(scenario); }).catch(()=>{
  byId('decision').textContent = 'The replay could not load. Please refresh this page.';
});
