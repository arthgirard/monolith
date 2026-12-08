import { api, ApiError, Unlinked } from "./api";
import { WORKER_URL } from "./config";
import { KEYS, link, onIdle, refresh, unlink, type Deps } from "./engine";
import { hitsToday, localDate, recordHit, type Hits } from "./hits";
import { detectBrowser, linkOs } from "./platform";
import { BLOCK_PAGE } from "./rules";
import type { RemoteState } from "./state";

const POLL = "poll";

const deps: Deps = {
  now: () => Date.now(),
  fetchState: (token) => api.state(token),
  goodbye: (token) => api.goodbye(token),
  storage: {
    get: (keys) => chrome.storage.local.get(keys),
    set: (items) => chrome.storage.local.set(items),
    remove: (keys) => chrome.storage.local.remove(keys),
  },
  setRules: async (rules) => {
    const existing = await chrome.declarativeNetRequest.getDynamicRules();
    await chrome.declarativeNetRequest.updateDynamicRules({ removeRuleIds: existing.map((r) => r.id), addRules: rules });
  },
  queryTabs: () => chrome.tabs.query({}),
  redirectTab: async (id, url) => {
    await chrome.tabs.update(id, { url }).catch(() => undefined);
  },
  setIcon: async (lit) => {
    const name = lit ? "lit" : "unlit";
    const path = Object.fromEntries([16, 32, 48, 128].map((s) => [s, `/icons/mark-${name}-${s}.png`]));
    await chrome.action.setIcon({ path }).catch(() => undefined);
  },
  blockUrl: (domain) => chrome.runtime.getURL(`${BLOCK_PAGE}?site=${encodeURIComponent(domain)}`),
  setUninstallUrl: (url) => chrome.runtime.setUninstallURL(url),
  mayShareTechnical,
};

/** Serialises refreshes: an alarm and a popup open at once must not interleave rule updates. */
let chain: Promise<void> = Promise.resolve();
function queueRefresh(): Promise<void> {
  chain = chain.then(() => refresh(deps)).catch(() => undefined);
  return chain;
}

/** Firefox's opt-in for technical data (the system's name, the screen locking). Chrome has none. */
async function mayShareTechnical(): Promise<boolean> {
  const firefox = (globalThis as { browser?: { permissions: { getAll(): Promise<{ data_collection?: string[] }> } } }).browser;
  if (!firefox) return true;
  const granted = await firefox.permissions.getAll().catch(() => ({ data_collection: [] as string[] }));
  return granted.data_collection?.includes("technicalAndInteraction") ?? false;
}

async function forcedInstall(): Promise<boolean> {
  try {
    return (await chrome.management.getSelf()).installType === "admin";
  } catch {
    return false;
  }
}

async function browserName(): Promise<string> {
  const brave = (navigator as Navigator & { brave?: { isBrave(): Promise<boolean> } }).brave;
  return detectBrowser(navigator.userAgent, brave ? await brave.isBrave().catch(() => false) : false);
}

export type Message =
  | { type: "refresh" }
  | { type: "link"; code: string }
  | { type: "sites"; domains: string[] }
  | { type: "off"; domains: string[] }
  | { type: "unlink" }
  | { type: "hit"; domain: string };

export interface Snapshot {
  linked: boolean;
  state: RemoteState | null;
  now: number;
}

async function snapshot(): Promise<Snapshot> {
  const stored = await chrome.storage.local.get([KEYS.token, KEYS.state]);
  return { linked: Boolean(stored[KEYS.token]), state: (stored[KEYS.state] as RemoteState | undefined) ?? null, now: Date.now() };
}

function errorCode(e: unknown): string {
  if (e instanceof ApiError) return e.code;
  if (e instanceof Unlinked) return "unlinked";
  return "network";
}

async function handle(message: Message): Promise<unknown> {
  switch (message.type) {
    case "refresh":
      await queueRefresh();
      return snapshot();
    case "link":
      try {
        const [browser, platform, forced, technical] = await Promise.all([
          browserName(),
          chrome.runtime.getPlatformInfo(),
          forcedInstall(),
          mayShareTechnical(),
        ]);
        await link(deps, () => api.link(message.code, browser, linkOs(platform.os, technical), forced), WORKER_URL);
        return { ok: true, ...(await snapshot()) };
      } catch (e) {
        return { ok: false, error: errorCode(e) };
      }
    case "sites":
    case "off":
      try {
        const token = (await chrome.storage.local.get(KEYS.token))[KEYS.token] as string | undefined;
        if (!token) return { ok: false, error: "unlinked" };
        await (message.type === "sites" ? api.putSites : api.putOff)(token, message.domains);
        await queueRefresh();
        return { ok: true, ...(await snapshot()) };
      } catch (e) {
        return { ok: false, error: errorCode(e) };
      }
    case "unlink":
      try {
        // On the refresh chain, so a poll already in flight can't store state after the unlink.
        const run = chain.then(() => unlink(deps, api.unlink));
        chain = run.catch(() => undefined);
        await run;
        return { ok: true, ...(await snapshot()) };
      } catch (e) {
        return { ok: false, error: errorCode(e) };
      }
    case "hit": {
      const { hits = {} } = (await chrome.storage.local.get("hits")) as { hits?: Hits };
      const today = localDate(Date.now());
      const next = recordHit(hits, message.domain, today);
      await chrome.storage.local.set({ hits: next });
      return { count: hitsToday(next, message.domain, today) };
    }
  }
}

chrome.runtime.onMessage.addListener((message: Message, _sender, reply) => {
  handle(message).then(reply);
  return true;
});

chrome.alarms.onAlarm.addListener((alarm) => {
  if (alarm.name === POLL) void queueRefresh();
});

function start() {
  chrome.alarms.create(POLL, { periodInMinutes: 0.5 });
  chrome.idle.setDetectionInterval(60);
  void queueRefresh();
}

chrome.runtime.onStartup.addListener(start);
chrome.runtime.onInstalled.addListener(start);
chrome.idle.onStateChanged.addListener((state) => {
  void onIdle(deps, state);
});
