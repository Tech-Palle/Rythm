# Foreground service declaration justification

**Declaration type:** `mediaPlayback`
(`android:foregroundServiceType="mediaPlayback"` on `PlaybackService`, with the
`FOREGROUND_SERVICE` and `FOREGROUND_SERVICE_MEDIA_PLAYBACK` permissions).

**Why it is essential:** Rythm is a music player. Playback must continue while
the screen is off or the app is not in the foreground. A Media3
`MediaSessionService` runs as a foreground service so Android keeps the audio
process alive and shows a persistent media notification with play/pause, next
and previous controls. Removing the foreground service would stop playback as
soon as the user leaves the app.

**User-visible benefit:** uninterrupted local music playback, lock-screen
controls, headset/Bluetooth media buttons, and a notification that can be used
to control or stop playback at any time.

**No other foreground service types are used.** The service does not access
location, camera, microphone, or the network.
