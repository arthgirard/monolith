import type { Message, Snapshot } from "../background";
import { fetchAsDataUrl, iconFor } from "../favicon";
import { normaliseDomain } from "../sites";
import { isEnforcing, viewFor, type RemoteState, type Site, type View } from "../state";
import { clock, duration, escapeHtml, t, withMono } from "../ui/i18n";
import { letterTile, markSvg, sceneSvg } from "../ui/scene";

const MAX_EXTRA_SITES = 50;
const isChrome = typeof (globalThis as { browser?: unknown }).browser === "undefined";

const pop = document.getElementById("pop")!;
const sceneEl = document.getElementById("scene")!;
const lockup = document.getElementById("lockup")!;
const body = document.getElementById("body")!;

let snap: Snapshot = { linked: false, state: null, now: Date.now() };
let error: string | null = null;
let adding = false;
let drawnScene = "";
let timer: number | undefined;

function send<T>(message: Message): Promise<T> {
  return chrome.runtime.sendMessage(message);
}

function errorText(code: string): string {
  switch (code) {
    case "bad_code":
      return t("linkBadCode");
    case "too_many_computers":
      return t("linkTooMany");
    case "invalid_body":
      return t("addSiteInvalid");
    default:
      return t("offline");
  }
}

function drawScene(night: boolean) {
  const key = night ? "night" : "day";
  if (drawnScene === key) return;
  drawnScene = key;
  pop.className = key;
  sceneEl.innerHTML = sceneSvg({ sky: key, lit: night, viewBox: "-61.5 2 223 124" });
  const ink = night ? "#F3EFE6" : "#1B1D23";
  lockup.innerHTML = `${markSvg(ink, ink, 12)}<span>monolith</span>`;
}

function row(site: Site, removable: boolean): string {
  const name = escapeHtml(site.name);
  const domain = site.name === site.domain ? "" : `<small>${escapeHtml(site.domain)}</small>`;
  const remove = removable
    ? `<button class="x" data-remove="${escapeHtml(site.domain)}" aria-label="${escapeHtml(t("removeSite", site.domain))}">×</button>`
    : "";
  return `<div class="it"><div class="w"><img class="fav" data-icon="${escapeHtml(site.domain)}" alt=""><div>${name}${domain}</div></div>${remove}</div>`;
}

function list(sites: Site[], removable: boolean): string {
  return `<div class="list">${sites.map((s) => row(s, removable)).join("")}</div>`;
}

async function fillIcons(enforcing: boolean) {
  const env = {
    chromeFavicon: isChrome
      ? (d: string) => chrome.runtime.getURL(`/_favicon/?pageUrl=${encodeURIComponent(`https://${d}`)}&size=32`)
      : null,
    enforcing,
    getCached: async (d: string) => {
      const { icons = {} } = (await chrome.storage.local.get("icons")) as { icons?: Record<string, string> };
      return icons[d] ?? null;
    },
    setCached: async (d: string, v: string) => {
      const { icons = {} } = (await chrome.storage.local.get("icons")) as { icons?: Record<string, string> };
      await chrome.storage.local.set({ icons: { ...icons, [d]: v } });
    },
    fetchIcon: fetchAsDataUrl,
  };
  for (const img of body.querySelectorAll<HTMLImageElement>("img[data-icon]")) {
    const domain = img.dataset.icon!;
    img.onerror = () => {
      img.onerror = null;
      img.src = letterTile(domain);
    };
    img.src = (await iconFor(domain, env).catch(() => null)) ?? letterTile(domain);
  }
}

async function hostAccessLine(): Promise<string> {
  if (isChrome) return "";
  const ok = await chrome.permissions.contains({ origins: ["<all_urls>"] });
  return ok ? "" : `<div class="access"><span>${escapeHtml(t("hostAccess"))}</span><button id="allow">${escapeHtml(t("hostAccessButton"))}</button></div>`;
}

function renderLink(code = "") {
  drawScene(false);
  const chars = code.padEnd(8).split("");
  const boxes = chars
    .map((c, i) => `${i === 4 ? "<i></i>" : ""}<span class="${c === " " ? "e" : ""}${i === code.length ? " at" : ""}">${escapeHtml(c.trim())}</span>`)
    .join("");
  body.innerHTML = `
    <div class="title">${escapeHtml(t("linkTitle"))}</div>
    <div class="sub">${escapeHtml(t("linkBody"))}</div>
    <label class="codebox">${boxes}<input id="code" autocomplete="off" spellcheck="false" maxlength="12" value="${escapeHtml(code)}" aria-label="${escapeHtml(t("linkTitle"))}"></label>
    <div class="quiet" style="margin-top:0">${escapeHtml(t("linkExpiry"))}</div>
    <button id="link" class="btn dark" style="margin-top:22px" ${code.length === 8 ? "" : "disabled"}>${escapeHtml(t("linkButton"))}</button>
    ${error ? `<div class="error">${escapeHtml(errorText(error))}</div>` : ""}`;
  const input = document.getElementById("code") as HTMLInputElement;
  input.focus();
  input.setSelectionRange(code.length, code.length);
  input.oninput = () => {
    error = null;
    renderLink(input.value.toUpperCase().replace(/[^0-9A-Z]/g, "").slice(0, 8));
  };
  input.onkeydown = (e) => {
    if (e.key === "Enter" && code.length === 8) void doLink(code);
  };
  document.getElementById("link")!.onclick = () => void doLink(code);
}

async function doLink(code: string) {
  const res = await send<{ ok: boolean; error?: string } & Snapshot>({ type: "link", code });
  if (!res.ok) {
    error = res.error ?? "network";
    renderLink(code);
    return;
  }
  error = null;
  snap = res;
  void render();
}

async function saveExtras(domains: string[]) {
  const res = await send<{ ok: boolean; error?: string } & Snapshot>({ type: "sites", domains });
  if (res.ok) {
    snap = res;
    error = null;
  } else {
    error = res.error === "locked_in" ? null : (res.error ?? "network");
  }
  void render();
}

function extrasOf(state: RemoteState | null): Site[] {
  return state?.sites.filter((s) => s.from === "computer") ?? [];
}

function renderFree(state: RemoteState | null, view: View) {
  drawScene(false);
  const phone = state?.sites.filter((s) => s.from === "phone") ?? [];
  const extras = extrasOf(state);
  const form = adding
    ? `<form class="addform" id="addform"><input id="site" placeholder="${escapeHtml(t("addSitePlaceholder"))}" autocomplete="off" spellcheck="false"><button>${escapeHtml(t("addSiteButton"))}</button></form>`
    : `<button class="add" id="add">+ ${escapeHtml(t("addSite"))}</button>`;
  body.innerHTML = `
    <div class="title">${escapeHtml(t("freeTitle"))}</div>
    <div class="sub">${escapeHtml(t("freeBody"))}</div>
    ${view === "phone-gone" ? `<div class="sub" style="margin-top:6px">${escapeHtml(t("phoneGone"))}</div>` : ""}
    <div class="lbl">${escapeHtml(t("fromPhone"))}</div>
    ${phone.length ? list(phone, false) : `<div class="sub" style="font-size:12px">${escapeHtml(t("noPhoneSites"))}</div>`}
    <div class="lbl">${escapeHtml(t("addedHere"))}</div>
    <div class="list">${extras.map((s) => row(s, true)).join("")}${form}</div>
    ${error ? `<div class="error">${escapeHtml(error === "limit" ? t("addSiteLimit") : errorText(error))}</div>` : ""}
    <div id="access"></div>`;
  const add = document.getElementById("add");
  if (add) add.onclick = () => ((adding = true), (error = null), void render());
  const formEl = document.getElementById("addform") as HTMLFormElement | null;
  if (formEl) {
    const input = document.getElementById("site") as HTMLInputElement;
    input.focus();
    formEl.onsubmit = (e) => {
      e.preventDefault();
      const domain = normaliseDomain(input.value);
      if (!domain) {
        error = "invalid_body";
        void render();
        return;
      }
      const current = extras.map((s) => s.domain);
      if (!current.includes(domain) && current.length >= MAX_EXTRA_SITES) {
        error = "limit";
        void render();
        return;
      }
      adding = false;
      void saveExtras([...new Set([...current, domain])]);
    };
  }
  for (const btn of body.querySelectorAll<HTMLButtonElement>("button[data-remove]")) {
    btn.onclick = () => void saveExtras(extras.map((s) => s.domain).filter((d) => d !== btn.dataset.remove));
  }
}

function lockedSub(state: RemoteState, view: View, now: number): { sub: string; hint: string } {
  let sub: string;
  let hint: string;
  if (view === "locked-quiet-phone") {
    const silent = duration(now - (state.phoneSyncedAt ?? now));
    sub = withMono(t("quietPhoneBody", silent), silent);
    hint = t("quietPhoneHint");
  } else {
    const time = clock(now - (state.sessionStartedAt ?? now));
    sub = withMono(t("lockedBody", time), time);
    hint = t("unlockHint");
  }
  return { sub, hint };
}

function renderLocked(state: RemoteState, view: View, now: number) {
  drawScene(true);
  const { sub, hint } = lockedSub(state, view, now);
  body.innerHTML = `
    <div class="title">${escapeHtml(t("lockedTitle"))}</div>
    <div class="sub" id="sub">${sub}</div>
    <div class="lbl">${escapeHtml(t("closedNow"))}</div>
    ${list(state.sites, false)}
    <div class="quiet">${escapeHtml(hint)}</div>
    <div id="access"></div>`;
}

async function render() {
  const now = Date.now();
  const view = viewFor(snap.state, snap.linked, now);
  if (view === "unlinked") return renderLink();
  const state = snap.state;
  if ((view === "locked" || view === "locked-quiet-phone") && state) renderLocked(state, view, now);
  else renderFree(state, view);
  const access = document.getElementById("access");
  if (access) {
    access.innerHTML = await hostAccessLine();
    const allow = document.getElementById("allow");
    if (allow) allow.onclick = () => void chrome.permissions.request({ origins: ["<all_urls>"] }).then(() => render());
  }
  await fillIcons(state !== null && isEnforcing(state, now));
}

async function start() {
  const stored = await chrome.storage.local.get(["token", "state"]);
  snap = { linked: Boolean(stored.token), state: (stored.state as RemoteState | undefined) ?? null, now: Date.now() };
  await render();
  snap = await send<Snapshot>({ type: "refresh" });
  await render();
  // The phone's timer ticks while the popup is open; nothing else redraws on its own.
  timer = window.setInterval(() => {
    const now = Date.now();
    const view = viewFor(snap.state, snap.linked, now);
    const sub = document.getElementById("sub");
    if (view === "locked" && snap.state && sub) sub.innerHTML = lockedSub(snap.state, view, now).sub;
  }, 1000);
}

window.addEventListener("unload", () => window.clearInterval(timer));
void start();
