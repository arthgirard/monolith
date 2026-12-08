import { env, SELF } from "cloudflare:test";
import { describe, expect, it } from "vitest";
import { isQuiet, type DesktopRow } from "../src/computers";
import type { ComputerRow } from "../src/types";
import { call, linkComputer, register } from "./helpers";

const now = 1_800_000_000_000;
const MIN = 60_000;
const computer = (c: Partial<ComputerRow> = {}): ComputerRow => ({
  id: "c",
  user_id: "u",
  name: "Chrome on Linux",
  forced: 0,
  created_at: now - 60 * MIN,
  last_seen_at: now - 6 * MIN,
  asleep_at: null,
  removed_at: null,
  ...c,
});
const desktop = (d: Partial<DesktopRow> = {}): DesktopRow => ({
  user_id: "u",
  active: 1,
  session_started_at: now - 30 * MIN,
  bypass_ends_at: null,
  apps: "[]",
  synced_at: now - MIN,
  ...d,
});

describe("isQuiet", () => {
  it("quiet: not forced, silent 5+ min, no goodbye, seen during this lock", () => {
    expect(isQuiet(computer(), desktop(), now)).toBe(true);
  });
  it("not quiet within 5 minutes of its last check-in", () => {
    expect(isQuiet(computer({ last_seen_at: now - 4 * MIN }), desktop(), now)).toBe(false);
  });
  it("not quiet when it said goodbye after its last check-in", () => {
    expect(isQuiet(computer({ asleep_at: now - 5.5 * MIN }), desktop(), now)).toBe(false);
  });
  it("still quiet when the goodbye came before its last check-in", () => {
    expect(isQuiet(computer({ asleep_at: now - 20 * MIN }), desktop(), now)).toBe(true);
  });
  it("not quiet when it hasn't checked in since this lock started", () => {
    expect(isQuiet(computer({ last_seen_at: now - 40 * MIN }), desktop(), now)).toBe(false);
  });
  it("not quiet when forced, however long it's silent", () => {
    expect(isQuiet(computer({ forced: 1 }), desktop(), now)).toBe(false);
  });
  it("not quiet when not locked in, or during a bypass", () => {
    expect(isQuiet(computer(), desktop({ active: 0 }), now)).toBe(false);
    expect(isQuiet(computer(), desktop({ bypass_ends_at: now + MIN }), now)).toBe(false);
    expect(isQuiet(computer(), null, now)).toBe(false);
  });
  it("removed is quiet, forced or not", () => {
    expect(isQuiet(computer({ removed_at: now - MIN, forced: 1 }), desktop(), now)).toBe(true);
    expect(isQuiet(computer({ removed_at: now - MIN }), null, now)).toBe(true);
  });
});

describe("goodbye and removal", () => {
  it("a goodbye marks it asleep and a check-in clears that", async () => {
    const user = await register("Ana");
    const c = await linkComputer(user);
    const asleep = () =>
      env.monolith_leaderboard.prepare("SELECT asleep_at FROM computers WHERE id = ?1").bind(c.computerId).first<{ asleep_at: number | null }>();
    expect((await call("POST", "/computer/goodbye", {}, c.token)).status).toBe(204);
    expect((await asleep())!.asleep_at).toBeGreaterThan(Date.now() - 5000);
    await call("GET", "/computer/state", undefined, c.token);
    expect((await asleep())!.asleep_at).toBeNull();
  });

  it("removed: its token stops working and the phone sees it as quiet", async () => {
    const user = await register("Ana");
    const c = await linkComputer(user);
    const res = await SELF.fetch(`https://leaderboard.test/bye?c=${c.computerId}&s=${c.uninstallSecret}`);
    expect(res.status).toBe(200);
    expect(res.headers.get("content-type")).toContain("text/html");
    expect(await res.text()).toContain("was removed");
    expect((await call("GET", "/computer/state", undefined, c.token)).status).toBe(401);
    const list = (await call("GET", "/computers", undefined, user)).body.computers;
    expect(list).toEqual([expect.objectContaining({ id: c.computerId, quiet: true })]);
    expect(list[0].removedAt).toBeGreaterThan(Date.now() - 5000);
  });

  it("a wrong uninstall secret changes nothing", async () => {
    const user = await register("Ana");
    const c = await linkComputer(user);
    const res = await SELF.fetch(`https://leaderboard.test/bye?c=${c.computerId}&s=wrong`);
    expect(res.status).toBe(404);
    expect((await call("GET", "/computer/state", undefined, c.token)).status).toBe(200);
  });

  it("GET /computers reports a quiet computer", async () => {
    const user = await register("Ana");
    const c = await linkComputer(user);
    await call("PUT", "/desktop", { active: true, sessionAgeMs: 30 * MIN, bypassEndsInMs: null, apps: [] }, user);
    await env.monolith_leaderboard.prepare("UPDATE computers SET last_seen_at = ?1").bind(Date.now() - 6 * MIN).run();
    expect((await call("GET", "/computers", undefined, user)).body.computers[0].quiet).toBe(true);
  });
});
