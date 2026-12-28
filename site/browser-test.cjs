// Run after site/prepare.mjs with playwright-core and its Chromium installed.
// The default serves only files from ./public. Use --live for the deployed site.
const { chromium } = require('playwright-core');
const assert = require('node:assert/strict');
const path = require('node:path');
const fs = require('node:fs');
const data = require('./public/checks.json');

async function check() {
  const browser = await chromium.launch({headless:true});
  try {
    const live = process.argv.includes('--live');
    const p = await browser.newPage({ reducedMotion:'reduce', permissions:['clipboard-write','clipboard-read'] });
    p.setDefaultTimeout(7000);
    const errors = [];
    p.on('pageerror', e=>errors.push(e.message));
    p.on('response', r=>{ if (r.status() >= 400) errors.push(r.url()); });
    if (!live) await p.route('https://getkord.co.uk/**', async route => {
      const root = path.resolve(__dirname,'public');
      const name = new URL(route.request().url()).pathname;
      const file = path.join(root,name === '/' ? 'index.html' : name);
      if (file.startsWith(root + path.sep) && fs.existsSync(file)) return route.fulfill({path:file});
      return route.fulfill({status:404});
    });
    await p.goto(live ? 'https://www.getkord.co.uk/' : 'https://getkord.co.uk/');
    assert.equal(p.url(),'https://getkord.co.uk/');
    await p.locator('#checks summary').first().waitFor();
    await p.waitForSelector('#decision[data-state="HOLD"]');
    await p.evaluate(()=>document.fonts.ready);
    for (const width of [320,375,390,600,768,820,1024,1280,1440]) {
      await p.setViewportSize({width,height:850});
      const overflow = await p.evaluate(()=>document.documentElement.scrollWidth - innerWidth);
      assert.equal(overflow,0,'Overflow at '+width);
    }
    console.log('OK 9 viewport widths');
    const names = [];
    while (true) {
      names.push(...await p.locator('.check-name').allTextContents());
      if (await p.isDisabled('#next')) break;
      await p.click('#next');
      assert.ok(names.length<=data.length);
    }
    assert.deepEqual(names,data.map(row=>row.name));
    await p.click('#prev');
    assert.equal(await p.isDisabled('#next'),false);
    await p.keyboard.press('/');
    assert.equal(await p.evaluate(()=>document.activeElement.id),'searchChecks');
    await p.fill('#searchChecks','Free-cam');
    assert.equal(await p.textContent('.check-name'),'Freecam interactions');
    await p.fill('#searchChecks','nonsense123');
    assert.equal(await p.textContent('#count'),'No matching checks');
    await p.click('#reset');
    await p.click('[data-category=Combat]');
    await p.selectOption('#response','Block');
    assert.equal(await p.inputValue('#group'),'Combat');
    assert.equal(await p.textContent('.check-name'),'PvP bots');
    await p.locator('#checks summary').first().click();
    assert.equal(await p.textContent('#checks details[open] code'),'PvPBot');
    await p.click('#reset');
    await p.fill('#searchChecks','ore esp');
    await p.click('#checks summary');
    assert.equal(await p.getAttribute('#checks details[open] a','href'),'/downloads/overworld-anti-xray.yml');
    console.log('OK all '+names.length+' entries, aliases, category, response and details');
    const verdict = () => p.getAttribute('#decision','data-state');
    for (const edition of ['java','bedrock']) {
      await p.selectOption('#edition',edition);
      for (const [scenario,expected] of [['duel','NONE'],['tracking','AIM_REVIEW'],['bot','HOLD']]) {
        await p.click('[data-sample='+scenario+']');
        assert.equal(await verdict(),expected);
        assert.equal(await p.locator('#chart circle').count(),24);
      }
      assert.equal(await p.inputValue('#scrubber'),edition==='java'?'24':'36');
      await p.locator('#scrubber').evaluate(el=>{el.value=12; el.dispatchEvent(new Event('input'));});
      assert.equal(await verdict(),'BOT_REVIEW');
      await p.locator('#scrubber').evaluate(el=>{el.value=24; el.dispatchEvent(new Event('input'));});
      assert.equal(await verdict(),edition==='java'?'HOLD':'BOT_REVIEW');
    }
    await p.click('[data-sample=bot]');
    await p.click('#playReplay');
    await p.waitForSelector('#decision[data-state="RUNNING"]');
    await p.click('#playReplay');
    assert.equal(await p.getAttribute('#playReplay','aria-label'),'Play replay');
    console.log('OK six scored replays, scrubber and playback');
    await p.setViewportSize({width:375,height:812});
    await p.click('.menu');
    await p.click('#links a[href="#crossplay"]');
    assert.equal(await p.getAttribute('.menu','aria-expanded'),'false');
    await p.click('#crossplay [data-copy]');
    await p.waitForFunction(()=>document.querySelector('#notice').textContent.length>0);
    assert.equal(await p.evaluate(()=>navigator.clipboard.readText()),'node kord-crossplay.mjs');
    const broken = await p.evaluate(()=>[...document.querySelectorAll('a[href^="#"]')].map(a=>a.hash).filter(h=>!document.getElementById(h.slice(1))));
    assert.deepEqual(broken,[]);
    assert.deepEqual(errors,[]);
    console.log('OK mobile navigation, links and installation command');
  } finally {
    await browser.close();
  }
}
check().catch(e=>{console.error(e);process.exitCode=1;});
