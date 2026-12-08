export interface Site {
  name: string;
  domain: string;
  from: "phone" | "computer";
}

/** What GET /computer/state answers. Times are epoch milliseconds. */
export interface RemoteState {
  active: boolean;
  sessionStartedAt: number | null;
  bypassEndsAt: number | null;
  phoneSyncedAt: number | null;
  sites: Site[];
  /** Phone sites turned off on the computers. Absent in a state stored by 0.1.0. */
  off?: string[];
}

export type View = "unlinked" | "free" | "locked" | "locked-quiet-phone" | "phone-gone";

const HOUR = 3600_000;
/** Past this the phone may be gone for good: the computer stops closing anything. */
export const PHONE_GONE_MS = 48 * HOUR;
/** The phone checks in every 6 hours during a lock: two missed heartbeats are worth a word. */
export const PHONE_QUIET_MS = 12 * HOUR;

function phoneSilence(s: RemoteState, now: number): number {
  return s.phoneSyncedAt === null ? Infinity : now - s.phoneSyncedAt;
}

/** Locked in on the phone, no bypass running, and the phone heard from within 48 hours. */
export function isEnforcing(s: RemoteState, now: number): boolean {
  if (!s.active) return false;
  if (s.bypassEndsAt !== null && s.bypassEndsAt > now) return false;
  return phoneSilence(s, now) <= PHONE_GONE_MS;
}

export function viewFor(s: RemoteState | null, linked: boolean, now: number): View {
  if (!linked) return "unlinked";
  if (!s) return "free";
  if (isEnforcing(s, now)) return phoneSilence(s, now) > PHONE_QUIET_MS ? "locked-quiet-phone" : "locked";
  if (s.active && s.phoneSyncedAt !== null && phoneSilence(s, now) > PHONE_GONE_MS) return "phone-gone";
  return "free";
}

/** Whether the popup may change the list or unlink. A phone gone quiet still counts as locked in on the server. */
export function canEdit(view: View): boolean {
  return view === "free";
}
