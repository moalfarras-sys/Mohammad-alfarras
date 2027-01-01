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

The configuration intentionally has no public hostname while migration is
pending. A Wrangler deployment of this configuration alone does not move the
admin hostname. Keep workers.dev and preview URLs off. Check the account, then
provision the private Worker and its validated secrets. A Vercel export with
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
