#!/usr/bin/env bash
# Monolith for your browser, installed for good: browser policy installs the extension so it
# can't be turned off or removed without admin rights, and turns incognito / private windows
# into closed ground too (Chrome-family incognito off; Firefox-family browsers run the extension
# in private windows). Native packages, Snaps and Flatpaks are covered.
#
#   sudo bash linux.sh              install for every supported browser found
#   sudo bash linux.sh --uninstall  remove everything this script can add
#
# Options: --browsers a,b,c skips detection (chrome, chromium, brave, edge, firefox, zen,
# librewolf, floorp, waterfox, or flatpak:<app id>), e.g. for an AppImage it can't find.
# For testing: --root DIR writes under DIR instead of /.
set -euo pipefail
umask 022

CHROME_ID="hakholjedemainjbegadmkgjkobfhncj"
GECKO_ID="monolith-browser@monolith"
FIREFOX_XPI_URL="https://addons.mozilla.org/firefox/downloads/latest/monolith-browser/latest.xpi"
CWS_UPDATE="https://clients2.google.com/service/update2/crx"

# Firefox-family browsers read /etc/<lower-case app name>/policies/policies.json.
GECKO_NAMES="firefox zen librewolf floorp waterfox"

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
has_any() {
  local b
  for b in "$@"; do
    has "$b" && return 0
    [ -x "/opt/$b/$b" ] && return 0
  done
  return 1
}

# Flatpak lists the installs of whoever runs it: under sudo, ask as the person who ran sudo so
# their own --user installs show up too. stdin stays closed: with `curl ... | sudo bash` it is
# the script itself.
fp() {
  if [ "$(id -u)" -eq 0 ] && [ -n "${SUDO_USER:-}" ] && [ "$SUDO_USER" != root ]; then
    sudo -H -u "$SUDO_USER" flatpak "$@" </dev/null
  else
    flatpak "$@" </dev/null
  fi
}

detect() {
  local found=() app
  has_any google-chrome google-chrome-stable google-chrome-beta google-chrome-unstable && found+=(chrome)
  has_any chromium chromium-browser && found+=(chromium)
  has_any brave-browser brave brave-browser-beta brave-browser-nightly && found+=(brave)
  has_any microsoft-edge microsoft-edge-stable microsoft-edge-beta microsoft-edge-dev && found+=(edge)
  has_any firefox firefox-esr firefox-developer-edition firefox-nightly && found+=(firefox)
  has_any zen zen-browser && found+=(zen)
  has_any librewolf && found+=(librewolf)
  has_any floorp && found+=(floorp)
  has_any waterfox && found+=(waterfox)
  if has flatpak; then
    while read -r app; do
      case "$app" in
        # These Flatpaks read the host's /etc policy folders, the same as the native packages.
        com.google.Chrome) found+=(chrome) ;;
        com.microsoft.Edge) found+=(edge) ;;
        com.brave.Browser) found+=(brave) ;;
        org.mozilla.firefox|app.zen_browser.zen|one.ablaze.floorp|io.gitlab.librewolf-community|net.waterfox.waterfox|org.chromium.Chromium|io.github.ungoogled_software.ungoogled_chromium)
          found+=("flatpak:$app") ;;
      esac
    done < <(fp list --app --columns=application 2>/dev/null || true)
  fi
  [ ${#found[@]} -gt 0 ] || return 0
  printf '%s\n' "${found[@]}" | awk '!seen[$0]++' | paste -sd, -
}
[ "$uninstall" -eq 1 ] || [ -n "$browsers" ] || browsers="$(detect)"

name_of() {
  case "$1" in
    chrome) echo "Chrome" ;;
    chromium) echo "Chromium" ;;
    brave) echo "Brave" ;;
    edge) echo "Edge" ;;
    firefox) echo "Firefox" ;;
    zen) echo "Zen" ;;
    librewolf) echo "LibreWolf" ;;
    floorp) echo "Floorp" ;;
    waterfox) echo "Waterfox" ;;
    flatpak:org.mozilla.firefox) echo "Firefox (Flatpak)" ;;
    flatpak:app.zen_browser.zen) echo "Zen (Flatpak)" ;;
    flatpak:one.ablaze.floorp) echo "Floorp (Flatpak)" ;;
    flatpak:io.gitlab.librewolf-community) echo "LibreWolf (Flatpak)" ;;
    flatpak:net.waterfox.waterfox) echo "Waterfox (Flatpak)" ;;
    flatpak:org.chromium.Chromium) echo "Chromium (Flatpak)" ;;
    flatpak:io.github.ungoogled_software.ungoogled_chromium) echo "Ungoogled Chromium (Flatpak)" ;;
    *) echo "$1" ;;
  esac
}

# Every folder a Chromium-family browser might read managed policies from.
chromium_dirs() {
  case "$1" in
    chrome) echo "$root/etc/opt/chrome/policies/managed" ;;
    chromium)
      echo "$root/etc/chromium/policies/managed"
      # Ubuntu's Chromium Snap reads this one, and its own data folder instead once that exists.
      echo "$root/etc/chromium-browser/policies/managed"
      [ -d "$root/var/snap/chromium/current/policies" ] && echo "$root/var/snap/chromium/current/policies/managed"
      ;;
    brave) echo "$root/etc/brave/policies/managed" ;;
    edge) echo "$root/etc/opt/edge/policies/managed" ;;
  esac
  return 0
}

chromium_policy() {
  # Edge calls incognito InPrivate.
  local private_key="IncognitoModeAvailability"
  [ "$1" = edge ] && private_key="InPrivateModeAvailability"
  printf '{\n  "ExtensionInstallForcelist": ["%s;%s"],\n  "%s": 1\n}\n' "$CHROME_ID" "$CWS_UPDATE" "$private_key"
}

write_chromium_policy() {
  local file="$1" kind="$2"
  mkdir -p "$(dirname "$file")"
  chromium_policy "$kind" > "$file"
  chmod 644 "$file"
}

# A Firefox-family browser with /etc/<name>/policies/policies.json ignores the policies.json it
# ships in its own distribution folder (Zen's turns off self-updates, LibreWolf's holds its
# defaults): a new file starts from that one so nothing it had is lost.
gecko_seed() {
  local name="$1" d
  for d in "$root/usr/lib64/$name" "$root/usr/lib/$name" "$root/opt/$name" "$root/usr/share/$name"; do
    if [ -f "$d/distribution/policies.json" ]; then echo "$d/distribution/policies.json"; return 0; fi
  done
  return 0
}

# Merges or removes our entry in one Firefox-family policies.json. The original is kept beside
# it the first time, so an uninstall restores it byte for byte; a file the script created is
# deleted. Uninstall leaves files that hold nothing of ours alone.
gecko_edit() {
  local file="$1" mode="$2" seed="${3:-}"
  "$PY" - "$file" "$mode" "$GECKO_ID" "$FIREFOX_XPI_URL" "$seed" <<'PY'
import json, os, sys
path, mode, gecko, xpi, seed = sys.argv[1:6]
backup = path + ".monolith-backup"
created = path + ".monolith-created"

def write(data):
    with open(path, "w") as f:
        json.dump(data, f, indent=2)
        f.write("\n")
    os.chmod(path, 0o644)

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
        if seed:
            try:
                with open(seed) as f:
                    data = json.load(f)
            except (OSError, ValueError):
                data = {}
    policies = data.setdefault("policies", {})
    policies.setdefault("ExtensionSettings", {})[gecko] = {
        "installation_mode": "force_installed",
        "install_url": xpi,
        "private_browsing": True,
    }
    write(data)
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
        settings = data.get("policies", {}).get("ExtensionSettings", {})
        if gecko in settings:
            settings.pop(gecko)
            write(data)
PY
}

# Where a Flatpak browser reads policies from, as "<kind> <file> <seed>". Flatpak loads
# "unmanaged extensions" from /var/lib/flatpak/extension, which only root can write:
# Firefox-family apps mount <app>.systemconfig at /app/etc/<name>, the Chromium Flatpak merges
# any <app>.Extension.<id> into its policy folders. Nothing is printed for an app with neither.
flatpak_target() {
  local app="$1" ref arch branch meta version loc seed
  ref="$(fp info --show-ref "$app" 2>/dev/null)" || return 0
  arch="$(cut -d/ -f3 <<<"$ref")"
  branch="$(cut -d/ -f4 <<<"$ref")"
  meta="$(fp info --show-metadata "$app" 2>/dev/null)" || return 0
  ext_version() {
    awk -v s="[Extension $1]" '$0 == s { on = 1; next } /^\[/ { on = 0 } on && /^version=/ { sub(/^version=/, ""); print; exit }' <<<"$meta"
  }
  if grep -qxF "[Extension $app.systemconfig]" <<<"$meta"; then
    version="$(ext_version "$app.systemconfig")"
    loc="$(fp info --show-location "$app" 2>/dev/null || true)"
    seed=""
    [ -n "$loc" ] && seed="$(find "$loc/files" -maxdepth 4 -path '*/distribution/policies.json' -print -quit 2>/dev/null || true)"
    echo "gecko $root/var/lib/flatpak/extension/$app.systemconfig/$arch/${version:-$branch}/policies/policies.json $seed"
  elif [ "$app" = org.chromium.Chromium ] && grep -qxF "[Extension $app.Extension]" <<<"$meta"; then
    version="$(ext_version "$app.Extension")"
    echo "chromium $root/var/lib/flatpak/extension/$app.Extension.monolith/$arch/${version:-1}/policies/managed/monolith.json"
  fi
  return 0
}

if [ "$uninstall" -eq 1 ]; then
  # Everything the script could have written, whatever is installed now.
  for kind in chrome chromium brave edge; do
    while read -r dir; do rm -f "$dir/monolith.json"; done < <(chromium_dirs "$kind")
  done
  rm -f "$root/var/snap/chromium/current/policies/managed/monolith.json"
  for name in $GECKO_NAMES; do gecko_edit "$root/etc/$name/policies/policies.json" uninstall; done
  # Earlier versions also wrote Firefox's distribution folders.
  for d in "$root/usr/lib64/firefox/distribution" "$root/usr/lib/firefox/distribution"; do
    [ -e "$d/policies.json" ] && gecko_edit "$d/policies.json" uninstall
  done
  for file in "$root"/var/lib/flatpak/extension/*.systemconfig/*/*/policies/policies.json; do
    [ -e "$file" ] && gecko_edit "$file" uninstall
  done
  rm -rf "$root"/var/lib/flatpak/extension/*.Extension.monolith
  echo "Removed Monolith's browser policies. Restart your browsers to finish."
  exit 0
fi

IFS=, read -r -a list <<< "$browsers"
if [ ${#list[@]} -eq 0 ] || [ -z "${list[0]}" ]; then
  echo "No supported browser found (Chrome, Chromium, Brave, Edge, Firefox, Zen, LibreWolf, Floorp, Waterfox)." >&2
  exit 1
fi

for browser in "${list[@]}"; do
  name="$(name_of "$browser")"
  case "$browser" in
    chrome|chromium|brave|edge)
      while read -r dir; do write_chromium_policy "$dir/monolith.json" "$browser"; done < <(chromium_dirs "$browser")
      echo "Installed for $name. Incognito is off."
      ;;
    firefox|zen|librewolf|floorp|waterfox)
      gecko_edit "$root/etc/$browser/policies/policies.json" install "$(gecko_seed "$browser")"
      echo "Installed for $name, private windows included."
      ;;
    flatpak:*)
      read -r kind file seed < <(flatpak_target "${browser#flatpak:}"; echo) || true
      case "${kind:-}" in
        gecko)
          gecko_edit "$file" install "$seed"
          echo "Installed for $name, private windows included."
          ;;
        chromium)
          write_chromium_policy "$file" chromium
          echo "Installed for $name. Incognito is off."
          ;;
        *)
          echo "Can't lock Monolith into $name: this Flatpak has no policy folder only an admin can change, or can't reach the store. Use the browser's native package instead." >&2
          ;;
      esac
      ;;
    *) echo "Skipping unknown browser: $browser" >&2 ;;
  esac
done

echo "Restart your browsers to finish (quit them fully, Flatpaks included)."
