import { describe, expect, it } from "vitest";
import { closeTab, type Tab, type TabApi } from "../src/close";

function fakeTabs(all: Tab[]) {
  const calls: string[] = [];
  const api: TabApi = {
    query: async ({ windowId }) => all.filter((t) => t.windowId === windowId),
    activate: async (id) => calls.push(`activate ${id}`),
    create: async (windowId) => calls.push(`create ${windowId}`),
    discard: async (id) => calls.push(`discard ${id}`),
    remove: async (id) => calls.push(`remove ${id}`),
  };
  return { api, calls };
}

describe("closeTab", () => {
  it("removes an ordinary tab", async () => {
    const tab = { id: 1, windowId: 1, pinned: false };
    const { api, calls } = fakeTabs([tab]);
    await closeTab(tab, api);
    expect(calls).toEqual(["remove 1"]);
  });

  it("keeps a pinned tab: goes to the last tab used and unloads it", async () => {
    const tab = { id: 1, windowId: 1, pinned: true, lastAccessed: 30 };
    const { api, calls } = fakeTabs([
      tab,
      { id: 2, windowId: 1, pinned: false, lastAccessed: 10 },
      { id: 3, windowId: 1, pinned: false, lastAccessed: 20 },
      { id: 4, windowId: 1, pinned: false, hidden: true, lastAccessed: 25 },
      { id: 5, windowId: 2, pinned: false, lastAccessed: 29 },
    ]);
    await closeTab(tab, api);
    expect(calls).toEqual(["activate 3", "discard 1"]);
  });

  it("opens a new tab when the pinned tab is the only one", async () => {
    const tab = { id: 1, windowId: 1, pinned: true };
    const { api, calls } = fakeTabs([tab]);
    await closeTab(tab, api);
    expect(calls).toEqual(["create 1", "discard 1"]);
  });
});
