# Admin deployment

Build from the root workspace lock with Node 24 and the existing OpenNext
and Wrangler versions installed by npm ci. Supply only the matching public
Supabase and site settings at build time. Keep private settings outside Git
and outside the build. Do not install packages while the adapter temporarily
moves an app lock. An interrupted build can leave .cloudflare-package-lock.json
in the app directory. Compare it to the tracked lock before restoring it.

```sh
npm run verify:production
npm --prefix apps/admin run build:cloudflare
cd apps/admin
../../node_modules/.bin/wrangler deploy --dry-run
node scripts/check-env.mjs "$PRIVATE_ADMIN_JSON"
```

The configuration publishes the exact admin.moalfarras.de route. For a
private first deployment omit routes from a temporary config in this directory.
Keep workers.dev and preview URLs off. Both applications use CMS_DB with
Hyperdrive origin TLS verify-full and caching off. Private settings stay in
Worker secrets. Use --keep-vars on deploy. Only pass --without-mail to
check-env when all SMTP credentials are absent and email is explicitly
out of service. Partial mail credentials fail validation.
A Vercel export with
masked entries cannot supply those values. Verify login, sign-out, rejected
unauthenticated requests, Supabase roles and authenticated access to the
website and both player editions. Verify PC installer and portable links.
Use a separate shared CMS_REVALIDATE_SECRET on admin and web. Preserve the
existing application encryption key and never reuse it as a new session key.

Use the exact proxied admin.moalfarras.de/* route only after validation.
Keep the existing origin as rollback until a real authorized editor save
and public readback work. Disable admin Git builds only after acceptance.
To revert, remove only the admin route. Keep DNS and mail unchanged.
Record any API route exclusions before a public site deployment. Preserve
each until its backend has working credentials, then test the Worker before
removing that exception. A public configuration response may come from
the bundled release list and does not prove a database write.
