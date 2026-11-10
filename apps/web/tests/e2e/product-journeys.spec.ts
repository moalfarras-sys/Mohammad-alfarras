import { expect, test } from "@playwright/test";

for (const locale of ["ar", "en"]) {
  test(`${locale} product and activation pages fit the viewport without script errors`, async ({ page }, testInfo) => {
    await page.emulateMedia({ reducedMotion: "reduce" });
    const errors: string[] = [];
    page.on("pageerror", (error) => errors.push(`${page.url()}: ${error.message}`));
    for (const [name, route] of [
      ["home", ""],
      ["pro", "/apps/moplayer2"],
      ["activation", "/activate?product=moplayer2"],
    ]) {
      const response = await page.goto(`/${locale}${route}`);
      expect(response?.status()).toBe(200);
      await expect(page.locator("main").first()).toBeVisible();
      await expect(page.locator("html")).toHaveAttribute("dir", locale === "ar" ? "rtl" : "ltr");
      await page.evaluate(() => document.fonts.ready);
      expect(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth + 1)).toBe(true);
      await page.screenshot({ path: testInfo.outputPath(`${locale}-${name}.png`) });
    }
    expect(errors).toEqual([]);
  });
}

// CountUp must render the same initial text on the server and client, even
// when the browser reports reduced motion before hydration.
for (const locale of ["ar", "en"]) {
  test(`${locale} work counters hydrate with reduced motion`, async ({ page }) => {
    await page.emulateMedia({ reducedMotion: "reduce" });
    const errors: string[] = [];
    page.on("pageerror", (error) => errors.push(error.message));
    await page.goto(`/${locale}/work`);
    await expect(page.locator(".v3w-stats dd")).toHaveCount(2);
    for (const counter of await page.locator(".v3w-stats dd").all()) {
      await expect(counter).not.toHaveText(/^[0٠]$/);
    }
    await expect(page.locator("#alhasakah-app")).toHaveCount(1);
    expect(errors).toEqual([]);
  });
}
