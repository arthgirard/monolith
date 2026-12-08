/** Block page visits per local day and site. Only today is kept; nothing leaves the computer. */
export type Hits = Record<string, Record<string, number>>;

export function recordHit(hits: Hits, domain: string, localDate: string): Hits {
  const today = hits[localDate] ?? {};
  return { [localDate]: { ...today, [domain]: (today[domain] ?? 0) + 1 } };
}

export function hitsToday(hits: Hits, domain: string, localDate: string): number {
  return hits[localDate]?.[domain] ?? 0;
}

export function localDate(now: number): string {
  const d = new Date(now);
  const pad = (n: number) => String(n).padStart(2, "0");
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`;
}
