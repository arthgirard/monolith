import { env } from "cloudflare:test";
import { describe, expect, it } from "vitest";
import { call, linkComputer, register } from "./helpers";

const newCode = async (token: string) => (await call("POST", "/computers/code", {}, token)).body.code as string;
const link = (code: string, browser = "Firefox", os = "Linux") => call("POST", "/link", { code, browser, os, forced: false });

describe("linking a computer", () => {
  it("a code links once and the computer gets its own token", async () => {
    const user = await register("Ana");
    const code = await newCode(user);
    const first = await link(code);
    expect(first.status).toBe(201);
    expect(first.body.token).toMatch(/^[A-Za-z0-9_-]{43}$/);
    expect(first.body.uninstallSecret).toMatch(/^[A-Za-z0-9_-]{22}$/);
    expect(await link(code)).toEqual({ status: 404, body: { error: "bad_code" } });
    const list = await call("GET", "/computers", undefined, user);
    expect(list.body.computers).toEqual([
      expect.objectContaining({ id: first.body.computerId, name: "Firefox on Linux", forced: false, quiet: false }),
    ]);
  });

  it("codes expire after 10 minutes", async () => {
    const user = await register("Ana");
    const res = await call("POST", "/computers/code", {}, user);
    expect(res.body.expiresAt - Date.now()).toBeGreaterThan(9 * 60_000);
    expect(res.body.expiresAt - Date.now()).toBeLessThanOrEqual(10 * 60_000);
    await env.monolith_leaderboard.prepare("UPDATE link_codes SET expires_at = ?1").bind(Date.now() - 1).run();
    expect(await link(res.body.code)).toEqual({ status: 404, body: { error: "bad_code" } });
  });

  it("a new code replaces the unused one", async () => {
    const user = await register("Ana");
    const old = await newCode(user);
    const fresh = await newCode(user);
    expect(await link(old)).toEqual({ status: 404, body: { error: "bad_code" } });
    expect((await link(fresh)).status).toBe(201);
  });

  it("accepts the code in lowercase and with a space", async () => {
    const user = await register("Ana");
    const code = await newCode(user);
    const typed = `${code.slice(0, 4).toLowerCase()} ${code.slice(4).toLowerCase()}`;
    expect((await link(typed)).status).toBe(201);
  });

  it("codes use the unambiguous alphabet", async () => {
    const user = await register("Ana");
    for (let i = 0; i < 50; i++) expect(await newCode(user)).toMatch(/^[2-9A-HJKMNP-Z]{8}$/);
  });

  it("refuses an unknown or malformed code", async () => {
    expect(await link("ZZZZZZZZ")).toEqual({ status: 404, body: { error: "bad_code" } });
    expect((await call("POST", "/link", { code: 5, browser: "Chrome", os: "Linux" })).status).toBe(400);
  });

  it("allows 5 computers, refuses the 6th", async () => {
    const user = await register("Ana");
    for (let i = 0; i < 5; i++) await linkComputer(user);
    expect(await call("POST", "/computers/code", {}, user)).toEqual({ status: 409, body: { error: "too_many_computers" } });
  });

  it("computer tokens never open user routes and vice versa", async () => {
    const user = await register("Ana");
    const computer = await linkComputer(user);
    expect((await call("GET", "/me", undefined, computer.token)).status).toBe(401);
    expect((await call("GET", "/computers", undefined, computer.token)).status).toBe(401);
    expect((await call("GET", "/computer/state", undefined, user)).status).toBe(401);
  });
});

describe("unlinking", () => {
  it("removes the computer and its token stops working", async () => {
    const user = await register("Ana");
    const computer = await linkComputer(user);
    expect((await call("DELETE", `/computers/${computer.computerId}`, undefined, user)).status).toBe(204);
    expect((await call("GET", "/computers", undefined, user)).body.computers).toEqual([]);
    expect((await call("GET", "/computer/state", undefined, computer.token)).status).toBe(401);
  });

  it("can't unlink someone else's computer", async () => {
    const ana = await register("Ana");
    const bo = await register("Bo");
    const computer = await linkComputer(ana);
    expect((await call("DELETE", `/computers/${computer.computerId}`, undefined, bo)).status).toBe(404);
  });

  it("unlinking works when free, not while locked in", async () => {
    const user = await register("Ana");
    const computer = await linkComputer(user);
    await call("PUT", "/desktop", { active: true, sessionAgeMs: 0, bypassEndsInMs: null, apps: [] }, user);
    expect(await call("DELETE", `/computers/${computer.computerId}`, undefined, user)).toEqual({ status: 409, body: { error: "locked_in" } });
    await call("PUT", "/desktop", { active: false, sessionAgeMs: null, bypassEndsInMs: null, apps: [] }, user);
    expect((await call("DELETE", `/computers/${computer.computerId}`, undefined, user)).status).toBe(204);
  });

  it("unlinking the last computer deletes the desktop row", async () => {
    const user = await register("Ana");
    const one = await linkComputer(user);
    const two = await linkComputer(user);
    await call("PUT", "/desktop", { active: false, sessionAgeMs: null, bypassEndsInMs: null, apps: [] }, user);
    const rows = () => env.monolith_leaderboard.prepare("SELECT COUNT(*) AS n FROM desktop").first<{ n: number }>().then((r) => r!.n);
    await call("DELETE", `/computers/${one.computerId}`, undefined, user);
    expect(await rows()).toBe(1);
    await call("DELETE", `/computers/${two.computerId}`, undefined, user);
    expect(await rows()).toBe(0);
  });

  it("a computer can unlink itself, and its token stops working", async () => {
    const user = await register("Ana");
    const computer = await linkComputer(user);
    expect((await call("DELETE", "/computer", undefined, computer.token)).status).toBe(204);
    expect((await call("GET", "/computers", undefined, user)).body.computers).toEqual([]);
    expect((await call("GET", "/computer/state", undefined, computer.token)).status).toBe(401);
  });

  it("a computer can't unlink itself while locked in", async () => {
    const user = await register("Ana");
    const computer = await linkComputer(user);
    await call("PUT", "/desktop", { active: true, sessionAgeMs: 0, bypassEndsInMs: null, apps: [] }, user);
    expect(await call("DELETE", "/computer", undefined, computer.token)).toEqual({ status: 409, body: { error: "locked_in" } });
    expect((await call("GET", "/computer/state", undefined, computer.token)).status).toBe(200);
  });

  it("the last computer unlinking itself drops the desktop row", async () => {
    const user = await register("Ana");
    const computer = await linkComputer(user);
    await call("PUT", "/desktop", { active: false, sessionAgeMs: null, bypassEndsInMs: null, apps: [] }, user);
    await call("DELETE", "/computer", undefined, computer.token);
    expect((await env.monolith_leaderboard.prepare("SELECT COUNT(*) AS n FROM desktop").first<{ n: number }>())!.n).toBe(0);
  });
});

describe("a computer that keeps its system to itself", () => {
  it("links with no system name and is called by its browser alone", async () => {
    const token = await register();
    const res = await link(await newCode(token), "Firefox", "");
    expect(res.status).toBe(201);
    const list = await call("GET", "/computers", undefined, token);
    expect(list.body.computers[0].name).toBe("Firefox");
  });
});
