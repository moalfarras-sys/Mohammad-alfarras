import Image from "next/image";
import Link from "next/link";
import {
  ArrowUpRight,
  AudioLines,
  Box,
  Check,
  CircleDashed,
  Cloud,
  Cpu,
  Disc3,
  Download,
  GitBranch,
  Laptop,
  MessageSquareText,
  Monitor,
  RefreshCw,
  RotateCcw,
  ShieldCheck,
  Smartphone,
  Wrench,
} from "lucide-react";

import { LiteYouTube } from "@/components/v3/lite-youtube";
import { MoosCopyLine } from "@/components/v3/moos-copy-line";
import { Reveal, SplitHeadline, Stagger, TiltCard } from "@/components/v3/motion-kit";
import themeCatalog from "@/content/moos-themes.json";
import type { MoosEdition, MoosRelease } from "@/lib/moos-release";
import type { Locale } from "@/types/cms";

import "@/styles/v3-moos.css";

/** Mira is the shipped assistant; technical Mo AI services remain her executor. */
const ASSISTANT = { en: "Mira", ar: "ميرا" } as const;

/** The MoOS film on the owner's channel (verified embeddable via oEmbed). */
const FILM = {
  id: "KcbQy8xuK2M",
  title: "MoOS | نظام تشغيل عربي من الأساس — كمبيوترك، بطريقتك",
};

function formatDate(locale: Locale, iso?: string) {
  if (!iso) return "";
  const date = new Date(`${iso}T12:00:00Z`);
  if (Number.isNaN(date.getTime())) return "";
  return new Intl.DateTimeFormat(locale === "ar" ? "ar" : "en-GB", { day: "numeric", month: "long", year: "numeric", timeZone: "UTC" }).format(date);
}

export function MoosV3({ locale, release, staticDownloadOrigin, showAppDirectory = true }: {
  locale: Locale;
  release: MoosRelease | null;
  /** Independent static hosting uses its own scripts and qualified R2 URLs. */
  staticDownloadOrigin?: string;
  showAppDirectory?: boolean;
}) {
  const isAr = locale === "ar";
  const repoUrl = release?.repoUrl ?? "https://github.com/moalfarras-sys/moos-image";
  const signingKeyUrl = release?.signingKeyUrl ?? "https://raw.githubusercontent.com/moalfarras-sys/moos-image/main/cosign.pub";
  const editions: MoosEdition[] = release?.editions ?? [];
  const desktopImage = editions.find((e) => e.id === "desktop")?.image ?? "ghcr.io/moalfarras-sys/moos:latest";
  const isoReady = Boolean(release?.iso.available && release.iso.url && !release.maintenance);
  const isoSha = release?.iso.sha256;
  const isoVersion = release?.iso.version;
  const isoBytes = release?.iso.sizeBytes;
  const isoSize = isoBytes ? new Intl.NumberFormat(locale, {
    style: "unit", unit: "gigabyte", maximumFractionDigits: 2,
  }).format(isoBytes / 1e9) : null;
  const maintenance = Boolean(release?.maintenance);
  const releaseDate = formatDate(locale, release?.releaseDate);
  const mira = isAr ? ASSISTANT.ar : ASSISTANT.en;

  const t = isAr
    ? {
        badge: isoReady ? "إصدار موقّع · تحميل ISO متاح" : "مرشّح للإصدار · قيد التطوير النشط",
        h1: "سطح مكتب *عربي* من أول تشغيل.",
        sub: "واجهة عربية وإنجليزية بخط مِعيار، وميرا لمهامك اليومية. جرّب MoOS من USB واستخدم تحديثات موقّعة يمكنك الرجوع عنها.",
        specs: ["KDE Plasma 6", "Intel و AMD", "ARM64 للسحابة"],
        ctaIso: "حمّل ISO",
        isoVersionLabel: "الإصدار",
        ctaInstaller: "خيارات التثبيت",
        ctaRepo: "المصدر على GitHub",
        heroCaption: "سطح مكتب MoOS الحقيقي — الوقت والطقس وحالة الجهاز بالعربية",
        floatLauncher: "قائمة التطبيقات بالعربية",
        floatAi: `${mira} · المساعدة الذكية`,
        filmKicker: "الفيلم",
        filmTitle: "شاهد MoOS *يعمل*.",
        filmBody: "جولة حقيقية داخل النظام على قناتي: سطح المكتب، القائمة العربية، التطبيقات والمساعدة الذكية.",
        play: "تشغيل الفيديو",
        miraKicker: "المساعدة الذكية",
        miraTitle: `تعرّف إلى *${mira}*.`,
        miraLead: mira + " مساعدة MoOS المدمجة: وجه حي، محادثة بالعربية والإنجليزية، وصوت وأدوات للكمبيوتر والبيت. تتابع الإجراءات داخل الواجهة، وتطلب إذنك عندما يحتاج الأمر موافقة.",
        miraCaption: "لقطات فعلية من واجهة ميرا في MoOS ببيانات عرض توضيحية.",
        miraHolo: "ميرا — الوجه المضيء",
        miraRose: "ميرا — الوجه الوردي",
        miraOpen: "افتح اللقطة بالحجم الكامل",
        miraPoints: [
          { icon: MessageSquareText, t: "محادثة وملفات", b: "محادثة بالعربية والإنجليزية مع ردود متدفقة، وإرفاق الصور وملفات PDF وWord للسؤال عنها." },
          { icon: AudioLines, t: "صوت ووجه حي", b: "تحدث معها عبر ميكروفون الكمبيوتر أو Echo بعد إعداده. الوجه وحالة الاستماع والتفكير والكلام تتفاعل مع المحادثة؛ الحركة تعتمد على الجهاز وإعداداته." },
          { icon: Wrench, t: "الكمبيوتر والنظام", b: "البحث عن التطبيقات وفتحها، فحص الجهاز، تحديث MoOS وإصلاح الصوت عبر إجراءات محددة، مع متابعة النتيجة داخل ميرا." },
          { icon: Cloud, t: "البيت والإضاءة", b: "التحكم بالأضواء والأجهزة المتصلة عبر Home Assistant بعد الإعداد، ومشاهد الإضاءة عبر Lumen، مع عرض حالة الأجهزة المتاحة." },
          { icon: Laptop, t: "بحث وتذكير ومشروعات", b: "بحث مع مصادر، تذكيرات ومؤقتات، فتح الملفات ومتابعة مهام المشروعات في الورشة بعد إعداد وكيلها." },
          { icon: ShieldCheck, t: "إذنك قبل التغيير", b: "تغييرات النظام الحساسة تنتظر موافقة صاحب الجهاز. رؤية الشاشة اختيارية ومغلقة افتراضياً؛ الردود تعتمد على المزوّد السحابي المهيّأ." },
        ],
        miraActions: ["افحص جهازي", "افتح المتصفح", "حدّث نظامي", "كم ضوء مضاء؟", "ذكّرني بعد ربع ساعة", "ابحث مع المصادر"],
        miraNote: "المحادثة السحابية تحتاج الإنترنت وإعداد المزوّد. الصوت والبيت والهاتف تحتاج إعداداتها وأجهزتها؛ يمكن اختيار الوجه المضيء أو الوردي داخل ميرا.",
        arabicKicker: "عربي من الجذر",
        arabicTitle: "مكتوب *لك*، لا مترجم لك.",
        arabicBody: "القائمة، البحث، أسماء التطبيقات، التاريخ والطقس، واتجاه الواجهة نفسه — عربية داخل النظام، لا طبقة ترجمة فوقه. وتبدّل للإنجليزية بضغطة.",
        arabicBullets: [
          "واجهة RTL مصمّمة من الأساس",
          "خط مِعيار للواجهة العربية والإنجليزية",
          "لوحات مفاتيح عربي · ألماني · إنجليزي بـ Alt+Shift",
          "بحث عربي فوري يفتح التطبيقات والملفات والأوامر",
        ],
        arabicCaption: "قائمة تطبيقات MoOS بالعربية — لقطة من النظام",
        worldsKicker: "ثلاثة عوالم",
        worldsTitle: "Linux في الأساس. Android و Windows *عند* الحاجة.",
        worlds: [
          { icon: Box, t: "تطبيقات Linux", b: "تطبيقات Flatpak من Flathub ومن متجر MoOS، معزولة ومحدّثة بوضوح." },
          { icon: Smartphone, t: "تطبيقات Android", b: "شغّل التطبيقات المتوافقة عبر Waydroid، وثبّت الحزم المدعومة بصيغتي APK وXAPK." },
          { icon: Laptop, t: "تطبيقات Windows", b: "شغّل البرامج المتوافقة عبر Wine ضمن بيئة خاصة بكل تطبيق." },
        ],
        statusKicker: "أين وصل المشروع",
        statusTitle: "ما الذي اختبرناه في *MoOS*؟",
        statusBody: "نفحص الإقلاع والتثبيت قبل نشر الإصدارات الموقّعة. يستمر اختبار التوافق على أجهزة واستخدامات إضافية.",
        statusImage: "تاريخ إصدار سطح المكتب",
        statusCaption: "مركز قيادة MoOS — رقم الإصدار ونقطة الرجوع وحالة الجهاز",
        done: "أُنجز",
        next: "التالي",
        doneItems: [
          "ثلاث صور موقّعة: مكتب، NVIDIA، وخوادم + نسخة ARM64",
          "مثبّت يعمل دون إنترنت ويحمي قرص الـ USB",
          "إقلاع وتثبيت وإعادة تشغيل مجرّبة في بوابة الإصدار",
          "تثبيت Cloud على قرص فارغ والدخول بمفتاح SSH في اختبار KVM",
          "نسخة ARM64 تدعم مسار التثبيت على Oracle A1",
          `${mira} بمحادثة وصوت وأدوات عبر المزوّد السحابي المهيّأ`,
        ],
        nextItems: [
          ...(isoReady ? [] : ["استضافة دائمة لملف ISO وفتح التحميل"]),
          "اختبار التثبيت على أجهزة حقيقية متنوعة",
          "اختبار الرجوع بعد تحديث معطوب عمداً",
          `تسهيل إعداد المزوّد والصوت والبيت داخل ${mira}`,
          "صورة Cloud ‏x86‑64 جاهزة للاستيراد في منصات الاستضافة",
        ],
        safeKicker: "تحديثات ذرّية",
        safeTitle: "يتحدّث كصورة *واحدة* — والرجوع جاهز.",
        safeBody: "يصل التحديث كصورة موقّعة ويُطبَّق بعد إعادة التشغيل، والنسخة السابقة تبقى على القرص.",
        features: [
          { icon: ShieldCheck, t: "موقّع ومتحقَّق منه", b: "النظام المثبّت يرفض أي تحديث غير موقّع بمفتاح MoOS." },
          { icon: RotateCcw, t: "تراجع فوري", b: "أمر واحد أو خيار من قائمة الإقلاع وترجع كما كنت." },
        ],
        updateTitle: "التحديث",
        rollbackTitle: "التراجع",
        themesKicker: "شخصية النظام",
        themesTitle: "ألوان MoOS",
        themesBody: "18 مظهرًا رسميًا. اختر الخلفية والألوان معًا من إعدادات المظهر.",
        light: "المظاهر الفاتحة",
        dark: "المظاهر الداكنة",
        downloadKicker: "التحميل",
        downloadTitle: "اختر نسختك.",
        downloadBody: "استخدم USB لتجربة MoOS على الكمبيوتر، أو اتبع دليل Oracle لإنشاء خادم جديد.",
        download: "خيارات التثبيت",
        recommended: "موصى به",
        copy: "نسخ",
        copied: "تم",
        verifyTitle: "تحقّق بنفسك",
        verifyBody: "كل نسخة موقّعة — تأكد أن الصورة من MoOS فعلاً قبل التثبيت:",
        isoTitle: "قرص USB قابل للإقلاع",
        isoUnavailable: "يُتاح تحميل ISO بعد التحقق من توقيعه وبصمته ورابطه العام. راجع دليل التثبيت لمعرفة الخيارات المتاحة لنسختك.",
        isoSoon: "قريباً",
        isoBody: "ISO لنسخة المكتب x86-64 على أجهزة Intel وAMD مع UEFI، اجتاز الإقلاع والتثبيت دون شبكة. تحقّق من SHA-256 والتوقيع قبل الكتابة على USB. يُنصح بـ16 GB RAM ومعالج 4 أنوية وSSD 256 GB؛ هذه توصيات وليست ضماناً لكل الأجهزة.",
        checksum: "SHA-256 الرسمي",
        signature: "حمّل التوقيع",
        checksumFile: "حمّل ملف SHA-256",
        guide: "دليل التثبيت",
        finalTitle: "جرّب *MoOS* على جهازك.",
        finalBody: "ابدأ بملف ISO الموقّع ودليل التثبيت بالصور.",
        more: "بقية التطبيقات",
        maintenanceMsg: "MoOS قيد التحديث حالياً — التحميل سيعود قريباً.",
        editionCopy: {
          desktop: { name: "MoOS للمكتب", summary: "تجربة وتثبيت من USB لأجهزة Intel وAMD." },
          nvidia: { name: "MoOS · NVIDIA", summary: "إصدار سطح المكتب ببرنامج تشغيل NVIDIA مدمج." },
          cloud: { name: "MoOS Cloud", summary: "ثبّت النسخة الموقّعة على قرص فارغ في خادم x86-64 يدعم UEFI، ثم اتصل به عبر SSH.", guide: "ثبّت MoOS Cloud" },
          arm: { name: "MoOS ARM", summary: "ابدأ بخادم Oracle A1 جديد. استورد قرص ARM64 واتصل به عبر SSH أو المتصفح.", guide: "خطوات التثبيت على Oracle" },
        } as Record<string, { name: string; summary: string; guide?: string }>,
      }
    : {
        badge: isoReady ? "Signed release · ISO download available" : "Release candidate · actively developed",
        h1: "An *Arabic-first* desktop from first boot.",
        sub: "An Arabic and English desktop with Meyar typography and Mira for everyday tasks. Try MoOS from USB and get signed updates with rollback.",
        specs: ["KDE Plasma 6", "Intel and AMD", "ARM64 for cloud"],
        ctaIso: "Download ISO",
        isoVersionLabel: "Version",
        ctaInstaller: "Installation options",
        ctaRepo: "Source on GitHub",
        heroCaption: "The real MoOS desktop — time, weather and machine health in Arabic",
        floatLauncher: "Arabic app launcher",
        floatAi: `${mira} · AI assistant`,
        filmKicker: "The film",
        filmTitle: "See MoOS *running*.",
        filmBody: "A real walkthrough on my channel: the desktop, the Arabic launcher, the apps and the assistant.",
        play: "Play video",
        miraKicker: "The assistant",
        miraTitle: `Meet *${mira}*.`,
        miraLead: mira + " is the assistant built into MoOS: a living face, Arabic and English chat, voice, and tools for your computer and home. Follow actions in the interface and approve changes when permission is needed.",
        miraCaption: "Real captures of Mira’s interface in MoOS, shown with illustrative demo data.",
        miraHolo: "Mira — holographic face",
        miraRose: "Mira — rose face",
        miraOpen: "Open the full-size capture",
        miraPoints: [
          { icon: MessageSquareText, t: "Chat and files", b: "Arabic and English conversations with streaming replies. Attach images, PDFs and Word documents to ask about them." },
          { icon: AudioLines, t: "Voice and a living face", b: "Talk through your computer microphone or a configured Echo. Her face and listening, thinking and speaking states follow the conversation; motion depends on your hardware and settings." },
          { icon: Wrench, t: "Computer and system", b: "Find and open apps, check your machine, update MoOS and repair audio through defined actions, with results tracked inside Mira." },
          { icon: Cloud, t: "Home and lighting", b: "Control connected lights and devices through Home Assistant after setup, use Lumen lighting scenes, and see which devices are available." },
          { icon: Laptop, t: "Research, reminders and projects", b: "Research with sources, reminders and timers, file opening, and tracked project tasks in the Workbench after configuring its agent." },
          { icon: ShieldCheck, t: "Your approval before changes", b: "Sensitive system changes wait for the owner. Screen viewing is optional and off by default; replies use the configured cloud provider." },
        ],
        miraActions: ["Check my machine", "Open the browser", "Update my system", "How many lights are on?", "Remind me in 15 minutes", "Research with sources"],
        miraNote: "Cloud conversations need internet access and provider setup. Voice, home and phone features need their configuration and devices. Choose the holographic or rose face inside Mira.",
        arabicKicker: "Arabic from the root",
        arabicTitle: "Written *for* Arabic — not translated into it.",
        arabicBody: "The launcher, search, app names, dates, weather and the direction of the interface itself are Arabic inside the system, not a translation layer on top. Switch to English in one click.",
        arabicBullets: [
          "An RTL interface designed as RTL",
          "Meyar typography for Arabic and English",
          "Arabic · German · English keyboards on Alt+Shift",
          "Instant Arabic search across apps, files and commands",
        ],
        arabicCaption: "The MoOS launcher in Arabic — a screenshot from the system",
        worldsKicker: "Three worlds",
        worldsTitle: "Linux at the core. Android and Windows *on-demand*.",
        worlds: [
          { icon: Box, t: "Linux apps", b: "Sandboxed Flatpak apps from Flathub and the MoOS store, with clear updates." },
          { icon: Smartphone, t: "Android apps", b: "Run compatible apps in Waydroid, with installation support for APK and supported XAPK packages." },
          { icon: Laptop, t: "Windows apps", b: "Run compatible programs through Wine with a separate environment for each app." },
        ],
        statusKicker: "Where it is now",
        statusTitle: "What we test in *MoOS*.",
        statusBody: "We check boot and installation before publishing signed releases. Compatibility testing continues across more devices and workloads.",
        statusImage: "Desktop release date",
        statusCaption: "MoOS command centre — build version, rollback point and machine health",
        done: "Done",
        next: "Next",
        doneItems: [
          "Three signed images: desktop, NVIDIA and cloud — plus ARM64",
          "An offline installer that protects the USB stick",
          "Boot, install and reboot proven in the release gate",
          "Cloud blank-disk install and SSH key login tested on KVM",
          "ARM64 installation path for Oracle A1",
          `${mira} with chat, voice and tools through the configured cloud provider`,
        ],
        nextItems: [
          ...(isoReady ? [] : ["Permanent ISO hosting and public download"]),
          "Install testing across a range of real hardware",
          "Rollback tested against a deliberately broken update",
          `Simpler provider, voice and home setup inside ${mira}`,
          "A ready-to-import x86‑64 Cloud image for hosting platforms",
        ],
        safeKicker: "Atomic updates",
        safeTitle: "Updates arrive as *one* image — rollback stays ready.",
        safeBody: "An update arrives as a signed image and applies after reboot; the previous version stays on disk.",
        features: [
          { icon: ShieldCheck, t: "Signed and verified", b: "The installed system refuses any update not signed with the MoOS key." },
          { icon: RotateCcw, t: "Instant rollback", b: "One command — or one boot-menu entry — and you are back where you were." },
        ],
        updateTitle: "Update",
        rollbackTitle: "Roll back",
        themesKicker: "System personality",
        themesTitle: "The colours of MoOS",
        themesBody: "18 official looks. Choose the wallpaper and colours together in Appearance settings.",
        light: "Light looks",
        dark: "Dark looks",
        downloadKicker: "Download",
        downloadTitle: "Pick your edition.",
        downloadBody: "Try MoOS on your computer from USB or follow the Oracle guide to create a new server.",
        download: "Installation options",
        recommended: "Recommended",
        copy: "Copy",
        copied: "Copied",
        verifyTitle: "Verify it yourself",
        verifyBody: "Every release is signed — confirm the image really came from MoOS before installing:",
        isoTitle: "Bootable USB image",
        isoUnavailable: "The ISO download is enabled after its signature, checksum and public link are verified. Consult the installation guide for the available options for your edition.",
        isoSoon: "Coming soon",
        isoBody: "An x86-64 desktop ISO for Intel/AMD UEFI PCs, proven through boot and offline installation. Verify its SHA-256 and signature before writing the USB. Recommended: 16 GB RAM, 4 CPU cores and a 256 GB SSD; these are sizing recommendations, not universal hardware guarantees.",
        checksum: "Official SHA-256",
        signature: "Download signature",
        checksumFile: "Download SHA-256 file",
        guide: "Installation guide",
        finalTitle: "Try *MoOS* on your computer.",
        finalBody: "Start with the signed ISO and the illustrated installation guide.",
        more: "More apps",
        maintenanceMsg: "MoOS is being updated right now — downloads will return shortly.",
        editionCopy: {
          desktop: { name: "MoOS Desktop", summary: "Try and install from USB on Intel and AMD PCs." },
          nvidia: { name: "MoOS · NVIDIA", summary: "The desktop edition with an integrated NVIDIA driver." },
          cloud: { name: "MoOS Cloud", summary: "Install the signed edition on a blank disk in a UEFI x86-64 server, then connect over SSH.", guide: "Install MoOS Cloud" },
          arm: { name: "MoOS ARM", summary: "Start a new Oracle A1 server. Import the ARM64 disk and connect over SSH or in a browser.", guide: "Install on Oracle" },
        } as Record<string, { name: string; summary: string; guide?: string }>,
      };

  // Download links stay plain <a>: a next/link would prefetch the download API and
  // inflate the counter without a real click.
  const guideOrigin = staticDownloadOrigin ?? "https://moos-site.moalfarras-moos.workers.dev";
  const guideUrl = `${guideOrigin}/downloads/moos/${isAr ? "installation" : "installation-en"}`;
  const installationGuide = (id: string) => `${guideUrl}#${id}`;
  const isoHref = staticDownloadOrigin && release?.iso.url ? release.iso.url : "/api/os/download?type=iso";
  const signatureHref = staticDownloadOrigin ? release?.iso.signatureUrl : `${isoHref}&asset=signature`;
  const checksumHref = staticDownloadOrigin ? release?.iso.checksumUrl : `${isoHref}&asset=checksum`;
  const editionIcon = (id: string) => (id === "cloud" ? Cloud : id === "nvidia" ? Cpu : Monitor);
  // Only the qualified generic desktop ISO is advertised as a downloadable ISO.
  const primaryHref = isoReady ? isoHref : "#download";
  const primaryLabel = isoReady ? t.ctaIso : t.ctaInstaller;

  return (
    <div className="st-page mo3" dir={isAr ? "rtl" : "ltr"}>
      {/* ── Hero ── */}
      <section className="mo3-hero">
        <div className="mo3-hero-bg" aria-hidden="true" />
        <div className="st-container mo3-hero-inner">
          <div className="mo3-hero-copy">
            <Reveal y={12}>
              <p className="mo3-badge">
                <span className="mo3-dot" aria-hidden="true" />
                {t.badge}
              </p>
            </Reveal>
            <div className="mo3-brand">
              <Image src="/images/moos/moos-logo.png" alt="" width={56} height={56} />
              <span>MoOS</span>
            </div>
            <SplitHeadline as="h1" immediate delay={0.1} text={t.h1} className="mo3-title" />
            <Reveal delay={0.3} y={16}>
              <p className="mo3-lede">{t.sub}</p>
            </Reveal>
            <Reveal delay={0.42} y={16}>
              {maintenance ? (
                <p className="mo3-warn">{t.maintenanceMsg}</p>
              ) : (
                <div className="mo3-actions">
                  <a href={primaryHref} className="st-btn st-btn--primary st-btn--lg">
                    <Download size={18} aria-hidden />
                    {primaryLabel}
                  </a>
                  <a href={guideUrl} className="st-btn st-btn--ghost st-btn--lg">
                    <ArrowUpRight size={17} aria-hidden />
                    {t.guide}
                  </a>
                </div>
              )}
              <ul className="mo3-specs">
                {t.specs.map((spec) => (
                  <li key={spec}>{spec}</li>
                ))}
              </ul>
            </Reveal>
          </div>

          <div className="mo3-hero-visual">
            <TiltCard className="mo3-monitor" max={5}>
              <div className="mo3-monitor-screen">
                <Image
                  src="/images/moos/desktop-dark.webp"
                  alt={t.heroCaption}
                  fill
                  priority
                  sizes="(max-width: 900px) 92vw, 640px"
                  className="v3-cover"
                />
              </div>
              <span className="mo3-monitor-stand" aria-hidden="true" />
            </TiltCard>
            <div className="mo3-float mo3-float--launcher" aria-hidden="true">
              <span className="mo3-float-shot">
                <Image src="/images/moos/launcher-arabic.webp" alt="" fill sizes="240px" className="v3-cover" />
              </span>
              <span className="mo3-float-label">{t.floatLauncher}</span>
            </div>
            <div className="mo3-float mo3-float--ai" aria-hidden="true">
              <span className="mo3-orb" />
              <span className="mo3-float-label">{t.floatAi}</span>
            </div>
            <p className="mo3-caption">{t.heroCaption}</p>
          </div>
        </div>
      </section>

      {/* ── Film ── */}
      <section id="film" className="mo3-section mo3-film">
        <div className="st-container">
          <header className="mo3-head mo3-head--center">
            <p className="mo3-kicker">{t.filmKicker}</p>
            <SplitHeadline as="h2" text={t.filmTitle} className="mo3-h2" />
            <p className="mo3-body">{t.filmBody}</p>
          </header>
          <Reveal className="mo3-film-frame" y={36}>
            <LiteYouTube id={FILM.id} title={FILM.title} playLabel={t.play} />
          </Reveal>
        </div>
      </section>

      {/* ── Mira ── */}
      <section className="mo3-section mo3-mira" id="mira">
        <div className="st-container mo3-split">
          <div className="mo3-mira-intro">
            <p className="mo3-kicker">{t.miraKicker}</p>
            <SplitHeadline as="h2" text={t.miraTitle} className="mo3-h2" />
            <p className="mo3-body">{t.miraLead}</p>
          </div>
          <Stagger className="mo3-points mo3-mira-points" gap={0.08}>
            {t.miraPoints.map((point) => (
              <article className="mo3-point" key={point.t}>
                <span className="mo3-icon">
                  <point.icon size={19} aria-hidden />
                </span>
                <div>
                  <h3>{point.t}</h3>
                  <p>{point.b}</p>
                </div>
              </article>
            ))}
          </Stagger>
          <div className="mo3-split-media mo3-mira-media">
            <div className="mo3-mira-gallery">
              {([
                { face: "holo", label: t.miraHolo },
                { face: "rose", label: t.miraRose },
              ] as const).map(({ face, label }) => (
                <figure className="mo3-mira-capture" key={face}>
                  <a
                    href={"/images/moos/mira-" + face + "-" + locale + ".webp"}
                    target="_blank"
                    rel="noopener noreferrer"
                    className="mo3-window-shot mo3-mira-shot"
                    aria-label={label + " — " + t.miraOpen}
                  >
                    <Image
                      src={"/images/moos/mira-" + face + "-" + locale + ".webp"}
                      alt={label + ". " + t.miraCaption}
                      fill
                      sizes="(max-width: 900px) 92vw, 600px"
                      className="mo3-mira-image"
                    />
                  </a>
                  <figcaption className="mo3-caption">{label}</figcaption>
                </figure>
              ))}
            </div>
            <ul className="mo3-prompts" aria-label={isAr ? "أمثلة على الإجراءات" : "Example actions"}>
              {t.miraActions.map((action) => (
                <li key={action}>{action}</li>
              ))}
            </ul>
            <p className="mo3-caption">{t.miraCaption}</p>
            <p className="mo3-note">{t.miraNote}</p>
          </div>
        </div>
      </section>

      {/* ── Arabic native ── */}
      <section className="mo3-section">
        <div className="st-container mo3-split mo3-split--flip">
          <div className="mo3-split-copy">
            <p className="mo3-kicker">{t.arabicKicker}</p>
            <SplitHeadline as="h2" text={t.arabicTitle} className="mo3-h2" />
            <p className="mo3-body">{t.arabicBody}</p>
            <ul className="mo3-checks">
              {t.arabicBullets.map((bullet) => (
                <li key={bullet}>
                  <Check size={16} aria-hidden />
                  {bullet}
                </li>
              ))}
            </ul>
          </div>
          <Reveal className="mo3-split-media">
            <div className="mo3-shot">
              <Image src="/images/moos/launcher-arabic.webp" alt={t.arabicCaption} fill sizes="(max-width: 900px) 92vw, 640px" className="v3-cover" />
            </div>
            <p className="mo3-caption">{t.arabicCaption}</p>
          </Reveal>
        </div>
      </section>

      {/* ── Three worlds ── */}
      <section className="mo3-section">
        <div className="st-container">
          <header className="mo3-head">
            <p className="mo3-kicker">{t.worldsKicker}</p>
            <SplitHeadline as="h2" text={t.worldsTitle} className="mo3-h2" />
          </header>
          <Stagger className="mo3-worlds" gap={0.1}>
            {t.worlds.map((world) => (
              <article className="mo3-world" key={world.t}>
                <span className="mo3-icon mo3-icon--lg">
                  <world.icon size={22} aria-hidden />
                </span>
                <h3>{world.t}</h3>
                <p>{world.b}</p>
              </article>
            ))}
          </Stagger>
          <Reveal className="mo3-icons-strip">
            <Image src="/images/moos/app-icons.webp" alt={isAr ? "أيقونات تطبيقات MoOS" : "MoOS app icons"} width={1320} height={528} sizes="(max-width: 900px) 92vw, 760px" />
          </Reveal>
        </div>
      </section>

      {/* ── Status ── */}
      <section className="mo3-section mo3-status" id="status">
        <div className="st-container">
          <header className="mo3-head">
            <p className="mo3-kicker">{t.statusKicker}</p>
            <SplitHeadline as="h2" text={t.statusTitle} className="mo3-h2" />
            <p className="mo3-body">{t.statusBody}</p>
          </header>
          <div className="mo3-status-grid">
            <Reveal className="mo3-status-media">
              <div className="mo3-shot mo3-shot--tall">
                <Image src="/images/moos/control-center-arabic.webp" alt={t.statusCaption} fill sizes="(max-width: 900px) 92vw, 620px" className="v3-cover v3-top" />
              </div>
              <p className="mo3-caption">{t.statusCaption}</p>
              {releaseDate ? (
                <p className="mo3-release">
                  <span>{t.statusImage}</span>
                  <strong>{releaseDate}</strong>
                </p>
              ) : null}
            </Reveal>
            <div className="mo3-lists">
              <Reveal className="mo3-list mo3-list--done">
                <h3>
                  <Check size={18} aria-hidden />
                  {t.done}
                </h3>
                <ul>
                  {t.doneItems.map((item) => (
                    <li key={item}>{item}</li>
                  ))}
                </ul>
              </Reveal>
              <Reveal className="mo3-list mo3-list--next" delay={0.1}>
                <h3>
                  <CircleDashed size={18} aria-hidden />
                  {t.next}
                </h3>
                <ul>
                  {t.nextItems.map((item) => (
                    <li key={item}>{item}</li>
                  ))}
                </ul>
              </Reveal>
            </div>
          </div>
        </div>
      </section>

      {/* ── Atomic updates ── */}
      <section className="mo3-section">
        <div className="st-container">
          <header className="mo3-head">
            <p className="mo3-kicker">{t.safeKicker}</p>
            <SplitHeadline as="h2" text={t.safeTitle} className="mo3-h2" />
            <p className="mo3-body">{t.safeBody}</p>
          </header>
          <div className="mo3-duo">
            <Reveal className="mo3-card">
              <span className="mo3-icon">
                <ShieldCheck size={19} aria-hidden />
              </span>
              <h3>{t.features[0].t}</h3>
              <p>{t.features[0].b}</p>
              <h4>
                <RefreshCw size={15} aria-hidden />
                {t.updateTitle}
              </h4>
              <MoosCopyLine command="moai-do update" copyLabel={t.copy} copiedLabel={t.copied} />
            </Reveal>
            <Reveal className="mo3-card" delay={0.1}>
              <span className="mo3-icon">
                <RotateCcw size={19} aria-hidden />
              </span>
              <h3>{t.features[1].t}</h3>
              <p>{t.features[1].b}</p>
              <h4>
                <RotateCcw size={15} aria-hidden />
                {t.rollbackTitle}
              </h4>
              <MoosCopyLine command="sudo bootc rollback && sudo systemctl reboot" copyLabel={t.copy} copiedLabel={t.copied} />
            </Reveal>
          </div>
        </div>
      </section>

      {/* ── Themes ── */}
      <section id="themes" className="mo3-section">
        <div className="st-container">
          <header className="mo3-head">
            <p className="mo3-kicker">{t.themesKicker}</p>
            <h2 className="mo3-h2">{t.themesTitle}</h2>
            <p className="mo3-body">{t.themesBody}</p>
          </header>
          {(["dark", "light"] as const).map((tone) => (
            <div className="mo3-theme-group" key={tone}>
              <h3>{t[tone]}</h3>
              <div className="mo3-themes">
                {themeCatalog.themes.filter((theme) => theme.tone === tone).map((theme) => (
                  <figure className="mo3-theme" key={theme.id} data-theme-id={theme.id}>
                    <span className="mo3-theme-shot">
                      <Image
                        src={`/images/moos/themes/official/${theme.id}.webp`}
                        alt={isAr ? `خلفية ${theme.ar}` : `${theme.en} wallpaper`}
                        fill
                        sizes="(max-width: 640px) 46vw, (max-width: 1000px) 30vw, 265px"
                        className="v3-cover"
                      />
                    </span>
                    <figcaption>{theme[locale]}</figcaption>
                  </figure>
                ))}
              </div>
            </div>
          ))}
        </div>
      </section>

      {/* ── Download ── */}
      <section id="download" className="mo3-section mo3-download">
        <div className="st-container">
          <header className="mo3-head">
            <p className="mo3-kicker">{t.downloadKicker}</p>
            <SplitHeadline as="h2" text={t.downloadTitle} className="mo3-h2" />
            <p className="mo3-body">{t.downloadBody}</p>
          </header>
          <div className="mo3-editions">
            {editions.map((edition) => {
              const Icon = editionIcon(edition.id);
              const copy = t.editionCopy[edition.id];
              return (
                <article key={edition.id} className={`mo3-edition${edition.recommended ? " is-featured" : ""}`}>
                  <div className="mo3-edition-head">
                    <span className="mo3-icon">
                      <Icon size={19} aria-hidden />
                    </span>
                    {edition.recommended ? <span className="mo3-pill">{t.recommended}</span> : null}
                  </div>
                  <h3>{copy?.name ?? edition.name}</h3>
                  <p>{copy?.summary ?? edition.summary}</p>
                  {maintenance ? (
                    <span className="st-btn st-btn--ghost" aria-disabled="true">
                      <Download size={16} aria-hidden />
                      {t.download}
                    </span>
                  ) : edition.id === "desktop" && isoReady ? (
                    <>
                      <a href={isoHref} className={`st-btn ${edition.recommended ? "st-btn--primary" : "st-btn--ghost"}`}>
                        <Download size={16} aria-hidden />
                        {t.ctaIso}
                      </a>
                      <a href={installationGuide("desktop")} className="st-btn st-btn--ghost">
                        <ArrowUpRight size={16} aria-hidden />
                        {isAr ? "دليل التثبيت بالصور" : "Illustrated installation guide"}
                      </a>
                    </>
                  ) : (
                    <a href={installationGuide(edition.id)} className="st-btn st-btn--ghost">
                      <ArrowUpRight size={16} aria-hidden />
                      {copy?.guide ?? t.guide}
                    </a>
                  )}
                </article>
              );
            })}
          </div>

          <div className="mo3-duo mo3-duo--tight">
            <div className="mo3-card">
              <h3>
                <ShieldCheck size={17} aria-hidden />
                {t.verifyTitle}
              </h3>
              <p>{t.verifyBody}</p>
              <MoosCopyLine command={`cosign verify --key ${signingKeyUrl} ${desktopImage}`} copyLabel={t.copy} copiedLabel={t.copied} />
            </div>
            <div className="mo3-card mo3-iso">
              <h3>
                <Disc3 size={17} aria-hidden />
                {t.isoTitle}
              </h3>
              {isoReady ? (
                <>
                  <p>{t.isoBody}</p>
                  {isoVersion ? (
                    <p className="mo3-release">
                      <span>{t.isoVersionLabel}</span>
                      <strong><bdi dir="ltr">{isoVersion}</bdi></strong>
                      {isoSize ? <bdi>{isoSize}</bdi> : null}
                    </p>
                  ) : null}
                  <a href={isoHref} className="st-btn st-btn--primary">
                    <Download size={16} aria-hidden />
                    {t.ctaIso}
                  </a>
                  <div className="mo3-actions">
                    {signatureHref ? <a href={signatureHref} className="st-btn st-btn--ghost">{t.signature}</a> : null}
                    {checksumHref ? <a href={checksumHref} className="st-btn st-btn--ghost">{t.checksumFile}</a> : null}
                  </div>
                  {isoSha ? (
                    <>
                      <span className="mo3-or">{t.checksum}</span>
                      <MoosCopyLine command={isoSha} copyLabel={t.copy} copiedLabel={t.copied} />
                    </>
                  ) : null}
                </>
              ) : (
                <>
                  <p>{t.isoUnavailable}</p>
                  <span className="mo3-pill mo3-pill--muted">{t.isoSoon}</span>
                </>
              )}
            </div>
          </div>
        </div>
      </section>

      {/* ── Final ── */}
      <section className="mo3-section mo3-section--last">
        <div className="st-container">
          <Reveal className="mo3-final">
            <div className="mo3-final-art" aria-hidden="true">
              <Image src="/images/moos/themes/official/org.moos.ui2.aurora.webp" alt="" fill sizes="100vw" className="v3-cover" />
            </div>
            <Image src="/images/moos/moos-logo.png" alt="" width={72} height={72} className="mo3-final-logo" />
            <SplitHeadline as="h2" text={t.finalTitle} className="mo3-h2" />
            <p className="mo3-body">{t.finalBody}</p>
            <div className="mo3-actions mo3-actions--center">
              <a href={primaryHref} className="st-btn st-btn--primary st-btn--lg">
                <Download size={18} aria-hidden />
                {primaryLabel}
              </a>
              <a href={repoUrl} target="_blank" rel="noopener noreferrer" className="st-btn st-btn--ghost st-btn--lg">
                <GitBranch size={17} aria-hidden />
                {t.ctaRepo}
                <ArrowUpRight size={15} aria-hidden />
              </a>
              {showAppDirectory ? <Link href={`/${locale}/apps`} prefetch={false} className="st-btn st-btn--ghost st-btn--lg">
                {t.more}
              </Link> : null}
            </div>
          </Reveal>
        </div>
      </section>
    </div>
  );
}
