<#
.SYNOPSIS
  Start a stable headless Android emulator, install the latest Rythm APK, load
  test songs and open scrcpy. Implements docs/EMULATOR_WORKFLOW.md.
.EXAMPLE
  .\scripts\emulator\start.ps1
  .\scripts\emulator\start.ps1 -Avd rythm_api36 -Apk C:\path\app-debug.apk -NoSongs
#>
param(
  [string]$Avd = 'rythm_final',
  [string]$Apk = '',
  [string]$SongsPath = '',
  [switch]$NoSongs,
  [switch]$NoScrcpy
)

# WSL/systemd and adb emit harmless startup notices on stderr; critical failures
# are checked explicitly below and throw. Do not let stderr notices abort early.
$ErrorActionPreference = 'Continue'
$repo = Split-Path (Split-Path $PSScriptRoot -Parent) -Parent
if (-not $Apk) { $Apk = Join-Path $repo 'app\build\outputs\apk\debug\app-debug.apk' }
if (-not $SongsPath) { $SongsPath = Join-Path $env:TEMP 'opencode\test_songs' }

# --- locate the single adb authority (Windows, bundled with scrcpy) ---------
$winget = Join-Path $env:LOCALAPPDATA 'Microsoft\WinGet\Packages'
$scrcpyRoot = Get-ChildItem $winget -Directory -Filter 'Genymobile.scrcpy*' -ErrorAction Stop |
  Select-Object -First 1
$scrcpyExe = Get-ChildItem $scrcpyRoot.FullName -Recurse -Filter 'scrcpy.exe' |
  Select-Object -First 1 -ExpandProperty FullName
$adbDir = Split-Path $scrcpyExe -Parent
$adb = Join-Path $adbDir 'adb.exe'
Write-Host "adb: $adb"

# --- 1. stop any previous session ------------------------------------------
Get-Process -Name scrcpy -ErrorAction SilentlyContinue | Stop-Process -Force -ErrorAction SilentlyContinue
# WSL --shutdown clears stale network/adb registration (the main cause of
# "Windows adb sees no device" after a previous emulator run).
wsl --shutdown 2>$null | Out-Null
Start-Sleep -Seconds 3

# --- 2. Windows adb is the ONLY adb server ---------------------------------
# Never run `adb` inside WSL in this workflow: a WSL adb server grabs the
# emulator and Windows adb/scrcpy then see nothing.
# adb prints "daemon not running; starting now" to stderr on a cold start; do not
# let PowerShell's $ErrorActionPreference = 'Stop' treat that as a fatal error.
$savedErrorPreference = $ErrorActionPreference
$ErrorActionPreference = 'Continue'
& $adb kill-server 2>$null | Out-Null
Start-Sleep -Seconds 1
& $adb start-server 2>$null | Out-Null
$ErrorActionPreference = $savedErrorPreference

# --- 3. launch emulator detached from the tool/terminal ---------------------
$wslScript = (& wsl -e wslpath "$PSScriptRoot\launch-headless.sh" 2>$null).Trim()
if (-not $wslScript) { throw 'wslpath failed for launch-headless.sh' }
$env:RYTHM_AVD = $Avd
$wslExe = (Get-Command wsl.exe).Source
$launcher = Start-Process -FilePath $wslExe -ArgumentList @('-e','bash',$wslScript) `
  -WindowStyle Hidden -PassThru
Remove-Item Env:RYTHM_AVD -ErrorAction SilentlyContinue
Write-Host "emulator launcher pid: $($launcher.Id)"

# --- 4. wait for device + boot ----------------------------------------------
$attached = $false
for ($i = 0; $i -lt 40; $i++) {
  if ((& $adb devices 2>$null | Out-String) -match 'emulator-5554') {
    $attached = $true; Write-Host "device attached after $($i * 2)s"; break
  }
  Start-Sleep -Seconds 2
}
if (-not $attached) {
  throw "No emulator-5554 in Windows adb. Check WSL log: /tmp/rythm_emu_stable.log"
}
$booted = $false
for ($i = 0; $i -lt 90; $i++) {
  $b = (& $adb shell getprop sys.boot_completed 2>$null | Out-String).Trim()
  if ($b -eq '1') { $booted = $true; Write-Host "booted after $($i * 2)s"; break }
  Start-Sleep -Seconds 2
}
if (-not $booted) { throw 'Boot timeout. Check /tmp/rythm_emu_stable.log' }

# --- 5. install app ---------------------------------------------------------
if (-not (Test-Path $Apk)) { throw "APK not found: $Apk" }
& $adb install -r $Apk
if ($LASTEXITCODE -ne 0) { throw 'APK install failed' }

# --- 6. load test songs (must be >= 30s; app filters shorter tracks) --------
if (-not $NoSongs -and (Test-Path $SongsPath)) {
  & $adb shell mkdir -p /sdcard/Music | Out-Null
  Get-ChildItem (Join-Path $SongsPath '*.wav') | ForEach-Object {
    & $adb push $_.FullName "/sdcard/Music/$($_.Name)" | Out-Null
  }
  & $adb shell 'for f in /sdcard/Music/*.wav; do am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d file://$f >/dev/null 2>&1; done' | Out-Null
  & $adb shell 'content call --method scan_volume --uri content://media/external_primary --arg external_primary' | Out-Null
  Start-Sleep -Seconds 4
  Write-Host 'test songs pushed and indexed'
}

# --- 7. clear state + grant permissions, then launch ------------------------
# Clearing app data after indexing makes the app re-check permission and
# re-query MediaStore; without it a stale "0 songs" state can persist.
& $adb shell am force-stop com.techpalle.rythm | Out-Null
& $adb shell pm clear com.techpalle.rythm | Out-Null
& $adb shell pm grant com.techpalle.rythm android.permission.READ_MEDIA_AUDIO | Out-Null
& $adb shell pm grant com.techpalle.rythm android.permission.POST_NOTIFICATIONS | Out-Null
& $adb shell am start -n com.techpalle.rythm/.MainActivity | Out-Null
Start-Sleep -Seconds 5

$pid = (& $adb shell pidof com.techpalle.rythm 2>$null | Out-String).Trim()
Write-Host "app pid: $pid"

# --- 8. scrcpy display ------------------------------------------------------
if (-not $NoScrcpy) {
  Start-Process -FilePath $scrcpyExe -ArgumentList @(
    '-s','emulator-5554','--window-title','Rythm','--no-audio','--max-fps=30'
  ) -WorkingDirectory $adbDir
  Write-Host 'scrcpy opened (window: Rythm)'
}

# --- 9. binary-safe screenshot proof ---------------------------------------
$shotDir = Join-Path $repo 'docs\design\screens\impl\library-pass'
New-Item -ItemType Directory -Force -Path $shotDir | Out-Null
$shot = Join-Path $shotDir '00-emulator-stable-check.png'
# PowerShell redirection corrupts binary stdout; use cmd.exe for screencap.
cmd /c "`"$adb`" exec-out screencap -p > `"$shot`""
$bytes = [IO.File]::ReadAllBytes($shot)
if ($bytes[0] -ne 0x89 -or $bytes[1] -ne 0x50) { throw 'screenshot is not a PNG' }
Write-Host "screenshot: $shot ($($bytes.Length) bytes)"
Write-Host 'READY'
