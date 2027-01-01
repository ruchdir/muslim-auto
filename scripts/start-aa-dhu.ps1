<#
.SYNOPSIS
    Launch Android Auto Desktop Head Unit (DHU) connected to the running emulator or USB phone.
#>
param(
    [string]$Serial = "",
    [ValidateSet("720p", "1080p", "wide", "default")]
    [string]$Preset = "720p",
    [switch]$InstallApk
)

$ErrorActionPreference = "Stop"

$sdk = Join-Path $env:LOCALAPPDATA "Android\Sdk"
$adb = Join-Path $sdk "platform-tools\adb.exe"
$dhuDir = Join-Path $sdk "extras\google\auto"
$dhu = Join-Path $dhuDir "desktop-head-unit.exe"

if (-not (Test-Path $dhu)) {
    throw "Android Auto DHU not found at: $dhu"
}

$configFile = switch ($Preset) {
    "1080p" { Join-Path $dhuDir "config\default_1080p.ini" }
    "wide" { Join-Path $dhuDir "config\default_wide.ini" }
    "default" { Join-Path $dhuDir "config\default.ini" }
    default { Join-Path $dhuDir "config\default_720p.ini" }
}

$adbArgs = @()
if (-not [string]::IsNullOrWhiteSpace($Serial)) {
    $adbArgs += @("-s", $Serial)
}

Write-Host "Checking connected Android devices..." -ForegroundColor Cyan
& $adb devices

$aaVersion = (& $adb @adbArgs shell dumpsys package com.google.android.projection.gearhead 2>$null |
    Select-String -Pattern "versionName=" |
    Select-Object -First 1).ToString().Trim()

if ([string]::IsNullOrWhiteSpace($aaVersion)) {
    Write-Warning "Android Auto (com.google.android.projection.gearhead) is not installed on target device."
} elseif ($aaVersion -match "stub") {
    Write-Warning "Android Auto on target is still a factory stub ($aaVersion)."
    Write-Warning "Sign into Google Play on the emulator and update 'Android Auto', then start Head Unit Server in Android Auto Developer settings."
} else {
    Write-Host "Android Auto found: $aaVersion" -ForegroundColor Green
}

if ($InstallApk) {
    $apkPath = Join-Path $PSScriptRoot "..\app\build\outputs\apk\debug\app-debug.apk"
    if (-not (Test-Path $apkPath)) {
        throw "Debug APK not found at $apkPath. Run .\gradlew.bat assembleDebug first."
    }
    Write-Host "Installing Muslim Auto APK with Play Store installer metadata..." -ForegroundColor Cyan
    & $adb @adbArgs install -r -i com.android.vending $apkPath
}

Write-Host "Forwarding tcp:5277 -> tcp:5277..." -ForegroundColor Cyan
& $adb @adbArgs forward tcp:5277 tcp:5277
if ($LASTEXITCODE -ne 0) {
    throw "Failed to forward tcp:5277 via ADB. Make sure one device/emulator is online (or pass -Serial)."
}

Write-Host "Launching Android Auto DHU ($Preset)..." -ForegroundColor Green
Write-Host "Reminder: Make sure 'Head Unit Server' is running inside Android Auto Developer settings on the phone/emulator." -ForegroundColor Yellow
Push-Location $dhuDir
try {
    & $dhu -c $configFile
} finally {
    Pop-Location
}
