# Public site on Cloudflare

Install workspace dependencies from the repository root with npm ci. Use the root
lock for the production adapter. The app lock stays available for independent
checks and the existing Vercel deployment. Do not run package installation during
the Cloudflare build. An interrupted wrapper may leave the original app lock as
apps/web/.cloudflare-package-lock.json. Verify the file and restore its original
name before proceeding.

Run npm run verify:web and npm run verify:admin, then run the following from the root.

```sh
node --test apps/web/cloudflare/site-download.test.mjs apps/web/cloudflare/moos-downloads/worker.test.mjs
npm --prefix apps/web run build:cloudflare
(cd apps/web && ../../node_modules/.bin/wrangler deploy --dry-run)
```

The current adapter reads middleware.js.nft.json for Node middleware while Next
emits proxy.js.nft.json. Use the edge-compatible locale middleware until the
adapter can trace proxy.ts. Verify root redirection, both locales, TV short links,
product and activation pages, app metadata and download routes on workerd.
OpenNext keeps the original image when the optional Images binding is absent.

The moalfarras-web configuration routes the apex and www to production.
The www redirect retains the path and query on HTTPS. No public preview is enabled.
Deploy from apps/web with ../../node_modules/.bin/wrangler deploy --keep-vars
after checking the account, public build values, dry run and secret names.
Confirm the two exact routes, both languages, application config and download
redirects from the edge. For rollback, restore the previous verified Worker
version or remove only these two routes after validating the fallback origin.
Keep proxied DNS, Google MX, TXT and the separate admin hostname intact.

Automatic Git deployments are disabled only for the apps/web Vercel project.
The previous report endpoint refused requests without CRON_SECRET. No schedule
is provisioned here. Inspect the old deployment for remaining cron invocations
before enabling a replacement with explicit approval for outbound email.
Configure the web app's own runtime secrets using the provider's private process.
Exclude Vercel deployment tokens. Rebuild with the correct public environment.
Check database TLS, session and activation continuity, rate limiting, uploads,
outbound mail and the existing report schedule before retiring the old origin.
Use a single scheduler. Maintain the independent admin and dashboard origins.
Match the full DNS export including mail and verification records. Keep rollback
available while checking TLS, both hostnames, response headers and origin traffic.

The site delegates the release endpoints to moos-site with manual redirects.
Always verify a 307 with no ISO body and a resumed range on moos-downloads.
The download, static guide and football workers retain separate configurations.
Never deploy one of them using the web app's default Wrangler configuration.
