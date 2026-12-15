import type { Message, Snapshot } from "../background";
import { closeTab, type TabApi } from "../close";
import { isEnforcing, type RemoteState } from "../state";
import { h, svg } from "../ui/dom";
import { duration, t } from "../ui/i18n";
import { markSvg, sceneSvg } from "../ui/scene";

const site = new URLSearchParams(location.search).get("site") ?? "";
const inFrame = window.top !== window;
const el = (id: string) => document.getElementById(id)!;

let state: RemoteState | null = null;

const chromeTabs: TabApi = {
  query: (info) => chrome.tabs.query(info),
  activate: (id) => chrome.tabs.update(id, { active: true }),
  create: (windowId) => chrome.tabs.create({ windowId }),
  discard: (id) => chrome.tabs.discard(id),
  remove: (id) => chrome.tabs.remove(id),
};

function send<T>(message: Message): Promise<T> {
  return chrome.runtime.sendMessage(message);
}

/** Wide tabs: stone on the left third, text beside it. Narrow ones: the phone's wall, centred. */
function layout() {
  const w = window.innerWidth;
  const h = window.innerHeight;
  const narrow = w / h < 1.25;
  document.body.classList.toggle("narrow", narrow);
  // viewBox x0 -20 (wide) or -110 (narrow), y0 -4, 320 x 182, sliced to fill.
  const x0 = narrow ? -110 : -20;
  el("scene").replaceChildren(svg(sceneSvg({ sky: "night", lit: true, viewBox: `${x0} -4 320 182` })));
  const scale = Math.max(w / 320, h / 182);
  const toX = (x: number) => w / 2 + (x - (x0 + 160)) * scale;
  const toY = (y: number) => h / 2 + (y - 87) * scale;
  const horizon = toY(112);
  const main = el("text");
  const unlock = el("unlock");
  if (narrow) {
    Object.assign(main.style, { left: "24px", right: "24px", top: `${horizon + 32}px`, bottom: "" });
    Object.assign(unlock.style, { left: "0", right: "0", bottom: "18px", top: "" });
  } else {
    const left = Math.max(toX(80) + 40, toX(68) + 48);
    Object.assign(main.style, { left: `${left}px`, right: "40px", bottom: `${h - horizon + 32}px`, top: "" });
    Object.assign(unlock.style, { left: `${left}px`, right: "", bottom: "22px", top: "" });
  }
  main.style.visibility = "visible";
}

function nameOf(domain: string): string {
  return state?.sites.find((s) => s.domain === domain)?.name ?? domain;
}

function tick() {
  const started = state?.sessionStartedAt;
  el("locked").textContent = started ? duration(Date.now() - started) : "";
}

/** Unlocked on the phone: go back to where you were headed. */
function leaveIfOpen() {
  if (state && !isEnforcing(state, Date.now()) && site) location.replace(`https://${site}`);
}

async function start() {
  document.documentElement.lang = chrome.i18n.getUILanguage();
  el("lockup").replaceChildren(svg(markSvg("#F3EFE6", "#F3EFE6", 12)), h("span", {}, "monolith"));
  el("sub").textContent = t("blockCanWait");
  el("lockedLabel").textContent = t("blockLockedIn");
  el("heldLabel").textContent = t("blockHeldOff");
  el("unlock").textContent = t("unlockHint");
  const close = el("close");
  close.textContent = t("blockClose");
  if (inFrame) close.remove();
  else close.onclick = async () => {
    const tab = await chrome.tabs.getCurrent();
    if (tab) await closeTab(tab, chromeTabs);
  };

  const stored = await chrome.storage.local.get("state");
  state = (stored.state as RemoteState | undefined) ?? null;
  el("name").textContent = nameOf(site);
  document.title = nameOf(site);
  tick();
  layout();
  window.addEventListener("resize", layout);

  if (!inFrame) {
    const { count } = await send<{ count: number }>({ type: "hit", domain: site });
    el("held").textContent = String(count);
  } else {
    el("held").parentElement!.remove();
  }
  const snap = await send<Snapshot>({ type: "refresh" });
  state = snap.state;
  el("name").textContent = nameOf(site);
  tick();
  leaveIfOpen();

  chrome.storage.onChanged.addListener((changes) => {
    if (!changes.state) return;
    state = (changes.state.newValue as RemoteState | undefined) ?? null;
    if (!state) location.replace(`https://${site}`);
    else leaveIfOpen();
  });
  setInterval(() => {
    tick();
    leaveIfOpen();
  }, 30_000);
}

void start();
