import { describe, expect, it } from "vitest";
import { clock, splitMono } from "../src/ui/i18n";

describe("i18n helpers", () => {
  it("clock reads like the phone's timer", () => {
    expect(clock(4_360_000)).toBe("1:12:40");
    expect(clock(-5)).toBe("0:00:00");
  });
  it("finds the number inside a translated sentence", () => {
    expect(splitMono("il y a 1:12:40 sur <ton> téléphone", "1:12:40")).toEqual({ before: "il y a ", mono: "1:12:40", after: " sur <ton> téléphone" });
    expect(splitMono("no number here", "1:12:40")).toEqual({ before: "no number here", mono: null, after: "" });
  });
});
