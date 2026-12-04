import type { MetadataRoute } from "next";

import { SITE_URL } from "@/content/site";

export default function robots(): MetadataRoute.Robots {
  return {
    rules: {
      userAgent: "*",
      allow: ["/", "/downloads/moos/installation", "/downloads/moos/guide-assets/"],
      disallow: ["/admin", "/admin/", "/api/", "/downloads/", "/draft/", "/*/draft/"],
    },
    sitemap: `${SITE_URL}/sitemap.xml`,
  };
}
