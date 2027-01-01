import { chromium } from '@playwright/test';
import { mkdir, readFile, writeFile } from 'node:fs/promises';
import path from 'node:path';

const base = process.env.MOOS_REVIEW_URL || 'http://127.0.0.1:19410';
const origin = new URL(base);
if (!['127.0.0.1', 'moos-site.moalfarras-moos.workers.dev'].includes(origin.hostname)) throw new Error('Review only the owned local or public MoOS host');
const directory = process.env.MOOS_REVIEW_OUTPUT || path.resolve('cloudflare/moos-site/.build/review');
const release = JSON.parse(await readFile(path.resolve('public/downloads/moos/latest-moos.json'), 'utf8'));
const themeCatalog = JSON.parse(await readFile(path.resolve('src/content/moos-themes.json'), 'utf8'));
await mkdir(directory, { recursive: true });
const options = { headless: true, chromiumSandbox: true };
if (process.env.MOOS_BROWSER_PATH) options.executablePath = process.env.MOOS_BROWSER_PATH;
const browser = await chromium.launch(options);
const results = [];
try {
  for (const locale of ['ar', 'en']) for (const width of [390, 768, 1440, 1920]) {
    const context = await browser.newContext({ viewport: { width, height: 900 }, reducedMotion: 'reduce' });
    const page = await context.newPage();
    const errors = [], requests = [], failures = [];
    page.on('pageerror', (error) => errors.push(error.message));
    page.on('console', (message) => { if (message.type() === 'error') errors.push(message.text()); });
    page.on('request', (request) => requests.push(request.url()));
    page.on('response', (response) => { if (response.status() >= 400) failures.push({ url: response.url(), status: response.status() }); });
    const response = await page.goto(`${base}/${locale}/`, { waitUntil: 'networkidle' });
    if (response.status() !== 200) throw new Error('Page did not load');
    await page.evaluate(() => document.fonts.ready);
    const height = await page.evaluate(() => document.documentElement.scrollHeight);
    for (let y = 0; y < height; y += 700) {
      await page.evaluate((position) => window.scrollTo({top: position, behavior: 'instant'}), y);
      await page.waitForTimeout(200);
    }
    // Scroll requests lazy images, but loading can outlive the last scroll.
    // Wait for completion without treating failed images as valid.
    await page.waitForFunction(() => [...document.images].every(image => image.complete),
      undefined, {timeout: 15000});
    const state = await page.evaluate(() => ({
      lang: document.documentElement.lang,
      dir: document.documentElement.dir,
      viewport: innerWidth,
      contentWidth: document.documentElement.scrollWidth,
      missingImages: [...document.images].filter((image) => !image.complete || !image.naturalWidth).map((image) => image.src),
      imageCount: document.images.length,
      fontStatus: document.fonts.status,
      downloadLinks: [...document.querySelectorAll('a[href]')].map((a) => a.href).filter((url) => url.includes('moos-offline.iso')),
      isoVersion: document.querySelector('.mo3-iso .mo3-release strong')?.textContent,
      commands: [...document.querySelectorAll('code')].map((code) => code.textContent),
      installationLinks: [...document.querySelectorAll('a[href]')].map((a) => a.href).filter((url) => url.includes('/downloads/moos/installation')),
      themeCards: Object.fromEntries([...document.querySelectorAll('#themes [data-theme-id]')].map((item) => [item.dataset.themeId, item.querySelector('figcaption')?.textContent])),
    }));
    const unexpected = requests.filter((url) => ![origin.hostname, 'i.ytimg.com'].includes(new URL(url).hostname));
    if (state.lang !== locale || state.dir !== (locale === 'ar' ? 'rtl' : 'ltr') || state.contentWidth > width || state.missingImages.length || errors.length || failures.length || unexpected.length) {
      throw new Error(JSON.stringify({ locale, width, state, errors, failures, unexpected }));
    }
    const isoLinks = [release.iso.url, release.iso.signatureUrl, release.iso.checksumUrl];
    if (state.isoVersion !== release.iso.version || !isoLinks.every((url) => state.downloadLinks.includes(url)) ||
        state.downloadLinks.some((url) => !isoLinks.includes(url))) throw new Error('ISO version or direct verification links disagree with the release');
    const guidePath = locale === 'ar' ? '/downloads/moos/installation' : '/downloads/moos/installation-en';
    const guideSections = ['nvidia', 'cloud', 'arm', 'desktop'];
    if (Object.keys(state.themeCards).length !== themeCatalog.themes.length ||
        themeCatalog.themes.some((theme) => state.themeCards[theme.id] !== theme[locale])) throw new Error('Public themes disagree with the official names');
    if (state.commands.some((command) => /bootc switch|system-reinstall-bootc/.test(command)) ||
        !state.installationLinks.some((url) => url.endsWith(guidePath)) ||
        !guideSections.every((id) => state.installationLinks.some((url) => url.endsWith(`${guidePath}#${id}`)))) throw new Error('Unqualified conversion command or missing localized guidance');
    await page.evaluate(() => window.scrollTo(0, 0));
    await page.screenshot({ path: path.join(directory, `${locale}-${width}.png`), fullPage: width === 390 });
    await page.keyboard.press('Tab');
    if (await page.evaluate(() => document.activeElement?.textContent?.trim()) !== (locale === 'ar' ? 'تخطّ إلى المحتوى' : 'Skip to content')) throw new Error('Skip link is not keyboard accessible');
    results.push({ locale, width, ...state, errors, failures, unexpected, requests: [...new Set(requests)], screenshot: `${locale}-${width}.png` });
    await context.close();
  }
  const context = await browser.newContext({ viewport: { width: 1440, height: 900 }, reducedMotion: 'no-preference' });
  const page = await context.newPage();
  const errors = [];
  page.on('pageerror', (error) => errors.push(error.message));
  await page.goto(`${base}/ar/`, { waitUntil: 'networkidle' });
  await page.waitForTimeout(1100);
  await page.locator('a[href="/en/"]').click();
  await page.waitForLoadState('networkidle');
  if (await page.locator('html').getAttribute('lang') !== 'en' || errors.length) throw new Error('Language switch failed');
  await context.close();
  const guideResults = [];
  for (const locale of ['ar', 'en']) for (const width of [320, 390, 1440]) {
    const guideContext = await browser.newContext({ viewport: { width, height: 760 }, javaScriptEnabled: false });
    const guide = await guideContext.newPage();
    guide.setDefaultTimeout(7500);
    const failedRequests = [];
    guide.on('response', (res) => { if (res.status() >= 400) failedRequests.push(res.url()); });
    const guideUrl = `${base}/downloads/moos/installation${locale === 'en' ? '-en' : ''}`;
    const response = await guide.goto(guideUrl);
    const state = await guide.evaluate(() => {
      const chooser = document.querySelector('.mo3-guide-picker');
      const cover = document.querySelector('.mo3-guide-cover');
      return {
        lang: document.documentElement.lang,
        dir: document.documentElement.dir,
        width: innerWidth,
        contentWidth: document.documentElement.scrollWidth,
        sections: ['desktop', 'arm', 'cloud', 'nvidia', 'remote', 'update'].every((id) => document.getElementById(id)),
        sectionLinks: [...document.querySelectorAll('a[href^="#"]')].every((link) => document.getElementById(link.hash.slice(1))),
        visibleChoices: chooser.getBoundingClientRect().bottom <= innerHeight,
        pickerAboveCover: chooser.getBoundingClientRect().bottom < cover.getBoundingClientRect().top,
        styles: [...document.querySelectorAll('link[rel="stylesheet"]')].map((link) => link.href),
      };
    });
    if (response.status() !== 200 || state.lang !== locale || state.dir !== (locale === 'ar' ? 'rtl' : 'ltr') ||
        state.contentWidth > width || !state.sections || !state.sectionLinks || !state.visibleChoices ||
        (width < 651 && !state.pickerAboveCover) ||
        !state.styles.some((url) => /\/assets\/site-[0-9a-f]{16}\.css$/.test(url)) || failedRequests.length) {
      throw new Error(JSON.stringify({ guideUrl, state, failedRequests }));
    }
    if (await guide.locator('main > section:visible').count()) throw new Error('Unselected setup instructions are visible');
    await guide.screenshot({ path: path.join(directory, `installation-${locale}-${width}.png`) });
    for (const id of ['desktop', 'arm', 'cloud']) {
      await guide.locator(`#choose-setup a[href="#${id}"]`).click();
      await guide.waitForURL(`${guideUrl}#${id}`);
      const visibleSection = guide.locator('main > section:visible');
      if (await visibleSection.count() !== 1 || await visibleSection.getAttribute('id') !== id) {
        throw new Error(`The selected ${id} setup must be the only visible section`);
      }
      if (id === 'arm') {
        if (width === 390 || width === 1440) {
          await guide.screenshot({ path: path.join(directory, `oracle-${locale}-${width}.png`) });
        }
        const fields = await guide.locator('.mo3-guide-fields dd').allTextContents();
        if (fields.join('|') !== 'Linux|QCOW2|Paravirtualized') throw new Error('Oracle import settings changed');
        await guide.locator('a[href="#arm-password"]').click();
        await guide.locator('#arm-password').waitFor({ state: 'visible' });
      }
      if (id === 'cloud') {
        const installer = await guide.locator('#cloud a.st-btn--primary').getAttribute('href');
        const commands = await guide.locator('#cloud ol pre').first().textContent();
        if (!/^https:\/\/raw\.githubusercontent\.com\/moalfarras-sys\/moos-image\/[0-9a-f]{40}\/scripts\/install-moos-cloud\.sh$/.test(installer) ||
            !commands?.includes(installer) || !commands.includes('sudo bash install-moos-cloud.sh /dev/vdb moos.pub') ||
            await guide.evaluate(() => document.documentElement.scrollWidth > innerWidth)) {
          throw new Error('Fresh Cloud installation guide has an invalid installer, target, key or layout');
        }
        if (width === 390 || width === 1440) {
          await guide.locator('#cloud .mo3-guide-section-head img').evaluate((image) => image.decode());
          await guide.screenshot({ path: path.join(directory, `cloud-${locale}-${width}.png`) });
        }
        await guide.locator('#cloud details summary').click();
        const update = guide.locator('#cloud details[open] pre');
        if (!(await update.isVisible()) || !(await update.textContent()).includes('moos-auto-update.service')) {
          throw new Error('Cloud existing-server update guidance failed');
        }
      }
      await guide.locator(`#${id} a[href="#choose-setup"]`).click();
      await guide.waitForURL(`${guideUrl}#choose-setup`);
    }
    await guide.locator('.mo3-guide-bar a[hreflang]').click();
    if (await guide.locator('html').getAttribute('lang') !== (locale === 'ar' ? 'en' : 'ar')) throw new Error('Guide language link failed');
    guideResults.push({ locale, ...state });
    await guideContext.close();
  }
  const guideContext = await browser.newContext({ viewport: { width: 390, height: 760 } });
  const guide = await guideContext.newPage();
  const legacyFragments = ['desktop', 'arm', 'arm-password', 'cloud', 'remote'];
  for (const id of legacyFragments) {
    const url = `${base}/downloads/moos/installation#${id}`;
    await guide.goto(url);
    await guide.waitForLoadState('networkidle');
    if (guide.url() !== url || await guide.locator('html').getAttribute('lang') !== 'ar') {
      throw new Error(`The Arabic ${id} link changed the language`);
    }
    await guide.locator(`#${id}`).waitFor({ state: 'visible' });
  }
  for (const id of legacyFragments) {
    await guide.goto(`${base}/downloads/moos/installation.html#${id}-en`);
    await guide.waitForURL(`${base}/downloads/moos/installation-en#${id}`);
    await guide.locator(`#${id}`).waitFor({ state: 'visible' });
  }
  await guideContext.close();
  // Actual Worker policy, response headers and immutable script bytes.
  const head = await fetch(`${base}/api/os/download?type=iso`, { method: 'HEAD', redirect: 'manual' });
  const signature = await fetch(`${base}/api/os/download?type=iso&asset=signature`, { redirect: 'manual' });
  const unknown = await fetch(`${base}/api/os/download?type=invalid`);
  const post = await fetch(`${base}/api/os/download?type=iso`, { method: 'POST' });
  const script = await fetch(`${base}/downloads/moos/moos-install.sh`);
  const local = await readFile(path.resolve('public/downloads/moos/moos-install.sh'));
  if (head.status !== 307 || !head.headers.get('location')?.endsWith('moos-offline.iso') || signature.status !== 307 || !signature.headers.get('location')?.endsWith('.sig') || unknown.status !== 400 || post.status !== 405 || script.status !== 200 || !Buffer.from(await script.arrayBuffer()).equals(local)) throw new Error('Actual Worker/script contract failed');
  const receipt = { checkedAt: new Date().toISOString(), base, results, languageClick: true,
    workerHead: head.status, signatureRedirect: signature.status, unknown: unknown.status, post: post.status,
    scriptBytesMatch: true, noVercelRequests: true, installationGuide: guideResults, legacyFragments, scope: 'Actual Chromium on the independent static assets and local/real Worker; not other projects, real OS installation or a complete YouTube playback test.' };
  await writeFile(path.join(directory, 'receipt.json'), JSON.stringify(receipt, null, 2));
  console.log(JSON.stringify({ checkedAt: receipt.checkedAt, base, views: results.length, guides: guideResults.length, legacyFragments: legacyFragments.length, noVercelRequests: true, languageClick: true, workerAndScript: 'PASS' }));
} finally { await browser.close(); }
