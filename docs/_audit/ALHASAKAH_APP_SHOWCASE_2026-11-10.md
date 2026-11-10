# Al-Hasakah Android app showcase — 2026-11-10

Added a bilingual download section to `/ar/work`, `/en/work` and the Al-Hasakah case study (production slug `alhasakah-net`). The case-study hero now links directly to the section. The index's project-story link uses the current CMS project slug; the section is attached to the case by its existing `alhasakah.net` project identity, so the bundled fallback slug also works.

The design uses the site's dark surface with emerald/gold accents, the real app icon and three real store screenshots in layered phone frames. It reuses the existing Reveal/ScrollLayer primitives for entrance and scroll depth, with a restrained download-button hover. Reduced-motion testing confirmed static phone transforms while scrolling. No dependency was added.

All download buttons point to the published listing:
https://play.google.com/store/apps/details?id=net.alhasakah.app

## Assets

Downloaded from that Google Play listing on November 10, 2026, resized and encoded as local WebP assets under `apps/web/public/images/alhasakah-app` (about 212 KB total):

- `icon.webp`: official app icon, 256×256.
- `home.webp`: app home/city-search screenshot, 720×1600.
- `places.webp`: featured local places screenshot, 720×1600.
- `categories.webp`: business categories screenshot, 720×1600.

No generated mock app UI, artificial reviews or download counts were added. The phone frames and decorative badges are presentation elements around the real screens.

## Verification

- Typecheck and lint passed.
- Reviewed Arabic/English at 390px and 1440px on the case and work index; correct Play URL, loaded images, no uncaught script errors or horizontal overflow.
- Confirmed normal scroll parallax changes transforms and reduced-motion keeps them fixed.
- Full production verification, browser suite and deployment results are recorded below when complete.

Guidance: https://nextjs.org/docs/app/api-reference/components/image, https://motion.dev/docs/react-scroll-animations, https://developer.mozilla.org/en-US/docs/Web/CSS/Reference/At-rules/@media/prefers-reduced-motion. Retained Next.js 16.4.5 and the installed framer-motion version.

Final local validation: `npm run verify:production` passed (web: 118 unit tests, admin: 11 tests; typechecks, lints, builds, dashboard and both Android verification gates). All 32 browser tests passed on the final production build. The additional Arabic/English mobile journey from Work → current Al-Hasakah case → in-page app section → exact Play store URL also passed.
