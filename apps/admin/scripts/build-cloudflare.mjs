import { spawnSync } from 'node:child_process';
import { existsSync, renameSync } from 'node:fs';
import { fileURLToPath } from 'node:url';

// Next traces shared packages from the workspace root. OpenNext infers that
// same root from the nearest lockfile. Keep the per-app Vercel lock intact.
process.chdir(fileURLToPath(new URL('../', import.meta.url)));
const lock = 'package-lock.json';
const saved = '.cloudflare-package-lock.json';
if (!existsSync('../../package-lock.json') || existsSync(saved)) {
  throw new Error('Check the workspace lock and restore any interrupted Cloudflare build first.');
}
const isolate = existsSync(lock);
if (isolate) renameSync(lock, saved);
try {
  const cli = fileURLToPath(new URL('../../../node_modules/.bin/opennextjs-cloudflare', import.meta.url));
  const child = spawnSync(cli, ['build', ...process.argv.slice(2)], { stdio: 'inherit' });
  if (child.error) throw child.error;
  process.exitCode = child.status ?? 1;
} finally {
  if (isolate) {
    if (existsSync(lock)) throw new Error('Unexpected lockfile created during build. Original retained in ' + saved);
    renameSync(saved, lock);
  }
}
