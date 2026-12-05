# Wireless adb on a fixed port (5555 unless -Port says another). Run from the platform-tools folder.
param(
    [string]$Adb = ".\adb.exe",
    [Parameter(Mandatory = $true)][string]$Ip,   # headset Wi-Fi address
    [string]$Serial = "",     # USB serial if more than one device is attached
    [ValidateRange(1, 65535)][int]$Port = 5555
)
$ErrorActionPreference = "Stop"
$s = @(); if ($Serial) { $s = @("-s", $Serial) }

Write-Host "Setting persist.adb.tcp.port=$Port as root..."
& $Adb @s shell "su -c 'setprop persist.adb.tcp.port $Port'"
$v = (& $Adb @s shell getprop persist.adb.tcp.port).Trim()
if ($v -ne "$Port") { Write-Host "FAIL: property is '$v' (is root granted to shell in Magisk?)"; exit 1 }

Write-Host "Restarting adbd on $Port..."
& $Adb @s tcpip $Port
Start-Sleep 3
& $Adb connect "${Ip}:${Port}"
$state = (& $Adb -s "${Ip}:${Port}" get-state 2>&1)
if ("$state".Trim() -eq "device") { Write-Host "OK: connected to ${Ip}:${Port}" }
else { Write-Host "FAIL: could not connect to ${Ip}:${Port} ($state)"; exit 1 }
