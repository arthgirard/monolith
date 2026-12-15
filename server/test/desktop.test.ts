import { env } from "cloudflare:test";
import { describe, expect, it } from "vitest";
import { call, linkComputer, register } from "./helpers";

const desktop = (active: boolean, extra: Record<string, unknown> = {}) => ({
  active,
  sessionAgeMs: active ? 600_000 : null,
  bypassEndsInMs: null,
  apps: ["com.instagram.android"],
  ...extra,
});
const state = async (token: string) => (await call("GET", "/computer/state", undefined, token)).body;
const lastSeen = async (id: string) =>
  (await env.monolith_leaderboard.prepare("SELECT last_seen_at FROM computers WHERE id = ?1").bind(id).first<{ last_seen_at: number }>())!.last_seen_at;

describe("PUT /desktop and GET /computer/state", () => {
  it("stores the phone's state with times made absolute from the upload", async () => {
    const user = await register("Ana");
    const computer = await linkComputer(user);
    expect((await call("PUT", "/desktop", desktop(true, { sessionAgeMs: -300_000, bypassEndsInMs: 300_000 }), user)).status).toBe(204);
    const s = await state(computer.token);
    const now = Date.now();
    expect(s.active).toBe(true);
    expect(Math.abs(s.sessionStartedAt - (now + 300_000))).toBeLessThan(2000);
    expect(Math.abs(s.bypassEndsAt - (now + 300_000))).toBeLessThan(2000);
    expect(Math.abs(s.phoneSyncedAt - now)).toBeLessThan(2000);
    expect(s.sites).toEqual([{ name: "Instagram", domain: "instagram.com", from: "phone" }]);
  });

  it("restarts the session when a bypass or an app unlock ends", async () => {
    const user = await register("Ana");
    const computer = await linkComputer(user);
    // An app unlock: the phone's clock starts again in 5 minutes.
    await call("PUT", "/desktop", desktop(true, { sessionAgeMs: -300_000 }), user);
    expect(Math.abs((await state(computer.token)).sessionStartedAt - (Date.now() + 300_000))).toBeLessThan(2000);
    // A bypass from a phone that sends 0 for a start still ahead: it restarts at the bypass's end.
    await call("PUT", "/desktop", desktop(true, { sessionAgeMs: 0, bypassEndsInMs: 900_000 }), user);
    const s = await state(computer.token);
    expect(s.sessionStartedAt).toBe(s.bypassEndsAt);
  });

  it("is free with nothing from the phone yet", async () => {
    const user = await register("Ana");
    const computer = await linkComputer(user);
    expect(await state(computer.token)).toEqual({ active: false, sessionStartedAt: null, bypassEndsAt: null, phoneSyncedAt: null, sites: [], off: [] });
  });

  it("refuses desktop state with no computer linked", async () => {
    const user = await register("Ana");
    expect(await call("PUT", "/desktop", desktop(true), user)).toEqual({ status: 409, body: { error: "no_computers" } });
    expect((await env.monolith_leaderboard.prepare("SELECT COUNT(*) AS n FROM desktop").first<{ n: number }>())!.n).toBe(0);
  });

  it("refuses a malformed desktop state", async () => {
    const user = await register("Ana");
    await linkComputer(user);
    for (const bad of [
      { ...desktop(true), active: "yes" },
      { ...desktop(true), apps: "com.instagram.android" },
      { ...desktop(true), sessionAgeMs: -960_001 },
      { ...desktop(true), bypassEndsInMs: 960_001 },
    ]) {
      expect((await call("PUT", "/desktop", bad, user)).status).toBe(400);
    }
  });

  it("state lists phone sites then extra sites, deduplicated", async () => {
    const user = await register("Ana");
    const computer = await linkComputer(user);
    await call("PUT", "/desktop", desktop(false), user);
    expect((await call("PUT", "/computer/sites", { domains: ["instagram.com", "news.ycombinator.com"] }, computer.token)).status).toBe(204);
    expect((await state(computer.token)).sites).toEqual([
      { name: "Instagram", domain: "instagram.com", from: "phone" },
      { name: "news.ycombinator.com", domain: "news.ycombinator.com", from: "computer" },
    ]);
  });

  it("extra sites are normalised and capped at 50", async () => {
    const user = await register("Ana");
    const computer = await linkComputer(user);
    await call("PUT", "/computer/sites", { domains: ["WWW.Reddit.com/r/x"] }, computer.token);
    expect((await call("GET", "/computers", undefined, user)).body.sites).toEqual(["reddit.com"]);
    const many = Array.from({ length: 51 }, (_, i) => `site${i}.com`);
    expect((await call("PUT", "/computer/sites", { domains: many }, computer.token)).status).toBe(400);
    expect((await call("PUT", "/computer/sites", { domains: ["not a site"] }, computer.token)).status).toBe(400);
  });

  it("extra sites can't change while locked in", async () => {
    const user = await register("Ana");
    const computer = await linkComputer(user);
    await call("PUT", "/desktop", desktop(true), user);
    expect(await call("PUT", "/computer/sites", { domains: ["reddit.com"] }, computer.token)).toEqual({
      status: 409,
      body: { error: "locked_in" },
    });
  });

  it("extra sites can change during a running bypass", async () => {
    const user = await register("Ana");
    const computer = await linkComputer(user);
    await call("PUT", "/desktop", desktop(true, { bypassEndsInMs: 60_000 }), user);
    expect((await call("PUT", "/computer/sites", { domains: ["reddit.com"] }, computer.token)).status).toBe(204);
  });

  it("a phone site turned off leaves state.sites and shows in off", async () => {
    const user = await register("Ana");
    const computer = await linkComputer(user);
    await call("PUT", "/desktop", desktop(false, { apps: ["com.instagram.android", "com.google.android.youtube"] }), user);
    expect((await call("PUT", "/computer/off", { domains: ["youtube.com"] }, computer.token)).status).toBe(204);
    const s = await state(computer.token);
    expect(s.sites).toEqual([{ name: "Instagram", domain: "instagram.com", from: "phone" }]);
    expect(s.off).toEqual(["youtube.com"]);
  });

  it("an off domain stays off when the phone stops and starts blocking it again", async () => {
    const user = await register("Ana");
    const computer = await linkComputer(user);
    await call("PUT", "/desktop", desktop(false, { apps: ["com.google.android.youtube"] }), user);
    await call("PUT", "/computer/off", { domains: ["youtube.com"] }, computer.token);
    await call("PUT", "/desktop", desktop(false, { apps: [] }), user);
    await call("PUT", "/desktop", desktop(false, { apps: ["com.google.android.youtube"] }), user);
    const s = await state(computer.token);
    expect(s.sites).toEqual([]);
    expect(s.off).toEqual(["youtube.com"]);
  });

  it("off is normalised and capped at 50", async () => {
    const user = await register("Ana");
    const computer = await linkComputer(user);
    await call("PUT", "/computer/off", { domains: ["WWW.YouTube.com/x"] }, computer.token);
    expect((await state(computer.token)).off).toEqual(["youtube.com"]);
    const many = Array.from({ length: 51 }, (_, i) => `site${i}.com`);
    expect((await call("PUT", "/computer/off", { domains: many }, computer.token)).status).toBe(400);
    expect((await call("PUT", "/computer/off", { domains: ["not a site"] }, computer.token)).status).toBe(400);
  });

  it("off can't change while locked in", async () => {
    const user = await register("Ana");
    const computer = await linkComputer(user);
    await call("PUT", "/desktop", desktop(true), user);
    expect(await call("PUT", "/computer/off", { domains: ["instagram.com"] }, computer.token)).toEqual({
      status: 409,
      body: { error: "locked_in" },
    });
  });

  it("off can change during a running bypass", async () => {
    const user = await register("Ana");
    const computer = await linkComputer(user);
    await call("PUT", "/desktop", desktop(true, { bypassEndsInMs: 60_000 }), user);
    expect((await call("PUT", "/computer/off", { domains: ["instagram.com"] }, computer.token)).status).toBe(204);
  });

  it("an empty off list turns everything back on", async () => {
    const user = await register("Ana");
    const computer = await linkComputer(user);
    await call("PUT", "/desktop", desktop(false, { apps: ["com.google.android.youtube"] }), user);
    await call("PUT", "/computer/off", { domains: ["youtube.com"] }, computer.token);
    expect((await call("PUT", "/computer/off", { domains: [] }, computer.token)).status).toBe(204);
    const s = await state(computer.token);
    expect(s.sites).toEqual([{ name: "YouTube", domain: "youtube.com", from: "phone" }]);
    expect(s.off).toEqual([]);
  });

  it("records a check-in, at most once a minute", async () => {
    const user = await register("Ana");
    const computer = await linkComputer(user);
    const db = env.monolith_leaderboard;
    await db.prepare("UPDATE computers SET last_seen_at = ?1").bind(Date.now() - 120_000).run();
    await state(computer.token);
    expect(Date.now() - (await lastSeen(computer.computerId))).toBeLessThan(2000);
    const recent = Date.now() - 30_000;
    await db.prepare("UPDATE computers SET last_seen_at = ?1").bind(recent).run();
    await state(computer.token);
    expect(await lastSeen(computer.computerId)).toBe(recent);
  });
});
