# Release build guide

The owner performs the Play Console steps; this file covers everything that can
be prepared in the repo.

## Identity

- `applicationId`: `com.techpalle.rythm` (confirmed permanent).
- `versionCode`: starts at 1; increment for every Play upload.
- `versionName`: semantic (1.0.0 for v1).

## Signing

Release signing reads from a git-ignored `keystore.properties` at the repo root,
or from environment variables. If neither is present, the release build falls
back to debug signing **for local testing only** — never upload that artifact.

Generate an upload key (owner runs this once, then keeps the keystore safe):

```bash
keytool -genkeypair -v \
  -keystore ~/rythm-upload.jks \
  -keyalg RSA -keysize 2048 -validity 10000 \
  -alias rythm-upload
```

`keystore.properties` format (never commit this file):

```properties
storeFile=/absolute/path/to/rythm-upload.jks
storePassword=...
keyAlias=rythm-upload
keyPassword=...
```

Environment alternative: `RYTHM_STORE_FILE`, `RYTHM_STORE_PASSWORD`,
`RYTHM_KEY_ALIAS`, `RYTHM_KEY_PASSWORD`.

Enroll in **Play App Signing** in the Play Console; upload the app-signed AAB.
Keep the upload keystore backed up — Play cannot recover it.

## Build

```bash
./gradlew clean bundleRelease
```

Output: `app/build/outputs/bundle/release/app-release.aab`.

R8 and resource shrinking are enabled for release (`isMinifyEnabled = true`,
`isShrinkResources = true`). Verify the release build on a device before upload.

## Native libraries / 16 KB

Debug builds currently package `libandroidx.graphics.path.so` from Compose.
Before upload, inspect the release AAB:

```bash
unzip -l app-release.aab | grep '\.so$'
```

No `.so` files is fine. If any are present, they must be 16 KB page-aligned;
check with `zipalign -c -P 16 -v 4 <apk>` on an extracted APK, or rebuild with a
16 KB-aligned toolchain. Record the result in `docs/PROGRESS.md`.

## Target level

`targetSdk = 37` (API 36+ required for new apps). Edge-to-edge and predictive
back are handled in Compose.

## Assets

- Adaptive launcher icon with a monochrome layer — `app/src/main/res/mipmap-*`.
- Notification small icon — use a flat white-on-transparent silhouette.
- 512x512 store icon and 1024x500 feature graphic drafts under `docs/play/assets/`.
- Screenshots: `adb exec-out screencap -p > screenshot.png` when a device is present.

All artwork must be original; no third-party or copyrighted assets.

## Policy documents

See `docs/play/` for privacy text, Data safety answers, foreground-service and
audio-permission justifications, store descriptions and release notes. The
human checklist is `docs/PLAY_STORE_CHECKLIST.md`.
