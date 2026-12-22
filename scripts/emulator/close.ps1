<#
.SYNOPSIS
  Gracefully close the Rythm emulator session: no leftover window, emulator,
  adb daemon or changed device settings.
  Double-click "Close Rythm Emulator" on the desktop to run this.
#>
$ErrorActionPreference = 'Continue'
$sessionDir = Join-Path $env:TEMP 'opencode\rythm-session'
$stateFile = Join-Path $sessionDir 'session.json'
$state = if (Test-Path $stateFile) { Get-Content $stateFile -Raw -Encoding UTF8 | ConvertFrom-Json } else { $null }
$taskName = 'RythmEmulator'

$winget = Join-Path $env:LOCALAPPDATA 'Microsoft\WinGet\Packages'
$scrcpyRoot = Get-ChildItem $winget -Directory -Filter 'Genymobile.scrcpy*' -ErrorAction SilentlyContinue |
  Select-Object -First 1
if ($scrcpyRoot) {
  $scrcpyExe = Get-ChildItem $scrcpyRoot.FullName -Recurse -Filter 'scrcpy.exe' |
    Select-Object -First 1 -ExpandProperty FullName
  $adb = Join-Path (Split-Path $scrcpyExe -Parent) 'adb.exe'
} elseif ($state -and $state.adb) {
  $adb = $state.adb
} else {
  Write-Host 'ERROR: adb not found.'; Read-Host 'Press Enter to close'; exit 1
}

# --- 1. close ONLY the Rythm display window, gracefully ----------------------
$windows = Get-Process -Name scrcpy -ErrorAction SilentlyContinue |
  Where-Object { $_.MainWindowTitle -eq 'Rythm' }
foreach ($p in $windows) {
  $null = $p.CloseMainWindow()
  if (-not $p.WaitForExit(3000)) { $p.Kill(); $p.WaitForExit(2000) }
  Write-Host 'Rythm display window closed.'
}

# --- 2. reset device settings to the phone baseline --------------------------
if (((& $adb devices 2>$null | Out-String) -match 'emulator-5554')) {
  & $adb shell wm size reset 2>$null | Out-Null
  & $adb shell wm density reset 2>$null | Out-Null
  & $adb shell settings put system font_scale 1.0 2>$null | Out-Null
  & $adb shell cmd uimode night no 2>$null | Out-Null
  Write-Host 'Device settings reset.'
}

# --- 3. graceful emulator shutdown (adb emu kill = clean AVD shutdown) --------
$deviceUp = $true
for ($i = 0; $i -lt 20 -and $deviceUp; $i++) {
  & $adb emu kill 2>$null | Out-Null
  Start-Sleep -Seconds 1
  $deviceUp = ((& $adb devices 2>$null | Out-String) -match 'emulator-5554')
}
if ($deviceUp) { Write-Host 'Emulator did not stop via adb; ending the host task...' }

# --- 4. make sure the host task is not left running ---------------------------
& schtasks /end /tn $taskName 2>$null | Out-Null
Start-Sleep -Seconds 2

# --- 5. targeted fallback for any orphaned emulator helper --------------------
wsl -e bash -lc 'pkill -9 -f qemu-system-x86_64[-]headless 2>/dev/null; pkill -9 -f qemu-system-x86_6[4] 2>/dev/null; pkill -9 -f crashpad_handle[r] 2>/dev/null; pkill -9 -f netsim[d] 2>/dev/null; true' 2>$null | Out-Null

# --- 6. stop the Windows adb daemon (no server left behind) -------------------
& $adb kill-server 2>$null | Out-Null

# --- 7. clear session state ---------------------------------------------------
Remove-Item $stateFile -Force -ErrorAction SilentlyContinue

# --- 8. verify no trails ------------------------------------------------------
Start-Sleep -Seconds 1
$leftWindows = @(Get-Process -Name scrcpy -ErrorAction SilentlyContinue |
  Where-Object { $_.MainWindowTitle -eq 'Rythm' }).Count
$leftDevice = ((& $adb devices 2>$null | Out-String) -match 'emulator-5554')
$leftProcs = (wsl -e bash -lc 'pgrep -f qemu-system-x86_6[4] -o -f crashpad_handle[r] -o -f netsim[d]' 2>$null | Out-String).Trim()
$taskState = (& schtasks /query /tn $taskName /fo list 2>$null | Select-String 'Status').ToString()
Write-Output ("CLEAN windows={0} device={1} wslProcs='{2}' task={3}" -f $leftWindows, $leftDevice, $leftProcs, $taskState)
Start-Sleep -Seconds 2
