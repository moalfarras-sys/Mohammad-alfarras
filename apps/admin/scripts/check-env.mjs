// Run against the exact private JSON supplied to Wrangler. Never print values.
import { readFileSync } from 'node:fs';

const [file, mode, ...extra] = process.argv.slice(2);
if (!file) throw new Error('Provide the private Worker secrets JSON path');
let env;
try {
  env = JSON.parse(readFileSync(file, 'utf8'));
} catch {
  throw new Error('Cannot read private Worker configuration');
}
const required = [
  'ADMIN_SESSION_SECRET', 'CMS_REVALIDATE_SECRET', 'SUPABASE_SERVICE_ROLE_KEY',
  'NEXT_PUBLIC_SUPABASE_URL', 'NEXT_PUBLIC_WEB_APP_URL',
];
const mail = ['SMTP_HOST', 'SMTP_USER', 'SMTP_PASS'];
if (extra.length || (mode !== undefined && mode !== '--without-mail')) throw new Error('Unknown deployment option');
if (mode !== '--without-mail' || mail.some(key => Object.hasOwn(env ?? {}, key))) required.push(...mail);
else console.warn('Mail delivery is not configured for this deployment.');
const valid = value => typeof value === 'string' && value.trim() && !value.includes('[SENSITIVE]');
if (!env || typeof env !== 'object' || Array.isArray(env) ||
    !Object.values(env).every(valid) || !required.every(key => valid(env[key])) ||
    !(valid(env.ADMIN_EMAIL) || valid(env.ADMIN_ALLOWLIST)) ||
    !(valid(env.ADMIN_PASSWORD) || valid(env.ADMIN_PASSWORD_HASH)) ||
    !(valid(env.NEXT_PUBLIC_SUPABASE_ANON_KEY) || valid(env.NEXT_PUBLIC_SUPABASE_PUBLISHABLE_KEY) ||
      valid(env.NEXT_PUBLIC_SUPABASE_PUBLISHABLE_DEFAULT_KEY)) ||
    env.CMS_REVALIDATE_SECRET === env.ADMIN_SESSION_SECRET ||
    !/^https:\/\/moalfarras\.de\/?$/.test(env.NEXT_PUBLIC_WEB_APP_URL)) {
  throw new Error('Refusing admin deployment with missing, redacted, or inconsistent settings');
}
console.log('Admin configuration present. Verify access before enabling its route.');
