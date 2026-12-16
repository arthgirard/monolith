import type { RemoteState, Site } from "./state";

/** The server's cap on each of the account's lists (added sites, turned-off phone sites). */
export const MAX_SITES = 50;

/** What one edit of the popup's list asks the server for. */
export type Change = { type: "sites"; domains: string[] } | { type: "off"; domains: string[] } | { type: "none" } | { type: "limit" };

const extrasOf = (state: RemoteState | null) => state?.sites.filter((s) => s.from === "computer").map((s) => s.domain) ?? [];
// A state stored by 0.1.0 has no off list.
const offOf = (state: RemoteState | null) => state?.off ?? [];

/** × on a row: a phone import is turned off (and remembered), a site added here is dropped. */
export function onRemove(state: RemoteState, domain: string): Change {
  const site = state.sites.find((s) => s.domain === domain);
  if (!site) return { type: "none" };
  if (site.from === "computer") return { type: "sites", domains: extrasOf(state).filter((d) => d !== domain) };
  const off = offOf(state);
  if (off.length >= MAX_SITES) return { type: "limit" };
  return { type: "off", domains: [...off, domain] };
}

/** "+ Add a site": a turned-off phone import comes back; anything new is added here. */
export function onAdd(state: RemoteState | null, domain: string): Change {
  const off = offOf(state);
  if (off.includes(domain)) return { type: "off", domains: off.filter((d) => d !== domain) };
  if (state?.sites.some((s) => s.domain === domain)) return { type: "none" };
  const extras = extrasOf(state);
  if (extras.length >= MAX_SITES) return { type: "limit" };
  return { type: "sites", domains: [...extras, domain] };
}

/** The popup's two groups: sites the phone brought, and sites added on a computer. */
export function groupSites(sites: Site[]): { phone: Site[]; added: Site[] } {
  return { phone: sites.filter((s) => s.from === "phone"), added: sites.filter((s) => s.from !== "phone") };
}
