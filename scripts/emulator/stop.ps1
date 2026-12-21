<#
.SYNOPSIS
  Tear down the Rythm emulator session and reset device settings changed
  during UI verification (size, density, font scale, theme).
.EXAMPLE
  .\scripts\emulator\stop.ps1
  .\scripts\emulator\stop.ps1 -ShutdownWsl
#>
param([switch]$ShutdownWsl)

$ErrorActionPreference = 'Stop'
$winget = Join-Path $env:LOCALAPPDATA 'Microsoft\WinGet\Packages'
$scrcpyRoot = Get-ChildItem $winget -Directory -Filter 'Genymobile.scrcpy*' -ErrorAction Stop |
  Select-Object -First 1
$scrcpyExe = Get-ChildItem $scrcpyRoot.FullName -Recurse -Filter 'scrcpy.exe' |
  Select-Object -First 1 -ExpandProperty FullName
$adb = Join-Path (Split-Path $scrcpyExe -Parent) 'adb.exe'

# 1. close display
Get-Process -Name scrcpy -ErrorAction SilentlyContinue | Stop-Process -Force -ErrorAction SilentlyContinue

# 2. reset device settings (phone baseline used by this workflow)
if ((& $adb devices 2>$null | Out-String) -match 'emulator-5554') {
  & $adb shell wm size 1080x2400 | Out-Null
  & $adb shell wm density 420 | Out-Null
  & $adb shell settings put system font_scale 1.0 | Out-Null
  & $adb shell cmd uimode night no | Out-Null
  Write-Host 'device settings reset (1080x2400, 420dpi, font 1.0, light theme)'
}

# 3. stop emulator with targeted patterns (never pkill -f "emulator" generically:
#    that matches the calling shell itself).
wsl -e bash -lc 'pkill -9 -f qemu-system-x86_64-headless 2>/dev/null || true; pkill -9 -f crashpad_handler 2>/dev/null || true; pkill -9 -f netsimd 2>/dev/null || true; echo stopped' 2>$null | Out-Null

# 4. stop Windows adb server
& $adb kill-server 2>$null | Out-Null

if ($ShutdownWsl) {
  wsl --shutdown 2>$null | Out-Null
  Write-Host 'WSL shut down'
}
Write-Host 'STOPPED'
