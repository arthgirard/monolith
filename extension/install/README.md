# Install Monolith for your browser for good

Browser policy installs the extension so it can't be turned off or removed without your
computer's admin password. It also turns off incognito in Chrome, Edge and Brave (extensions
don't run there), and lets the extension run in Firefox's private windows.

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
