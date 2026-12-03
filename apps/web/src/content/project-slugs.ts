export const legacyProjectSlugs = new Map([
  ["alhasakah", "alhasakah-net"],
  ["qamishli", "qamishli-net"],
  ["seel", "seeltransport"],
  ["schnell", "schnellsicherumzug"],
  ["schnell-sicher", "schnellsicherumzug"],
]);

export function canonicalProjectSlug(slug: string): string {
  return legacyProjectSlugs.get(slug) ?? slug;
}
