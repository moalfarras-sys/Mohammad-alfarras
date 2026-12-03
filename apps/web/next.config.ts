import path from "node:path";
import type { NextConfig } from "next";
import { legacyProjectSlugs } from "./src/content/project-slugs";

const adminAppUrl = process.env.NEXT_PUBLIC_ADMIN_APP_URL || "https://admin.moalfarras.de";
const moosSiteUrl = "https://moos-site.moalfarras-moos.workers.dev";

const nextConfig: NextConfig = {
  // Preserve the repository's maintained agent guide during local development.
  agentRules: false,
  transpilePackages: ["@moalfarras/shared"],
  async rewrites() {
    // Cloudflare serves the published guides and release files without moving visitors off the site.
    return {
      beforeFiles: [
        { source: "/downloads/moos/:guide(installation|installation-en)", destination: `${moosSiteUrl}/downloads/moos/:guide` },
        { source: "/downloads/moos/guide-assets/:path*", destination: `${moosSiteUrl}/downloads/moos/guide-assets/:path*` },
        { source: "/downloads/moos/:asset(latest-moos\\.json|delivery-proof\\.json|moos-install\\.sh|moos-cloud-install\\.sh)", destination: `${moosSiteUrl}/downloads/moos/:asset` },
        { source: "/api/os/download", destination: `${moosSiteUrl}/api/os/download` },
      ],
    };
  },
  async redirects() {
    return [
      // Retire legacy static-export entrypoints that Google still crawls.
      // Keep them as permanent redirects instead of serving a soft/hard 404.
      { source: "/index.html", destination: "/ar", permanent: true },
      { source: "/:locale(en|ar)/index.html", destination: "/:locale", permanent: true },
      ...Array.from(legacyProjectSlugs, ([legacy, canonical]) => ({
        source: `/:locale(en|ar)/work/${legacy}`,
        destination: `/:locale/work/${canonical}`,
        permanent: true,
      })),
      { source: "/:locale(en|ar)/admin", destination: adminAppUrl, permanent: true },
      { source: "/:locale(en|ar)/admin/:path*", destination: `${adminAppUrl}/website`, permanent: true },
      // Friendly Pro aliases -> canonical moplayer2 URL (protects old links and typos).
      { source: "/:locale(en|ar)/apps/moplayerpro", destination: "/:locale/apps/moplayer2", permanent: true },
      { source: "/:locale(en|ar)/apps/moplayer-pro", destination: "/:locale/apps/moplayer2", permanent: true },
      // Mo AI is a floating widget, not a page: old /ai URLs land on home with
      // the chat auto-opened (?ai=open is consumed by the widget loader).
      { source: "/:locale(en|ar)/ai", destination: "/:locale?ai=open", permanent: false },
      { source: "/:locale(en|ar)/apps/moos", destination: "/:locale/moos", permanent: true },
      { source: "/moos", destination: "/ar/moos", permanent: true },
      { source: "/downloads/moos/:guide(installation|installation-en).html", destination: "/downloads/moos/:guide", permanent: true },
      { source: "/downloads/moos/arm", destination: "/downloads/moos/installation#arm", permanent: true },
      // Nested MoPlayer aliases the owner expects to work.
      { source: "/:locale(en|ar)/apps/moplayer/pro", destination: "/:locale/apps/moplayer2", permanent: true },
      { source: "/:locale(en|ar)/apps/moplayer/pc", destination: "/:locale/apps/moplayer-pc", permanent: true },
      // Legacy static APK URLs: binaries moved to GitHub Releases (free Vercel
      // bandwidth); the download API 307s old clients to the current asset.
      { source: "/downloads/moplayer2/app-release.apk", destination: "/api/app/download/latest?product=moplayer2", permanent: false },
      { source: "/downloads/moplayer/app-sideload-universal-release.apk", destination: "/api/app/download/latest?product=moplayer", permanent: false },
      { source: "/downloads/moplayer/app-sideload-arm64-v8a-release.apk", destination: "/api/app/download/latest?product=moplayer", permanent: false },
      { source: "/downloads/moplayer/app-sideload-armeabi-v7a-release.apk", destination: "/api/app/download/latest?product=moplayer", permanent: false },
    ];
  },
  turbopack: {
    root: path.join(process.cwd(), "../.."),
  },
  images: {
    formats: ["image/avif", "image/webp"],
    deviceSizes: [384, 480, 640, 750, 828, 1080, 1200, 1920],
    qualities: [60, 65, 70, 75],
    minimumCacheTTL: 2592000,
    dangerouslyAllowSVG: true,
    contentSecurityPolicy: "default-src 'self'; script-src 'none'; sandbox;",
    remotePatterns: [
      {
        protocol: "https",
        hostname: "i.ytimg.com",
      },
      {
        protocol: "https",
        hostname: "img.youtube.com",
      },
      {
        protocol: "https",
        hostname: "yt3.ggpht.com",
      },
      {
        protocol: "https",
        hostname: "yt3.googleusercontent.com",
      },
      {
        protocol: "https",
        hostname: "ckefrnalgnbuaxsuufyx.supabase.co",
      },
      {
        protocol: "https",
        hostname: "media.api-sports.io",
      },
      {
        protocol: "https",
        hostname: "cdn.weatherapi.com",
      },
      {
        protocol: "https",
        hostname: "moalfarras.de",
      },
      {
        protocol: "https",
        hostname: "www.moalfarras.de",
      },
      {
        protocol: "https",
        hostname: "alhasakah.net",
      },
      {
        protocol: "https",
        hostname: "qamishli.net",
      },
      {
        protocol: "https",
        hostname: "xubrjnbolomqrgeutcfw.supabase.co",
      },
    ],
  },
  allowedDevOrigins: ["127.0.0.1"],
  outputFileTracingRoot: path.join(process.cwd(), "../.."),
  async headers() {
    const vercelScriptOrigin = "https://va.vercel-scripts.com";
    const devScriptDirective =
      process.env.NODE_ENV === "production"
        ? `'self' 'unsafe-inline' ${vercelScriptOrigin}`
        : `'self' 'unsafe-inline' 'unsafe-eval' ${vercelScriptOrigin}`;
    return [
      {
        source: "/(.*)",
        headers: [
          { key: "Strict-Transport-Security", value: "max-age=63072000; includeSubDomains; preload" },
          { key: "X-Content-Type-Options", value: "nosniff" },
          { key: "X-Frame-Options", value: "DENY" },
          { key: "Referrer-Policy", value: "strict-origin-when-cross-origin" },
          { key: "Permissions-Policy", value: "camera=(), microphone=(), geolocation=()" },
          {
            key: "Content-Security-Policy",
            value:
              `default-src 'self'; img-src 'self' https://moalfarras.de https://www.moalfarras.de https://alhasakah.net https://qamishli.net https://xubrjnbolomqrgeutcfw.supabase.co https://i.ytimg.com https://img.youtube.com https://yt3.ggpht.com https://yt3.googleusercontent.com https://ckefrnalgnbuaxsuufyx.supabase.co https://media.api-sports.io https://cdn.weatherapi.com data: blob:; style-src 'self' 'unsafe-inline' https://fonts.googleapis.com; font-src 'self' https://fonts.gstatic.com data:; script-src ${devScriptDirective}; connect-src 'self' https://ckefrnalgnbuaxsuufyx.supabase.co https://raw.githubusercontent.com ${vercelScriptOrigin}; frame-src https://www.youtube.com https://www.youtube-nocookie.com; object-src 'none'; base-uri 'self'; frame-ancestors 'none';`,
          },
        ],
      },
    ];
  },
};

export default nextConfig;
