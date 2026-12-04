/** Export existing product artwork and native SVG layouts; no fabricated app screenshots. */
import { readFile, mkdir, writeFile } from 'node:fs/promises';
import { resolve, join } from 'node:path';
import { fileURLToPath } from 'node:url';
import sharp from 'sharp';

const repo = fileURLToPath(new URL('../', import.meta.url));
const destination = resolve(process.argv[2] ?? join(repo, 'artifacts/google-play/graphics'));
const source = (path) => join(repo, path);
const classicArt = 'apps/moplayer-android/app/src/main/res/drawable/moplayer_logo_transparent_v1_full.png';
const proArt = 'apps/moplayer-pro-android/app/src/main/res/drawable-nodpi/baner_tv.png';
const dataImage = async (path) => `data:image/png;base64,${(await readFile(source(path))).toString('base64')}`;
const proBanner = (await readFile(source('docs/google-play/branding/pro-tv-banner.svg'), 'utf8'))
  .replace('__PRO_BANNER__', await dataImage(proArt));
for (const [product, art, accent, name, label] of [
  ['classic', classicArt, '#78b5ff', 'MoPlayer', 'Your sources. A familiar TV experience.'],
  ['pro', proArt, '#ffad67', 'MoPlayer Pro', 'Your library. Your screen. Your player.'],
]) {
  const folder = join(destination, product);
  await mkdir(folder, { recursive: true });
  const image = await dataImage(art);
  if (product === 'classic') {
    await sharp(source(art)).resize(512, 512).ensureAlpha().png().toFile(join(folder, 'icon.png'));
    await sharp(source('apps/moplayer-android/app/src/main/res/drawable-nodpi/app_banner.png')).removeAlpha().png().toFile(join(folder, 'tv-banner.png'));
  } else {
    // The store uses the full mark; the adaptive launcher foreground has extra mask-safe space.
    const foreground = await dataImage('apps/moplayer-pro-android/app/src/main/res/drawable-nodpi/ic_launcher_polished.png');
    await sharp(Buffer.from(`<svg xmlns="http://www.w3.org/2000/svg" xmlns:xlink="http://www.w3.org/1999/xlink" width="512" height="512"><rect width="512" height="512" fill="#0a0908"/><image width="512" height="512" xlink:href="${foreground}"/></svg>`))
      .ensureAlpha().png().toFile(join(folder, 'icon.png'));
    await sharp(Buffer.from(proBanner)).resize(320, 180).removeAlpha().png().toFile(join(folder, 'tv-banner.png'));
    // Play's TV listing banner is distinct from the smaller Android launcher asset.
    await sharp(Buffer.from(proBanner)).resize(1280, 720).removeAlpha().png().toFile(join(folder, 'tv-store-banner.png'));
  }
  const feature = `<svg xmlns="http://www.w3.org/2000/svg" xmlns:xlink="http://www.w3.org/1999/xlink" width="1024" height="500">
    <defs><linearGradient id="shade"><stop stop-color="#070e1c"/><stop offset="1" stop-color="#070e1c" stop-opacity="0.15"/></linearGradient></defs>
    <rect width="1024" height="500" fill="#070e1c"/>
    <image x="430" y="0" width="594" height="500" preserveAspectRatio="xMidYMid slice" xlink:href="${image}"/>
    <rect width="1024" height="500" fill="url(#shade)"/>
    <rect x="56" y="128" width="44" height="4" rx="2" fill="${accent}"/>
    <text x="56" y="217" fill="#ffffff" font-size="56" font-family="DejaVu Sans, sans-serif" font-weight="700">${name}</text>
    <text x="58" y="270" fill="${accent}" font-size="21" font-family="DejaVu Sans, sans-serif">${label}</text>
    <text x="58" y="326" fill="#d2dbea" font-size="18" font-family="DejaVu Sans, sans-serif">Android TV · Google TV · Android</text>
    <text x="58" y="404" fill="#bdc9da" font-size="16" font-family="DejaVu Sans, sans-serif">Player only. No channels or content included.</text>
  </svg>`;
  await sharp(Buffer.from(feature)).removeAlpha().png().toFile(join(folder, 'feature-graphic.png'));
  const entries = [];
  for (const filename of ['icon.png', 'tv-banner.png', 'feature-graphic.png', ...(product === 'pro' ? ['tv-store-banner.png'] : [])]) {
    const metadata = await sharp(join(folder, filename)).metadata();
    entries.push({ filename, width: metadata.width, height: metadata.height, alpha: metadata.hasAlpha });
  }
  await writeFile(join(folder, 'graphics.json'), JSON.stringify(entries, null, 2) + '\n');
  console.log(product, entries);
}
if (process.argv.includes('--write-tv-banner')) {
  await sharp(Buffer.from(proBanner)).resize(640, 360).removeAlpha().png()
    .toFile(source('apps/moplayer-pro-android/app/src/main/res/drawable-nodpi/tv_launcher_banner.png'));
}
