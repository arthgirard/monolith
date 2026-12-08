import { authenticateComputer } from "./auth";
import { newToken, sha256Hex } from "./codes";
import { HttpError, empty, invalidBody, json, readJson } from "./http";
import { normaliseDomain, sitesForApps } from "./sites";
import type { ComputerRow, Env, UserRow } from "./types";
import { parseDesktop } from "./validate";

export const MAX_COMPUTERS = 5;
export const LINK_CODE_MS = 10 * 60 * 1000;
export const MAX_EXTRA_SITES = 50;
/** Silence longer than this, from a computer that was in use, earns the phone's dot. */
export const QUIET_AFTER_MS = 5 * 60_000;
/** A check-in younger than this isn't written again, to spare D1 a write every 30 seconds. */
export const CHECK_IN_WRITE_MS = 60_000;

export interface DesktopRow {
  user_id: string;
  active: number;
  session_started_at: number | null;
  bypass_ends_at: number | null;
  apps: string;
  synced_at: number;
}

/** Locked in and no bypass running: what keeps the computer's sites closed and its list fixed. */
export function isEnforcing(row: DesktopRow | null, now: number): boolean {
  if (!row || row.active !== 1) return false;
  return !(row.bypass_ends_at !== null && row.bypass_ends_at > now);
}

/**
 * Whether a computer that was closing your sites during this lock stopped without saying
 * goodbye. A forced install can't be switched off, so its silence only ever means off or
 * offline; a removed one always counts.
 */
export function isQuiet(c: ComputerRow, desktop: DesktopRow | null, now: number): boolean {
  if (c.removed_at !== null) return true;
  if (!isEnforcing(desktop, now) || c.forced === 1) return false;
  if (now - c.last_seen_at <= QUIET_AFTER_MS) return false;
  if (c.asleep_at !== null && c.asleep_at >= c.last_seen_at) return false;
  const started = desktop!.session_started_at;
  return started !== null && c.last_seen_at >= started;
}

function desktopOf(db: D1Database, userId: string): Promise<DesktopRow | null> {
  return db.prepare("SELECT * FROM desktop WHERE user_id = ?1").bind(userId).first<DesktopRow>();
}

/** No 0/O, 1/I/L: the code is read off a phone and typed on a computer. */
const LINK_ALPHABET = "23456789ABCDEFGHJKMNPQRSTUVWXYZ";
const LINK_CODE_PATTERN = /^[2-9A-HJKMNP-Z]{8}$/;

/** 8 characters from [LINK_ALPHABET], with rejection so every character is equally likely. */
export function newLinkCode(): string {
  const out: string[] = [];
  const limit = 256 - (256 % LINK_ALPHABET.length);
  while (out.length < 8) {
    for (const b of crypto.getRandomValues(new Uint8Array(16))) {
      if (b < limit && out.length < 8) out.push(LINK_ALPHABET[b % LINK_ALPHABET.length]);
    }
  }
  return out.join("");
}

export function normalizeLinkCode(input: unknown): string | null {
  if (typeof input !== "string") return null;
  const code = input.toUpperCase().replace(/[\s-]/g, "");
  return LINK_CODE_PATTERN.test(code) ? code : null;
}

function base64url(bytes: Uint8Array): string {
  return btoa(String.fromCharCode(...bytes)).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
}

function label(value: unknown): string {
  if (typeof value !== "string") throw invalidBody();
  const trimmed = value.trim();
  if (!trimmed || trimmed.length > 40) throw invalidBody();
  return trimmed;
}

export function computerName(browser: string, os: string): string {
  return os ? `${browser} on ${os}` : browser;
}

async function countComputers(db: D1Database, userId: string): Promise<number> {
  const row = await db.prepare("SELECT COUNT(*) AS n FROM computers WHERE user_id = ?1").bind(userId).first<{ n: number }>();
  return row?.n ?? 0;
}

export async function newCode(_req: Request, env: Env, user: UserRow, now: number): Promise<Response> {
  const db = env.monolith_leaderboard;
  if ((await countComputers(db, user.id)) >= MAX_COMPUTERS) throw new HttpError(409, "too_many_computers");
  const code = newLinkCode();
  const expiresAt = now + LINK_CODE_MS;
  await db
    .prepare(
      `INSERT INTO link_codes (user_id, code_hash, expires_at) VALUES (?1, ?2, ?3)
       ON CONFLICT (user_id) DO UPDATE SET code_hash = excluded.code_hash, expires_at = excluded.expires_at`,
    )
    .bind(user.id, await sha256Hex(code), expiresAt)
    .run();
  return json({ code, expiresAt });
}

export async function linkComputer(req: Request, env: Env, now: number): Promise<Response> {
  const db = env.monolith_leaderboard;
  const body = await readJson(req);
  if (typeof body.code !== "string") throw invalidBody();
  const browser = label(body.browser);
  // Firefox users can keep technical data (the system's name) to themselves: then there is none.
  const os = body.os === "" ? "" : label(body.os);
  if (body.forced !== undefined && typeof body.forced !== "boolean") throw invalidBody();
  const code = normalizeLinkCode(body.code);
  if (!code) throw new HttpError(404, "bad_code");
  const reviewCode = env.REVIEW_CODE ? normalizeLinkCode(env.REVIEW_CODE) : null;
  if (reviewCode && code === reviewCode) return linkReviewer(db, browser, os, body.forced === true, now);

  const row = await db
    .prepare("SELECT user_id, expires_at FROM link_codes WHERE code_hash = ?1")
    .bind(await sha256Hex(code))
    .first<{ user_id: string; expires_at: number }>();
  if (!row || row.expires_at < now) throw new HttpError(404, "bad_code");
  if ((await countComputers(db, row.user_id)) >= MAX_COMPUTERS) throw new HttpError(409, "too_many_computers");

  const computerId = crypto.randomUUID();
  const token = newToken();
  const uninstallSecret = base64url(crypto.getRandomValues(new Uint8Array(16)));
  // Deleting by user and hash makes the code single use even if two links race.
  const used = await db.prepare("DELETE FROM link_codes WHERE user_id = ?1 AND code_hash = ?2").bind(row.user_id, await sha256Hex(code)).run();
  if (used.meta.changes !== 1) throw new HttpError(404, "bad_code");
  await db
    .prepare(
      `INSERT INTO computers (id, user_id, token_hash, name, forced, created_at, last_seen_at, bye_hash)
       VALUES (?1, ?2, ?3, ?4, ?5, ?6, ?6, ?7)`,
    )
    .bind(computerId, row.user_id, await sha256Hex(token), computerName(browser, os), body.forced === true ? 1 : 0, now, await sha256Hex(uninstallSecret))
    .run();
  return json({ token, computerId, uninstallSecret }, 201);
}

/** The store reviewers' demo account: nobody holds its token, so no phone can sign in as it. */
const REVIEW_USER_ID = "review";
const REVIEW_APPS = ["com.instagram.android", "com.google.android.youtube", "com.zhiliaoapp.musically"];
const REVIEW_SESSION_MS = 72 * 60_000;
const REVIEW_KEEP_MS = 7 * 24 * 60 * 60_000;

/**
 * Links a reviewer's browser to the demo account, locked in with a few sites. The code can be used
 * any number of times; demo computers silent for a week are cleared so the account doesn't grow.
 */
async function linkReviewer(db: D1Database, browser: string, os: string, forced: boolean, now: number): Promise<Response> {
  const computerId = crypto.randomUUID();
  const token = newToken();
  const uninstallSecret = base64url(crypto.getRandomValues(new Uint8Array(16)));
  await db.batch([
    db
      .prepare("INSERT OR IGNORE INTO users (id, token_hash, display_name, created_at) VALUES (?1, ?2, 'Review', ?3)")
      .bind(REVIEW_USER_ID, await sha256Hex(newToken()), now),
    db
      .prepare(
        `INSERT INTO desktop (user_id, active, session_started_at, bypass_ends_at, apps, synced_at) VALUES (?1, 1, ?2, NULL, ?3, ?4)
         ON CONFLICT (user_id) DO UPDATE SET active = 1, session_started_at = excluded.session_started_at,
           bypass_ends_at = NULL, apps = excluded.apps, synced_at = excluded.synced_at`,
      )
      .bind(REVIEW_USER_ID, now - REVIEW_SESSION_MS, JSON.stringify(REVIEW_APPS), now),
    db.prepare("DELETE FROM computers WHERE user_id = ?1 AND last_seen_at < ?2").bind(REVIEW_USER_ID, now - REVIEW_KEEP_MS),
    db
      .prepare(
        `INSERT INTO computers (id, user_id, token_hash, name, forced, created_at, last_seen_at, bye_hash)
         VALUES (?1, ?2, ?3, ?4, ?5, ?6, ?6, ?7)`,
      )
      .bind(computerId, REVIEW_USER_ID, await sha256Hex(token), computerName(browser, os), forced ? 1 : 0, now, await sha256Hex(uninstallSecret)),
  ]);
  return json({ token, computerId, uninstallSecret }, 201);
}

export async function listComputers(_req: Request, env: Env, user: UserRow, now: number): Promise<Response> {
  const db = env.monolith_leaderboard;
  const desktop = await desktopOf(db, user.id);
  const { results } = await db
    .prepare("SELECT * FROM computers WHERE user_id = ?1 ORDER BY created_at")
    .bind(user.id)
    .all<ComputerRow>();
  const sites = await db
    .prepare("SELECT domain FROM extra_sites WHERE user_id = ?1 ORDER BY added_at, domain")
    .bind(user.id)
    .all<{ domain: string }>();
  return json({
    computers: results.map((c) => ({
      id: c.id,
      name: c.name,
      lastSeenAt: c.last_seen_at,
      asleepAt: c.asleep_at,
      removedAt: c.removed_at,
      forced: c.forced === 1,
      quiet: isQuiet(c, desktop, now),
    })),
    sites: sites.results.map((s) => s.domain),
  });
}

/** Forgets a computer of [userId]; refused while locked in. With none left, the phone's state has no reader. */
async function removeComputer(db: D1Database, userId: string, computerId: string, now: number): Promise<void> {
  if (isEnforcing(await desktopOf(db, userId), now)) throw new HttpError(409, "locked_in");
  const res = await db.prepare("DELETE FROM computers WHERE id = ?1 AND user_id = ?2").bind(computerId, userId).run();
  if (res.meta.changes !== 1) throw new HttpError(404, "not_found");
  if ((await countComputers(db, userId)) === 0) {
    await db.prepare("DELETE FROM desktop WHERE user_id = ?1").bind(userId).run();
  }
}

export async function unlinkComputer(_req: Request, env: Env, user: UserRow, now: number, computerId: string): Promise<Response> {
  await removeComputer(env.monolith_leaderboard, user.id, computerId, now);
  return empty();
}

/** The computer unlinks itself from its own popup. */
export async function unlinkSelf(req: Request, env: Env, now: number): Promise<Response> {
  const computer = await authenticateComputer(req, env);
  await removeComputer(env.monolith_leaderboard, computer.user_id, computer.id, now);
  return empty();
}

export async function putDesktop(req: Request, env: Env, user: UserRow, now: number): Promise<Response> {
  const db = env.monolith_leaderboard;
  const body = parseDesktop(await readJson(req), now);
  if ((await countComputers(db, user.id)) === 0) throw new HttpError(409, "no_computers");
  await db
    .prepare(
      `INSERT INTO desktop (user_id, active, session_started_at, bypass_ends_at, apps, synced_at) VALUES (?1, ?2, ?3, ?4, ?5, ?6)
       ON CONFLICT (user_id) DO UPDATE SET active = excluded.active, session_started_at = excluded.session_started_at,
         bypass_ends_at = excluded.bypass_ends_at, apps = excluded.apps, synced_at = excluded.synced_at`,
    )
    .bind(user.id, body.active ? 1 : 0, body.sessionStartedAt, body.bypassEndsAt, JSON.stringify(body.apps), now)
    .run();
  return empty();
}

export async function computerState(req: Request, env: Env, now: number): Promise<Response> {
  const db = env.monolith_leaderboard;
  const computer = await authenticateComputer(req, env);
  if (now - computer.last_seen_at >= CHECK_IN_WRITE_MS || computer.asleep_at !== null) {
    await db.prepare("UPDATE computers SET last_seen_at = ?2, asleep_at = NULL WHERE id = ?1").bind(computer.id, now).run();
  }
  // The demo phone never goes quiet: a reviewer should see the locked-in popup, not a warning.
  if (computer.user_id === REVIEW_USER_ID) {
    await db.prepare("UPDATE desktop SET synced_at = ?2 WHERE user_id = ?1").bind(REVIEW_USER_ID, now).run();
  }
  const desktop = await desktopOf(db, computer.user_id);
  const extras = await db
    .prepare("SELECT domain FROM extra_sites WHERE user_id = ?1 ORDER BY added_at, domain")
    .bind(computer.user_id)
    .all<{ domain: string }>();
  const off = await db
    .prepare("SELECT domain FROM off_sites WHERE user_id = ?1 ORDER BY added_at, domain")
    .bind(computer.user_id)
    .all<{ domain: string }>();
  const offDomains = off.results.map((o) => o.domain);
  const phone = sitesForApps(desktop ? (JSON.parse(desktop.apps) as string[]) : [])
    .filter((s) => !offDomains.includes(s.domain))
    .map((s) => ({ ...s, from: "phone" }));
  const taken = new Set(phone.map((s) => s.domain));
  const added = extras.results
    .filter((e) => !taken.has(e.domain))
    .map((e) => ({ name: e.domain, domain: e.domain, from: "computer" }));
  return json({
    active: desktop?.active === 1,
    sessionStartedAt: desktop?.session_started_at ?? null,
    bypassEndsAt: desktop?.bypass_ends_at ?? null,
    phoneSyncedAt: desktop?.synced_at ?? null,
    sites: [...phone, ...added],
    off: offDomains,
  });
}

/** A list of sites as a computer sends it: validated, normalised, deduplicated. */
function readDomains(body: Record<string, unknown>): string[] {
  if (!Array.isArray(body.domains) || body.domains.length > MAX_EXTRA_SITES) throw invalidBody();
  return [
    ...new Set(
      body.domains.map((d) => {
        const domain = typeof d === "string" ? normaliseDomain(d) : null;
        if (!domain) throw invalidBody();
        return domain;
      }),
    ),
  ];
}

/** Makes the account's list in [table] exactly [domains], keeping when each was first added. */
async function replaceList(db: D1Database, table: "extra_sites" | "off_sites", userId: string, domains: string[], now: number): Promise<void> {
  const placeholders = domains.map((_, i) => `?${i + 2}`).join(", ");
  await db.batch([
    domains.length
      ? db.prepare(`DELETE FROM ${table} WHERE user_id = ?1 AND domain NOT IN (${placeholders})`).bind(userId, ...domains)
      : db.prepare(`DELETE FROM ${table} WHERE user_id = ?1`).bind(userId),
    ...domains.map((d) => db.prepare(`INSERT OR IGNORE INTO ${table} (user_id, domain, added_at) VALUES (?1, ?2, ?3)`).bind(userId, d, now)),
  ]);
}

/** Replaces one of the account's site lists; neither changes while locked in. */
async function putList(table: "extra_sites" | "off_sites", req: Request, env: Env, now: number): Promise<Response> {
  const db = env.monolith_leaderboard;
  const computer = await authenticateComputer(req, env);
  const domains = readDomains(await readJson(req));
  if (isEnforcing(await desktopOf(db, computer.user_id), now)) throw new HttpError(409, "locked_in");
  await replaceList(db, table, computer.user_id, domains, now);
  return empty();
}

/** Sites added on the computers. */
export const putSites = (req: Request, env: Env, now: number) => putList("extra_sites", req, env, now);

/** Phone sites turned off on the computers. */
export const putOff = (req: Request, env: Env, now: number) => putList("off_sites", req, env, now);

/** The screen locked or the computer went idle: the silence that follows isn't a way around. */
export async function goodbye(req: Request, env: Env, now: number): Promise<Response> {
  const computer = await authenticateComputer(req, env);
  await env.monolith_leaderboard.prepare("UPDATE computers SET asleep_at = ?2 WHERE id = ?1").bind(computer.id, now).run();
  return empty();
}

function page(status: number, line: string): Response {
  const html = `<!DOCTYPE html><html><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>Monolith</title><style>html,body{margin:0;height:100%;background:#0F1422;color:#F3EFE6;font-family:Geist,system-ui,sans-serif}
main{height:100%;display:flex;flex-direction:column;align-items:center;justify-content:center;gap:20px;text-align:center;padding:0 24px}
p{margin:0;font-size:18px;opacity:.8}a{color:#D8D7EE}</style></head><body><main>
<svg width="40" height="40" viewBox="0 0 46 46"><path fill="#D8D7EE" fill-rule="evenodd" d="M0,0H46V46H0Z M6,6H40V40H6Z M10,10H36V36H10Z M16,16H30V30H16Z"/><rect x="20" y="20" width="6" height="6" fill="#D8D7EE"/></svg>
<p>${line}</p></main></body></html>`;
  return new Response(html, { status, headers: { "content-type": "text/html; charset=utf-8" } });
}

/** Opened by the browser when the extension is removed: the uninstall secret proves which one. */
export async function bye(req: Request, env: Env, now: number): Promise<Response> {
  const params = new URL(req.url).searchParams;
  const id = params.get("c");
  const secret = params.get("s");
  if (!id || !secret) return page(404, "Nothing to do here.");
  const res = await env.monolith_leaderboard
    .prepare("UPDATE computers SET removed_at = ?3 WHERE id = ?1 AND bye_hash = ?2 AND removed_at IS NULL")
    .bind(id, await sha256Hex(secret), now)
    .run();
  if (res.meta.changes !== 1) return page(404, "Nothing to do here.");
  return page(200, "Monolith for your browser was removed.");
}

/** One link for both stores: the phone shares it, the computer's browser picks its own. */
export async function getExtension(req: Request, env: Env): Promise<Response> {
  const ua = req.headers.get("user-agent") ?? "";
  const target = ua.includes("Firefox/") ? env.FIREFOX_STORE_URL : ua.includes("Chrome/") ? env.CHROME_STORE_URL : "";
  if (target) return Response.redirect(target, 302);
  const links = [
    env.CHROME_STORE_URL && `<a href="${env.CHROME_STORE_URL}">Chrome, Edge, Brave</a>`,
    env.FIREFOX_STORE_URL && `<a href="${env.FIREFOX_STORE_URL}">Firefox</a>`,
  ].filter(Boolean);
  const line = links.length
    ? `Monolith for your browser: ${links.join(" · ")}`
    : "Monolith for your browser isn't in the stores yet.";
  return page(200, line);
}
