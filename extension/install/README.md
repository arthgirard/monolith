# Install Monolith for your browser for good

Browser policy installs the extension so it can't be turned off or removed without your computer's admin password. It also turns off incognito in Chrome-family browsers (extensions don't run there), and lets the extension run in private windows of Firefox-family browsers.

Covered: Chrome, Chromium, Brave, Edge, Firefox, Zen, LibreWolf, Floorp and Waterfox. On Linux that includes Snap and Flatpak installs, except the LibreWolf and Waterfox Flatpaks, which read no policy only an admin can change. Edge takes Monolith from the Chrome Web Store only on Linux, or on a PC joined to a work domain, so the Windows script skips it elsewhere and the Mac profile leaves it out. Floorp isn't in the Mac profile.

For a browser the Linux script can't find, such as an AppImage, name it: `sudo bash linux.sh --browsers zen`.

Install the extension and link it to your phone first.

## Linux

    curl -fsSLO <link to linux.sh> && sudo bash linux.sh

Undo: `sudo bash linux.sh --uninstall`

## Windows

In an admin PowerShell:

    powershell -ExecutionPolicy Bypass -File windows.ps1

Undo: the same with `-Uninstall`.

## Mac

Open `macos.mobileconfig`, then approve it in System Settings, Privacy & Security, Profiles.
Undo: remove the profile there.

Restart your browsers afterwards.
