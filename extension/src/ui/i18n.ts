/** A message from _locales in the browser's language. */
export function t(key: string, ...subs: string[]): string {
  return chrome.i18n.getMessage(key, subs) || key;
}

/** "1h 12m", "13h", "45m": how long, in the app's short form. */
export function duration(ms: number): string {
  const minutes = Math.max(0, Math.floor(ms / 60_000));
  const h = Math.floor(minutes / 60);
  const m = minutes % 60;
  if (h === 0) return t("durationM", String(m));
  if (m === 0) return t("durationH", String(h));
  return t("durationHM", String(h), String(m));
}

/** "1:12:40": the phone's own timer. */
export function clock(ms: number): string {
  const s = Math.max(0, Math.floor(ms / 1000));
  const pad = (n: number) => String(n).padStart(2, "0");
  return `${Math.floor(s / 3600)}:${pad(Math.floor((s % 3600) / 60))}:${pad(s % 60)}`;
}

export function escapeHtml(s: string): string {
  return s.replace(/[&<>"']/g, (c) => `&#${c.charCodeAt(0)};`);
}

/** [text] with [part] wrapped in a mono span, for a number inside a translated sentence. */
export function withMono(text: string, part: string): string {
  const i = text.indexOf(part);
  if (i < 0) return escapeHtml(text);
  return `${escapeHtml(text.slice(0, i))}<span class="mono">${escapeHtml(part)}</span>${escapeHtml(text.slice(i + part.length))}`;
}
