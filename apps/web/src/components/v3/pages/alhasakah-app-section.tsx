import Image from "next/image";
import Link from "next/link";
import { ArrowUpRight, Check, MapPin, Search, Smartphone } from "lucide-react";

import { Reveal } from "@/components/v3/motion-kit";
import type { Locale } from "@/types/cms";

import { ScrollLayer } from "./v3-page-motion";
import styles from "./alhasakah-app-section.module.css";

const storeUrl = "https://play.google.com/store/apps/details?id=net.alhasakah.app";

const copy = {
  ar: {
    eyebrow: "من الويب إلى هاتفك",
    name: "دليل الحسكة",
    title: "الحسكة.",
    accent: "أقرب إليك.",
    body: "أماكن تعرفها، وأماكن تنتظر أن تكتشفها. مطاعم ومحلات وأطباء وخدمات في مدن المحافظة، الآن في تطبيق واحد يرافقك أينما كنت.",
    features: ["ابحث عن مكانك القادم", "استكشف المدن والتصنيفات", "تواصل مع الأنشطة بسهولة"],
    download: "حمّل تطبيق دليل الحسكة",
    store: "من متجر Google Play",
    note: "متاح الآن على أندرويد",
    case: "اكتشف قصة المشروع",
    imageHome: "الشاشة الرئيسية لتطبيق دليل الحسكة والبحث في مدن المحافظة",
    imagePlaces: "أنشطة وأماكن مميزة في تطبيق دليل الحسكة",
    imageCategories: "تصنيفات المطاعم والأطباء والمحلات في تطبيق دليل الحسكة",
    caption: "لقطات حقيقية من التطبيق",
    nearby: "دليلك المحلي، معك دائمًا",
  },
  en: {
    eyebrow: "From the web to your pocket",
    name: "Al-Hasakah Guide",
    title: "Your city.",
    accent: "A little closer.",
    body: "Familiar places. New discoveries. Restaurants, shops, doctors and local services across the governorate, together in one app that goes wherever you do.",
    features: ["Find your next local spot", "Explore cities and categories", "Connect with local businesses"],
    download: "Get Al-Hasakah Guide",
    store: "on Google Play",
    note: "Available now for Android",
    case: "Explore the project story",
    imageHome: "Al-Hasakah Guide home screen and city search",
    imagePlaces: "Featured local places in Al-Hasakah Guide",
    imageCategories: "Restaurant, doctor and shop categories in Al-Hasakah Guide",
    caption: "Real screens from the app",
    nearby: "Your local guide, always with you",
  },
} as const;

export function AlhasakahAppSection({ locale, caseHref }: { locale: Locale; caseHref?: string }) {
  const t = copy[locale];
  return (
    <section id="alhasakah-app" className={styles.section} aria-labelledby="alhasakah-app-title">
      <div className="st-container">
        <div className={styles.panel}>
          <div className={styles.glow} aria-hidden="true" />
          <Reveal className={styles.copy} y={24} amount={0.15}>
            <p className={styles.eyebrow}><span />{t.eyebrow}</p>
            <div className={styles.identity}>
              <Image src="/images/alhasakah-app/icon.webp" alt="" width={52} height={52} />
              <span>{t.name}<small>ANDROID APP</small></span>
            </div>
            <h2 id="alhasakah-app-title" className={styles.title}>{t.title}<br /><span>{t.accent}</span></h2>
            <p className={styles.body}>{t.body}</p>
            <ul className={styles.features}>
              {t.features.map((feature) => <li key={feature}><Check size={16} aria-hidden="true" />{feature}</li>)}
            </ul>
            <a href={storeUrl} className={styles.download}>
              <Smartphone size={25} strokeWidth={1.6} aria-hidden="true" />
              <span>{t.download}<small>{t.store}</small></span>
              <ArrowUpRight size={21} aria-hidden="true" className={styles.arrow} />
            </a>
            <p className={styles.availability}><span />{t.note}</p>
            {caseHref ? <Link href={caseHref} className={styles.caseLink}>{t.case}<ArrowUpRight size={15} aria-hidden="true" /></Link> : null}
          </Reveal>

          <figure className={styles.figure}>
            <div className={styles.stage} dir="ltr">
              <div className={styles.orbit} aria-hidden="true" />
              <div className={styles.orbitSmall} aria-hidden="true" />
              <ScrollLayer className={styles.phoneBack} speed={-28} rotate={-12}>
                <div className={styles.phone}><Image src="/images/alhasakah-app/categories.webp" alt={t.imageCategories} width={720} height={1600} sizes="(max-width: 600px) 38vw, 180px" /></div>
              </ScrollLayer>
              <ScrollLayer className={styles.phoneSide} speed={32} rotate={12}>
                <div className={styles.phone}><Image src="/images/alhasakah-app/places.webp" alt={t.imagePlaces} width={720} height={1600} sizes="(max-width: 600px) 38vw, 180px" /></div>
              </ScrollLayer>
              <ScrollLayer className={styles.phoneFront} speed={-40} rotate={-2}>
                <div className={styles.phone}><Image src="/images/alhasakah-app/home.webp" alt={t.imageHome} width={720} height={1600} sizes="(max-width: 600px) 49vw, 230px" /></div>
              </ScrollLayer>
              <div className={styles.searchBadge} aria-hidden="true"><Search size={18} /><span>{locale === "ar" ? "وين نروح اليوم؟" : "Where to next?"}</span></div>
              <div className={styles.locationBadge}><MapPin size={17} aria-hidden="true" /><span>{t.nearby}</span></div>
            </div>
            <figcaption>{t.caption}</figcaption>
          </figure>
        </div>
      </div>
    </section>
  );
}
