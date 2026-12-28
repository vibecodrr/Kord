import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { createHash } from 'node:crypto';

const base = new URL(process.argv[2] ?? 'https://www.getkord.co.uk');
const files = ['index.html', 'style.css', 'site.js', 'island.svg', 'kord.svg',
  'fonts/dm-sans.woff2', 'fonts/space-grotesk.woff2',
  'fonts/dm-sans-OFL.txt', 'fonts/space-grotesk-OFL.txt',
  'downloads/config.yml', 'downloads/kord-crossplay.mjs', 'downloads/Kord-0.1.0.jar', 'downloads/Kord-0.1.0.jar.sha256'];
const digest = data => createHash('sha256').update(data).digest('hex');
for (const file of files) {
  const url = new URL(file === 'index.html' ? '/' : '/' + file, base);
  const res = await fetch(url, {signal: AbortSignal.timeout(15000)});
  assert.equal(res.status, 200, url.href + ' returned HTTP ' + res.status);
  const expected = readFileSync(new URL('./public/' + file, import.meta.url));
  const received = Buffer.from(await res.arrayBuffer());
  assert.equal(digest(received), digest(expected), 'Unexpected file at ' + url.href);
  if (file.endsWith('.jar')) assert.match(res.headers.get('content-disposition') || '', /attachment/);
  console.log('OK', file);
}
const missing = await fetch(new URL('/kord-missing-page-check',base), {signal: AbortSignal.timeout(15000)});
assert.equal(missing.status, 404);
console.log('OK 404');
