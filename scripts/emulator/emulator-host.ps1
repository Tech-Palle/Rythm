# Hosts the Rythm emulator for its entire lifetime.
# Runs as the "RythmEmulator" Scheduled Task (unlimited execution time), so the
# emulator is NOT a child of any short-lived console/shortcut process.
$ErrorActionPreference = 'Continue'
$sessionDir = Join-Path $env:TEMP 'opencode\rythm-session'
New-Item -ItemType Directory -Force -Path $sessionDir | Out-Null
$hostLog = Join-Path $sessionDir 'host.log'

function Log([string]$msg) {
  $line = "{0} {1}" -f (Get-Date -Format 'HH:mm:ss'), $msg
  Add-Content -Path $hostLog -Value $line -Encoding UTF8
  Write-Host $line
}

# C:\... -> /mnt/c/... (no dependency on wslpath in the hidden task context)
function To-WslPath([string]$p) {
  if (-not $p) { return '' }
  $full = [IO.Path]::GetFullPath($p)
  if ($full -match '^([A-Za-z]):\\(.*)$') {
    return '/mnt/' + $matches[1].ToLower() + '/' + ($matches[2] -replace '\\', '/')
  }
  return $full
}

try {
  $script = To-WslPath (Join-Path $PSScriptRoot 'launch-session.sh')
  $wslLog = To-WslPath (Join-Path $sessionDir 'emulator.log')
  Log "host start script=$script log=$wslLog"

  $env:RYTHM_AVD = 'rythm_live'
  $env:RYTHM_GPU = 'swiftshader_indirect'
  $env:RYTHM_SESSION_LOG = $wslLog
  try {
    # Blocks until the emulator exits (launch-session.sh execs the emulator), so
    # this task stays Running and owns the process tree for the whole session.
    & "$env:WINDIR\System32\wsl.exe" -e bash $script 2>&1 | ForEach-Object { Log $_ }
    Log "wsl exited with $LASTEXITCODE"
  } finally {
    Remove-Item Env:RYTHM_AVD, Env:RYTHM_GPU, Env:RYTHM_SESSION_LOG -ErrorAction SilentlyContinue
  }
} catch {
  Log "ERROR: $_"
} finally {
  Log 'host end'
}
