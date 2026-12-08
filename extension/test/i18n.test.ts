import { describe, expect, it } from "vitest";
import { clock, escapeHtml, withMono } from "../src/ui/i18n";

describe("i18n helpers", () => {
  it("clock reads like the phone's timer", () => {
    expect(clock(4_360_000)).toBe("1:12:40");
    expect(clock(-5)).toBe("0:00:00");
  });
  it("wraps the number inside a translated sentence and escapes the rest", () => {
    expect(withMono("1:12:40 on your <phone>", "1:12:40")).toBe('<span class="mono">1:12:40</span> on your &#60;phone&#62;');
    expect(escapeHtml(`"a"&'b'`)).toBe("&#34;a&#34;&#38;&#39;b&#39;");
  });
});
