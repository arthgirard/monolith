import { onDomain } from "./sites";

export const BLOCK_PAGE = "/block/block.html";

/** One redirect rule per closed site, covering its subdomains, for pages and embedded frames. */
export function buildRules(domains: string[]): chrome.declarativeNetRequest.Rule[] {
  return domains.map((domain, i) => ({
    id: i + 1,
    priority: 1,
    condition: {
      requestDomains: [domain],
      resourceTypes: ["main_frame", "sub_frame"] as chrome.declarativeNetRequest.ResourceType[],
    },
    action: {
      type: "redirect" as chrome.declarativeNetRequest.RuleActionType,
      redirect: { extensionPath: `${BLOCK_PAGE}?site=${encodeURIComponent(domain)}` },
    },
  }));
}

/** Open tabs already on a closed site: rules only catch new requests, so these are sent over by hand. */
export function tabsToRedirect(tabs: { id?: number; url?: string }[], domains: string[]): { id: number; domain: string }[] {
  const out: { id: number; domain: string }[] = [];
  for (const tab of tabs) {
    if (tab.id === undefined || !tab.url) continue;
    let host: string;
    try {
      const url = new URL(tab.url);
      if (url.protocol !== "http:" && url.protocol !== "https:") continue;
      host = url.hostname;
    } catch {
      continue;
    }
    const domain = domains.find((d) => onDomain(host, d));
    if (domain) out.push({ id: tab.id, domain });
  }
  return out;
}
