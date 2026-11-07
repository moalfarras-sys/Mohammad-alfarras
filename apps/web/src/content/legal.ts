import type { Localized } from "./site";

export const privacyCopy = {
  en: {
    eyebrow: "Privacy",
    title: "Privacy policy for MoPlayer, MoPlayer Pro and moalfarras.space.",
    updated: "Last reviewed: November 7, 2026",
    intro:
      "This policy covers the MoPlayer Classic and MoPlayer Pro Android/Android TV apps, the Moalfarras website, activation, downloads and support. Privacy contact: Mohammad Alfarras, mohammad.alfarras@gmail.com.",
    sections: [
      {
        title: "A player for your own sources",
        body: "MoPlayer and MoPlayer Pro do not supply IPTV servers, channels, playlists, subscriptions or a media catalog. You choose a source you are authorized to use. Requests for its catalog, guide, artwork and playback go to that provider, which receives your network address and the credentials needed for the request under its own privacy practices.",
      },
      {
        title: "Data kept on your device",
        body: "Source addresses and credentials, imported catalogs, guide data, favorites, watch progress and app settings are saved locally so the player can work and resume playback. These are not a cloud watch-history service. Android cloud backup of app data is disabled. Remove sources in the app or clear app storage in Android settings to erase local app data; uninstalling also removes app-private data.",
      },
      {
        title: "Activation and QR source transfer",
        body: "When you use activation, the app sends a public device identifier, device type/name, app version and activation-session information to Moalfarras services to associate the device and process activation. Device/activation records may remain for that purpose. If you choose the website QR handoff, source details are encrypted temporarily on the service, delivered to the requesting device once, and removed after retrieval or expiry. This transfer is not permanent cloud storage of your provider credentials. Pro may keep an encrypted pending source locally until import finishes or its local expiry is reached.",
      },
      {
        title: "Optional weather, casting and external players",
        body: "Weather may use an IP-derived approximate city or the city you select, through Moalfarras weather services and providers such as IP-API and Open-Meteo. It does not request GPS location. You can disable weather or choose manual weather where available. If you choose Cast or an external player, playback addresses and media metadata are sent to the selected receiver or app so it can play the source. Google Cast components are subject to Google's privacy practices and may process device/diagnostic information.",
      },
      {
        title: "Network services and security",
        body: "The apps contact Moalfarras for configuration, activation and support information. Google Play builds use Google Play for app updates; direct-download builds can download a verified app update from our release service. Hosting, database and delivery providers process the information needed to operate these services and may retain operational/security logs, including network addresses and request details. Moalfarras endpoints use HTTPS. A source you choose, or a third-party service, may use HTTP; do not assume all playback traffic is encrypted. No advertising SDK is included in these Android builds.",
      },
      {
        title: "Website contact and support",
        body: "If you submit a website contact/support form, we process the details you provide, such as name, email, optional phone number and message, to respond and manage the request. Messages may be stored by our configured database and delivered by our email provider. Do not send provider passwords, playlist URLs or private viewing information in support messages or screenshots.",
      },
      {
        title: "Retention, deletion and your choices",
        body: "Local data remains until you remove it or clear app storage. QR source payloads expire or are removed after one-time retrieval; activation records, support messages and operational logs have separate operational retention and are not covered by that one-time deletion. To ask about access, correction or deletion of information held by Moalfarras, contact mohammad.alfarras@gmail.com and identify the relevant device or support request without sending provider credentials. We may need to verify the request and retain information required for security or legal obligations. Source providers and Google manage their own records and deletion requests.",
      },
    ],
    todoTitle: "Legal notice",
    todo: "Verified legal operator details are managed in the admin control center and published only when the required responsible name, address, and email are available.",
    contact: "Privacy contact",
  },
  ar: {
    eyebrow: "الخصوصية",
    title: "سياسة خصوصية MoPlayer وMoPlayer Pro وموقع moalfarras.space.",
    updated: "آخر مراجعة: 7 نوفمبر 2026",
    intro:
      "تغطي هذه السياسة تطبيقي MoPlayer كلاسيك وMoPlayer Pro على Android وAndroid TV، وموقع Moalfarras والتفعيل والتنزيل والدعم. مسؤول التواصل بشأن الخصوصية: محمد الفراس، mohammad.alfarras@gmail.com.",
    sections: [
      {
        title: "مشغّل لمصادرك الخاصة",
        body: "لا يوفّر MoPlayer أو MoPlayer Pro سيرفرات IPTV أو قنوات أو قوائم تشغيل أو اشتراكات أو مكتبة محتوى. تختار مصدراً تملك حق استخدامه. تُرسل طلبات مكتبته ودليله وصوره وتشغيله إلى مزوّد المصدر، الذي يتلقى عنوان الشبكة وبيانات الدخول اللازمة للطلب وفق ممارسات خصوصيته الخاصة.",
      },
      {
        title: "البيانات المحفوظة على جهازك",
        body: "تُحفظ عناوين المصادر وبيانات دخولها والمكتبات المستوردة والدليل والمفضلة وتقدّم المشاهدة والإعدادات محلياً لتشغيل التطبيق واستكمال المشاهدة. ليست هذه خدمة سجل مشاهدة سحابي. النسخ الاحتياطي السحابي لبيانات التطبيق عبر Android معطّل. يمكنك حذف المصادر من التطبيق أو مسح بياناته من إعدادات Android لحذف البيانات المحلية؛ وإلغاء التثبيت يحذف أيضاً بيانات التطبيق الخاصة.",
      },
      {
        title: "التفعيل ونقل المصدر عبر QR",
        body: "عند استخدام التفعيل، يرسل التطبيق معرّف جهاز عاماً ونوع الجهاز أو اسمه وإصدار التطبيق ومعلومات جلسة التفعيل إلى خدمات Moalfarras لربط الجهاز ومعالجة التفعيل. قد تبقى سجلات الجهاز والتفعيل لهذا الغرض. عند اختيار إرسال المصدر من الموقع عبر QR، تُشفّر تفاصيله مؤقتاً على الخدمة وتُسلّم مرة واحدة للجهاز الطالب ثم تُحذف بعد الاستلام أو انتهاء الصلاحية. هذا النقل ليس تخزيناً سحابياً دائماً لبيانات مزوّدك. قد يحتفظ Pro بمصدر معلّق مشفّر محلياً حتى اكتمال الاستيراد أو انتهاء صلاحيته المحلية.",
      },
      {
        title: "الطقس والبث والمشغّلات الخارجية الاختيارية",
        body: "قد يستخدم الطقس مدينة تقريبية مستنتجة من عنوان الشبكة أو المدينة التي تختارها، عبر خدمات طقس Moalfarras ومزوّدين مثل IP-API وOpen-Meteo، دون طلب موقع GPS. يمكنك تعطيل الطقس أو اختيار الطقس اليدوي حيث يتاح. إذا اخترت Cast أو مشغّلاً خارجياً، تُرسل عناوين التشغيل وبيانات الوسائط إلى الجهاز أو التطبيق المحدد لتشغيل المصدر. تخضع مكوّنات Google Cast لممارسات خصوصية Google وقد تعالج معلومات الجهاز والتشخيص.",
      },
      {
        title: "الخدمات الشبكية والأمان",
        body: "يتصل التطبيقان بخدمات Moalfarras لجلب الإعدادات ومعلومات التفعيل والدعم. تدير Google Play تحديثات نسخة المتجر، بينما تستطيع نسخة التحميل المباشر تنزيل تحديث تطبيق موثّق من خدمة الإصدارات لدينا. يعالج مزوّدو الاستضافة وقاعدة البيانات والتوصيل المعلومات اللازمة لتشغيل هذه الخدمات، وقد يحتفظون بسجلات تشغيل وأمان تشمل عناوين الشبكة وتفاصيل الطلبات. تستخدم خدمات Moalfarras بروتوكول HTTPS. قد يستخدم المصدر الذي تختاره أو خدمة خارجية HTTP؛ لذلك لا تفترض أن كل حركة التشغيل مشفّرة. لا تتضمن هاتان النسختان من Android حزمة إعلانات.",
      },
      {
        title: "التواصل والدعم عبر الموقع",
        body: "إذا أرسلت نموذج تواصل أو دعم، نعالج التفاصيل التي تختار تقديمها، مثل الاسم والبريد والهاتف الاختياري والرسالة، للرد وإدارة الطلب. قد تُخزّن الرسائل في قاعدة البيانات المضبوطة وتُرسل عبر مزوّد البريد. لا ترسل كلمات مرور المزوّد أو روابط قوائم التشغيل أو تفاصيل المشاهدة الخاصة ضمن رسائل الدعم أو الصور.",
      },
      {
        title: "الاحتفاظ والحذف وخياراتك",
        body: "تبقى البيانات المحلية حتى تحذفها أو تمسح بيانات التطبيق. تنتهي صلاحية محتوى مصدر QR أو يُحذف بعد استلامه مرة واحدة؛ وللسجلات التشغيلية وسجلات التفعيل ورسائل الدعم احتفاظ تشغيلي منفصل لا يشمله حذف المصدر لمرة واحدة. للاستفسار أو طلب الوصول إلى بيانات تحتفظ بها Moalfarras أو تصحيحها أو حذفها، راسل mohammad.alfarras@gmail.com وحدّد الجهاز أو طلب الدعم المعني دون إرسال بيانات دخول المزوّد. قد نحتاج إلى التحقق من الطلب والاحتفاظ بمعلومات لازمة للأمان أو الالتزامات القانونية. يدير مزوّدو المصادر وGoogle سجلاتهم وطلبات حذفها بأنفسهم.",
      },
    ],
    todoTitle: "الإشعار القانوني",
    todo: "تُدار بيانات المشغّل القانونية من لوحة الإدارة ولا تُنشر إلا بعد تأكيد الاسم والعنوان والبريد المطلوبين.",
    contact: "تواصل بخصوص الخصوصية",
  },
} satisfies Localized<{
  eyebrow: string;
  title: string;
  updated: string;
  intro: string;
  sections: Array<{ title: string; body: string }>;
  todoTitle: string;
  todo: string;
  contact: string;
}>;

export const supportCopy = {
  en: {
    eyebrow: "Support",
    title: "MoPlayer support inside the same product ecosystem.",
    intro:
      "Get help with MoPlayer installation, compatibility, releases, and downloads in the same product and privacy ecosystem.",
    sent: "Your support request was sent successfully.",
    directTitle: "Direct routes",
    formTitle: "Send support request",
    name: "Name",
    email: "Email",
    message: "Describe the issue or question",
    submit: "Send support request",
    privacy: "Privacy policy",
    product: "Product page",
    legalTitle: "Important product note",
    legal:
      "MoPlayer does not provide channels, playlists, subscriptions, or copyrighted media. Support can help with the app surface, installation, release compatibility, and download questions.",
    todoTitle: "Legal notice",
    todo: "Legal notice links are managed from the admin control center and appear only after the required operator details are verified.",
  },
  ar: {
    eyebrow: "الدعم",
    title: "دعم MoPlayer داخل منظومة المنتج نفسها.",
    intro:
      "استخدم هذه الصفحة لأسئلة التثبيت، التوافق، الإصدارات، أو التنزيل. دعم MoPlayer مرتبط بالمنتج والخصوصية ودراسة الحالة، وليس موقع مساعدة منفصلاً.",
    sent: "تم إرسال طلب الدعم بنجاح.",
    directTitle: "قنوات مباشرة",
    formTitle: "أرسل طلب دعم",
    name: "الاسم",
    email: "البريد الإلكتروني",
    message: "اشرح المشكلة أو السؤال",
    submit: "إرسال طلب الدعم",
    privacy: "سياسة الخصوصية",
    product: "صفحة المنتج",
    legalTitle: "ملاحظة مهمة عن المنتج",
    legal:
      "MoPlayer لا يوفّر قنوات أو قوائم تشغيل أو اشتراكات أو محتوى محمي الحقوق. الدعم يساعد في واجهة التطبيق، التثبيت، توافق الإصدارات، وأسئلة التنزيل.",
    todoTitle: "معلومات تحتاج تأكيد المالك",
    todo: "للاستخدام التجاري من ألمانيا، يجب تأكيد ما إذا كان يلزم ربط Impressum / إشعار قانوني من صفحات الدعم والمنتج.",
  },
} satisfies Localized<Record<string, string>>;
