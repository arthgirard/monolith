import { describe, expect, it } from "vitest";
import { hitsToday, recordHit } from "../src/hits";

describe("hits", () => {
  it("count per site per local day and drop older days", () => {
    let hits = recordHit({}, "instagram.com", "2026-12-07");
    hits = recordHit(hits, "instagram.com", "2026-12-07");
    hits = recordHit(hits, "youtube.com", "2026-12-07");
    expect(hitsToday(hits, "instagram.com", "2026-12-07")).toBe(2);
    hits = recordHit(hits, "instagram.com", "2026-12-08");
    expect(hits).toEqual({ "2026-12-08": { "instagram.com": 1 } });
    expect(hitsToday(hits, "youtube.com", "2026-12-08")).toBe(0);
  });
});
