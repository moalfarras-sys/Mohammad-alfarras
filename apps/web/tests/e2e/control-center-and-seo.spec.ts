import { expect, test } from "@playwright/test";

test.describe("public site smoke", () => {
  test("Arabic home hero is visible", async ({ page }) => {
    await page.goto("/ar");
    await expect(page.locator("html")).toHaveAttribute("dir", "rtl");
    await expect(page.locator("main").first()).toBeVisible();
    await expect(
      page.getByRole("navigation").first().getByRole("link", { name: "AI", exact: true }),
    ).toHaveCount(0);
    await expect(page.getByRole("button", { name: /تحدّث مع Mo AI/ })).toBeVisible();
  });

  test("English work surface loads", async ({ page }) => {
    await page.goto("/en/work");
    await expect(page.getByRole("heading", { level: 1, name: /Projects that are live/i })).toBeVisible();
    await expect(page.getByRole("group", { name: "Filter projects" })).toBeVisible();

    const caseStudyLink = page.getByRole("link", { name: /^Read the case —/ }).first();
    await expect(caseStudyLink).toHaveAttribute("href", /^\/en\/work\/.+/);
    await caseStudyLink.click();
    await expect(page).toHaveURL(/\/en\/work\/.+/);

    await page.getByRole("button", { name: "Ask the assistant", exact: true }).click();
    await expect(page.locator(".mo-ai-panel")).toBeVisible();
    await expect(page.locator(".mo-ai-form input")).toHaveValue(/Walk me through the .+ case study/, {
      timeout: 10_000,
    });
  });

  test("Arabic work discovery stays readable on mobile", async ({ page }) => {
    await page.setViewportSize({ width: 390, height: 844 });
    await page.goto("/ar/work");

    await expect(page.locator("html")).toHaveAttribute("dir", "rtl");
    await expect(page.getByRole("heading", { level: 1, name: /مشاريع.*تعمل فعلاً/ })).toBeVisible();
    const hasHorizontalOverflow = await page.evaluate(
      () => document.documentElement.scrollWidth > document.documentElement.clientWidth + 1,
    );
    expect(hasHorizontalOverflow).toBe(false);
  });

  test("case studies expose the story and project navigation", async ({ page }) => {
    await page.goto("/en/work/moplayer");
    await expect(page.getByText("From brief to outcome", { exact: true })).toBeVisible();
    await expect(page.getByRole("heading", { name: "What actually changed?" })).toBeVisible();
    await expect(page.getByRole("navigation", { name: "Project navigation" })).toBeVisible();
  });

  test("localized support loads the request form and keeps confirmation links working", async ({ page }) => {
    for (const locale of ["ar", "en"]) {
      const response = await page.goto(`/${locale}/support?support=sent`, { timeout: 15_000 });
      expect(response?.status()).toBe(200);
      await expect(page.locator(".st-notice[role=status]")).toBeVisible();
      await expect(page.locator('form input[name="email"]')).toBeVisible();
      await expect(page.locator('.st-channels a[href^="mailto:"]')).toBeVisible();
    }
  });

  test("MoPlayer activation surfaces load on mobile", async ({ page }) => {
    await page.setViewportSize({ width: 390, height: 844 });
    await page.goto("/en/activate");
    await expect(page.getByRole("heading", { name: /Activate your device/i })).toBeVisible();
    await expect(page.getByRole("textbox", { name: /Device code/i })).toBeVisible();
    await expect(page.getByRole("button", { name: /Open Mo Ai assistant/i })).toHaveCount(0);

    await page.goto("/ar/activate");
    await expect(page.locator('[lang="ar"][dir="rtl"]').first()).toBeVisible();
    await expect(page.getByRole("textbox").first()).toBeVisible();
  });
});

test.describe("legacy public admin redirects", () => {
  test("localized admin routes leave the public site", async ({ request }) => {
    for (const path of ["/ar/admin", "/en/admin", "/en/admin/settings"]) {
      const response = await request.get(path, { maxRedirects: 0 });
      expect(response.status()).toBe(308);
      expect(response.headers().location).toMatch(
        /^https:\/\/admin\.moalfarras\.de(?:\/|\/website)?$/,
      );
    }
  });
});

test.describe("search indexing signals", () => {
  test("legacy static-export index files permanently redirect to canonical pages", async ({
    request,
  }) => {
    const cases = [
      ["/index.html", "/ar"],
      ["/ar/index.html", "/ar"],
      ["/en/index.html", "/en"],
    ] as const;

    for (const [path, destination] of cases) {
      const response = await request.get(path, { maxRedirects: 0 });
      expect(response.status()).toBe(308);
      expect(response.headers().location).toBe(destination);
    }
  });

  test("sitemap only advertises final indexable public pages", async ({ request }) => {
    const response = await request.get("/sitemap.xml");
    expect(response.ok()).toBe(true);

    const body = await response.text();
    expect(body).toContain("<loc>https://moalfarras.de/en</loc>");
    expect(body).not.toContain("<loc>https://moalfarras.de/en/ai</loc>");
    expect(body).not.toContain("<loc>https://moalfarras.de/ar/ai</loc>");
    expect(body).toContain("<loc>https://moalfarras.de/en/apps/moplayer2</loc>");
    expect(body).toContain("<loc>https://moalfarras.de/en/moos</loc>");
    expect(body).toContain("<loc>https://moalfarras.de/downloads/moos/installation-en</loc>");
    expect(body).not.toContain("<loc>https://moalfarras.de/app</loc>");
    expect(body).not.toContain("<loc>https://moalfarras.de/privacy</loc>");
    expect(body).not.toContain("<loc>https://moalfarras.de/support</loc>");

    const homeEntry = body.match(
      /<url>\s*<loc>https:\/\/moalfarras\.de\/en<\/loc>[\s\S]*?<\/url>/,
    )?.[0];
    expect(homeEntry).toBeTruthy();
    expect(homeEntry).toContain("<lastmod>2026-09-28T00:00:00.000Z</lastmod>");
  });

  test("published case studies resolve with the bundled project catalogue", async ({ request }) => {
    for (const locale of ["ar", "en"]) {
      for (const slug of ["alhasakah-net", "qamishli-net", "moalfarras-space", "seeltransport", "schnellsicherumzug"]) {
        const path = `/${locale}/work/${slug}`;
        const response = await request.get(path, { maxRedirects: 0 });
        expect(response.status(), path).toBe(200);
        expect(await response.text()).toContain(`href="https://moalfarras.de${path}"`);
      }
      const legacy = await request.get(`/${locale}/work/seel`, { maxRedirects: 0 });
      expect(legacy.status()).toBe(308);
      expect(legacy.headers().location).toBe(`/${locale}/work/seeltransport`);
    }
  });

  test("localized pages publish self-canonical language alternates", async ({ request }) => {
    const response = await request.get("/ar/about");
    expect(response.ok()).toBe(true);

    // The site is Arabic-first: x-default always points at the /ar variant.
    const body = await response.text();
    expect(body).toMatch(
      /<link rel="canonical" href="https:\/\/moalfarras\.de\/ar\/about"/i,
    );
    expect(body).toMatch(
      /<link rel="alternate" hreflang="x-default" href="https:\/\/moalfarras\.de\/ar\/about"/i,
    );
    expect(body).toMatch(
      /<link rel="alternate" hreflang="en" href="https:\/\/moalfarras\.de\/en\/about"/i,
    );
  });

  test("retired assistant pages redirect home and auto-open the chat widget", async ({
    request,
  }) => {
    for (const locale of ["ar", "en"]) {
      const response = await request.get(`/${locale}/ai`, { maxRedirects: 0 });
      expect(response.status()).toBe(307);
      expect(response.headers().location).toBe(`/${locale}?ai=open`);
    }
  });
});


test("MoOS and both installation guides stay on the public origin", async ({ page }) => {
  await page.goto("/en");
  const origin = new URL(page.url()).origin;
  await page.locator("a.v3h-moos-link").click();
  await expect(page).toHaveURL(`${origin}/en/moos`);
  await page.locator('a[href="/downloads/moos/installation-en"]').first().click();
  await expect(page).toHaveURL(`${origin}/downloads/moos/installation-en`);
  await expect(page.getByRole("heading", { level: 1, name: "Get started with MoOS" })).toBeVisible();
  await page.getByRole("link", { name: "العربية", exact: true }).click();
  await expect(page).toHaveURL(`${origin}/downloads/moos/installation`);
  await expect(page.locator("html")).toHaveAttribute("dir", "rtl");
  await expect(page.locator('link[rel="canonical"]')).toHaveAttribute("href", "https://moalfarras.de/downloads/moos/installation");
  await page.locator('a[href="#arm"]').first().click();
  await expect(page.locator('#arm a.st-btn--primary')).toHaveAttribute("href", /^https:\/\/github\.com\/moalfarras-sys\/moos-image\/actions\/runs\/\d+#artifacts$/);
});
