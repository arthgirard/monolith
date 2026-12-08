# Store listings

Same text for the Chrome Web Store and Firefox Add-ons. Both listings are unlisted: people reach
them through the link the phone shares (`<worker>/get`).

## Name

Monolith

## Summary (132 characters max)

Closes your blocked sites on this computer while your phone is locked in with Monolith.

## Description

Monolith for your browser follows your phone. When you lock in on your phone, the sites of the
apps you block there close on this computer too, along with any site you add here. When you
unlock with your tag, they open again.

Nothing on the computer can unlock. Link it once with a code from your phone (Settings, then
Computers). The computer gets its own key: it can see whether you're locked in and your list of
sites, nothing else.

Needs the Monolith app on Android.

## Permission justifications

- Access to all sites (host permissions, declarativeNetRequestWithHostAccess): only used to close
  the sites on your list while your phone is locked in, by sending them to Monolith's own page.
  The list can be any site you add, so access can't be narrowed to fixed domains.
- tabs: to send tabs that are already open on a closed site to Monolith's page when you lock in.
- storage: keeps this computer's key, the last lock state and today's count on this computer.
- alarms: checks with your phone's state every 30 seconds.
- idle: tells your phone when this computer's screen locks, so a sleeping computer isn't mistaken
  for a switched-off extension.
- favicon (Chrome): shows each site's icon from the browser's own cache.

## Data

Sent to the Monolith server: this computer's name ("Chrome on Linux"), whether it was installed
by policy, the sites you add here, and a check-in time. Nothing about your browsing is sent.
Firefox data collection declaration: none (review before submitting).

## Screenshots

Take them from the popup (free and locked in) and the block page, 1280 x 800.
