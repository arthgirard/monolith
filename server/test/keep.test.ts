import { env } from "cloudflare:test";
import { describe, expect, it } from "vitest";
import { call, callBytes, linkComputer, newUser, register } from "./helpers";

const DAY = 24 * 60 * 60 * 1000;
const computersOf = async (token: string) => (await call("GET", "/computers", undefined, token)).body.computers as unknown[];

// An account that only links computers never syncs a board: its computers are its activity.
describe("a linked computer keeps the account", () => {
  it("leaving your last group keeps an account with a computer", async () => {
    const ana = await newUser("Ana");
    await linkComputer(ana.token);
    expect((await call("DELETE", `/groups/${ana.group.id}`, undefined, ana.token)).status).toBe(204);
    expect((await call("GET", "/me", undefined, ana.token)).status).toBe(200);
    expect(await computersOf(ana.token)).toHaveLength(1);
  });

  it("deleting your backup keeps an account with a computer", async () => {
    const token = await register();
    await linkComputer(token);
    await callBytes("PUT", "/backup", token, new Uint8Array(3));
    expect((await callBytes("DELETE", "/backup", token)).status).toBe(204);
    expect((await call("GET", "/me", undefined, token)).status).toBe(200);
    expect(await computersOf(token)).toHaveLength(1);
  });

  it("the stale sweep keeps an old account whose computer checked in lately", async () => {
    const token = await register();
    await linkComputer(token);
    await callBytes("PUT", "/backup", token, new Uint8Array(3));
    const old = Date.now() - 121 * DAY;
    await env.monolith_leaderboard.batch([
      env.monolith_leaderboard.prepare("UPDATE users SET created_at = ?1").bind(old),
      env.monolith_leaderboard.prepare("UPDATE backups SET updated_at = ?1").bind(old),
    ]);
    await callBytes("PUT", "/backup", await register(), new Uint8Array(3));
    expect((await call("GET", "/me", undefined, token)).status).toBe(200);
  });

  it("the stale sweep still removes an account whose computer went silent long ago", async () => {
    const token = await register();
    await linkComputer(token);
    await callBytes("PUT", "/backup", token, new Uint8Array(3));
    const old = Date.now() - 121 * DAY;
    await env.monolith_leaderboard.batch([
      env.monolith_leaderboard.prepare("UPDATE users SET created_at = ?1").bind(old),
      env.monolith_leaderboard.prepare("UPDATE backups SET updated_at = ?1").bind(old),
      env.monolith_leaderboard.prepare("UPDATE computers SET created_at = ?1, last_seen_at = ?1").bind(old),
    ]);
    await callBytes("PUT", "/backup", await register(), new Uint8Array(3));
    expect((await call("GET", "/me", undefined, token)).status).toBe(401);
  });
});
