/** "Chrome", "Edge", ...: the first half of a computer's name on the phone. */
export function detectBrowser(ua: string, isBrave: boolean): string {
  if (ua.includes("Firefox/")) return "Firefox";
  if (ua.includes("Edg/")) return "Edge";
  if (ua.includes("OPR/")) return "Opera";
  if (ua.includes("Vivaldi/")) return "Vivaldi";
  if (isBrave) return "Brave";
  return "Chrome";
}

/** From runtime.getPlatformInfo().os. */
export function detectOs(os: string): string {
  switch (os) {
    case "win":
      return "Windows";
    case "mac":
      return "macOS";
    case "cros":
      return "ChromeOS";
    default:
      return "Linux";
  }
}

/** The system's name for the phone, or "" when the user keeps Firefox's technical data to themselves. */
export function linkOs(os: string, mayShareTechnical: boolean): string {
  return mayShareTechnical ? detectOs(os) : "";
}
