# Cloudflare routing

[https://getkord.co.uk](https://getkord.co.uk) is the canonical website. Both hostnames reach the `kord-site` Worker. The apex uses a [Worker route](https://developers.cloudflare.com/workers/configuration/routing/routes/) over a proxied DNS record. The www hostname uses a [custom domain](https://developers.cloudflare.com/workers/configuration/routing/custom-domains/). Keep both connected for existing bookmarks and download links.

[worker.mjs](../site/worker.mjs) runs before assets. Requests for www and HTTP go directly to the HTTPS apex with a permanent 308. It copies the path and query onto a fixed destination, including paths beginning with two slashes. Local previews and HTTPS apex requests use the asset binding.

## Build and deploy

Use the [build instructions](../README.md#build-and-verify) first. From the repository root, use a Cloudflare account authorised for the zone and Worker.

```sh
node --test site/worker.test.mjs
node site/prepare.mjs --with-archive
npx wrangler@4.175.0 deploy --config site/wrangler.json
node site/verify.mjs
node site/verify.mjs https://www.getkord.co.uk
```

The archive option keeps the 0.1.0 download and checksum working. A fresh checkout retrieves the previous JAR from the site and compares it against its pinned digest. If unavailable, put the [previous release](https://github.com/vibecodrr/Kord/releases/tag/v0.1.0) JAR into `site/public/downloads/` first.

Both verification commands check redirects with a query string, compare public page assets and downloads with their local SHA-256 digests, check attachment headers and confirm that a missing page returns 404. Allow for asset propagation before investigating a mismatch. See [validation](validation.md) for browser tests. Keep API credentials out of the repository and the public directory.
