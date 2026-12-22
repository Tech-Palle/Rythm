# Rythm emulator workflow (Windows + WSL headless)

Repeatable way to open a Rythm APK in an Android emulator for phone-only UI
verification. This replaces the ad-hoc attempts that produced black screens,
offline devices and hanging QEMU threads.

## Root causes fixed

| Symptom | Cause | Fix in this workflow |
|---|---|---|
| Emulator window never appears | WSL has no usable GUI/display | Run headless (`-no-window`) and show it with Windows `scrcpy` |
| `Unable to create /run/user/1000/avd/running ... Permission denied` | Emulator expects a user runtime dir WSL does not provide | `XDG_RUNTIME_DIR=/tmp/runtime-srinu`, `mkdir`, `chmod 700` |
| Windows `adb devices` shows nothing / `device offline` | A **WSL adb server** grabbed the device; Windows adb cannot share it across the WSL/network boundary | Windows adb (bundled with scrcpy) is the **only** adb. Never run `adb` inside WSL. `wsl --shutdown` first to clear stale registration |
| Emulator dies when the tool call ends | Tool/terminal timeout killed the process | Launch via `Start-Process wsl.exe ... -WindowStyle Hidden`, detached |
| QEMU spins at ~100% CPU, never publishes adb | `-feature -Vulkan` with swiftshader | Omit it; use the flags in `launch-headless.sh` |
| Screenshot is UTF-16 garbage / "Cannot read binary file" | PowerShell redirection corrupts binary `adb exec-out` | Use `cmd /c "adb exec-out screencap -p > file"` and check PNG magic bytes |
| App shows `0 songs` / `No music found` despite files on device | Rythm filters `DURATION >= 30_000 ms`; short tones are skipped, and stale app state can persist | Generate tones **≥ 30 s**, index MediaStore, then `pm clear` + grant + launch |

## Prerequisites

- WSL Ubuntu with Android SDK at `~/tools/android-sdk` and AVD `rythm_final`
  (or `rythm_api36`). Check: `wsl -e bash -lc '$HOME/tools/android-sdk/emulator/emulator -list-avds'`.
- Windows `scrcpy` installed via WinGet (its folder contains `scrcpy.exe` and `adb.exe`).
- Python 3 on Windows (only for generating test songs).

## Quick start

From `C:\Users\srinivas\Downloads\Rythm`:

```powershell
# one command: reset, boot, install latest debug APK, load songs, open scrcpy
.\scripts\emulator\start.ps1
```

Options:

```powershell
.\scripts\emulator\start.ps1 -Avd rythm_api36      # alternate AVD
.\scripts\emulator\start.ps1 -Apk C:\path\app-debug.apk
.\scripts\emulator\start.ps1 -NoSongs              # empty library
.\scripts\emulator\start.ps1 -NoScrcpy             # headless only
```

Generate test songs once (if `test_songs` is missing):

```powershell
python .\scripts\emulator\make-test-songs.py
```

Teardown and reset device settings:

```powershell
.\scripts\emulator\stop.ps1
.\scripts\emulator\stop.ps1 -ShutdownWsl
```

## What `start.ps1` does (in order)

1. Closes any old `scrcpy`, runs `wsl --shutdown` to clear stale adb/network state.
2. Restarts **Windows** adb server (`kill-server` → `start-server`).
3. Launches `scripts/emulator/launch-headless.sh` in WSL as a detached hidden
   process with `RYTHM_AVD` set. Emulator log: `/tmp/rythm_emu_stable.log` in WSL.
4. Polls Windows adb for `emulator-5554` (≤ 80 s) then `sys.boot_completed` (≤ 180 s).
   Cold boot is typically 25–60 s.
5. Installs the APK with `adb install -r`.
6. Pushes `*.wav` from `test_songs` to `/sdcard/Music`, broadcasts
   `MEDIA_SCANNER_SCAN_FILE` per file, then `content call ... scan_volume`.
7. `pm clear`, grants `READ_MEDIA_AUDIO` + `POST_NOTIFICATIONS`, starts `MainActivity`.
8. Opens `scrcpy` titled `Rythm`.
9. Saves a binary-safe screenshot to
   `docs/design/screens/impl/library-pass/00-emulator-stable-check.png` and prints `READY`.

## Manual equivalent (if you do not want the scripts)

```powershell
$dir = "<scrcpy-win64-vX>\"; $adb = "$dir\adb.exe"
Get-Process scrcpy -EA SilentlyContinue | Stop-Process -Force
wsl --shutdown; Start-Sleep 3
& $adb kill-server; & $adb start-server
$wslScript = (& wsl -e wslpath '.\scripts\emulator\launch-headless.sh').Trim()
Start-Process (Get-Command wsl.exe).Source -ArgumentList @('-e','bash',$wslScript) -WindowStyle Hidden
# ... wait for device and boot ...
& $adb install -r '.\app\build\outputs\apk\debug\app-debug.apk'
& $adb shell pm clear com.techpalle.rythm
& $adb shell pm grant com.techpalle.rythm android.permission.READ_MEDIA_AUDIO
& $adb shell am start -n com.techpalle.rythm/.MainActivity
Start-Process "$dir\scrcpy.exe" -ArgumentList '-s','emulator-5554','--window-title','Rythm','--no-audio','--max-fps=30' -WorkingDirectory $dir
```

## Verification

- `adb devices -l` from **Windows** shows `emulator-5554 device`.
- `adb shell getprop sys.boot_completed` returns `1`.
- `adb shell pidof com.techpalle.rythm` is non-empty.
- `adb shell uiautomator dump /sdcard/w.xml` then read it; expect `6 songs`
  and titles, not `No music found`.
- Screenshot is a real PNG (`89 50 4E 47`) and shows the app, not black.

## Notes / limits

- Phone-only verification (1080×2400, 420 dpi, `font_scale 1.0`). Tablet/foldable/
  watch are handled in code but not emulated here.
- `-no-snapshot-save` forces a clean cold boot each run (slower, deterministic).
- Reset size/density/font/theme with `stop.ps1` after any UI experiments.
- Use only the debug APK for UI work; the signed release APK is in
  `C:\Users\srinivas\Desktop\rythm-final\library-pass\`.

## Persistent desktop session (2026-12-22)

For an interactive, persistent session use the desktop shortcuts
("Rythm Emulator" / "Close Rythm Emulator") which run
`scripts/emulator/open.ps1` and `scripts/emulator/close.ps1`.

- The emulator is hosted by the Scheduled Task **RythmEmulator**
  (`scripts/emulator/emulator-host.ps1`, unlimited runtime, does not stop on idle),
  so it survives the shortcut window and any terminal.
- `open.ps1` reuses an existing session, resets the display to 1080x2400@420/font 1.0,
  grants media/notification permissions, installs the debug APK if missing, launches
  the app and opens the visible `scrcpy` window (WSL has no GUI, so the window is
  Windows scrcpy over the headless emulator).
- `close.ps1` closes the window gracefully, resets device settings, runs
  `adb emu kill` (clean shutdown), ends the task, kills the adb server and prints
  a `CLEAN windows=0 device=False wslProcs=''` verification line.
- Known-good emulator flags: cold boot (`-no-snapshot-load -no-snapshot-save`),
  `-memory 2048`, `-gpu swiftshader_indirect`. Quickboot snapshot loading and
  `-gpu host` were unstable on this WSL setup.