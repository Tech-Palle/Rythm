<#
.SYNOPSIS
  Open (or reuse) the persistent Rythm emulator session with a visible window.
  Double-click "Rythm Emulator" on the desktop to run this.
  The emulator itself is hosted by the long-running "RythmEmulator" Scheduled
  Task so it survives this window; this script only prepares display/app/UI.
#>
param([switch]$Reinstall)

$ErrorActionPreference = 'Continue'
$repo = Split-Path (Split-Path $PSScriptRoot -Parent) -Parent
$sessionDir = Join-Path $env:TEMP 'opencode\rythm-session'
New-Item -ItemType Directory -Force -Path $sessionDir | Out-Null
$taskName = 'RythmEmulator'

# --- locate the single adb authority (Windows, bundled with scrcpy) ---
$winget = Join-Path $env:LOCALAPPDATA 'Microsoft\WinGet\Packages'
$scrcpyRoot = Get-ChildItem $winget -Directory -Filter 'Genymobile.scrcpy*' -ErrorAction SilentlyContinue |
  Select-Object -First 1
if (-not $scrcpyRoot) { Write-Host 'ERROR: scrcpy/adb not found (WinGet Genymobile.scrcpy).'; Read-Host 'Press Enter to close'; exit 1 }
$scrcpyExe = Get-ChildItem $scrcpyRoot.FullName -Recurse -Filter 'scrcpy.exe' |
  Select-Object -First 1 -ExpandProperty FullName
$adbDir = Split-Path $scrcpyExe -Parent
$adb = Join-Path $adbDir 'adb.exe'

function Get-Devices { (& $adb devices 2>$null | Out-String) }
function Test-Booted {
  ((& $adb shell getprop sys.boot_completed 2>$null | Out-String).Trim() -eq '1')
}

if ((Get-Devices) -match 'emulator-5554' -and (Test-Booted)) {
  Write-Host 'Emulator already running - reusing session.'
} else {
  Write-Host 'Starting emulator...'
  & $adb kill-server 2>$null | Out-Null
  Start-Sleep -Milliseconds 500
  & $adb start-server 2>$null | Out-Null

  # The Scheduled Task hosts the emulator for its whole lifetime (no job kill).
  & schtasks /run /tn $taskName 2>$null | Out-Null

  Write-Host 'Waiting for device...'
  $attached = $false
  for ($i = 0; $i -lt 75; $i++) {
    if ((Get-Devices) -match 'emulator-5554') { $attached = $true; break }
    Start-Sleep -Seconds 2
  }
  if (-not $attached) {
    Write-Host 'ERROR: emulator did not attach. See emulator.log in the session folder.'
    Read-Host 'Press Enter to close'; exit 1
  }
  Write-Host 'Waiting for Android to finish booting...'
  $booted = $false
  for ($i = 0; $i -lt 150; $i++) {
    if (Test-Booted) { $booted = $true; break }
    Start-Sleep -Seconds 2
  }
  if (-not $booted) {
    Write-Host 'ERROR: boot timed out. See emulator.log in the session folder.'
    Read-Host 'Press Enter to close'; exit 1
  }
  Write-Host 'Emulator booted.'
}

# --- phone display baseline -------------------------------------------------
& $adb shell wm size 1080x2400 2>$null | Out-Null
& $adb shell wm density 420 2>$null | Out-Null
& $adb shell settings put system font_scale 1.0 2>$null | Out-Null
& $adb shell cmd uimode night no 2>$null | Out-Null

# --- app install + permissions ---------------------------------------------
$apk = Join-Path $repo 'app\build\outputs\apk\debug\app-debug.apk'
$installed = (& $adb shell pm path com.techpalle.rythm 2>$null | Out-String).Trim()
if ($Reinstall -or -not $installed) {
  if (-not (Test-Path $apk)) { Write-Host "ERROR: APK not found: $apk"; exit 1 }
  Write-Host 'Installing app...'
  & $adb install -r $apk 2>$null | Out-Null
}
& $adb shell pm grant com.techpalle.rythm android.permission.READ_MEDIA_AUDIO 2>$null | Out-Null
& $adb shell pm grant com.techpalle.rythm android.permission.POST_NOTIFICATIONS 2>$null | Out-Null

# --- launch the app ---------------------------------------------------------
& $adb shell am force-stop com.techpalle.rythm 2>$null | Out-Null
& $adb shell am start -n com.techpalle.rythm/.MainActivity 2>$null | Out-Null

# --- visible window (scrcpy) -------------------------------------------------
$live = Get-Process -Name scrcpy -ErrorAction SilentlyContinue | Where-Object { $_.MainWindowTitle -eq 'Rythm' }
if (-not $live) {
  Start-Process -FilePath $scrcpyExe -ArgumentList @(
    '-s', 'emulator-5554', '--window-title=Rythm', '--no-audio', '--max-fps=60'
  ) -WorkingDirectory $adbDir | Out-Null
  Write-Host 'Rythm window opened.'
} else {
  Write-Host 'Rythm window already open.'
}
Write-Host 'READY - Rythm is open. Use "Close Rythm Emulator" to shut it down cleanly.'
Start-Sleep -Seconds 2
