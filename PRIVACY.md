# Privacy policy: Monolith for your browser

Last updated: 30 December 2026

This covers the Monolith browser extension for Chrome and Firefox, and the part of the Monolith Android app that talks to it. The extension has one job: while your phone is locked in with Monolith, it closes the sites on your list on your computer.

## What the extension sends

The extension talks only to Monolith's server. It sends:

- When you link it with a code from your phone: the browser's name and the system's name (for example "Firefox" and "Linux"), and whether it was installed for good by a setup script.
- About every 30 seconds: a check-in, so it can learn whether your phone is locked in. The server keeps the time of the last check-in.
- When the screen locks or the computer goes idle: a short goodbye. The server keeps its time, so your phone can tell a sleeping computer from one that went quiet.
- The sites you add on the computer.
- If the extension is removed, the browser opens a Monolith page that marks the computer as removed.

On Firefox, the system's name and the screen-lock goodbye count as technical data, which Firefox asks you about when you install the extension. If you say no, they are not sent: the computer is named by its browser alone, and a locked screen looks like a quiet computer to your phone. You can change your answer in Firefox's add-on settings.

The extension does not send the pages you visit, your browsing history, page content, or anything you type on websites. It does not run scripts inside web pages.

## What stays on your computer

The extension keeps its link token, the latest lock state, cached site icons and how many times today each closed site was opened. None of this leaves the computer. Site icons come from the sites themselves, requested without cookies, or from the browser's own icon cache.

## What the phone sends for your computers

Only while at least one computer is linked, the Monolith app sends: whether you're locked in, how long ago the session started, when a pause ends, and the list of apps you block. This is kept as one record that each update replaces.

## What stays on your phone

The app's alerts look at how long you've used your apps, from Android's own usage records: today for the break reminder, and the last seven days to suggest an app to block. Those times are worked out on the phone each time and never leave it. Only the alerts' settings, and which apps have already been suggested, are part of your encrypted backup, if you use one.

## How it is kept

- Data lives on Monolith's server on Cloudflare (Workers and D1). The server does not store IP addresses or location, and its request logs are turned off.
- Link tokens and link codes are stored only as hashes. A link code expires after 10 minutes and works once.
- People in your Monolith friends groups never see your computers, your sites or your lock state through this feature.
- Nothing is sold, shared with third parties, used for advertising, or used for anything other than closing your sites.

## Deleting it

- Unlinking a computer from the app (Settings, Computers) deletes that computer's record. Unlinking the last one also deletes the phone's lock state.
- Sites you added stay with your account until you remove them in the extension.
- An account with no activity from the phone or any computer for 120 days is deleted with everything in it.

## Questions

Open an issue at https://github.com/arthgirard/monolith/issues.
