import { authenticateComputer } from "./auth";
import { newToken, sha256Hex } from "./codes";
import { HttpError, empty, invalidBody, json, readJson } from "./http";
import type { ComputerRow, Env, UserRow } from "./types";

export const MAX_COMPUTERS = 5;
export const LINK_CODE_MS = 10 * 60 * 1000;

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
  return `${browser} on ${os}`;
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
  const os = label(body.os);
  if (body.forced !== undefined && typeof body.forced !== "boolean") throw invalidBody();
  const code = normalizeLinkCode(body.code);
  if (!code) throw new HttpError(404, "bad_code");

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

export async function listComputers(_req: Request, env: Env, user: UserRow): Promise<Response> {
  const db = env.monolith_leaderboard;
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
      quiet: false,
    })),
    sites: sites.results.map((s) => s.domain),
  });
}

export async function unlinkComputer(_req: Request, env: Env, user: UserRow, _now: number, computerId: string): Promise<Response> {
  const db = env.monolith_leaderboard;
  const res = await db.prepare("DELETE FROM computers WHERE id = ?1 AND user_id = ?2").bind(computerId, user.id).run();
  if (res.meta.changes !== 1) throw new HttpError(404, "not_found");
  return empty();
}

export async function computerState(req: Request, env: Env): Promise<Response> {
  await authenticateComputer(req, env);
  return json({});
}
