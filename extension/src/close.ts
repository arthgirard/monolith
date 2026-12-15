export interface Tab {
  id?: number;
  windowId: number;
  pinned: boolean;
  hidden?: boolean;
  lastAccessed?: number;
}

export interface TabApi {
  query(info: { windowId: number }): Promise<Tab[]>;
  activate(id: number): Promise<unknown>;
  create(windowId: number): Promise<unknown>;
  discard(id: number): Promise<unknown>;
  remove(id: number): Promise<unknown>;
}

/**
 * Closes the block page's tab. A pinned tab (a Zen essential, a Chrome pin) is kept:
 * removing it would unpin it for good. It is left for the last tab used and unloaded instead.
 */
export async function closeTab(tab: Tab, tabs: TabApi): Promise<void> {
  if (tab.id === undefined) return;
  if (!tab.pinned) {
    await tabs.remove(tab.id);
    return;
  }
  const others = (await tabs.query({ windowId: tab.windowId }))
    .filter((t) => t.id !== undefined && t.id !== tab.id && !t.hidden)
    .sort((a, b) => (b.lastAccessed ?? 0) - (a.lastAccessed ?? 0));
  if (others[0]) await tabs.activate(others[0].id!);
  else await tabs.create(tab.windowId);
  await tabs.discard(tab.id).catch(() => undefined);
}
