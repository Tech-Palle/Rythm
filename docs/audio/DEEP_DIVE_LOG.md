# Rythm audio engine deep dive — working log

Session start: 2026-12-31 02:21 local (RMX3197, serial 6LVGKN75CQKBKVLV).
Branch: `feat/tasks-dec30`. Push URL protected with `NO_PUSH`.
Baseline HEAD after pulling 8 remote commits: `05f6fd4 feat(ui): redesign Current output card on Equalizer`.

## Plan / task list

- [x] Phase 0 — map the audio pipeline, confirm build/tests/lint baseline.
- [x] Phase 1 — pipeline truth table from phone data + suspect checks.
- [ ] Phase 2 — preamp fix (positive preamp, Auto headroom, clipping flag).
- [ ] Phase 3 — make the chain provably clean (float chain, double biquads,
      bit-exact bypass, preset gain, dithered final quantise, system effects).
- [ ] Phase 4 — Playback engine setting (only if a second engine measures better).
- [ ] Phase 5 — phone checks with final build + final measurements.
- [ ] Final — tests, lint, signed release, summary + listening checklist, restore push URL.

## Phase 0 — pipeline map

```
MediaStore file (FLAC/WAV/MP3/M4A)
  -> platform MediaCodec decoder (PCM output decided by Media3/MediaCodec)
  -> deck DefaultAudioSink processor chain:
       1. GainAutomationAudioProcessor (crossfade/fade per frame)
       2. EqualizerAudioProcessor -> EqualizerDsp
            graphic path:  preamp (-6..+6 dB) -> 10 RBJ peaking bands (Q=1.41)
                           -> 100 Hz low shelf (bass boost 0..+8 dB)
            parametric:    profilePreamp + userPreamp + autoHeadroom
                           -> up to 16 RBJ biquads (peaking/shelves/notch)
            mid/side width (side gain 0.5..1.8, 20 % neutral)
            dry/wet master bypass blend (20 ms)
            look-ahead peak limiter (-1 dBFS ceiling, 2 ms lookahead)
       3. Media3 silence/sonic/volume
  -> AudioTrack (PCM16 48k/44.1k/96k as created by DefaultAudioSink)
  -> AudioFlinger mixer/output thread (device native 48 kHz, PCM_32_BIT HAL)
  -> speaker / headset / Bluetooth
```

Two persistent ExoPlayer decks (active + standby for crossfade) share the same
`SoundIntelligenceSettings` and each has its own processor pair.
`DefaultRenderersFactory.setEnableAudioFloatOutput` is not called, so the sink
is built with the Media3 default (16-bit PCM output). No code broadcasts
`ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION` or `CLOSE`. AudioAttributes:
`USAGE_MEDIA`, `CONTENT_TYPE_MUSIC`. The Settings "ReplayGain" row is a
placeholder; there is no ReplayGain/loudness code in the app.

### Baseline check (HEAD 05f6fd4)

- `testDebugUnitTest`: **328 tests, 0 failures**.
- `assembleDebug`: passes.
- `lintReportDebug`: crashed inside AGP lint (`Range [12484, 12536) out of
  bounds for length 8342`), not an app lint finding. Retried at final checkpoint.
- Phone connected and stays awake (`stay_on_while_plugged_in=7`).
- Checkpoint 1 (after Phase 1 commit): 355 unit tests, 0 failures.

## Phase 1 — pipeline truth table (measured on RMX3197, debug build)

Instrumentation: `AudioPipelineDiagnostics` (Log.i tag `RythmAudioPipeline`,
release-safe) fed by Media3 `AnalyticsListener` callbacks
(`onAudioInputFormatChanged`, `onDownstreamFormatChanged`,
`onAudioTrackInitialized`, `onAudioSessionIdChanged`, `onAudioAttributesChanged`),
`PlaybackEngine.onTracksChanged`, and the two Rythm processors' `onConfigure`.
Processor input = decoder PCM reaching the first processor in the chain.

| Test file | Source format | Decoder PCM into Rythm chain | Rythm chain in/out | AudioTrack created | AudioFlinger output thread |
|---|---|---|---|---|---|
| `hi24_96k.flac` (FLAC 24-bit/96 kHz stereo) | audio/flac, PCM24, 96000 Hz, 2 ch | **PCM16**, 96000 Hz, 2 ch | PCM16 96000 -> PCM16 96000 | PCM16, 96000 Hz, 2ch, buffer 192000, tunnel/offload false | AudioOut_15, **48000 Hz**, HAL/processing PCM_32_BIT, track session 3977 SRate 96000 PCM16 (mixer resamples 96k->48k) |
| `cd16_44k.flac` (16-bit/44.1 kHz stereo) | audio/flac, PCM16, 44100 Hz, 2 ch | PCM16, 44100 Hz, 2 ch | PCM16 44100 -> PCM16 44100 | PCM16, 44100 Hz, 2ch, buffer 88200 | AudioOut_15, 48000 Hz, PCM_32_BIT (mixer resamples 44.1k->48k) |
| `pcm16_48k.wav` | audio/raw, PCM16, 48000 Hz, 2 ch | PCM16, 48000 Hz, 2 ch | PCM16 48000 -> PCM16 48000 | PCM16, 48000 Hz, 2ch, buffer 96000 | AudioOut_15, 48000 Hz, PCM_32_BIT |
| `mp3_48k.mp3` (192 kbps) | audio/mpeg, 48000 Hz, 2 ch | PCM16, 48000 Hz, 2 ch | PCM16 48000 -> PCM16 48000 | PCM16, 48000 Hz, 2ch, buffer 96000 | AudioOut_15, 48000 Hz, PCM_32_BIT |

- **Audio session / system effects**: `sessionId=3985 announced=false` in
  Media3 callbacks. `dumpsys media.audio_flinger` shows Rythm's track (client
  30801) with session 3977 and **no per-session effect chain**; the only chain
  on AudioOut_15 is `2 effects for session 0`: **Dirac Shared Controller** and
  **Dirac [music]** (registered, not enabled). Rythm does not announce its
  session, so session-scoped system/OEM effects cannot attach.
- **AudioAttributes**: `USAGE_MEDIA`, `CONTENT_TYPE_MUSIC` (confirmed in
  `dumpsys audio` focus stack entry for `com.techpalle.rythm`).
- **High-res**: the platform decoder already outputs PCM16 at 96 kHz, so the
  24-bit samples are lost before Rythm's chain. Rythm never receives 24-bit PCM.
- **Sample rates**: AudioTrack keeps the track's rate (44.1/48/96 kHz), then
  AudioFlinger's output thread runs at 48 kHz and its mixer resamples any other
  rate. 48 kHz avoids the mixer resampler.

### Suspect checks (baseline measurements)

Harness: `app/src/test/java/com/techpalle/rythm/AudioQualityHarnessTest.kt`
(generated signals only; writes `app/build/audio-quality-metrics.txt`).

1. **PCM16/float handling / truncation**
   - EqualizerAudioProcessor accepts PCM16 and float and runs DSP in float, but
     converts back to PCM16 after the EQ: `clamp(-1..1) * 32767` with
     `roundToInt`, **no dither**.
   - GainAutomationAudioProcessor in PCM16 applies `(sample * gain).toInt()` —
     **integer truncation without dither** for every non-unity fade sample.
   - PCM16 +6 dB preamp, limiter off, -3 dBFS 1 kHz: output clipped at 1.000,
     **THD+N = -17.37 dB** (hard clipping). Float path at same settings:
     THD+N = -151.6 dB, peak 1.413 (no clipping in float).
   - Flat PCM16 limiter off: THD+N -90.4 dB (16-bit quantisation dominated).
2. **Biquad precision**
   - Coefficients (`BiquadCoefficients`, band arrays) and state (DF2T z1/z2)
     are 32-bit float; coefficient smoothing exists.
   - Response error vs double reference: graphic/parametric curves <= 0.065 dB
     up to 18 kHz except high-Q/notch: at 1 kHz Q=10 notch the float path only
     reaches **-74.7 dB** attenuation instead of deep null (ideal -240 dB),
     i.e. float coefficient/state noise floors high-Q notches. High-Q low-band
     error is measured after switching the reference to a true double cascade.
3. **Bit-exact bypass**
   - `pcm16_disabled_limiter_off`: **4800/4800 samples differ**, max 64954 LSB.
     Cause: processor always converts + runs filters + limiter ring, and the
     limiter ring delays every sample by 96 frames (2 ms) with zero-filled start,
     even when the limiter is disabled. `float_disabled_limiter_off`: also
     4800/4800 differ (delayed by ring). Flat enabled: same failure.
4. **Gain staging / presets** (19-tone multisine, limiter off vs on)
   - `-3 dBFS` input: Warm Studio +0.22 dBFS peak / 6 clipped samples / +3.04 dB
     RMS vs flat; Bass Boost **+3.94 dBFS / 1204 clipped samples / +6.98 dB**;
     Vocal -1.85 dBFS / 0 clips / +1.18 dB; Acoustic -0.72 dBFS / 0 clips /
     +2.31 dB.
   - `0 dBFS` input: Warm Studio +3.22 dBFS / 842 clips; Bass Boost
     **+6.94 dBFS / 6315 clips**; Vocal +1.16 dBFS / 70 clips; Acoustic
     +2.28 dBFS / 431 clips. With limiter on peaks are held to -1 dBFS, but
     Bass Boost is still +3.86 dB louder than flat at -3 dBFS input (level
     bias) and the limiter is working hard on loud material.
5. **System-effect hook**: not announced (see truth table). Confirmed.
6. **Sample-rate handling**: platform mixer resamples 44.1k/96k to 48k on this
   device (AudioFlinger output thread 48000 Hz). 48 kHz tracks are not
   resampled by AudioFlinger.
7. **24-bit FLAC**: platform FLAC decoder outputs PCM16 before Rythm's chain.

## Baseline objective numbers (before any DSP change)

```
RESPONSE_ERROR graphic_bass_boost_preset max_abs_db=0.047 worst_hz=31
RESPONSE_ERROR graphic_all_plus6 max_abs_db=0.061 worst_hz=31
RESPONSE_ERROR graphic_all_minus9 max_abs_db=0.044 worst_hz=31
RESPONSE_ERROR graphic_bass_shelf_8db max_abs_db=0.065 worst_hz=25
RESPONSE_ERROR parametric_default_curve max_abs_db=0.063 worst_hz=25
RESPONSE_ERROR parametric_low_q10_stress max_abs_db=165.292 (notch ideal -240 dB, measured -74.7 dB)
THDN float_flat_limiter_off=-153.451 dB
THDN float_graphic_preamp_plus6_limiter_off=-151.642 dB (out peak=1.413)
THDN float_graphic_preamp_plus6_limiter_on=-129.654 dB
THDN float_parametric_peak_plus6_limiter_off=-134.702 dB
THDN float_parametric_peak_plus6_userpreamp_plus6=-134.702 dB
THDN pcm16_flat_limiter_off=-90.368 dB
THDN pcm16_graphic_preamp_plus6_limiter_off=-17.370 dB out_peak=1.000
THDN pcm16_graphic_preamp_plus6_limiter_on=-92.533 dB out_peak=0.891
NOISE pcm16 flat silence limiter off/on rms=0.000 peak=0.000 (no dither)
NOISE float flat silence peak=0.000
BYPASS_NULL pcm16_disabled_limiter_off mismatches=4800/4800 max_diff_lsb=64954 first=0
BYPASS_NULL pcm16_flat_enabled_limiter_off mismatches=4800/4800 max_diff_lsb=64954 first=0
BYPASS_NULL pcm16_disabled_limiter_on mismatches=4800/4800 max_diff_lsb=61533 first=0
BYPASS_NULL pcm16_flat_enabled_limiter_on mismatches=4800/4800 max_diff_lsb=61533 first=0
BYPASS_NULL float_disabled_limiter_off mismatches=4800/4800 first=0
PREAMP graphic_plus6_measured_gain_db=6.000
PREAMP parametric_user_plus12_measured_gain_db=0.000 (expected +12)
PREAMP parametric_imported_minus6_measured_gain_db=-6.000
PREAMP parametric_imported_minus6_user_plus12_measured_gain_db=0.000 (expected +6)
```

(Full preset lines are in the harness output; copied into the Phase 3 entry
when the presets are changed.)

## Change log (hypothesis -> before -> change -> after -> keep/revert)

### Phase 3a — double-precision biquads (keep)

- **Hypothesis**: RBJ biquad coefficients and DF2T state stored in 32-bit
  float limit high-Q/notch accuracy and add rounding noise.
- **Before**: coefficients and state `FloatArray` (`EqualizerDsp`,
  `BiquadCoefficients`); Q=10 1 kHz notch reached about -75 dB in the phone-era
  float path (first harness run, 0.7 s window) and the standalone float-coeff
  reference reaches -102.67 dB; `parametric_default_curve` response error 0.063 dB;
  float +6 dB parametric peak THD+N -134.70 dB.
- **Change**: all DSP filter coefficients (10 graphic peaking bands, 100 Hz low
  shelf, 16 parametric banks) and all filter/limiter ring state are now
  `Double`; per-frame signal math runs in double; output samples are still
  32-bit float. Coeffs are recomputed in double with the same RBJ formulas and
  smoothing parameters.
- **After**: Q=10 1 kHz notch steady-state (2 s, Q=10) **-151.83 dB** with the
  double DSP vs **-102.67 dB** float-coefficient reference (49 dB deeper null);
  `parametric_default_curve` max error 0.063 -> **0.025 dB**; float parametric
  +6 dB THD+N -134.70 -> **-152.54 dB**; graphic response errors unchanged
  (0.045..0.067 dB, limited by the 0.35 s measurement window at 25/31 Hz).
  Existing continuity and limiter tests pass. Note: the combined `low_q10_stress`
  reading is dominated by the 31 Hz Q=10 settling time, so the isolated notch
  metric is the comparison used.

### Phase 4 — no second playback engine; setting hidden (decision)

- **Rule**: add a "Playback engine" setting only if a second engine measures
  better than the current Media3/DefaultAudioSink path. Otherwise hide it
  completely. No Oboe/AAudio/FFmpeg/USB work.
- **Current engine evidence** (final harness, see metrics file): graphic and
  parametric response errors <= 0.07 dB; Q=10 1 kHz notch -151.83 dB; float
  THD+N -151.6..-152.5 dB at +6 dB boost; PCM16 active path THD+N -90.46 dB
  (limiter on, +6 dB) and -95.03 dB (bypass); TPDF idle noise -96.38 dBFS;
  bypass null 0/4800 mismatches PCM16 and float; named presets 0 clipped
  samples at 0 dBFS. The DSP runs in 32-bit float internally and ends in one
  TPDF PCM16 quantiser; AudioTrack runs at the source rate (48/44.1/96 kHz)
  with PCM16 output, and AudioFlinger's AudioOut_15 mixer runs at 48 kHz with a
  PCM_32_BIT HAL format.
- **Why no second engine**: the only plausible gain would be replacing
  AudioFlinger's 44.1/96 -> 48 kHz mixer resampling or using float AudioTrack
  output. This build's Media3 pipeline cannot pass a custom float chain to
  AudioTrack (Phase 3b correction), so a second engine would need a separate
  low-level AudioTrack sink, its own resampler and duplicate gapless/crossfade/
  session/effect handling. No measurement from the phone shows the current
  path's measurable distortion or response is limited by the system mixer
  (the Rythm chain itself is already at -150 dB float / -96 dBFS dithered 16-bit
  levels). The decision rule is no measured improvement -> no change, so no
  second engine is added and no "Playback engine" setting exists in the app.
- **Settings check**: Audio & Output contains Equalizer, Allow system sound
  effects and the ReplayGain placeholder; Player contains only Now Playing
  style. There is no engine selector to hide or show. Android 14
  `setPreferredMixerAttributes` is noted as future work only.

### Phase 3b correction — Media3 pipeline limit, phone-verified (keep)

- **Phone finding**: with `setEnableAudioFloatOutput(true)` and a float
  AudioTrack sink, 48 kHz PCM16 playback (mp3_48k) failed with
  `SilenceSkippingAudioProcessor.onConfigure: UnhandledAudioFormatException
  AudioFormat[sampleRate=48000, channelCount=2, encoding=4]`.
- **Root cause (Media3 1.12.0-rc02 DefaultAudioSink bytecode)**: when
  `enableFloatOutput && isEncodingHighResolutionPcm(decoderPcm)` (the
  high-resolution branch) the sink builds only `[channelMapping,
  ToFloatPcmAudioProcessor]` and does **not** add the custom AudioProcessor
  chain at all; for PCM16 decoder output it builds `[channelMapping,
  ToInt16Pcm, custom chain..., SilenceSkippingAudioProcessor,
  SonicAudioProcessor]`, and `SilenceSkippingAudioProcessor.onConfigure` only
  accepts encoding 2 (PCM16). So this Media3 pipeline does not allow custom
  processors to output PCM_FLOAT to AudioTrack.
- **Change**: removed forced float AudioTrack (`setEnableFloatOutput(false)`,
  no `setEnableAudioFloatOutput(true)`). `GainAutomationAudioProcessor` still
  outputs PCM_FLOAT and the equalizer still processes in 32-bit float; the
  engine constructs `EqualizerAudioProcessor(forcePcm16Output = true)` so the
  chain ends in exactly one TPDF-dithered PCM16 quantiser. Direct callers/tests
  default to keeping the input encoding (float in -> float out). The earlier
  Phase 3b phone note that showed `AudioTrack PCM_FLOAT 96000` was the
  high-resolution branch without the Rythm chain; final truth table uses the
  corrected chain.
- **After (phone RMX3197, debug build)**: mp3_48k plays with
  `audioTrack[encoding=PCM16 (raw=2) sampleRate=48000 ... bufferSize=96000]`,
  gain/eq configured at 48000; hi24_96k plays with
  `audioTrack[encoding=PCM16 (raw=2) sampleRate=96000 ... bufferSize=192000]`,
  gain/eq configured at 96000; no playback errors, track switch works.
  `BypassDitherChainTest` gain+equalizer chain (engine configuration) gives
  bit-exact PCM16 with 0 mismatches; harness bypass/dither/THD numbers are
  unchanged from Phase 3b.

### Phase 3d — opt-in system effect session announcement (keep)

- **Change**: `SystemAudioEffectsController` broadcasts
  `AudioEffect.ACTION_OPEN/CLOSE_AUDIO_EFFECT_CONTROL_SESSION` for the active
  deck's audio session (SESSION id, package name, music content type).
  `PlaybackSettings.allowSystemSoundEffects` defaults **true**, persisted in
  DataStore (`playback_allow_system_sound_effects`), with a Settings > Audio &
  Output toggle "Allow system sound effects" (description: "Let installed
  effects process Rythm audio"). Engine hooks: active-deck session id,
  `onIsPlayingChanged`, deck swap (close old, open new), settings change,
  release (close). Only the active deck is announced. Diagnostics
  `sessionAnnounced` reflects the broadcast result.
- **Phone verification (RMX3197, debug build)**: UI hierarchy shows the new
  row in Audio & Output. With playback active on session 4025, toggling the row
  off logged `RythmAudioEffects: closeAudioEffectSession sessionId=4025` and
  `event=sessionAnnounced` with `announced=false`; toggling it on logged
  `RythmAudioEffects: openAudioEffectSession sessionId=4025 sent=true
  enabled=true` and the next pipeline line showed `announced=true`. Playback
  continued and the next track played with no errors. `dumpsys
  media.audio_flinger` on this phone still lists only a global session 0
  Dirac effect chain (Dirac Shared Controller + Dirac [music], 2 effects); no
  per-session effect chain attached to 4025, so no audible difference from the
  announcement is claimed or measured here.
- **Tests**: `PlaybackSettingsTest` covers default true and preservation
  through normalization.

### Phase 3c — automatic peak-normalisation trim for named presets (keep)

- **Hypothesis**: the named graphic presets boost overlapping bands (plus the
  default 35 % bass shelf when selected in the app), so their response peaks
  well above 0 dBFS and clips full-scale material when the limiter is off.
- **Before** (Phase 0 harness, preset bands as custom curves, bass boost 0):
  at -3 dBFS input with limiter off: Warm Studio peak +0.21 dBFS (6 clipped
  samples), Bass Boost +3.93 dBFS (1196), Acoustic -0.72; at 0 dBFS input:
  Warm Studio +3.21 dBFS (843 clips), Bass Boost +6.93 dBFS (6285 clips),
  Vocal +1.15 dBFS (70), Acoustic +2.28 dBFS (431); RMS +1.18..+6.97 dB vs
  flat.
- **Change**: new `EqualizerDsp.presetTrimDb(settings, sampleRate)` evaluates
  the wet graphic response (bands + current bass-boost low shelf) on a
  1024-point log grid 20 Hz..min(20 kHz, 0.449*fs). For named non-FLAT presets
  (Warm Studio, Bass Boost, Vocal, Acoustic) it returns a negative trim
  `-(grid_peak_db + 0.02 dB)` when the peak is above 0 dB; FLAT and CUSTOM
  return 0 dB (manual curves keep exact user gain). The trim is applied as
  linear gain in the graphic preamp target (user preamp still adds on top) and
  included in `magnitudeResponseDb` / preview responses so the curve matches
  the audio path. The preview composable now also keys on `state.preset`.
  Trim is linear gain only, so the preset's relative tone balance is unchanged.
- **After** (harness mirrors a real selection: named preset + default 35 % bass
  boost, multisine input):
  - Trim with default bass: Warm Studio -7.38 dB, Bass Boost -12.33 dB,
    Vocal -5.96 dB, Acoustic -5.65 dB.
  - At 0 dBFS input, limiter off: Warm Studio peak **-2.53 dBFS, 0 clips**;
    Bass Boost **-3.61 dBFS, 0 clips**; Vocal **-3.87 dBFS, 0 clips**;
    Acoustic **-1.88 dBFS, 0 clips**. At -3 dBFS input: all 0 clips too.
  - RMS delta vs flat is now **-1.78..-3.92 dB** (was +1.18..+6.97 dB):
    presets are slightly quieter than flat instead of much louder/clipped.
  - `RESPONSE_ERROR graphic_bass_boost_preset` max error 0.053 dB vs ideal
    (now includes the trim). Limiter-on peaks follow the trimmed signal
    (ceiling not reached on this signal).
  - `PresetGainTest` added (named presets peak <= 0 dB at 48 kHz and 44.1 kHz;
    trim grows with bass boost; FLAT/CUSTOM untrimmed; band edit switches to
    CUSTOM and drops trim; full-scale multisine passes with 0 clips and
    RMS delta within bounds). Existing DSP/continuity/preview tests pass.
  - UI preview change not viewed on device.

### Phase 3b — float chain, bit-exact bypass, single TPDF dither (keep)

- **Hypothesis**: PCM16/float conversions between stages, an always-active
  ring-delayed processor and undithered integer gain stages degrade the chain;
  a neutral EQ with limiter off should be sample-exact.
- **Before**: bypass null test 4800/4800 mismatches (PCM16 and float; every
  sample shifted by the 96-frame limiter ring with zero-filled start);
  `GainAutomationAudioProcessor` applied PCM16 fade gain with
  `(sample * gain).toInt()` (truncation, no dither); `EqualizerAudioProcessor`
  converted back with `clamp * 32767` round (no dither); AudioTrack created as
  PCM16; PCM16 flat limiter-off THD+N -90.37 dB.
- **Change**:
  - `GainAutomationAudioProcessor` now returns `ENCODING_PCM_FLOAT` and applies
    fades in float (PCM16 input is divided by 32768 in float; no integer gain).
  - `GainRenderersFactory` enables float output to AudioTrack
    (`setEnableAudioFloatOutput(true)`, sink `.setEnableFloatOutput(true)`).
    Media3 falls back to PCM16 when a device cannot take float.
  - `EqualizerDsp` targets dry (wet mix 0) for a neutral EQ with limiter off.
    `EqualizerAudioProcessor` latches raw bit-for-bit copy at flush boundaries
    when bypassed (no conversion, no filter, no dither, no look-ahead latency),
    drops incomplete trailing bytes, and does not dither the settled dry path.
    Active PCM16 output is quantised once with TPDF dither (two uniform
    [-0.5, 0.5) LSB, deterministic xorshift, reset at flush).
  - The look-ahead limiter ring stays unchanged for enabled processing and for
    limiter-on bypass (existing limiter/continuity tests pass). Limiter on is
    active processing, so neutral + limiter on is not claimed as raw bypass.
- **After**:
  - `BYPASS_NULL pcm16_disabled_limiter_off mismatches=0/4800`;
    `pcm16_flat_enabled_limiter_off mismatches=0/4800`;
    `float_disabled_limiter_off mismatches=0/4800`; first sample matches (no
    latency). Limiter-on rows still differ by design (limiter active).
  - Dither: idle noise through active PCM16 path = **0.497 LSB RMS
    (-96.38 dBFS)** with dither on; **0.000 LSB** with dither off. Samples stay
    within +/-2 LSB.
  - PCM16 flat limiter-off THD+N -90.37 -> **-95.03 dB** (bit-exact bypass);
    PCM16 +6 dB limiter-on THD+N -92.53 -> **-90.46 dB** (TPDF adds the
    ~0.5 LSB noise floor and removes correlated quantisation distortion);
    PCM16 +6 dB limiter-off -17.37 dB unchanged (hard clamp with limiter off is
    expected; the clipping flag reports it).
  - Crossfade fade test proves a 1-LSB sample scaled by ~0.7 stays a non-zero
    float (old integer path truncated it to 0).
  - Phone check (RMX3197, debug build, hi24_96k.flac): `RythmAudioPipeline`
    reported `audioTrack[encoding=PCM_FLOAT (raw=4) sampleRate=96000
    channelConfig=12 bufferSize=384000 tunneling=false offload=false]`;
    AudioFlinger `AT::add` shows format `0x00000005` (PCM float) at 96000 Hz,
    and no playback errors occurred. (The global diagnostics snapshot can be
    overwritten by the second deck's processor configure, so per-deck accuracy
    is checked again in Phase 5.)

### Phase 2 — preamp block removed, Auto headroom toggle, clipping flag (keep)

- **Hypothesis**: positive parametric preamp was cancelled by
  `computeAutoHeadroom` (always added negative gain when the response +
  preamps exceeded 0 dB), and the graphic preamp range stopped at +6 dB.
- **Before**: `parametric_user_plus12_measured_gain_db=0.000` (expected +12);
  `parametric_imported_minus6_user_plus12=0.000`; user preamp clamped to
  -12..+12; graphic preamp clamped to -6..+6.
- **Project instruction**: user preamp must accept at least -24..+12 dB and
  apply; three gain concepts stay separate (imported profile preamp, user
  preamp, automatic headroom); Auto headroom is a separate setting, default off;
  clipping flag in Equalizer screen with short hold.
- **Change**:
  - `EqualizerSettings.PREAMP_MIN_DB = -24`, `PREAMP_MAX_DB = +12` (graphic).
  - `ParametricSettings.USER_PREAMP_MIN_DB = -24`, `USER_PREAMP_MAX_DB = +12`.
  - New persisted `ParametricSettings.autoHeadroomEnabled = false`;
    `computeAutoHeadroom` adds attenuation only when it is on. Imported profile
    preamp is still added exactly once.
  - Equalizer screen: Auto headroom toggle with description; preamp summary now
    lists imported preamp, your preamp, automatic headroom and total preamp.
  - New `ClipMonitor` (1.5 s hold, 20 ms timestamp throttle); `EqualizerDsp`
    flags when the post-EQ/pre-limiter signal exceeds full scale (+/-1.0).
    Equalizer header shows a small "Clipping" chip while held.
- **After** (same harness + new `PreampHeadroomTest`):
  - `parametric_user_plus12_measured_gain_db=12.000`; imported -6 + user +12 =
    `+6.000`; imported -6 alone still `-6.000` (applied once).
  - Auto headroom off: level unchanged (+12 dB measured). Auto headroom on:
    user +12 + flat response = 0 dB total measured; negative preamp preserved;
    +6 dB filter + +6 dB user is attenuated to <= 0 dB peak.
  - Graphic +12 dB measured +12.000 dB; -24 dB measured -24.000 dB.
  - ClipMonitor hold 1.5 s verified; DSP overs at +6 dB preamp raise the flag,
    quiet material does not.
- **Not verified**: UI toggle/chip appearance on device (no screenshot);
  positive preamp audible clipping depends on file headroom and limiter state
  (limiter still default on with -1 dBFS ceiling).
