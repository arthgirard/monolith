import { SELF } from "cloudflare:test";
import { addDays, utcToday } from "../src/dates";
import type { Share } from "../src/types";

export const share = (saved = true, streak = true, pauses = true, apps = true): Share => ({ saved, streak, pauses, apps });

export async function call(method: string, path: string, body?: unknown, token?: string) {
  const headers: Record<string, string> = {};
  if (body !== undefined) headers["content-type"] = "application/json";
  if (token) headers.authorization = `Bearer ${token}`;
  const res = await SELF.fetch(`https://leaderboard.test${path}`, {
    method,
    headers,
    body: body === undefined ? undefined : JSON.stringify(body),
  });
  const text = await res.text();
  // eslint-disable-next-line @typescript-eslint/no-explicit-any
  return { status: res.status, body: (text ? JSON.parse(text) : null) as any };
}

export interface Group {
  id: string;
  inviteCode: string;
  name: string | null;
  memberCount: number;
  otherMembers: string[];
  share: Share;
}

export function genToken(): string {
  const bytes = crypto.getRandomValues(new Uint8Array(32));
  return btoa(String.fromCharCode(...bytes)).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
}

/** Registers a phone-generated identity and returns its token. */
export async function register(displayName?: string) {
  const token = genToken();
  const res = await call("POST", "/users", displayName === undefined ? { token } : { token, displayName });
  if (res.status !== 201) throw new Error(`register ${res.status} ${JSON.stringify(res.body)}`);
  return token;
}

/** New identity + new group. */
export async function newUser(displayName = "Ana", s: Share = share()) {
  const token = await register(displayName);
  const res = await call("POST", "/groups", { share: s }, token);
  if (res.status !== 201) throw new Error(`newUser ${res.status} ${JSON.stringify(res.body)}`);
  return { token, group: res.body.group as Group };
}

/** Existing user creates another group. */
export async function anotherGroup(token: string, s: Share = share()) {
  const res = await call("POST", "/groups", { share: s }, token);
  if (res.status !== 201) throw new Error(`anotherGroup ${res.status} ${JSON.stringify(res.body)}`);
  return res.body.group as Group;
}

/** Join as a freshly registered identity (no token) or as an existing one. Returns the token in use and the group. */
export async function join(inviteCode: string, displayName: string, s: Share = share(), token?: string) {
  const t = token ?? (await register(displayName));
  const res = await call("POST", "/join", { inviteCode, share: s }, t);
  if (res.status !== 201) throw new Error(`join ${res.status} ${JSON.stringify(res.body)}`);
  return { token: t, group: res.body.group as Group };
}

export const today = (offset = 0) => addDays(utcToday(Date.now()), offset);

export async function callBytes(method: string, path: string, token: string, body?: Uint8Array) {
  const res = await SELF.fetch(`https://leaderboard.test${path}`, {
    method,
    headers: { authorization: `Bearer ${token}`, ...(body ? { "content-type": "application/octet-stream" } : {}) },
    body,
  });
  const bytes = new Uint8Array(await res.arrayBuffer());
  return { status: res.status, bytes, json: () => JSON.parse(new TextDecoder().decode(bytes)) };
}

export interface LinkedComputer {
  token: string;
  computerId: string;
  uninstallSecret: string;
}

/** Makes a link code as the phone behind [userToken] and links a computer with it. */
export async function linkComputer(userToken: string, browser = "Chrome", os = "Linux", forced = false): Promise<LinkedComputer> {
  const code = await call("POST", "/computers/code", {}, userToken);
  if (code.status !== 200) throw new Error(`code ${code.status} ${JSON.stringify(code.body)}`);
  const res = await call("POST", "/link", { code: code.body.code, browser, os, forced });
  if (res.status !== 201) throw new Error(`link ${res.status} ${JSON.stringify(res.body)}`);
  return res.body as LinkedComputer;
}
