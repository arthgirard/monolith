import { describe, expect, it } from "vitest";
import { link, onIdle, refresh } from "../src/engine";
import { fakeDeps, lockedState, NOW, unlinked } from "./fakes";

describe("refresh", () => {
  it("switching to enforcing sets rules and redirects open tabs on blocked sites", async () => {
    const { fake, deps } = fakeDeps();
    fake.tabs = [{ id: 7, url: "https://www.instagram.com/reels" }, { id: 8, url: "https://example.com" }];
    fake.remote = lockedState(["instagram.com"]);
    await refresh(deps);
    expect(fake.rules.map((r) => r.condition.requestDomains)).toEqual([["instagram.com"]]);
    expect(fake.redirected).toEqual([{ id: 7, url: "ext://block/block.html?site=instagram.com" }]);
    expect(fake.icon).toBe(true);
    expect(fake.store.state).toEqual(fake.remote);
  });

  it("doesn't send tabs over again on every poll", async () => {
    const { fake, deps } = fakeDeps();
    fake.tabs = [{ id: 7, url: "https://instagram.com/" }];
    fake.remote = lockedState(["instagram.com"]);
    await refresh(deps);
    await refresh(deps);
    expect(fake.redirected).toHaveLength(1);
  });

  it("a site added during a lock closes its open tabs too", async () => {
    const { fake, deps } = fakeDeps();
    fake.remote = lockedState(["instagram.com"]);
    await refresh(deps);
    fake.tabs = [{ id: 9, url: "https://youtube.com/watch" }];
    fake.remote = lockedState(["instagram.com", "youtube.com"]);
    await refresh(deps);
    expect(fake.redirected).toEqual([{ id: 9, url: "ext://block/block.html?site=youtube.com" }]);
  });

  it("switching to free removes every rule", async () => {
    const { fake, deps } = fakeDeps();
    fake.remote = lockedState(["instagram.com"]);
    await refresh(deps);
    fake.remote = lockedState(["instagram.com"], { active: false });
    await refresh(deps);
    expect(fake.rules).toEqual([]);
    expect(fake.icon).toBe(false);
  });

  it("a 401 clears token, state and every rule", async () => {
    const { fake, deps } = fakeDeps();
    fake.remote = lockedState(["instagram.com"]);
    await refresh(deps);
    fake.remoteError = unlinked();
    await refresh(deps);
    expect(fake.rules).toEqual([]);
    expect(fake.store.token).toBeUndefined();
    expect(fake.store.state).toBeUndefined();
    expect(fake.icon).toBe(false);
  });

  it("a network error keeps the last state", async () => {
    const { fake, deps } = fakeDeps();
    fake.remote = lockedState(["instagram.com"]);
    await refresh(deps);
    fake.remoteError = new TypeError("Failed to fetch");
    await refresh(deps);
    expect(fake.rules).toHaveLength(1);
    expect(fake.store.state).toEqual(lockedState(["instagram.com"]));
  });

  it("offline, a bypass running out closes the sites again", async () => {
    const { fake, deps } = fakeDeps();
    fake.remote = lockedState(["instagram.com"], { bypassEndsAt: NOW + 60_000 });
    await refresh(deps);
    expect(fake.rules).toEqual([]);
    fake.remoteError = new TypeError("Failed to fetch");
    fake.now = NOW + 61_000;
    await refresh(deps);
    expect(fake.rules).toHaveLength(1);
  });

  it("does nothing without a token", async () => {
    const { fake, deps } = fakeDeps({});
    fake.remote = lockedState(["instagram.com"]);
    await refresh(deps);
    expect(fake.rules).toEqual([]);
  });
});

describe("onIdle", () => {
  it("goodbye is sent on idle and locked, a check-in on active", async () => {
    const { fake, deps } = fakeDeps();
    fake.remote = lockedState([]);
    await onIdle(deps, "idle");
    await onIdle(deps, "locked");
    expect(fake.goodbyes).toBe(2);
    await onIdle(deps, "active");
    expect(fake.store.state).toEqual(fake.remote);
  });

  it("says no goodbye when Firefox's technical data is turned off", async () => {
    const { fake, deps } = fakeDeps();
    fake.technical = false;
    await onIdle(deps, "locked");
    await onIdle(deps, "idle");
    expect(fake.goodbyes).toBe(0);
  });

  it("says nothing when not linked", async () => {
    const { fake, deps } = fakeDeps({});
    await onIdle(deps, "locked");
    expect(fake.goodbyes).toBe(0);
  });
});

describe("link", () => {
  it("keeps the token, points the uninstall page at this computer and refreshes", async () => {
    const { fake, deps } = fakeDeps({});
    fake.remote = lockedState(["instagram.com"]);
    await link(deps, async () => ({ token: "new", computerId: "c1", uninstallSecret: "s1" }), "https://worker.test");
    expect(fake.store.token).toBe("new");
    expect(fake.store.computerId).toBe("c1");
    expect(fake.uninstallUrl).toBe("https://worker.test/bye?c=c1&s=s1");
    expect(fake.rules).toHaveLength(1);
  });
});
