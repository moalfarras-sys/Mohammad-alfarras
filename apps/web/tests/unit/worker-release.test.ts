// @vitest-environment node
import { describe, it, expect, vi } from "vitest";
import windows from "../../public/downloads/moplayer/windows/latest-windows.json";
import moos from "../../public/downloads/moos/latest-moos.json";

const state = vi.hoisted(() => ({ cms: {} as Record<string, unknown> }));
vi.mock("@/lib/content/store", () => ({
  readSnapshot: async () => ({}),
  getSiteSetting: () => state.cms,
}));
vi.mock("node:fs/promises", () => ({ readFile: async () => { throw new Error("No public disk"); } }));

const { readLatestWindowsRelease } = await import("@/lib/windows-release");
const { readLatestMoosRelease } = await import("@/lib/moos-release");

describe("Worker release manifests", () => {
  it("provides both PC assets and the signed ISO without disk access", async () => {
    const release = await readLatestWindowsRelease();
    expect(release?.downloadUrl).toEqual(windows.downloadUrl);
    expect(release?.portableDownloadUrl).toEqual(windows.portableDownloadUrl);
    expect((await readLatestMoosRelease())?.iso.sha256).toEqual(moos.iso.sha256);
  });
  it("honors the dashboard maintenance switch while keeping release files", async () => {
    state.cms = { maintenance: true };
    expect(await readLatestWindowsRelease()).toMatchObject({
      maintenance: true, downloadUrl: windows.downloadUrl, portableDownloadUrl: windows.portableDownloadUrl,
    });
  });
});
