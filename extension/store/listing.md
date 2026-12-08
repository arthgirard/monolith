# Store listings

Same text for the Chrome Web Store and Firefox Add-ons. Chrome is unlisted and Firefox is listed; people mostly reach them through the link the phone shares (`<worker>/get`).

## Name

Monolith

## Summary (132 characters max)

Closes your blocked sites on this computer while your phone is locked in with Monolith.

## Description

Monolith for your browser follows your phone. When you lock in on your phone, the sites of the apps you block there close on this computer too, along with any site you add here. When you unlock with your tag, they open again.

Nothing on the computer can unlock. Link it once with a code from your phone (Settings, then Computers). The computer gets its own key: it can see whether you're locked in and your list of sites, nothing else.

Needs the Monolith app on Android.

## Single purpose (Chrome)

Closes the sites on your list on this computer while your phone is locked in with Monolith.

## Permission justifications

### declarativeNetRequestWithHostAccess

Used to close the sites on the user's list while their phone is locked in with Monolith: requests to those sites are redirected to the extension's own page. When the phone unlocks, the rules are removed and nothing is redirected. The extension does not read, change or record page content or browsing history.

### Host permission (all sites)

The user chooses which sites to close: the apps they block on their phone mapped to sites, plus any site they add themselves. That list can include any domain and changes over time, so access cannot be limited to fixed domains in the manifest. Host access is only used so the redirect rules can apply to the sites on that list. No content scripts are injected and no page content is read.

### tabs

When the phone locks in, tabs already open on a site from the list are sent to the extension's page, because redirect rules only catch new requests. Only tab URLs are checked, against the list.

### storage

Keeps the link token, the latest lock state and the user's site list on the computer, so sites stay closed while offline.

### alarms

Checks with Monolith's server every 30 seconds whether the user's phone is locked in, so sites close and reopen on time.

### idle

When the screen locks or the computer goes idle, tells the user's phone the computer is asleep, so it isn't shown as a computer that stopped working. Only the locked or idle state is used.

### favicon (Chrome)

Shows each site's icon next to its name in the popup's site list, from the browser's own icon cache.

## Data

Sent to the Monolith server: the browser and system name ("Chrome on Linux"), whether it was installed by policy, the sites added on the computer, check-in times, and a goodbye when the screen locks or goes idle. Nothing about browsing is sent: no URLs visited, no history, no page content.

Chrome data usage: "User activity" ticked (the screen-lock goodbye), everything else unticked, all three statements ticked.

Firefox data collection: required `browsingActivity` (the site list), optional `technicalAndInteraction` (the system name and the screen-lock goodbye, sent only if the user opts in).

Privacy policy: https://github.com/arthgirard/monolith/blob/main/PRIVACY.md

## Test instructions

Monolith for your browser works with the Monolith Android app (source: https://github.com/arthgirard/monolith). Normally the phone shows an 8-character code to link the browser.

To test without a phone: open the extension's popup and enter the reviewer code (kept out of git: it is the server's `REVIEW_CODE` secret). The extension links to a demo account that is locked in. Visit instagram.com, youtube.com or tiktok.com: the tab is sent to Monolith's page, and tabs already open on those sites are sent there too. To start over, remove and reinstall the extension.

Firefox source build (Node 20+): `npm ci`, then `npm run build`. The add-on is `dist/firefox/`. esbuild bundles `src/` without minifying.

## Images

In `store/images/`: three 1280 x 800 screenshots (popup free, popup locked in, the page a closed site shows), the 440 x 280 small tile and the 1400 x 560 banner, all 24-bit PNG without alpha.
