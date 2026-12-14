# Monolith for your browser, installed for good on Windows: browser policy installs the
# extension so it can't be turned off or removed without admin rights. Chrome-family incognito
# is turned off; Firefox runs the extension in private windows.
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

$chromium = @(
  @{ Name = "Chrome"; Key = "HKLM:\SOFTWARE\Policies\Google\Chrome"; Private = "IncognitoModeAvailability" },
  @{ Name = "Edge"; Key = "HKLM:\SOFTWARE\Policies\Microsoft\Edge"; Private = "InPrivateModeAvailability" },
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

# Firefox reads ExtensionSettings as one JSON string in the registry.
$ff = "HKLM:\SOFTWARE\Policies\Mozilla\Firefox"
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
  Write-Output "Removed from Firefox."
} else {
  $settings[$GeckoId] = @{ installation_mode = "force_installed"; install_url = $FirefoxXpiUrl; private_browsing = $true }
  New-Item -Path $ff -Force | Out-Null
  New-ItemProperty -Path $ff -Name ExtensionSettings -Value ($settings | ConvertTo-Json -Compress -Depth 5) -PropertyType String -Force | Out-Null
  Write-Output "Installed for Firefox, private windows included."
  Write-Output "Restart your browsers to finish."
}
