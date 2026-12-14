#!/usr/bin/env bash
# Monolith for your browser, installed for good: browser policy installs the extension so it
# can't be turned off or removed without admin rights, and turns incognito / private windows
# into closed ground too (Chrome-family incognito off; Firefox runs the extension in private
# windows).
#
#   sudo bash linux.sh              install for every supported browser found
#   sudo bash linux.sh --uninstall  remove exactly what this script added
#
# Options for testing: --root DIR writes under DIR instead of /; --browsers a,b,c skips detection.
set -euo pipefail

CHROME_ID="hakholjedemainjbegadmkgjkobfhncj"
GECKO_ID="monolith-browser@monolith"
FIREFOX_XPI_URL="https://addons.mozilla.org/firefox/downloads/latest/monolith-browser/latest.xpi"
CWS_UPDATE="https://clients2.google.com/service/update2/crx"

root=""
browsers=""
uninstall=0
while [ $# -gt 0 ]; do
  case "$1" in
    --root) root="${2%/}"; shift 2 ;;
    --browsers) browsers="$2"; shift 2 ;;
    --uninstall) uninstall=1; shift ;;
    -h|--help) sed -n '2,12p' "$0"; exit 0 ;;
    *) echo "Unknown option: $1" >&2; exit 2 ;;
  esac
done

if [ -z "$root" ] && [ "$(id -u)" -ne 0 ]; then
  echo "Run it with sudo: browser policies live in system folders." >&2
  exit 1
fi

if command -v python3 >/dev/null 2>&1; then
  PY=python3
else
  echo "This script needs python3 to edit Firefox's policies.json." >&2
  exit 1
fi

has() { command -v "$1" >/dev/null 2>&1; }
detect() {
  local found=()
  { has google-chrome || has google-chrome-stable; } && found+=(chrome)
  { has chromium || has chromium-browser; } && found+=(chromium)
  { has brave-browser || has brave; } && found+=(brave)
  { has microsoft-edge || has microsoft-edge-stable; } && found+=(edge)
  has firefox && found+=(firefox)
  local IFS=,
  echo "${found[*]}"
}
[ -n "$browsers" ] || browsers="$(detect)"

chromium_dir() {
  case "$1" in
    chrome) echo "$root/etc/opt/chrome/policies/managed" ;;
    chromium) echo "$root/etc/chromium/policies/managed" ;;
    brave) echo "$root/etc/brave/policies/managed" ;;
    edge) echo "$root/etc/opt/edge/policies/managed" ;;
  esac
}

chromium_policy() {
  # Edge calls incognito InPrivate.
  local private_key="IncognitoModeAvailability"
  [ "$1" = edge ] && private_key="InPrivateModeAvailability"
  printf '{\n  "ExtensionInstallForcelist": ["%s;%s"],\n  "%s": 1\n}\n' "$CHROME_ID" "$CWS_UPDATE" "$private_key"
}

firefox_files() {
  echo "$root/etc/firefox/policies/policies.json"
  # Fedora and some distributions read the copy next to the browser.
  for d in "$root/usr/lib64/firefox/distribution" "$root/usr/lib/firefox/distribution"; do
    [ -d "$d" ] && echo "$d/policies.json"
  done
  return 0
}

# Merges or removes our entry in one Firefox policies.json. The original is kept beside it the
# first time, so an uninstall restores it byte for byte.
firefox_edit() {
  local file="$1" mode="$2"
  "$PY" - "$file" "$mode" "$GECKO_ID" "$FIREFOX_XPI_URL" <<'PY'
import json, os, sys
path, mode, gecko, xpi = sys.argv[1:5]
backup = path + ".monolith-backup"
created = path + ".monolith-created"
if mode == "install":
    if os.path.exists(path):
        if not os.path.exists(backup) and not os.path.exists(created):
            with open(path, "rb") as src, open(backup, "wb") as dst:
                dst.write(src.read())
        with open(path) as f:
            data = json.load(f)
    else:
        os.makedirs(os.path.dirname(path), exist_ok=True)
        open(created, "w").close()
        data = {}
    policies = data.setdefault("policies", {})
    policies.setdefault("ExtensionSettings", {})[gecko] = {
        "installation_mode": "force_installed",
        "install_url": xpi,
        "private_browsing": True,
    }
    with open(path, "w") as f:
        json.dump(data, f, indent=2)
        f.write("\n")
else:
    if os.path.exists(backup):
        os.replace(backup, path)
    elif os.path.exists(created):
        os.remove(created)
        if os.path.exists(path):
            os.remove(path)
    elif os.path.exists(path):
        with open(path) as f:
            data = json.load(f)
        data.get("policies", {}).get("ExtensionSettings", {}).pop(gecko, None)
        with open(path, "w") as f:
            json.dump(data, f, indent=2)
            f.write("\n")
PY
}

IFS=, read -r -a list <<< "$browsers"
if [ ${#list[@]} -eq 0 ] || [ -z "${list[0]}" ]; then
  echo "No supported browser found (Chrome, Chromium, Brave, Edge, Firefox)." >&2
  exit 1
fi

for browser in "${list[@]}"; do
  case "$browser" in
    chrome|chromium|brave|edge)
      dir="$(chromium_dir "$browser")"
      if [ "$uninstall" -eq 1 ]; then
        rm -f "$dir/monolith.json"
        echo "Removed from $browser."
      else
        mkdir -p "$dir"
        chromium_policy "$browser" > "$dir/monolith.json"
        chmod 644 "$dir/monolith.json"
        echo "Installed for $browser. Incognito is off."
      fi
      ;;
    firefox)
      while read -r file; do
        if [ "$uninstall" -eq 1 ]; then firefox_edit "$file" uninstall; else firefox_edit "$file" install; fi
      done < <(firefox_files)
      if [ "$uninstall" -eq 1 ]; then echo "Removed from Firefox."; else echo "Installed for Firefox, private windows included."; fi
      ;;
    *) echo "Skipping unknown browser: $browser" >&2 ;;
  esac
done

[ "$uninstall" -eq 1 ] || echo "Restart your browsers to finish."
