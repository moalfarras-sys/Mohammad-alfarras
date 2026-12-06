/** Compose marketing graphics around unchanged, real app captures. No invented UI. */
import {readFile, mkdir, writeFile} from 'node:fs/promises';
import {resolve, join} from 'node:path';
import {createRequire} from 'node:module';
const requireWeb=createRequire(new URL('../apps/web/package.json',import.meta.url));
const {chromium}=requireWeb('@playwright/test');

const root=process.cwd();
const base=join(root,'artifacts/google-play/pro-2026-11-12');
const out=join(base,'marketing/visual-v2');
await mkdir(out,{recursive:true});
const data=async (p,mime='image/png')=>`data:${mime};base64,${(await readFile(p)).toString('base64')}`;
const icon=await data(join(base,'submission/shared/icon.png'));
const fontRoot=join(root,'apps/moplayer-pro-android/app/src/main/res/font');
const manrope=await data(join(fontRoot,'manrope_bold.ttf'),'font/ttf');
const cairo=await data(join(fontRoot,'cairo_bold.ttf'),'font/ttf');
const browser=await chromium.launch({headless:true,...(process.env.PLAYWRIGHT_CHROMIUM_EXECUTABLE?{executablePath:process.env.PLAYWRIGHT_CHROMIUM_EXECUTABLE}:{})});
try {
 for(const lang of ['en','ar']) {
  const image=await data(join(base,`screenshots/visual-v2/tv/pro-movies-${lang}.png`));
  const ar=lang==='ar';
  const page=await browser.newPage({viewport:{width:1024,height:500},deviceScaleFactor:1});
  const html=`<!doctype html><html><meta charset="utf-8"><style>
  @font-face{font-family:Brand;src:url('${manrope}')}@font-face{font-family:Arabic;src:url('${cairo}')}
  *{box-sizing:border-box}body{margin:0;background:#0b0c0e;color:#f8f6f3;font-family:Brand,Arabic,sans-serif;width:1024px;height:500px;overflow:hidden}
  .glow{position:absolute;inset:0;background:radial-gradient(ellipse at 80% 65%,#8b4f202b,transparent 65%)}
  .top{position:absolute;left:40px;top:29px;display:flex;gap:14px;align-items:center;font-size:25px;letter-spacing:-.7px}.top img{width:50px;height:50px;border-radius:12px}.top em{color:#ffa460;font-style:normal}
  .copy{position:absolute;left:48px;top:143px;width:343px}.copy.ar{direction:rtl;text-align:right;font-family:Arabic}
  h1{font-size:${ar?47:43}px;line-height:${ar?1.5:1.23};letter-spacing:${ar?0:-1.8}px;margin:0 0 22px;font-weight:700}h1 span{color:#ffab69}
  p{font-size:17px;line-height:1.7;color:#b9babd;margin:0}.platform{font-size:14px;color:#d4ccc5;margin-top:21px}
  .frame{position:absolute;left:425px;top:112px;width:551px;height:310px;border-radius:12px;box-shadow:0 22px 70px #0008;outline:1px solid #f5b48238;overflow:hidden}.frame img{width:100%;height:100%;display:block}
  .line{position:absolute;left:48px;right:48px;bottom:49px;height:1px;background:#ffffff16}.note{position:absolute;bottom:18px;left:48px;right:48px;color:#a8a9ac;font-size:12px;display:flex;justify-content:space-between;align-items:center}.note b{color:#dda977;font-weight:400}
  </style><body><div class="glow"></div><div class="top"><img src="${icon}"><div>MoPlayer <em>Pro</em></div></div>
  <div class="copy ${ar?'ar':''}"><h1>${ar?'مكتبتك.<br><span>على كل شاشة.</span>':'Your library.<br><span>On your screen.</span>'}</h1><p>${ar?'مشغّل لمصادرك الخاصة.':'A player for your own sources.'}</p><p class="platform">Android · Android TV · Google TV</p></div>
  <div class="frame"><img src="${image}"></div><div class="line"></div><div class="note"><span>${ar?'واجهة التطبيق الفعلية · مكتبة عرض محلية':'Actual app interface · Local demonstration library'}</span><b>${ar?'لا يتضمن قنوات أو اشتراكات.':'No channels or subscriptions included.'}</b></div></body></html>`;
  await page.setContent(html);await page.evaluate(()=>document.fonts.ready);await page.locator('.frame img').evaluate(e=>e.decode());
  await page.screenshot({path:join(out,`feature-${lang}.png`)});
  await writeFile(join(out,`feature-${lang}.html`),html);
  await page.close();
 }
 const page=await browser.newPage({viewport:{width:1280,height:720},deviceScaleFactor:1});
 await page.setContent(`<!doctype html><style>@font-face{font-family:B;src:url('${manrope}')}body{margin:0;width:1280px;height:720px;background:radial-gradient(ellipse at 50% 45%,#55311e,#101013 62%);display:flex;flex-direction:column;align-items:center;justify-content:center;color:#faf6ef;font-family:B}img{width:300px;height:300px;border-radius:54px}h1{font-size:74px;letter-spacing:-3px;margin:24px 0 0}span{color:#ffa460}</style><img src="${icon}"><h1>MoPlayer <span>Pro</span></h1>`);
 await page.evaluate(()=>document.fonts.ready);await page.locator('img').evaluate(e=>e.decode());
 await page.screenshot({path:join(out,'tv-store-banner.png')});await page.close();
 console.log(out);
} finally {await browser.close();}
