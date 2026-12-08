import { describe, expect, it } from "vitest";
import { canEdit, isEnforcing, viewFor, type RemoteState } from "../src/state";

const now = 1_800_000_000_000;
const H = 3600_000;
const base: RemoteState = { active: true, sessionStartedAt: now - 60_000, bypassEndsAt: null, phoneSyncedAt: now - 60_000, sites: [] };

describe("isEnforcing", () => {
  it("closes while the phone is locked in", () => expect(isEnforcing(base, now)).toBe(true));
  it("opens during a bypass", () => expect(isEnforcing({ ...base, bypassEndsAt: now + 1 }, now)).toBe(false));
  it("closes again when the bypass ran out, without a new upload", () =>
    expect(isEnforcing({ ...base, bypassEndsAt: now - 1 }, now)).toBe(true));
  it("stops after 48 hours without the phone", () =>
    expect(isEnforcing({ ...base, phoneSyncedAt: now - 48 * H - 1 }, now)).toBe(false));
  it("opens when the phone is free", () => expect(isEnforcing({ ...base, active: false }, now)).toBe(false));
  it("opens when the phone never said anything", () => expect(isEnforcing({ ...base, phoneSyncedAt: null }, now)).toBe(false));
});

describe("viewFor", () => {
  it("unlinked without a token", () => expect(viewFor(base, false, now)).toBe("unlinked"));
  it("unlinked before the first answer too", () => expect(viewFor(null, false, now)).toBe("unlinked"));
  it("free before the first answer once linked", () => expect(viewFor(null, true, now)).toBe("free"));
  it("locked", () => expect(viewFor(base, true, now)).toBe("locked"));
  it("locked with a phone quiet for a few hours is still just locked", () =>
    expect(viewFor({ ...base, phoneSyncedAt: now - 5 * H }, true, now)).toBe("locked"));
  it("says the phone is quiet after 12 hours", () =>
    expect(viewFor({ ...base, phoneSyncedAt: now - 13 * H }, true, now)).toBe("locked-quiet-phone"));
  it("phone gone after 48 hours", () =>
    expect(viewFor({ ...base, phoneSyncedAt: now - 49 * H }, true, now)).toBe("phone-gone"));
  it("free during a bypass", () => expect(viewFor({ ...base, bypassEndsAt: now + 60_000 }, true, now)).toBe("free"));
});

describe("canEdit", () => {
  it("only the free view edits the list or unlinks: the server refuses both while the phone is locked in, even gone quiet", () => {
    expect(canEdit("free")).toBe(true);
    for (const view of ["phone-gone", "locked", "locked-quiet-phone", "unlinked"] as const) expect(canEdit(view), view).toBe(false);
  });
});
