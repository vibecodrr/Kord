# Cloudflare routing

The Worker `kord-site` serves the plugin and static site. The working custom domain is [www.getkord.co.uk](https://www.getkord.co.uk). The route `getkord.co.uk/*` is also attached. It requires the apex record to be proxied by Cloudflare.

At initial deployment the apex returned [Cloudflare error 1034](https://developers.cloudflare.com/support/troubleshooting/http-status-codes/cloudflare-1xxx-errors/error-1034/). The API declined an apex custom domain with code 100117 because conflicting DNS records already exist. The existing Wrangler session can deploy Workers and routes but cannot edit these records.

## Connect the apex to the existing route

1. Open [DNS records for getkord.co.uk](https://dash.cloudflare.com/?to=/:account/getkord.co.uk/dns/records) and save a copy of the existing apex web records before editing. Keep mail, verification, subdomain and other unrelated records intact.
2. If the apex serves only the Kord website, point its web DNS at a proxied placeholder A record with name `@`, IPv4 address `192.0.2.0` and the orange cloud enabled. Resolve conflicting apex web records with the DNS owner. The Worker is the origin. Cloudflare documents this [originless configuration](https://developers.cloudflare.com/support/troubleshooting/http-status-codes/cloudflare-1xxx-errors/error-1034/).
3. After DNS updates, check both hosts. The route is already deployed. Run `node site/verify.mjs https://getkord.co.uk` and `node site/verify.mjs https://www.getkord.co.uk` from a release checkout after `node site/prepare.mjs`.
4. If another service controls the records, coordinate with its owner before replacing them. Keep using the working www address in the meantime.

For future migrations, Cloudflare also supports [custom domains](https://developers.cloudflare.com/workers/configuration/routing/custom-domains/). The current site uses a custom domain for www and a [Worker route](https://developers.cloudflare.com/workers/configuration/routing/routes/) for the apex.
