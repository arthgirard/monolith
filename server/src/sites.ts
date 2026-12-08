/**
 * What a blocked app is on the web, so a linked computer can close it too. Keyed by the app's
 * package name, as the phone sends it. Apps with no single web home are left out.
 */
export const APP_SITES: Record<string, { name: string; domains: string[] }> = {
  "com.instagram.android": { name: "Instagram", domains: ["instagram.com"] },
  "com.instagram.barcelona": { name: "Threads", domains: ["threads.net", "threads.com"] },
  "com.facebook.katana": { name: "Facebook", domains: ["facebook.com"] },
  "com.facebook.lite": { name: "Facebook", domains: ["facebook.com"] },
  "com.facebook.orca": { name: "Messenger", domains: ["messenger.com"] },
  "com.zhiliaoapp.musically": { name: "TikTok", domains: ["tiktok.com"] },
  "com.ss.android.ugc.trill": { name: "TikTok", domains: ["tiktok.com"] },
  "com.google.android.youtube": { name: "YouTube", domains: ["youtube.com"] },
  "com.twitter.android": { name: "X", domains: ["x.com", "twitter.com"] },
  "com.reddit.frontpage": { name: "Reddit", domains: ["reddit.com"] },
  "com.snapchat.android": { name: "Snapchat", domains: ["snapchat.com"] },
  "com.pinterest": { name: "Pinterest", domains: ["pinterest.com"] },
  "com.linkedin.android": { name: "LinkedIn", domains: ["linkedin.com"] },
  "tv.twitch.android.app": { name: "Twitch", domains: ["twitch.tv"] },
  "com.discord": { name: "Discord", domains: ["discord.com"] },
  "com.tumblr": { name: "Tumblr", domains: ["tumblr.com"] },
  "com.netflix.mediaclient": { name: "Netflix", domains: ["netflix.com"] },
  "com.amazon.avod.thirdpartyclient": { name: "Prime Video", domains: ["primevideo.com"] },
  "com.disney.disneyplus": { name: "Disney+", domains: ["disneyplus.com"] },
  "org.telegram.messenger": { name: "Telegram", domains: ["web.telegram.org"] },
  "com.whatsapp": { name: "WhatsApp", domains: ["web.whatsapp.com"] },
  "xyz.blueskyweb.app": { name: "Bluesky", domains: ["bsky.app"] },
  "com.bereal.ft": { name: "BeReal", domains: ["bereal.com"] },
  "com.tinder": { name: "Tinder", domains: ["tinder.com"] },
};

const MAX_HOST = 253;

/** A site as people type it ("https://www.Reddit.com/r/x") reduced to the host a rule matches. */
export function normaliseDomain(input: string): string | null {
  const trimmed = input.trim();
  if (!trimmed) return null;
  let host: string;
  try {
    host = new URL(trimmed.includes("://") ? trimmed : `https://${trimmed}`).hostname;
  } catch {
    return null;
  }
  if (host.startsWith("www.")) host = host.slice(4);
  if (!host.includes(".") || host.length > MAX_HOST || host.startsWith(".") || host.endsWith(".")) return null;
  return host;
}

/** The sites behind [packages], one per domain, in the order the apps came. */
export function sitesForApps(packages: string[]): { name: string; domain: string }[] {
  const seen = new Set<string>();
  const out: { name: string; domain: string }[] = [];
  for (const pkg of packages) {
    const entry = APP_SITES[pkg];
    if (!entry) continue;
    for (const domain of entry.domains) {
      if (seen.has(domain)) continue;
      seen.add(domain);
      out.push({ name: entry.name, domain });
    }
  }
  return out;
}
