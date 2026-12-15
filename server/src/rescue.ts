import { newLinkCode } from "./computers";
import { HttpError, empty, json } from "./http";
import { DAY_MS, type Env, type UserRow } from "./types";

/** Codes stay around this long, released or not, then go. */
const KEEP_MS = 30 * DAY_MS;

interface RescueRow {
  code: string;
  released_at: number | null;
}

/** The user's latest code: the open one, or the last released one until a new one is asked for. */
function latest(db: D1Database, userId: string): Promise<RescueRow | null> {
  return db
    .prepare("SELECT code, released_at FROM rescues WHERE user_id = ?1 ORDER BY created_at DESC LIMIT 1")
    .bind(userId)
    .first<RescueRow>();
}

/** A stuck phone asks for a code to mail the developer. The same open code comes back every time. */
export async function postRescue(_req: Request, env: Env, user: UserRow, now: number): Promise<Response> {
  const db = env.monolith_leaderboard;
  await db.prepare("DELETE FROM rescues WHERE created_at < ?1").bind(now - KEEP_MS).run();
  const current = await latest(db, user.id);
  if (current && current.released_at === null) return json({ code: current.code });
  for (;;) {
    const code = newLinkCode();
    const res = await db
      .prepare("INSERT OR IGNORE INTO rescues (code, user_id, created_at, released_at) VALUES (?1, ?2, ?3, NULL)")
      .bind(code, user.id, now)
      .run();
    if (res.meta.changes === 1) return json({ code });
  }
}

/** Whether the developer released the phone's code yet. */
export async function getRescue(_req: Request, env: Env, user: UserRow, _now: number): Promise<Response> {
  const current = await latest(env.monolith_leaderboard, user.id);
  if (!current) throw new HttpError(404, "not_found");
  return json({ code: current.code, released: current.released_at !== null });
}

async function sameSecret(given: string, expected: string): Promise<boolean> {
  const a = new TextEncoder().encode(given);
  const b = new TextEncoder().encode(expected);
  if (a.byteLength !== b.byteLength) return false;
  return crypto.subtle.timingSafeEqual(a, b);
}

/** The developer ends a stuck phone's lock. The code is taken as typed: any case, dash or not. */
export async function releaseRescue(req: Request, env: Env, now: number, rawCode: string): Promise<Response> {
  const given = req.headers.get("authorization")?.match(/^Bearer (\S+)$/)?.[1];
  if (!env.ADMIN_SECRET || !given || !(await sameSecret(given, env.ADMIN_SECRET))) throw new HttpError(401, "unauthorized");
  let code: string;
  try {
    code = decodeURIComponent(rawCode).toUpperCase().replace(/-/g, "");
  } catch {
    throw new HttpError(404, "not_found");
  }
  const res = await env.monolith_leaderboard
    .prepare("UPDATE rescues SET released_at = COALESCE(released_at, ?2) WHERE code = ?1")
    .bind(code, now)
    .run();
  if (res.meta.changes === 0) throw new HttpError(404, "not_found");
  return empty();
}
