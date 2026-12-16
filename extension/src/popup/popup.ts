import type { Message, Snapshot } from "../background";
import { fetchAsDataUrl, iconFor } from "../favicon";
import { normaliseDomain } from "../sites";
import { groupSites, onAdd, onRemove, type Change } from "../sitelist";
import { canEdit, isEnforcing, viewFor, type RemoteState, type Site, type View } from "../state";
import { h, nodes, svg } from "../ui/dom";
import { clock, duration, t } from "../ui/i18n";
import { letterTile, markSvg, phoneIcon, sceneSvg } from "../ui/scene";

const isChrome = typeof (globalThis as { browser?: unknown }).browser === "undefined";

const pop = document.getElementById("pop")!;
const sceneEl = document.getElementById("scene")!;
const lockup = document.getElementById("lockup")!;
const panel = document.getElementById("panel")!;
const body = document.getElementById("body")!;

let snap: Snapshot = { linked: false, state: null, now: Date.now() };
let error: string | null = null;
let adding = false;
let confirmingUnlink = false;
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
  lockup.replaceChildren(svg(markSvg(ink(), ink(), 12)), h("span", {}, "monolith"));
}

const ink = () => (drawnScene === "night" ? "#F3EFE6" : "#1B1D23");

/** The panel's words: a title and a line, or a label over a big number and a line. */
function titlePanel(title: string, line: string) {
  panel.replaceChildren(h("div", { class: "ptitle" }, title), h("div", { class: "pline" }, line));
}

function numberPanel(label: string, num: string, line: string) {
  panel.replaceChildren(h("div", { class: "plabel" }, label), h("div", { class: "pnum", id: "num" }, num), h("div", { class: "pline" }, line));
}

function group(label: string, count: number): HTMLElement {
  return h("div", { class: "group" }, h("span", {}, label), h("span", { class: "mono" }, String(count)));
}

function row(site: Site, opts: { removable?: boolean; source?: boolean } = {}): HTMLElement {
  const label = h("div", { class: "w" }, h("div", {}, site.name), site.name === site.domain ? null : h("small", {}, site.domain));
  const icon = h("img", { class: "fav", "data-icon": site.domain, alt: "" });
  const source = opts.source && site.from === "phone" ? h("span", { class: "src" }, svg(phoneIcon(ink()))) : null;
  const remove = opts.removable ? h("button", { class: "x", "data-remove": site.domain, "aria-label": t("removeSite", site.domain) }, "×") : null;
  return h("div", { class: "it" }, icon, label, source, remove);
}

function emptyPhoneRow(): HTMLElement {
  return h("div", { class: "it empty" }, h("span", { class: "src" }, svg(phoneIcon(ink()))), h("div", { class: "w" }, t("noPhoneSites")));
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
  titlePanel(t("linkTitle"), t("linkBody"));
  const boxes: Node[] = [];
  code.padEnd(8).split("").forEach((c, i) => {
    if (i === 4) boxes.push(h("i"));
    const cls = [c === " " ? "e" : "", i === code.length ? "at" : ""].filter(Boolean).join(" ");
    boxes.push(h("span", { class: cls }, c.trim()));
  });
  body.replaceChildren(
    ...nodes(
      h(
        "label",
        { class: "codebox" },
        ...boxes,
        h("input", { id: "code", autocomplete: "off", spellcheck: "false", maxlength: "12", value: code, "aria-label": t("linkTitle") }),
      ),
      h("div", { class: "quiet" }, t("linkExpiry")),
      h("button", { id: "link", class: "btn dark", disabled: code.length !== 8 }, t("linkButton")),
      error ? h("div", { class: "err link-err" }, errorText(error)) : null,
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

async function save(change: Change) {
  if (change.type === "none") return void render();
  if (change.type === "limit") {
    error = "limit";
    return void render();
  }
  const res = await send<{ ok: boolean; error?: string } & Snapshot>(change);
  if (res.ok) {
    snap = res;
    error = null;
  } else {
    error = res.error === "locked_in" ? null : (res.error ?? "network");
  }
  void render();
}

async function doUnlink() {
  const res = await send<{ ok: boolean; error?: string } & Snapshot>({ type: "unlink" });
  confirmingUnlink = false;
  if (res.ok) {
    snap = res;
    error = null;
  } else if (res.error !== "locked_in") {
    error = res.error ?? "network";
  }
  void render();
}

/** How this computer follows the phone, with the quiet way out when unlinking is allowed. */
function footer(view: View): HTMLElement {
  if (confirmingUnlink && canEdit(view)) {
    return h(
      "div",
      { class: "foot confirm" },
      h("span", {}, t("unlinkConfirm")),
      h("button", { id: "unlink-yes" }, t("unlinkButton")),
      h("button", { id: "unlink-no" }, t("cancel")),
    );
  }
  const gone = view === "phone-gone";
  return h(
    "div",
    { class: gone ? "foot warn" : "foot" },
    h("span", {}, svg(phoneIcon(ink())), gone ? t("phoneGone") : t("following")),
    canEdit(view) ? h("button", { id: "unlink" }, t("unlink")) : null,
  );
}

function renderFree(state: RemoteState | null, view: View) {
  drawScene(false);
  titlePanel(t("freeTitle"), t("freeBody"));
  const { phone, added } = groupSites(state?.sites ?? []);
  const editable = canEdit(view);
  const form = !editable
    ? null
    : adding
    ? h(
        "form",
        { class: "addform", id: "addform" },
        h("input", { id: "site", placeholder: t("addSitePlaceholder"), autocomplete: "off", spellcheck: "false" }),
        h("button", {}, t("addSiteButton")),
      )
    : h("button", { class: "add", id: "add" }, `+ ${t("addSite")}`);
  const err = error ? h("div", { class: "err-row" }, h("div", { class: "err" }, error === "limit" ? t("addSiteLimit") : errorText(error))) : null;
  body.replaceChildren(
    ...nodes(
      h("div", { id: "access" }),
      group(t("groupPhone"), phone.length),
      h("div", { class: "list" }, ...(phone.length ? phone.map((s) => row(s, { removable: editable })) : [emptyPhoneRow()])),
      group(t("groupAdded"), added.length),
      h("div", { class: "list" }, ...added.map((s) => row(s, { removable: editable })), form, err),
      footer(view),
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
      adding = false;
      void save(onAdd(state, domain));
    };
  }
  for (const btn of body.querySelectorAll<HTMLButtonElement>("button[data-remove]")) {
    btn.onclick = () => state && void save(onRemove(state, btn.dataset.remove!));
  }
  const unlink = document.getElementById("unlink");
  if (unlink) unlink.onclick = () => ((confirmingUnlink = true), void render());
  const yes = document.getElementById("unlink-yes");
  if (yes) yes.onclick = () => void doUnlink();
  const no = document.getElementById("unlink-no");
  if (no) no.onclick = () => ((confirmingUnlink = false), void render());
}

function renderLocked(state: RemoteState, view: View, now: number) {
  drawScene(true);
  const quiet = view === "locked-quiet-phone";
  if (quiet) numberPanel(t("quietLabel"), duration(now - (state.phoneSyncedAt ?? now)), t("quietLine"));
  else numberPanel(t("lockedLabel"), clock(now - (state.sessionStartedAt ?? now)), t("unlockHint"));
  body.replaceChildren(
    ...nodes(
      quiet ? h("div", { class: "hint" }, t("quietPhoneHint")) : null,
      h("div", { id: "access" }),
      group(t("closedNow"), state.sites.length),
      h("div", { class: "list" }, ...state.sites.map((s) => row(s, { source: true }))),
      footer(view),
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
    const num = document.getElementById("num");
    if (view === "locked" && snap.state && num) num.textContent = clock(now - (snap.state.sessionStartedAt ?? now));
  }, 1000);
}

window.addEventListener("unload", () => window.clearInterval(timer));
void start();
