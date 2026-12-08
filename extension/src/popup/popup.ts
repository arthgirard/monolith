import type { Message, Snapshot } from "../background";
import { fetchAsDataUrl, iconFor } from "../favicon";
import { normaliseDomain } from "../sites";
import { isEnforcing, viewFor, type RemoteState, type Site, type View } from "../state";
import { h, nodes, svg } from "../ui/dom";
import { clock, duration, splitMono, t } from "../ui/i18n";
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
  sceneEl.replaceChildren(svg(sceneSvg({ sky: key, lit: night, viewBox: "-61.5 2 223 124" })));
  const ink = night ? "#F3EFE6" : "#1B1D23";
  lockup.replaceChildren(svg(markSvg(ink, ink, 12)), h("span", {}, "monolith"));
}

function row(site: Site, removable: boolean): HTMLElement {
  const label = h("div", {}, site.name, site.name === site.domain ? null : h("small", {}, site.domain));
  const icon = h("img", { class: "fav", "data-icon": site.domain, alt: "" });
  const remove = removable ? h("button", { class: "x", "data-remove": site.domain, "aria-label": t("removeSite", site.domain) }, "×") : null;
  return h("div", { class: "it" }, h("div", { class: "w" }, icon, label), remove);
}

function list(sites: Site[], removable: boolean): HTMLElement {
  return h("div", { class: "list" }, ...sites.map((s) => row(s, removable)));
}

/** A translated sentence with its number in mono. */
function withMono(text: string, part: string): (Node | string)[] {
  const { before, mono, after } = splitMono(text, part);
  return mono === null ? [before] : [before, h("span", { class: "mono" }, mono), after];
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

async function hostAccessLine(): Promise<HTMLElement | null> {
  if (isChrome) return null;
  const ok = await chrome.permissions.contains({ origins: ["<all_urls>"] });
  return ok ? null : h("div", { class: "access" }, h("span", {}, t("hostAccess")), h("button", { id: "allow" }, t("hostAccessButton")));
}

function renderLink(code = "") {
  drawScene(false);
  const boxes: Node[] = [];
  code.padEnd(8).split("").forEach((c, i) => {
    if (i === 4) boxes.push(h("i"));
    const cls = [c === " " ? "e" : "", i === code.length ? "at" : ""].filter(Boolean).join(" ");
    boxes.push(h("span", { class: cls }, c.trim()));
  });
  body.replaceChildren(
    ...nodes(
      h("div", { class: "title" }, t("linkTitle")),
      h("div", { class: "sub" }, t("linkBody")),
      h(
        "label",
        { class: "codebox" },
        ...boxes,
        h("input", { id: "code", autocomplete: "off", spellcheck: "false", maxlength: "12", value: code, "aria-label": t("linkTitle") }),
      ),
      h("div", { class: "quiet", style: "margin-top:0" }, t("linkExpiry")),
      h("button", { id: "link", class: "btn dark", style: "margin-top:22px", disabled: code.length !== 8 }, t("linkButton")),
      error ? h("div", { class: "error" }, errorText(error)) : null,
    ),
  );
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
    ? h(
        "form",
        { class: "addform", id: "addform" },
        h("input", { id: "site", placeholder: t("addSitePlaceholder"), autocomplete: "off", spellcheck: "false" }),
        h("button", {}, t("addSiteButton")),
      )
    : h("button", { class: "add", id: "add" }, `+ ${t("addSite")}`);
  body.replaceChildren(
    ...nodes(
      h("div", { class: "title" }, t("freeTitle")),
      h("div", { class: "sub" }, t("freeBody")),
      view === "phone-gone" ? h("div", { class: "sub", style: "margin-top:6px" }, t("phoneGone")) : null,
      h("div", { class: "lbl" }, t("fromPhone")),
      phone.length ? list(phone, false) : h("div", { class: "sub", style: "font-size:12px" }, t("noPhoneSites")),
      h("div", { class: "lbl" }, t("addedHere")),
      h("div", { class: "list" }, ...extras.map((s) => row(s, true)), form),
      error ? h("div", { class: "error" }, error === "limit" ? t("addSiteLimit") : errorText(error)) : null,
      h("div", { id: "access" }),
    ),
  );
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

function lockedSub(state: RemoteState, view: View, now: number): { sub: (Node | string)[]; hint: string } {
  let sub: (Node | string)[];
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
  body.replaceChildren(
    ...nodes(
      h("div", { class: "title" }, t("lockedTitle")),
      h("div", { class: "sub", id: "sub" }, ...sub),
      h("div", { class: "lbl" }, t("closedNow")),
      list(state.sites, false),
      h("div", { class: "quiet" }, hint),
      h("div", { id: "access" }),
    ),
  );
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
    const line = await hostAccessLine();
    access.replaceChildren(...(line ? [line] : []));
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
    if (view === "locked" && snap.state && sub) sub.replaceChildren(...lockedSub(snap.state, view, now).sub);
  }, 1000);
}

window.addEventListener("unload", () => window.clearInterval(timer));
void start();
