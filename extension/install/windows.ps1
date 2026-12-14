# Monolith for your browser, installed for good on Windows: browser policy installs the
# extension so it can't be turned off or removed without admin rights. Chrome-family incognito
# is turned off; Firefox-family browsers run the extension in private windows. Policies live in
# the registry, so they reach every install of a browser: per-user, Microsoft Store or portable.
#
#   Run in an admin PowerShell:  powershell -ExecutionPolicy Bypass -File windows.ps1
#   Remove what it added:        powershell -ExecutionPolicy Bypass -File windows.ps1 -Uninstall
param([switch]$Uninstall)
$ErrorActionPreference = "Stop"

$ChromeId = "hakholjedemainjbegadmkgjkobfhncj"
$GeckoId = "monolith-browser@monolith"
$FirefoxXpiUrl = "https://addons.mozilla.org/firefox/downloads/latest/monolith-browser/latest.xpi"
$Entry = "$ChromeId;https://clients2.google.com/service/update2/crx"

$isAdmin = ([Security.Principal.WindowsPrincipal][Security.Principal.WindowsIdentity]::GetCurrent()).IsInRole([Security.Principal.WindowsBuiltInRole]::Administrator)
if (-not $isAdmin) { Write-Error "Run it from an admin PowerShell: browser policies live in the system registry."; exit 1 }

# Edge force-installs extensions from outside its own Add-ons store only on PCs joined to a
# domain: anywhere else its policy would be ignored, so it isn't written.
$onDomain = (Get-CimInstance Win32_ComputerSystem).PartOfDomain

$chromium = @(
  @{ Name = "Chrome"; Key = "HKLM:\SOFTWARE\Policies\Google\Chrome"; Private = "IncognitoModeAvailability" },
  @{ Name = "Chromium"; Key = "HKLM:\SOFTWARE\Policies\Chromium"; Private = "IncognitoModeAvailability" },
  @{ Name = "Edge"; Key = "HKLM:\SOFTWARE\Policies\Microsoft\Edge"; Private = "InPrivateModeAvailability"; NeedsDomain = $true },
  @{ Name = "Brave"; Key = "HKLM:\SOFTWARE\Policies\BraveSoftware\Brave"; Private = "IncognitoModeAvailability" }
)

foreach ($b in $chromium) {
  $list = "$($b.Key)\ExtensionInstallForcelist"
  if ($Uninstall) {
    if (Test-Path $list) {
      (Get-Item $list).Property | Where-Object { (Get-ItemProperty $list).$_ -eq $Entry } | ForEach-Object { Remove-ItemProperty -Path $list -Name $_ }
    }
    if (Test-Path $b.Key) { Remove-ItemProperty -Path $b.Key -Name $b.Private -ErrorAction SilentlyContinue }
    Write-Output "Removed from $($b.Name)."
  } elseif ($b.NeedsDomain -and -not $onDomain) {
    Write-Output "Skipped $($b.Name): it only accepts Monolith from the Chrome Web Store on PCs joined to a work domain."
  } else {
    New-Item -Path $list -Force | Out-Null
    $existing = (Get-Item $list).Property | ForEach-Object { (Get-ItemProperty $list).$_ }
    if ($existing -notcontains $Entry) {
      $n = 1
      while ((Get-Item $list).Property -contains "$n") { $n++ }
      New-ItemProperty -Path $list -Name "$n" -Value $Entry -PropertyType String | Out-Null
    }
    New-ItemProperty -Path $b.Key -Name $b.Private -Value 1 -PropertyType DWord -Force | Out-Null
    Write-Output "Installed for $($b.Name). Incognito is off."
  }
}

# Firefox-family browsers read HKLM\SOFTWARE\Policies\Mozilla\<their name>, with
# ExtensionSettings as one JSON string.
foreach ($name in @("Firefox", "Zen", "LibreWolf", "Floorp", "Waterfox")) {
  $ff = "HKLM:\SOFTWARE\Policies\Mozilla\$name"
  $settings = @{}
  if ((Test-Path $ff) -and (Get-ItemProperty $ff).ExtensionSettings) {
    # Windows PowerShell 5.1 parses JSON only into objects: copy their entries into the hashtable by hand.
    $parsed = (Get-ItemProperty $ff).ExtensionSettings | ConvertFrom-Json
    foreach ($entry in $parsed.PSObject.Properties) { $settings[$entry.Name] = $entry.Value }
  }
  if ($Uninstall) {
    $settings.Remove($GeckoId)
    if ($settings.Count -eq 0) { if (Test-Path $ff) { Remove-ItemProperty -Path $ff -Name ExtensionSettings -ErrorAction SilentlyContinue } }
    else { Set-ItemProperty -Path $ff -Name ExtensionSettings -Value ($settings | ConvertTo-Json -Compress -Depth 5) }
    Write-Output "Removed from $name."
  } else {
    $settings[$GeckoId] = @{ installation_mode = "force_installed"; install_url = $FirefoxXpiUrl; private_browsing = $true }
    New-Item -Path $ff -Force | Out-Null
    New-ItemProperty -Path $ff -Name ExtensionSettings -Value ($settings | ConvertTo-Json -Compress -Depth 5) -PropertyType String -Force | Out-Null
    Write-Output "Installed for $name, private windows included."
  }
}
if (-not $Uninstall) { Write-Output "Restart your browsers to finish." }
