"use client";

import Image from "next/image";
import Link from "next/link";
import { ArrowUpRight, BadgeCheck, Box, Download, KeyRound, MonitorPlay, Play, Tv } from "lucide-react";
import { motion } from "framer-motion";

import { PageShell } from "@/components/ui/os-primitives";
import { unoptimizedImage } from "@/lib/asset-url";
import { formatDownloadNumber } from "@/lib/download-display";
import { withLocale } from "@/lib/i18n";
import { repairMojibakeDeep } from "@/lib/text-cleanup";
import type { Locale } from "@/types/cms";

type AppVisual = {
  image?: string;
  icon?: string;
  version?: string;
  downloads?: number;
};

type DownloadSummary = {
  total: number;
  since?: string;
  classic: number;
  pro: number;
  pc: number;
};

const copy = {
  en: {
    eyebrow: "MoPlayer App Ecosystem",
    title: "Next-Gen Apps for a Connected World",
    body:
      "A premium product hub for Android TV, activation, official releases, and connected setup flows. Built to make MoPlayer feel simple, cinematic, and ready for normal users.",
    primary: "Activate MoPlayer",
    secondary: "Explore product",
    download: "Download APK",
    heroBadges: ["Android TV-first", "Official APK flow", "Secure website activation", "Remote setup ready"],
    gridTitle: "A compact app store experience, designed around clarity.",
    gridBody:
      "Every surface has a job: explain the product, move people to setup, and keep the activation path obvious on mobile and TV.",
    quickPreview: "Quick preview",
    appCards: [
      {
        title: "MoPlayer",
        label: "Android TV / IPTV player",
        body: "A cinematic TV-first media product with activation, source setup, widgets, and official release handling.",
        badges: ["Official product", "TV interface", "Activation-ready"],
        cta: "Open MoPlayer",
        href: "apps/moplayer",
        image: "/images/moplayer_ui_playlist-final.png",
        icon: "/images/moplayer-icon-512.png",
        accent: "metal",
      },
      {
        title: "MoPlayer Pro",
        label: "New Android TV app line",
        body: "A separate next-generation product channel with its own public page, releases, and admin controls.",
        badges: ["Separate product", "Same domain", "Admin-ready"],
        cta: "Open MoPlayer Pro",
        href: "apps/moplayer2",
        image: "/images/moplayer-tv-hero.png",
        icon: "/images/moplayer-icon-512.png",
        accent: "metal",
      },
      {
        title: "Guided Activation",
        label: "Pairing and setup flow",
        body: "A simple step-by-step route that helps users choose MoPlayer, continue with an account layer, and verify their TV code.",
        badges: ["MO code", "One-hand mobile", "Secure source send"],
        cta: "Start activation",
        href: "activate",
        image: "/images/moplayer-activation-flow.webp",
        icon: "/images/moplayer-brand-logo-final.png",
        accent: "metal",
      },
      {
        title: "Release Center",
        label: "APK delivery surface",
        body: "A clear product release path for downloads, metadata, and future version notes without confusing the visitor.",
        badges: ["APK path", "Version clarity", "Website-linked"],
        cta: "Download APK",
        href: "/api/app/download/latest?product=moplayer",
        image: "/images/moplayer-release-panel.webp",
        icon: "/images/moplayer-icon-512.png",
        accent: "metal",
      },
    ],
    flowTitle: "From interest to activation in seconds.",
    flow: [
      ["Discover", "Understand what MoPlayer does without reading a technical manual."],
      ["Download", "Use the official website path for the latest APK and product information."],
      ["Activate", "Pair the Android TV app with a short MO code and finish setup from the phone."],
    ],
    finalTitle: "Make the app feel premium before the user even opens it.",
    finalBody:
      "The Apps page now acts like a focused product store: clear product value, direct download and activation paths, and a visual language that matches the MoPlayer TV experience.",
  },
  ar: {
    eyebrow: "منظومة تطبيقات MoPlayer",
    title: "تطبيقات الجيل القادم لعالم متصل",
    body:
      "مركز منتجات فاخر لتجربة Android TV، التفعيل، التحميل الرسمي، وخطوات الإعداد المرتبطة بالموقع. الهدف أن يشعر المستخدم أن MoPlayer واضح، سينمائي، وسهل من أول لحظة.",
    primary: "فعّل MoPlayer",
    secondary: "استكشف المنتج",
    download: "تحميل APK",
    heroBadges: ["مصمم للتلفزيون", "تحميل رسمي", "تفعيل آمن من الموقع", "جاهز للإعداد عن بعد"],
    gridTitle: "تجربة متجر تطبيقات صغيرة وواضحة.",
    gridBody:
      "كل جزء له وظيفة واضحة: شرح المنتج، توجيه المستخدم للإعداد، وجعل مسار التفعيل مفهومًا على الجوال والتلفزيون.",
    quickPreview: "معاينة سريعة",
    appCards: [
      {
        title: "MoPlayer",
        label: "مشغل Android TV / IPTV",
        body: "منتج وسائط مخصص للتلفزيون مع تفعيل، إعداد مصادر، ويدجت، ومسار إصدار رسمي.",
        badges: ["منتج رسمي", "واجهة تلفزيونية", "جاهز للتفعيل"],
        cta: "افتح MoPlayer",
        href: "apps/moplayer",
        image: "/images/moplayer-hero-3d-final.png",
        icon: "/images/moplayer-icon-512.png",
        accent: "metal",
      },
      {
        title: "التفعيل الموجّه",
        label: "ربط الجهاز والإعداد",
        body: "مسار بسيط خطوة بخطوة لاختيار MoPlayer، متابعة الحساب، ثم تأكيد كود التلفزيون بسهولة.",
        badges: ["كود MO", "مناسب للجوال", "إرسال مصدر آمن"],
        cta: "ابدأ التفعيل",
        href: "activate",
        image: "/images/moplayer-activation-flow.webp",
        icon: "/images/moplayer-brand-logo-final.png",
        accent: "metal",
      },
      {
        title: "مركز الإصدارات",
        label: "تحميل APK الرسمي",
        body: "مسار واضح للتحميل، معلومات الإصدار، والتحديثات القادمة بدون تشتيت للمستخدم.",
        badges: ["مسار APK", "وضوح الإصدار", "مرتبط بالموقع"],
        cta: "تحميل APK",
        href: "/api/app/download/latest?product=moplayer",
        image: "/images/moplayer-release-panel.webp",
        icon: "/images/moplayer-icon-512.png",
        accent: "metal",
      },
    ],
    flowTitle: "من الاهتمام إلى التفعيل خلال ثوانٍ.",
    flow: [
      ["اكتشف", "افهم ما يقدمه MoPlayer بدون مصطلحات تقنية معقدة."],
      ["حمّل", "استخدم المسار الرسمي من الموقع للحصول على ملف APK ومعلومات المنتج."],
      ["فعّل", "اربط تطبيق Android TV بكود MO قصير وأنهِ الإعداد من الجوال."],
    ],
    finalTitle: "اجعل التطبيق يبدو فاخرًا قبل أن يفتحه المستخدم.",
    finalBody:
      "صفحة التطبيقات أصبحت مركز منتج واضح: قيمة مفهومة، مسارات تحميل وتفعيل مباشرة، وهوية بصرية مناسبة لتجربة MoPlayer على التلفزيون.",
  },
} as const;

export function AppsShowcasePage({
  locale,
  siteImages,
  appVisuals,
  downloadStats,
  classicAvailable = true,
}: {
  locale: Locale;
  siteImages?: Record<string, string>;
  appVisuals?: {
    classic?: AppVisual;
    pro?: AppVisual;
    pc?: AppVisual;
  };
  downloadStats?: DownloadSummary;
  classicAvailable?: boolean;
}) {
  const c = repairMojibakeDeep(copy[locale]);
  const isAr = locale === "ar";
  // Mirrors moplayer-landing: when the classic runtime config disables the app
  // or turns on maintenance, download CTAs become inert chips.
  const releasePendingLabel = isAr ? "تحت الصيانة" : "Release pending";
  const classicDownloadHref = "/api/app/download/latest?product=moplayer";
  const appsHero = siteImages?.apps_hero?.trim() || "/images/moplayer-hero-3d-final.png";
  const appsHeroIcon = appVisuals?.pro?.icon || appVisuals?.classic?.icon || appVisuals?.pc?.icon || "/images/moplayer-icon-512.png";
  const downloadMetricLabel = isAr ? "تحميلات رسمية" : "official downloads";
  const versionMetricLabel = isAr ? "آخر إصدار" : "latest version";
  const classicBase = c.appCards[0];
  const moplayer2Card = {
    title: "MoPlayer Pro",
    label: isAr ? "أفضل تطبيق IPTV لـ Android TV" : "Premium IPTV for Android TV",
    body: isAr
      ? "مشغل IPTV جديد بأداء أقوى، واجهة احترافية خاصة، دعم Xtream/M3U، QR Activation، وإدارة أفضل."
      : "A faster IPTV player with a premium warm glass UI, Xtream / M3U / QR activation, and powerful playback controls.",
    badges: isAr ? ["Glass UI", "Xtream + M3U", "QR Activation"] : ["Glass UI", "Xtream + M3U", "QR Activation"],
    cta: isAr ? "افتح MoPlayer Pro" : "Open MoPlayer Pro",
    href: "apps/moplayer2",
    image: appVisuals?.pro?.image || "/images/moplayer-pro-hero.webp",
    icon: appVisuals?.pro?.icon || "/images/moplayer-icon-512.png",
    accent: "metal",
    downloads: appVisuals?.pro?.downloads ?? 0,
    version: appVisuals?.pro?.version,
  };
  const moplayerPcCard = {
    title: "MoPlayer PC",
    label: isAr ? "تطبيق ويندوز للكمبيوتر" : "Windows desktop player",
    body: isAr
      ? "نسخة مكتبية كاملة لنظام Windows: تثبيت سريع، نسخة محمولة، ودعم Xtream / M3U بأداء قوي."
      : "A full desktop build for Windows: a fast installer, a portable option, and powerful Xtream / M3U playback.",
    badges: isAr ? ["Windows 10/11", "مثبت + محمول", "Xtream + M3U"] : ["Windows 10/11", "Installer + portable", "Xtream + M3U"],
    cta: isAr ? "افتح MoPlayer PC" : "Open MoPlayer PC",
    href: "apps/moplayer-pc",
    image: appVisuals?.pc?.image || "/images/moplayer-pc-desktop.png",
    icon: appVisuals?.pc?.icon || "/images/moplayer-icon-512.png",
    accent: "metal",
    downloads: appVisuals?.pc?.downloads ?? 0,
    version: appVisuals?.pc?.version,
  };
  const moplayerClassicCard = {
    ...classicBase,
    title: "MoPlayer Classic",
    href: "apps/moplayer/classic",
    image: appVisuals?.classic?.image || classicBase.image,
    icon: appVisuals?.classic?.icon || classicBase.icon,
    downloads: appVisuals?.classic?.downloads ?? 0,
    version: appVisuals?.classic?.version,
  };
  const moplayerIosCard = {
    title: "MoPlayer iOS",
    label: isAr ? "تطبيق iPhone قيد تجهيز App Store" : "iPhone app in App Store preparation",
    body: isAr
      ? "نسخة iPhone مبنية بـ Flutter مع Xtream و M3U و QR Activation و demo قانوني آمن لمراجعة App Store."
      : "A Flutter iPhone build with Xtream, M3U, QR activation, source management, and a safe legal demo mode for App Store review.",
    badges: isAr ? ["iPhone", "Legal Demo", "App Store Prep"] : ["iPhone", "Legal Demo", "App Store Prep"],
    cta: isAr ? "افتح MoPlayer iOS" : "Open MoPlayer iOS",
    href: "apps/moplayer-ios",
    image: appVisuals?.pro?.image || "/images/moplayer-pro-hero.webp",
    icon: appVisuals?.pro?.icon || "/images/moplayer-icon-512.png",
    accent: "metal",
    downloads: 0,
    version: "1.0.0",
  };
  const moosCard = {
    title: "MoOS",
    label: isAr ? "نظام تشغيل للكمبيوتر" : "Desktop operating system",
    body: isAr
      ? "نظام تشغيل شخصي مبني على Fedora Atomic و KDE Plasma 6 — تحديثات ذرّية موقّعة، نسخة سحابية، وعربية أصيلة. ثبّته بأمر واحد."
      : "A personal OS on Fedora Atomic and KDE Plasma 6 — signed atomic updates, a cloud edition, and Arabic-native. Install with one command.",
    badges: isAr ? ["نظام حقيقي", "تحديثات موقّعة", "مجاني ومفتوح"] : ["Real OS", "Signed updates", "Free & open"],
    cta: isAr ? "افتح نظام MoOS" : "Open MoOS",
    href: "moos",
    image: "/images/moos/desktop-dark.webp",
    icon: "/images/moos/moos-logo.png",
    accent: "metal",
    downloads: 0,
    version: isAr ? "مستمر" : "Rolling",
  };
  const appCards = [moosCard, moplayerClassicCard, moplayer2Card, moplayerPcCard, moplayerIosCard];

  return (
    <PageShell className="apps-lux-page">
      <main className="apps-showcase" dir={isAr ? "rtl" : "ltr"}>
        <section className="apps-hero">
          {/* CSS entrance, not framer: this block holds the LCP h1, and a
              JS-gated opacity:0 kept it invisible until hydration. */}
          <div className="apps-hero-copy moh-hero-rise">
            <span className="apps-kicker">
              <BadgeCheck className="h-4 w-4" />
              {c.eyebrow}
            </span>
            <h1>{c.title}</h1>
            <p>{c.body}</p>
            <div className="apps-actions">
              <Link href={`${withLocale(locale, "activate")}?product=moplayer`} className="apps-button apps-button-primary">
                <KeyRound className="h-4 w-4" />
                {c.primary}
              </Link>
              <Link href={withLocale(locale, "apps/moplayer")} className="apps-button apps-button-ghost">
                <ArrowUpRight className="h-4 w-4" />
                {c.secondary}
              </Link>
            </div>
            <div className="apps-proof-grid">
              {c.heroBadges.map((badge) => (
                <span key={badge}>
                  <BadgeCheck className="h-4 w-4" />
                  {badge}
                </span>
              ))}
            </div>
            {/* Only shown once there is something to show: while the counter
                store is unreachable every figure reads 0, and a wall of zeros
                sells the products worse than no counter at all. */}
            {downloadStats && downloadStats.total > 0 ? (
              <div className="apps-download-strip">
                <div className="apps-download-total">
                  <span>{isAr ? "تحميلات التطبيقات" : "App downloads"}</span>
                  <strong>{formatDownloadNumber(downloadStats.total, locale)}</strong>
                </div>
                <div className="apps-download-products">
                  {[
                    ["MoPlayer Classic", downloadStats.classic],
                    ["MoPlayer Pro", downloadStats.pro],
                    ["MoPlayer PC", downloadStats.pc],
                  ]
                    .filter(([, value]) => Number(value) > 0)
                    .map(([label, value]) => (
                      <span key={label}>
                        <strong>{formatDownloadNumber(Number(value), locale)}</strong>
                        {label}
                      </span>
                    ))}
                </div>
              </div>
            ) : null}
          </div>

          <div className="apps-hero-device moh-hero-fade moh-hero-delay-1">
            <div className="apps-device-orbit" />
            <Image
              src={appsHero}
              alt="MoPlayer Android TV product mockup"
              width={900}
              height={700}
              priority
              unoptimized={unoptimizedImage(appsHero)}
              className="apps-device-image"
            />
            <div className="apps-device-panel">
              <Image src={appsHeroIcon} alt="" width={42} height={42} unoptimized={unoptimizedImage(appsHeroIcon)} />
              <div>
                <strong>MoPlayer</strong>
                <span>TV-first product system</span>
              </div>
              <Tv className="h-5 w-5" />
            </div>
          </div>
        </section>

        <section className="apps-section">
          <div className="apps-section-head">
            <span className="apps-kicker">
              <Box className="h-4 w-4" />
              Apps
            </span>
            <h2>{c.gridTitle}</h2>
            <p>{c.gridBody}</p>
          </div>

          <div className="apps-bento">
            {appCards.map((app, index) => (
              <motion.article
                key={app.title}
                initial={{ opacity: 0, y: 18 }}
                animate={{ opacity: 1, y: 0 }}
                transition={{ duration: 0.55, delay: 0.2 + index * 0.08 }}
                className={`apps-card apps-card-${app.accent} ${index === 0 ? "apps-card-featured" : ""}`}
              >
                <div className="apps-card-media">
                  <Image
                    src={app.image}
                    alt={app.title}
                    fill
                    sizes={index === 0 ? "(max-width: 900px) 100vw, 58vw" : "(max-width: 900px) 100vw, 34vw"}
                    className="apps-card-image"
                    unoptimized={unoptimizedImage(app.image)}
                  />
                  <div className="apps-preview">
                    <Play className="h-4 w-4" />
                    {c.quickPreview}
                  </div>
                </div>
                <div className="apps-card-body">
                  <div className="apps-card-title-row">
                    <Image src={app.icon} alt="" width={48} height={48} className="apps-card-icon" />
                    <div>
                      <span>{app.label}</span>
                      <h3>{app.title}</h3>
                    </div>
                  </div>
                  <p>{app.body}</p>
                  <div className="apps-badges">
                    {app.badges.map((badge) => (
                      <span key={badge}>{badge}</span>
                    ))}
                  </div>
                  <div className="apps-card-metrics">
                    {app.downloads > 0 ? (
                      <span>
                        <strong>{formatDownloadNumber(app.downloads, locale)}</strong>
                        {downloadMetricLabel}
                      </span>
                    ) : null}
                    {app.version ? (
                      <span>
                        <strong>{app.version}</strong>
                        {versionMetricLabel}
                      </span>
                    ) : null}
                  </div>
                  {app.href.startsWith("/api/") ? (
                    // Plain <a>: a Next Link would prefetch the download API and
                    // inflate the counter without a real click.
                    classicAvailable ? (
                      <a href={app.href} className="apps-card-link">
                        <Download className="h-4 w-4" />
                        {app.cta}
                      </a>
                    ) : (
                      <span className="apps-card-link" aria-disabled="true">
                        <Download className="h-4 w-4" />
                        {releasePendingLabel}
                      </span>
                    )
                  ) : (
                    <Link href={withLocale(locale, app.href)} className="apps-card-link">
                      <ArrowUpRight className="h-4 w-4" />
                      {app.cta}
                    </Link>
                  )}
                </div>
              </motion.article>
            ))}
          </div>
        </section>

        <section className="apps-flow">
          <div className="apps-section-head">
            <span className="apps-kicker">
              <MonitorPlay className="h-4 w-4" />
              Flow
            </span>
            <h2>{c.flowTitle}</h2>
          </div>
          <div className="apps-flow-grid">
            {c.flow.map(([title, body], index) => (
              <motion.div
                key={title}
                initial={{ opacity: 0, y: 18 }}
                animate={{ opacity: 1, y: 0 }}
                transition={{ duration: 0.45, delay: index * 0.08 }}
                className="apps-flow-card"
              >
                <span>0{index + 1}</span>
                <h3>{title}</h3>
                <p>{body}</p>
              </motion.div>
            ))}
          </div>
        </section>

        <section className="apps-final-cta">
          <h2>{c.finalTitle}</h2>
          <p>{c.finalBody}</p>
          <div className="apps-actions">
            <Link href={`${withLocale(locale, "activate")}?product=moplayer`} className="apps-button apps-button-primary">
              <KeyRound className="h-4 w-4" />
              {c.primary}
            </Link>
            {classicAvailable ? (
              // Plain <a>: a Next Link would prefetch the download API and
              // inflate the counter without a real click.
              <a download href={classicDownloadHref} className="apps-button apps-button-ghost">
                <Download className="h-4 w-4" />
                {c.download}
              </a>
            ) : (
              <span className="apps-button apps-button-ghost" aria-disabled="true">
                <Download className="h-4 w-4" />
                {releasePendingLabel}
              </span>
            )}
          </div>
        </section>
      </main>
    </PageShell>
  );
}
