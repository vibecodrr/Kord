import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { createHash } from 'node:crypto';

const base = new URL(process.argv[2] ?? 'https://getkord.co.uk');
if (['getkord.co.uk','www.getkord.co.uk'].includes(base.hostname)) {
  for (const origin of ['http://getkord.co.uk','http://www.getkord.co.uk','https://www.getkord.co.uk']) {
    const path = '/downloads/Kord-0.2.0.jar?ref=kord%20test';
    const res = await fetch(origin + path,{method:'HEAD',redirect:'manual',signal:AbortSignal.timeout(15000)});
    assert.equal(res.status,308,origin + ' did not redirect permanently');
    assert.equal(res.headers.get('location'),'https://getkord.co.uk' + path);
    console.log('OK 308', origin);
  }
}
const files = ['index.html', 'style.css', 'site.js', 'explore.js', 'checks.json', 'replays.json', 'island.svg', 'kord.svg',
  'fonts/dm-sans.woff2', 'fonts/space-grotesk.woff2',
  'fonts/dm-sans-OFL.txt', 'fonts/space-grotesk-OFL.txt',
  'downloads/config.yml', 'downloads/overworld-anti-xray.yml', 'downloads/kord-crossplay.mjs',
  'downloads/Kord-0.2.0.jar', 'downloads/Kord-0.2.0.jar.sha256'];
const digest = data => createHash('sha256').update(data).digest('hex');
for (const file of files) {
  const url = new URL(file === 'index.html' ? '/' : '/' + file, base);
  const res = await fetch(url, {signal: AbortSignal.timeout(15000)});
  assert.equal(res.status, 200, url.href + ' returned HTTP ' + res.status);
  const expected = readFileSync(new URL('./public/' + file, import.meta.url));
  const received = Buffer.from(await res.arrayBuffer());
  assert.equal(digest(received), digest(expected), 'Unexpected file at ' + url.href);
  if (file.startsWith('downloads/')) assert.match(res.headers.get('content-disposition') || '', /attachment/);
  console.log('OK', file);
}
const missing = await fetch(new URL('/kord-missing-page-check',base), {signal: AbortSignal.timeout(15000)});
assert.equal(missing.status, 404);
console.log('OK 404');
