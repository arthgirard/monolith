import { describe, expect, it } from "vitest";
import { groupSites, onAdd, onRemove } from "../src/sitelist";
import type { RemoteState, Site } from "../src/state";

const phone = (domain: string, name = domain): Site => ({ name, domain, from: "phone" });
const added = (domain: string): Site => ({ name: domain, domain, from: "computer" });
const s: RemoteState = {
  active: false,
  sessionStartedAt: null,
  bypassEndsAt: null,
  phoneSyncedAt: null,
  sites: [phone("instagram.com", "Instagram"), phone("x.com", "X"), phone("twitter.com", "X"), added("news.com")],
  off: ["youtube.com"],
};
const many = (n: number) => Array.from({ length: n }, (_, i) => `site${i}.com`);

describe("onRemove", () => {
  it("removing a phone row turns off just that domain", () => {
    expect(onRemove(s, "x.com")).toEqual({ type: "off", domains: ["youtube.com", "x.com"] });
  });

  it("removing an added row drops it from the extras", () => {
    expect(onRemove(s, "news.com")).toEqual({ type: "sites", domains: [] });
  });

  it("a 51st off is refused", () => {
    expect(onRemove({ ...s, off: many(50) }, "x.com")).toEqual({ type: "limit" });
  });
});

describe("onAdd", () => {
  it("adding a turned-off domain turns it back on instead of adding an extra", () => {
    expect(onAdd(s, "youtube.com")).toEqual({ type: "off", domains: [] });
  });

  it("adding a domain already listed changes nothing", () => {
    expect(onAdd(s, "instagram.com")).toEqual({ type: "none" });
    expect(onAdd(s, "news.com")).toEqual({ type: "none" });
  });

  it("adding a new domain appends it to the extras", () => {
    expect(onAdd(s, "a.com")).toEqual({ type: "sites", domains: ["news.com", "a.com"] });
  });

  it("a 51st extra is refused", () => {
    expect(onAdd({ ...s, sites: many(50).map(added) }, "a.com")).toEqual({ type: "limit" });
  });

  it("works with no state yet", () => {
    expect(onAdd(null, "a.com")).toEqual({ type: "sites", domains: ["a.com"] });
  });

  it("works with a stored 0.1.0 state that has no off field", () => {
    const old = { ...s, off: undefined } as unknown as RemoteState;
    expect(onAdd(old, "a.com")).toEqual({ type: "sites", domains: ["news.com", "a.com"] });
    expect(onRemove(old, "x.com")).toEqual({ type: "off", domains: ["x.com"] });
  });
});

describe("groupSites", () => {
  it("splits phone sites from added ones, keeping order", () => {
    expect(groupSites(s.sites)).toEqual({
      phone: [phone("instagram.com", "Instagram"), phone("x.com", "X"), phone("twitter.com", "X")],
      added: [added("news.com")],
    });
  });

  it("empty in, empty groups out", () => {
    expect(groupSites([])).toEqual({ phone: [], added: [] });
  });
});
