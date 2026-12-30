# Sound Intelligence — decisions

Short decision log for Rythm's parametric EQ, output detection and per-device profiles.

## Stage 1 — Parametric EQ + profile import (branch `feat/tasks-dec30`)

- **Single engine:** extended `EqualizerDsp`, `EqualizerAudioProcessor`, `GainRenderersFactory` and `PlaybackEngine`. No second AudioTrack/ExoPlayer/engine, no Android `Equalizer` effect, no reflection.
- **Two persisted modes:** `SoundIntelligenceSettings` (schema v2) holds `graphic: EqualizerSettings` and `parametric: ParametricSettings` separately plus `activeMode`, `enabled`, `abBypass` and `importedProfiles`. Legacy `equalizer_settings` (v1 JSON) migrates to v2 preserving all graphic fields and master `enabled`; corrupt/future-schema data falls back to defaults.
- **Filters:** preallocated 16-slot RBJ biquad bank (peaking, low shelf, high shelf, notch), shared coefficients (`domain/ParametricBiquads.kt`) between DSP, graph and headroom. Frequency clamped to 20 Hz..min(20 kHz, 0.45 × sample rate) per stream; gain ±15 dB; Q 0.1–10 (AutoEq notch Q 30 clamps to 10 with a warning); non-finite values fall back to safe defaults. All state arrays and scratch buffers preallocated; no allocation in the audio loop.
- **Three preamps:** imported profile preamp (0.1 dB resolution), manual user preamp, and derived automatic safety headroom. Headroom is the dense 2048-point log-grid peak response (20 Hz..Nyquist clamp) plus both preamps, attenuated only by the remaining excess (clamped at −24 dB). Extra profile attenuation gives back exactly the same amount of automatic headroom, so it is never applied twice. UI shows all three, the total, and a clip warning when headroom hits its limit, the combined peak exceeds +0.5 dB, or the total preamp is positive. The existing look-ahead limiter remains the last safety net.
- **Smooth updates:** both filter banks run continuously with a 20 ms one-pole `modeMix` crossfade; per-filter blend smooths enable/disable; master bypass and A/B smooth `wetMix`. No universal sample-to-sample jump limit: smoothing uses the existing 25 ms parameter / 20 ms bypass time constants per 32-frame control block. Continuity test compares 440 Hz sine through the real DSP against a per-sample-coefficient reference of the same smoothing path (after compensating the 2 ms look-ahead and ~0.33 ms half-block latency) and measures second-difference high-frequency energy against the static-parameter floor. Thresholds: reference error ≤ −12 dB (0.25 relative RMS; 32-frame coefficient quantization at 440 Hz leaves ~0.2 rad phase error) and HF residual ≤ max(3× static floor, −80 dBFS) (second difference attenuates the tone ~−50 dB, so a 0.002 step stands out). Covered: rapid slider, mode switch, filter bypass, A/B.
- **Import/export:** untrusted AutoEq `ParametricEQ.txt` (`Preamp:`, `Filter N: ON|OFF PK|LSC|HSC|NO Fc … Hz Gain … dB Q …`) and app JSON via system file picker (no storage permission, no network, no INTERNET). Caps: 256 KB, 512 lines, 16 filters; NaN/Inf rejected; out-of-range values clamped with warnings; unknown filter types ignored with warnings. Preview with attribution (name + source), filter list, preamp and warnings; applying requires confirmation, and replacing an existing saved profile requires a second confirmation. Export writes JSON with schema version. No headphone measurements or datasets are bundled.
- **Audio offload:** inspected Media3 1.12.0-rc02 in the app: `GainRenderersFactory` builds `DefaultAudioSink.Builder` (offload disabled by default), app never sets `AudioOffloadPreferences`, and Media3 skips `AudioProcessor`s in offload/passthrough mode. Explicit `sink.setOffloadMode(AudioSink.OFFLOAD_MODE_DISABLED)` (API 29+) and `ActiveDspOffloadPolicy` plus a source-guard test ensure enabling offload later cannot silently bypass the processor. **Trade-off:** decoding/PCM mixing stays on the application CPU instead of a hardware offload path, so battery use can increase during EQ processing; correctness of DSP is prioritised, and no device battery measurement was made.
- **Deck parity:** `PlaybackEngine` pushes every normalized setting to both persistent decks; processors are never recreated. Unit test verifies identical rendered output from two `EqualizerAudioProcessor` instances for PCM16/float, mono/stereo, 44.1/48/96 kHz.

### Manual checks required from the owner (not verifiable without listening/device)
- Audible A/B of Graphic, Parametric, imported AutoEq profile, Warm Studio preset and Flat on real music.
- Drag filter points rapidly, switch Graphic↔Parametric, toggle a filter and A/B while music plays; listen for clicks or zipper noise.
- Crossfade between tracks, including a 44.1 kHz → 48/96 kHz sample-rate change and mono → stereo track change; confirm no glitch and both decks use the same curve.
- Import a real `ParametricEQ.txt` via the system file picker, check the preview/warnings, confirm overwrite behaviour, and export/re-import JSON.
- Check clipping behaviour with a loud track and +15 dB overlapping boosts with the limiter on/off; verify the UI warning.
- Battery/thermal check during long playback with parametric EQ active (offload disabled).


## Stage 2 — Output detection + per-device profiles (Dec 2026)

### What Android/Media3 actually expose (route evidence)
- `AudioManager.registerAudioDeviceCallback` / `getDevices(GET_DEVICES_OUTPUTS)` reports output devices that are **connected/disconnected**. It does **not** report which device is actively receiving Rythm's media audio. This is treated as *detected/available* only.
- On API 33+, `AudioManager.getAudioDevicesForAttributes(AudioAttributes)` returns devices **anticipated** for the given `AudioAttributes`. Rythm passes the exact Media3 attributes it uses for playback (`USAGE_MEDIA` / `CONTENT_TYPE_MUSIC`). This is labeled **"Detected, route not verified (anticipated for Rythm media attributes)"**. It is not proof the active `AudioTrack` is routed there.
- Media3 `DefaultAudioSink` keeps the `AudioTrack` routing listener internal (`AudioTrackAudioOutput` / `OnRoutingChangedListener` are not exposed by supported app APIs in the current integration). No supported Media3 API in this app can prove the active AudioTrack route.
- Therefore the UI never labels a route "verified" unless supported evidence exists. Current builds report only "detected/anticipated, route not verified".
- No reflection, no second `AudioTrack`, no `getCommunicationDevice()` (voice-call API) used for music routing.

### Detector / lifecycle
- One process-wide `AudioOutputMonitor` (`playback/AudioOutputMonitor.kt`) owns the `AudioDeviceCallback`, is attached once from `AppContainer` (lazy process scope), and exposes a `StateFlow<OutputSnapshot>`. No polling.
- Duplicate callback events are de-duplicated by device id; snapshot is refreshed on add/remove and initial attach.
- Call-only routes (SCO/telephony) are ignored for music. Unknown/new type constants are guarded by API level and mapped to "Other output".

### Identity and privacy
- Stable internal device id = type + normalized product name + salted SHA-256 of the raw device address when Android exposes one. The raw Bluetooth address is never stored or logged; only a short fingerprint is stored.
- Confidence levels shown in UI: user-assigned, name match, category only, unknown. Name collisions (same visible name, no/empty address) get distinct internal ids.
- No `BLUETOOTH_CONNECT` permission and no location permission added. Import/export uses system file picker only.

### Profile model and precedence
- `DeviceProfile` bundles full `SoundIntelligenceSettings` (EQ mode, graphic/parametric settings, preamp, bass/width/limiter as stored), name/category/source/version/user-customised.
- Selection order (first match wins): exact device-assigned profile > user-customised profile for that exact device record > user-chosen category profile > global settings.
- A profile from a different device is never applied just because category matches.
- Per-device settings (auto-detect, auto-switch, ask-before-first-apply default on, restore last profile, manual category override, alias, favourites, assignments) are stored in DataStore `output_profile_settings_v1` (schema versioned, corrupt/future -> safe defaults). Global EQ settings are never overwritten by profile switching.

### Playback application
- `OutputProfileController` (process scope) combines output snapshot + output settings + global sound settings, resolves one effective `SoundIntelligenceSettings`, and applies it to both deck DSP processors through `PlaybackEngine.applySoundSettings`. No processor recreation, no crossfade restart, no duplicate callbacks.
- Playback never waits on detection/profile lookup/file import. On resolve/import failure the last safe/effective settings remain active.
- Device changes while paused/backgrounded/during crossfade/service restart resolve through the same controller; on service restart the new engine re-attaches its sink and receives the current effective settings.

### Stage 2 follow-up fixes (same branch)
- **Editing target (explicit):** EQ sliders continue to edit **Global EQ settings** (persisted as before). When a device profile is actively applied, the Current output card now states this explicitly ("Editing: Global EQ settings" and a note that global edits do not overwrite the active device profile). No silent overwrite of global settings by profile switching; no silent profile-edit ambiguity.
- **Offload:** Audio offload is disabled by app DSP config on API 29+ (`OFFLOAD_MODE_DISABLED` in the gain/renderers factory; Stage 1 guard). Runtime offload active/bypass state is not exposed by supported Media3 APIs, so the UI shows an honest config/status note (not a runtime "verified off"). On API < 29 the app cannot force the same setting; UI states that runtime state is not verifiable via supported API.
- **Profile-switch continuity test:** added `device profile switch stays continuous during steady sine` in `ParametricDspTest.kt` (same rendered-sine vs per-sample-reference method as Stage 1).
- **USB identity:** USB device IDs use type + normalized product name only (no address) because USB address/path may change across ports/reboots. Bluetooth/other routes still use salted address hash for disambiguation; raw address never stored/logged.

### Manual checks I must do myself (not verified here)
- Bluetooth earbuds/headphones: connect/disconnect, confirm "Current output" updates, first-time prompt appears once, accept applies profile, decline keeps global, reconnect restores expected profile.
- Wired headset: plug/unplug while playing and while paused; confirm no playback glitch and EQ/profile remains consistent.
- USB DAC / USB headset (if available): confirm category mapping and that route stays labeled "Detected, route not verified" (not falsely verified).
- Built-in speaker fallback after disconnect; confirm global settings return when no device profile applies.
- Device switch during crossfade: start crossfade, switch route, confirm no restart/click and both decks keep same effective settings.
- Service/process restart while a device profile is active: force-stop/reopen app, confirm profile/global resolution is restored safely.
- Import/export device profile JSON via picker; confirm invalid/corrupt file is rejected safely and does not change active settings.

## Stage 3 — Parametric EQ UI rework (2026-12-30, `feat/tasks-dec30`)

- **State ownership:** `ParametricEditorState` (hoisted in `EqualizerScreen`) is the single owner of selection, live drag filters, drag flag and pending commit, shared by the portrait graph and fullscreen landscape overlay.
- **Graph:** plots filter-only `parametricFiltersResponseDb` (preamp/headroom excluded) at 256 log points; labels outside the plot; 20 dp hit radius; grab offset preserved; touch slop splits tap from drag; live curve computed on `Dispatchers.Default` into a separate buffer, static curve computed when idle; `finally` commits cancelled drags.
- **Fullscreen landscape:** `SCREEN_ORIENTATION_SENSOR_LANDSCAPE`, hidden system bars, graph-only overlay with Add/Reset icons top-left and X top-right; tapping a dot opens an anchored floating Hz/dB/Q slider window (live preview, commit on release); drag never opens it; empty tap or Back closes the window first, second Back exits; exit restores orientation and bars.
- **Advanced list:** Add/Reset above the list; Add disabled at 16 filters with a visible limit note; per-filter text fields apply on the tick only; frequencies rounded to 0.1 Hz <1 kHz and 1 Hz >=1 kHz.
- **Drag CPU:** `OutputProfileController.previewGlobal` updates DSP only and does not republish the resolved profile (commit uses `applyGlobal`), avoiding a whole-screen recomposition per drag frame. `parametricResponsePeakDb` precomputes active biquad coefficients once per call and `magnitudeDb` uses double-angle identities. RMX3197 debug build: 1.2 s portrait drag went from 4 frames (90th 150 ms) to ~44 frames (90th ~48-69 ms).
- **Device verification:** fullscreen enter/exit via X and Back returns to portrait; Add/Reset icons work in fullscreen (10->16, extra Add ignored, Reset ->10); floating window sliders changed only the selected filter and persisted across force-stop; 328 unit tests pass, lint 0 errors. `uiautomator dump` in forced landscape flips ColorOS `user_rotation` to 1 (test-tool artifact; reset with `wm user-rotation lock 0`).

## Stage 4 — Current output card + device battery (2026-12-30, `feat/tasks-dec30`)

- **Hero card:** the Current output section moved to the top of the Equalizer
  screen and was rebuilt as a bordered gradient card: animated per-category
  Canvas artwork (`OutputDeviceArt.kt`), name, category, live connection pill,
  battery row, applied profile + confidence, route evidence, editing-target
  note, library/reset actions, and an expandable "Output settings" row with the
  detection toggles and offload note (folded by default so the Equalizer
  controls stay near the top). Action rows wrap with `FlowRow` and the artwork
  shrinks at large font scales. The device library and all its actions are
  unchanged below the card.
- **Battery honesty:** public Android APIs expose no getter for Bluetooth device
  battery. `BLUETOOTH_CONNECT` (declared and requested only after the user taps
  "Show battery" for a Bluetooth output) lets the monitor receive the
  system-sent `android.bluetooth.device.action.BATTERY_LEVEL_CHANGED` broadcast
  with extra `android.bluetooth.device.extra.BATTERY_LEVEL` (raw strings, no
  hidden API or reflection). The level is applied only when exactly one
  Bluetooth output is connected and is cleared when it disconnects. If no
  report arrives, the card says the battery is not reported; wired/USB outputs
  state that the type does not report battery. Never guesses a level.
- **Primary output fix:** `TYPE_REMOTE_SUBMIX` (type 25, a virtual capture mix
  seen on some phones) is no longer classified as an output and is left out of
  the anticipated set, so it cannot become the primary card or fake
  "anticipated" evidence. `OutputSnapshot.primary` now prefers anticipated,
  then any external output over the built-in speaker, then the first connected
  device. RMX3197 verification: primary is OnePlus Nord Buds 4 Pro with the
  earbuds artwork, not remote-submix or the speaker.
