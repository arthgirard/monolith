/** How a site's icon is found here: the browser's own cache on Chrome, the site itself on Firefox. */
export interface IconEnv {
  /** Chrome's `_favicon` URL for a domain; null on Firefox, which has no such cache. */
  chromeFavicon: ((domain: string) => string) | null;
  /** Closed sites can't be reached, so nothing is fetched while locked in. */
  enforcing: boolean;
  getCached(domain: string): Promise<string | null>;
  setCached(domain: string, dataUrl: string): Promise<void>;
  /** An image URL fetched as a data URL, or null. */
  fetchIcon(url: string): Promise<string | null>;
}

/** No third-party icon service: the list of sites never goes to anyone else. */
export async function iconFor(domain: string, env: IconEnv): Promise<string | null> {
  if (env.chromeFavicon) return env.chromeFavicon(domain);
  const cached = await env.getCached(domain);
  if (cached || env.enforcing) return cached;
  const icon = await env.fetchIcon(`https://${domain}/favicon.ico`).catch(() => null);
  if (icon) await env.setCached(domain, icon);
  return icon;
}

/** fetchIcon for the real browser: an image response turned into a data URL. */
export async function fetchAsDataUrl(url: string): Promise<string | null> {
  const res = await fetch(url, { credentials: "omit" });
  if (!res.ok) return null;
  const blob = await res.blob();
  if (!blob.type.startsWith("image/") || blob.size === 0 || blob.size > 100_000) return null;
  return await new Promise((resolve) => {
    const reader = new FileReader();
    reader.onload = () => resolve(typeof reader.result === "string" ? reader.result : null);
    reader.onerror = () => resolve(null);
    reader.readAsDataURL(blob);
  });
}
