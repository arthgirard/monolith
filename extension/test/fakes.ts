import type { Deps } from "../src/engine";
import type { RemoteState } from "../src/state";
import { Unlinked } from "../src/api";

export const NOW = 1_800_000_000_000;

export function lockedState(domains: string[], overrides: Partial<RemoteState> = {}): RemoteState {
  return {
    active: true,
    sessionStartedAt: NOW - 60_000,
    bypassEndsAt: null,
    phoneSyncedAt: NOW - 60_000,
    sites: domains.map((domain) => ({ name: domain, domain, from: "phone" as const })),
    ...overrides,
  };
}

/** A browser and server in memory: what the engine did is read back from the fields. */
export function fakeDeps(initial: Record<string, unknown> = { token: "t", computerId: "c" }) {
  const store: Record<string, unknown> = { ...initial };
  const fake = {
    store,
    rules: [] as chrome.declarativeNetRequest.Rule[],
    tabs: [] as { id?: number; url?: string }[],
    redirected: [] as { id: number; url: string }[],
    icon: null as boolean | null,
    goodbyes: 0,
    technical: true,
    uninstallUrl: null as string | null,
    remote: null as RemoteState | null,
    remoteError: null as Error | null,
    now: NOW,
  };
  const deps: Deps = {
    now: () => fake.now,
    fetchState: async () => {
      if (fake.remoteError) throw fake.remoteError;
      return fake.remote!;
    },
    mayShareTechnical: async () => fake.technical,
    goodbye: async () => {
      fake.goodbyes++;
    },
    storage: {
      get: async (keys) => Object.fromEntries(keys.filter((k) => k in store).map((k) => [k, store[k]])),
      set: async (items) => void Object.assign(store, items),
      remove: async (keys) => keys.forEach((k) => delete store[k]),
    },
    setRules: async (rules) => {
      fake.rules = rules;
    },
    queryTabs: async () => fake.tabs,
    redirectTab: async (id, url) => void fake.redirected.push({ id, url }),
    setIcon: async (lit) => {
      fake.icon = lit;
    },
    blockUrl: (domain) => `ext://block/block.html?site=${domain}`,
    setUninstallUrl: async (url) => {
      fake.uninstallUrl = url;
    },
  };
  return { fake, deps };
}

export const unlinked = () => new Unlinked();
