import { WORKER_URL } from "./config";
import type { RemoteState } from "./state";

/** The server no longer knows this computer: it was unlinked or removed. */
export class Unlinked extends Error {
  constructor() {
    super("unlinked");
  }
}

/** A refusal the popup shows in words: bad_code, too_many_computers, locked_in, invalid_body. */
export class ApiError extends Error {
  constructor(readonly code: string) {
    super(code);
  }
}

async function call<T>(method: string, path: string, token: string | null, body?: unknown): Promise<T> {
  const headers: Record<string, string> = {};
  if (token) headers.authorization = `Bearer ${token}`;
  if (body !== undefined) headers["content-type"] = "application/json";
  const res = await fetch(WORKER_URL + path, { method, headers, body: body === undefined ? undefined : JSON.stringify(body) });
  if (res.status === 401) throw new Unlinked();
  if (!res.ok) {
    const code = await res.json().then((b: { error?: string }) => b.error).catch(() => undefined);
    throw new ApiError(code ?? `http_${res.status}`);
  }
  return (res.status === 204 ? undefined : await res.json()) as T;
}

export interface Linked {
  token: string;
  computerId: string;
  uninstallSecret: string;
}

export const api = {
  link: (code: string, browser: string, os: string, forced: boolean) => call<Linked>("POST", "/link", null, { code, browser, os, forced }),
  state: (token: string) => call<RemoteState>("GET", "/computer/state", token),
  putSites: (token: string, domains: string[]) => call<void>("PUT", "/computer/sites", token, { domains }),
  putOff: (token: string, domains: string[]) => call<void>("PUT", "/computer/off", token, { domains }),
  goodbye: (token: string) => call<void>("POST", "/computer/goodbye", token, {}),
  unlink: (token: string) => call<void>("DELETE", "/computer", token),
};
