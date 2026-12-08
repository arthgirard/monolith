import { Unlinked } from "./api";
import { buildRules, tabsToRedirect } from "./rules";
import { isEnforcing, type RemoteState } from "./state";

/** The browser and the server, as the engine needs them; background.ts wires the real ones. */
export interface Deps {
  now(): number;
  fetchState(token: string): Promise<RemoteState>;
  goodbye(token: string): Promise<void>;
  /** Firefox asks the user before an extension sends technical data; other browsers have no such choice. */
  mayShareTechnical(): Promise<boolean>;
  storage: {
    get(keys: string[]): Promise<Record<string, unknown>>;
    set(items: Record<string, unknown>): Promise<void>;
    remove(keys: string[]): Promise<void>;
  };
  setRules(rules: chrome.declarativeNetRequest.Rule[]): Promise<void>;
  queryTabs(): Promise<{ id?: number; url?: string }[]>;
  redirectTab(id: number, url: string): Promise<void>;
  setIcon(lit: boolean): Promise<void>;
  blockUrl(domain: string): string;
  setUninstallUrl(url: string): Promise<void>;
}

/** Stored keys. `applied` is the set of domains the rules close right now. */
export const KEYS = { token: "token", computerId: "computerId", state: "state", fetchedAt: "fetchedAt", applied: "applied" } as const;

/** Closes exactly the domains [state] calls for, now; sends open tabs on newly closed ones to the block page. */
export async function apply(deps: Deps, state: RemoteState | null, now: number): Promise<void> {
  const stored = await deps.storage.get([KEYS.applied]);
  const applied = (stored[KEYS.applied] as string[] | undefined) ?? [];
  const domains = state && isEnforcing(state, now) ? [...new Set(state.sites.map((s) => s.domain))] : [];
  const same = domains.length === applied.length && domains.every((d) => applied.includes(d));
  if (!same) {
    await deps.setRules(buildRules(domains));
    const added = domains.filter((d) => !applied.includes(d));
    if (added.length) {
      for (const tab of tabsToRedirect(await deps.queryTabs(), added)) await deps.redirectTab(tab.id, deps.blockUrl(tab.domain));
    }
    await deps.storage.set({ [KEYS.applied]: domains });
  }
  await deps.setIcon(domains.length > 0);
}

/** Drops everything that tied this browser to a phone. */
async function forget(deps: Deps): Promise<void> {
  await deps.storage.remove([KEYS.token, KEYS.computerId, KEYS.state, KEYS.fetchedAt]);
}

/** Asks the server, keeps the answer, applies it. Offline, the last answer is applied against the clock. */
export async function refresh(deps: Deps): Promise<void> {
  const stored = await deps.storage.get([KEYS.token, KEYS.state]);
  const token = stored[KEYS.token] as string | undefined;
  if (!token) {
    await apply(deps, null, deps.now());
    return;
  }
  let state = (stored[KEYS.state] as RemoteState | undefined) ?? null;
  try {
    state = await deps.fetchState(token);
    await deps.storage.set({ [KEYS.state]: state, [KEYS.fetchedAt]: deps.now() });
  } catch (e) {
    if (e instanceof Unlinked) {
      await forget(deps);
      state = null;
    }
  }
  await apply(deps, state, deps.now());
}

/** Screen locked or idle: say goodbye first, so the silence that follows doesn't look like a way around. */
export async function onIdle(deps: Deps, idle: "active" | "idle" | "locked"): Promise<void> {
  if (idle === "active") return refresh(deps);
  // A locked screen is technical data: without the user's yes, the phone just sees a quiet computer.
  if (!(await deps.mayShareTechnical())) return;
  const token = (await deps.storage.get([KEYS.token]))[KEYS.token] as string | undefined;
  if (!token) return;
  try {
    await deps.goodbye(token);
  } catch {
    // Offline: the phone may see a quiet computer, which is what offline is.
  }
}

/** After the server took the code: keep the token, let an uninstall tell the phone, then follow. */
export async function link(
  deps: Deps,
  linkWithServer: () => Promise<{ token: string; computerId: string; uninstallSecret: string }>,
  workerUrl: string,
): Promise<void> {
  const linked = await linkWithServer();
  await deps.storage.set({ [KEYS.token]: linked.token, [KEYS.computerId]: linked.computerId });
  const params = new URLSearchParams({ c: linked.computerId, s: linked.uninstallSecret });
  await deps.setUninstallUrl(`${workerUrl}/bye?${params}`);
  await refresh(deps);
}

/** Unlinked from the popup: the server agrees first (it refuses while locked in), then nothing stays closed. */
export async function unlink(deps: Deps, unlinkWithServer: (token: string) => Promise<void>): Promise<void> {
  const token = (await deps.storage.get([KEYS.token]))[KEYS.token] as string | undefined;
  if (token) {
    try {
      await unlinkWithServer(token);
    } catch (e) {
      if (!(e instanceof Unlinked)) throw e;
    }
  }
  await forget(deps);
  await apply(deps, null, deps.now());
  await deps.setUninstallUrl("");
}
