import { sha256Hex } from "./codes";
import { HttpError } from "./http";
import type { ComputerRow, Env, UserRow } from "./types";

async function userFor(header: string | null, env: Env): Promise<UserRow | null | undefined> {
  if (header === null) return undefined;
  const match = header.match(/^Bearer (\S+)$/);
  if (!match) return null;
  return env.monolith_leaderboard
    .prepare("SELECT id, display_name FROM users WHERE token_hash = ?1")
    .bind(await sha256Hex(match[1]))
    .first<UserRow>();
}

export async function authenticate(req: Request, env: Env): Promise<UserRow> {
  const user = await userFor(req.headers.get("authorization"), env);
  if (!user) throw new HttpError(401, "unauthorized");
  return user;
}

/** A linked computer, by its own token. Never a user: the two tokens live in different tables. */
export async function authenticateComputer(req: Request, env: Env): Promise<ComputerRow> {
  const match = req.headers.get("authorization")?.match(/^Bearer (\S+)$/);
  if (!match) throw new HttpError(401, "unauthorized");
  const computer = await env.monolith_leaderboard
    .prepare("SELECT * FROM computers WHERE token_hash = ?1 AND removed_at IS NULL")
    .bind(await sha256Hex(match[1]))
    .first<ComputerRow>();
  if (!computer) throw new HttpError(401, "unauthorized");
  return computer;
}
