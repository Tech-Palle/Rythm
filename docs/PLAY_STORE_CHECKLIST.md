# Play Store readiness checklist (human steps)

Everything marked **[repo]** is prepared in this repository. Everything marked
**[owner]** must be done in the Play Console or on the owner's machine.

## Before the first upload

- [x] **[repo]** `applicationId` confirmed as `com.techpalle.rythm` (permanent).
- [x] **[repo]** `versionCode = 1`, `versionName = 1.0.0`.
- [x] **[repo]** Release build type with R8 + resource shrinking.
- [x] **[repo]** `docs/RELEASE.md` with key generation and Play App Signing steps.
- [x] **[repo]** `docs/play/PRIVACY.md`, `DATA_SAFETY.md`,
      `FOREGROUND_SERVICE_JUSTIFICATION.md`, `AUDIO_PERMISSION_JUSTIFICATION.md`,
      `STORE_LISTING.md`.
- [x] **[repo]** `docs/play/assets/` placeholder for original artwork.
- [ ] **[owner]** Generate upload key and enroll in Play App Signing.
- [ ] **[owner]** Create original adaptive icon with monochrome layer,
      notification small icon, 512x512 store icon and 1024x500 feature graphic.
- [ ] **[owner]** Publish a privacy policy URL if the form requires one.
- [ ] **[owner]** Capture screenshots on a real device.
- [ ] **[owner]** Upload `app-release.aab` and confirm target API 36+.
- [ ] **[owner]** Verify no native libraries, or that they are 16 KB aligned.
- [ ] **[owner]** Complete Data safety, Data deletion, and target API declarations.

## Testing requirement (important — start early)

- [ ] **[owner]** A new personal developer account created **after 13 Nov 2023**
      must run a **closed test** with at least **12 testers opted in for 14
      continuous days** before applying for production access. Start recruiting
      testers as soon as the first AAB is ready; this is the usual schedule
      blocker.
- [ ] **[owner]** Complete the declaration that the app is not a sensitive app.
- [ ] **[owner]** Submit the closed test, wait 14 days, then apply for production.

## After release

- [ ] **[owner]** Increment `versionCode` for every upload.
- [ ] **[owner]** Keep the upload keystore backed up.
- [ ] **[owner]** Update release notes and screenshots when the owner adds UI.
