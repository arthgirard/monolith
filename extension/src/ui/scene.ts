// The stone on its horizon, as the app draws it (StoneGeometry.kt): a 100 x 150 view, slab x 32..68,
// y 18..112, horizon at y 112, glyph placed with translate(29 15) scale(.7).

const SPIRAL = "M10 170 V10 H50 V170 H20 V20 H40 V160 H30 V37";
const CORE = "M27 27 H33 V33 H27 Z";
const GLYPH = "translate(29 15) scale(.7)";

/** The light's bloom, as StoneGeometry.bloom: twelve faint strokes, widest first, that fade out smoothly. */
const BLOOM = (() => {
  const inner = 4.44 / 2, reach = 5 / 0.7, step = (reach - inner) / 12;
  let reached = 0, strokes = "";
  for (let i = 0; i < 12; i++) {
    const outer = reach - i * step;
    const strength = 0.2 * (1 - (outer - step / 2 - inner) / (reach - inner)) ** 2;
    const alpha = 1 - (1 - strength) / (1 - reached);
    strokes += `<path d="${SPIRAL}" fill="none" stroke="#D8D7EE" stroke-opacity="${alpha.toFixed(4)}" stroke-width="${(outer * 2).toFixed(2)}"/>`;
    reached = strength;
  }
  return strokes;
})();

let next = 0;

function glyph(stroke: string): string {
  return `<g transform="${GLYPH}"><path d="${SPIRAL}" fill="none" stroke="${stroke}" stroke-width="6"/><path d="${CORE}" fill="${stroke}"/></g>`;
}

export interface SceneOptions {
  sky: "day" | "night";
  lit: boolean;
  viewBox: string;
  /** "xMidYMid slice" by default: the scene fills its box. */
  aspect?: string;
}

export function sceneSvg(o: SceneOptions): string {
  const id = `s${next++}`;
  let defs = `<clipPath id="c${id}"><rect x="32" y="18" width="36" height="94"/></clipPath>`;
  let ground: string;
  if (o.sky === "night") {
    defs += `<linearGradient id="k${id}" gradientUnits="userSpaceOnUse" x1="0" y1="0" x2="0" y2="112"><stop offset="0" stop-color="#0A0E1A"/><stop offset=".55" stop-color="#121A2E"/><stop offset=".85" stop-color="#24304A"/><stop offset="1" stop-color="#3E4A66"/></linearGradient>`;
    ground = `<rect x="-2000" y="-1000" width="4100" height="1112" fill="url(#k${id})"/><rect x="-2000" y="112" width="4100" height="1000" fill="#0F1422"/>`;
  } else {
    defs += `<linearGradient id="k${id}" gradientUnits="userSpaceOnUse" x1="0" y1="0" x2="0" y2="112"><stop offset="0" stop-color="#F7F7FA"/><stop offset=".6" stop-color="#EEEFF4"/><stop offset=".9" stop-color="#E1E2EA"/><stop offset="1" stop-color="#D2D4E0"/></linearGradient>`;
    ground = `<rect x="-2000" y="-1000" width="4100" height="1112" fill="url(#k${id})"/><rect x="-2000" y="112" width="4100" height="1000" fill="#E9EAEE"/><line x1="-2000" y1="112" x2="2100" y2="112" stroke="rgba(27,29,35,.16)" stroke-width=".35"/>`;
  }
  let slab: string;
  if (o.lit) {
    defs += `<radialGradient id="h${id}"><stop offset="0" stop-color="#D8D7EE" stop-opacity=".5"/><stop offset=".55" stop-color="#D8D7EE" stop-opacity=".16"/><stop offset="1" stop-color="#D8D7EE" stop-opacity="0"/></radialGradient><radialGradient id="q${id}"><stop offset="0" stop-color="#fff" stop-opacity=".45"/><stop offset="1" stop-color="#fff" stop-opacity="0"/></radialGradient>`;
    ground += `<ellipse cx="50" cy="112" rx="70" ry="5" fill="url(#h${id})"/>`;
    slab = `<g clip-path="url(#c${id})"><rect x="32" y="18" width="36" height="94" fill="#111626"/>${glyph("#05070D")}<g transform="${GLYPH}">${BLOOM}<path d="${SPIRAL}" fill="none" stroke="#D8D7EE" stroke-width="4.44"/></g><circle cx="50" cy="35" r="7" fill="url(#q${id})"/><rect x="48.446" y="34.446" width="3.108" height="3.108" fill="#fff"/></g>`;
  } else {
    defs += `<mask id="m${id}">${glyph("#fff")}</mask>`;
    slab = `<g clip-path="url(#c${id})"><rect x="32" y="18" width="36" height="94" fill="#26282F"/><g transform="translate(.756 .756)">${glyph("#686B75")}</g>${glyph("#0E0F13")}<g mask="url(#m${id})"><g transform="translate(1.092 1.092)">${glyph("#1C1E24")}</g></g></g>`;
  }
  return `<svg xmlns="http://www.w3.org/2000/svg" viewBox="${o.viewBox}" preserveAspectRatio="${o.aspect ?? "xMidYMid slice"}" aria-hidden="true"><defs>${defs}</defs>${ground}${slab}</svg>`;
}

/** The Monolith mark, Cut: a slab with two grooves from its foot, in one colour. */
export function markSvg(color: string, height: number): string {
  return `<svg width="${(height * 34) / 46}" height="${height}" viewBox="0 0 34 46" aria-hidden="true"><path fill="${color}" d="M0 0H34V46H26V16H21V46H13V16H8V46H0Z"/></svg>`;
}

/** A site with no icon of its own: its first letter on a brand-grey tile. */
export function letterTile(domain: string): string {
  const letter = (domain.replace(/^www\./, "")[0] ?? "?").toUpperCase();
  const svg = `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 32 32"><rect width="32" height="32" rx="7" fill="#E2E4E9"/><text x="16" y="21.5" text-anchor="middle" font-family="Geist, sans-serif" font-size="16" font-weight="500" fill="#707176">${letter}</text></svg>`;
  return `data:image/svg+xml,${encodeURIComponent(svg)}`;
}

/** A small outlined phone: marks what came from the phone. */
export function phoneIcon(color: string, size = 12): string {
  return `<svg width="${size}" height="${size}" viewBox="0 0 12 12" aria-hidden="true"><rect x="3" y="1" width="6" height="10" rx="1.5" fill="none" stroke="${color}" stroke-width="1.1"/><path d="M5 9.2h2" stroke="${color}" stroke-width="1.1"/></svg>`;
}
