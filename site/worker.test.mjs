import { test } from 'node:test';
import assert from 'node:assert/strict';
import worker from './worker.mjs';

const env = { ASSETS: { fetch: req => new Response(req.url) } };
for (const origin of ['http://getkord.co.uk', 'http://www.getkord.co.uk', 'https://www.getkord.co.uk']) {
  test('Permanent canonical redirect from ' + origin, async () => {
    for (const path of ['/', '/downloads/Kord-0.1.0.jar?from=github', '/checks?q=aim%20assist', '//example.net/a']) {
      const resp = await worker.fetch(new Request(origin + path), env);
      assert.equal(resp.status, 308);
      assert.equal(resp.headers.get('location'), 'https://getkord.co.uk' + path);
    }
  });
}
test('Never redirects the canonical site or local preview', async () => {
  for (const url of ['https://getkord.co.uk/', 'http://localhost:8787/checks']) {
    const r = await worker.fetch(new Request(url), env);
    assert.equal(r.status, 200);
    assert.equal(await r.text(), url);
  }
});
