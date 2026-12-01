# Collect QuestEnhancer's state and logs from the headset into one folder and a zip.
# Run from the folder that holds adb.exe (or with adb on PATH):
#   cd C:\platform-tools
#   powershell -ExecutionPolicy Bypass -File C:\path\to\qe-logs.ps1
# Options: -Device SERIAL (when more than one headset is connected), -Full (whole logcat too),
#          -Out FOLDER (default: qe-logs-<date> in the current folder).
# Run it right after the bug happens: logcat only keeps the last few minutes.
param(
    [string]$Device = "",
    [switch]$Full,
    [string]$Out = ""
)
$ErrorActionPreference = "Stop"

$adb = if (Test-Path ".\adb.exe") { ".\adb.exe" } else { "adb" }
$sel = @()
if ($Device -ne "") { $sel = @("-s", $Device) }
if ($Out -eq "") { $Out = "qe-logs-" + (Get-Date -Format "yyyyMMdd-HHmmss") }

$state = (& $adb @sel get-state 2>&1) | Out-String
if ($state -notmatch "device") {
    Write-Host "No headset found by adb ($($state.Trim())). Connect it, allow USB debugging, and try again."
    Write-Host "With two headsets connected, add -Device and the serial from: $adb devices"
    exit 1
}

$script = Join-Path $PSScriptRoot "qe-logs-device.sh"
$remoteScript = "/data/local/tmp/qe-logs-device.sh"
$remoteOut = "/data/local/tmp/qe-logs"
$mode = if ($Full) { "full" } else { "" }

& $adb @sel push $script $remoteScript | Out-Null

# Root shows Vector, the root grant and the switch values. Without it the logs are still taken.
$id = (& $adb @sel shell "su -c id" 2>&1) | Out-String
if ($id -match "uid=0") {
    Write-Host "Root: yes"
    & $adb @sel shell "su -c 'sh $remoteScript $remoteOut $mode'"
} else {
    Write-Host "Root: no (in Magisk > Superuser, allow Shell for a full report). Collecting what adb can see."
    & $adb @sel shell "sh $remoteScript $remoteOut $mode"
}

New-Item -ItemType Directory -Force -Path $Out | Out-Null
& $adb @sel pull "$remoteOut/." $Out | Out-Null
& $adb @sel shell "rm -rf $remoteOut $remoteScript" 2>&1 | Out-Null
# su-created files are root-owned; remove them as root too.
if ($id -match "uid=0") { & $adb @sel shell "su -c 'rm -rf $remoteOut'" 2>&1 | Out-Null }

$zip = "$Out.zip"
Compress-Archive -Path (Join-Path $Out "*") -DestinationPath $zip -Force
Write-Host ""
Write-Host "Saved: $((Resolve-Path $zip).Path)"
Write-Host "Attach that zip to your bug report. state.txt says which build and switches were in use."
