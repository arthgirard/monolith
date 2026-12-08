// Pages are built from elements, never from HTML strings: text always lands as text.

type Child = Node | string | null | undefined | false;

/** [children] without the left-out ones, for replaceChildren. */
export function nodes(...children: Child[]): (Node | string)[] {
  return children.filter((c): c is Node | string => c !== null && c !== undefined && c !== false);
}
type Props = Record<string, string | boolean | null | undefined>;

/** An element with [props] as attributes (false/null/undefined left out, true as empty) and [children]. */
export function h<K extends keyof HTMLElementTagNameMap>(tag: K, props: Props = {}, ...children: Child[]): HTMLElementTagNameMap[K] {
  const el = document.createElement(tag);
  for (const [name, value] of Object.entries(props)) {
    if (value === null || value === undefined || value === false) continue;
    el.setAttribute(name, value === true ? "" : value);
  }
  for (const child of children) if (child !== null && child !== undefined && child !== false) el.append(child);
  return el;
}

/** One of our own drawings (scene.ts), which never contain user text, parsed as SVG. */
export function svg(markup: string): Element {
  const withNs = /^<svg[^>]*xmlns=/.test(markup) ? markup : markup.replace(/^<svg/, '<svg xmlns="http://www.w3.org/2000/svg"');
  const doc = new DOMParser().parseFromString(withNs, "image/svg+xml");
  return document.importNode(doc.documentElement, true);
}
