const MAX_HOST = 253;

/** A site as people type it ("https://www.Reddit.com/r/x") reduced to the host a rule matches. Same contract as the server's. */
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

/** Whether [host] is [domain] or one of its subdomains. */
export function onDomain(host: string, domain: string): boolean {
  return host === domain || host.endsWith(`.${domain}`);
}
