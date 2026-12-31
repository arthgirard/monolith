export interface Env {
  monolith_leaderboard: D1Database;
  /** Store listings for the browser extension; empty until they exist. */
  CHROME_STORE_URL: string;
  FIREFOX_STORE_URL: string;
  /** A fixed link code for store reviewers, who have no phone: links to a demo account. Unset: none. */
  REVIEW_CODE?: string;
  /** The developer's key for releasing rescue codes. Unset: no release is possible. */
  ADMIN_SECRET?: string;
}

export interface Share {
  saved: boolean;
  streak: boolean;
  pauses: boolean;
  apps: boolean;
}

export interface UserRow {
  id: string;
  display_name: string;
}

export interface ComputerRow {
  id: string;
  user_id: string;
  name: string;
  forced: number;
  created_at: number;
  last_seen_at: number;
  asleep_at: number | null;
  removed_at: number | null;
}

export interface ShareColumns {
  share_saved: number;
  share_streak: number;
  share_pauses: number;
  share_apps: number;
}

export function shareOf(c: ShareColumns): Share {
  return { saved: c.share_saved === 1, streak: c.share_streak === 1, pauses: c.share_pauses === 1, apps: c.share_apps === 1 };
}

export const MAX_GROUPS = 10;

/** The colours a stone can take on a group's horizon. An app that doesn't know a name shows Pearl. */
export const STONE_COLORS = ["pearl", "sky", "cobalt", "violet", "orchid", "pink", "coral", "amber", "lime", "mint"];

export const MAX_MEMBERS = 20;
export const MAX_BLOCKED_APPS = 200;
export const RETENTION_DAYS = 35;
export const INACTIVE_DAYS = 120;
export const DAY_MS = 24 * 60 * 60 * 1000;
