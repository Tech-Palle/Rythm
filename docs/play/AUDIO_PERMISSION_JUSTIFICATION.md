# Audio permission justification

**Permissions:** `READ_MEDIA_AUDIO` on Android 13+ (API 33), and
`READ_EXTERNAL_STORAGE` with `maxSdkVersion="32"` on older versions.

**Why essential:** Rythm's only function is to play music already on the device.
It queries `MediaStore.Audio` to build the Songs, Albums, Artists and Genres
library and to resolve each song to a playable URI. Without audio read access
there is no library and no playback.

**Scope:** the app never requests `MANAGE_EXTERNAL_STORAGE`, never crawls the
file system directly, never records audio, and never uploads anything. The
permission is requested in context when the library first opens. If it is
denied, the app shows a clear explanation and an "Open settings" button; all
other screens remain usable.

**Notification permission:** `POST_NOTIFICATIONS` on Android 13+ is requested
when playback starts. Playback and the app work without it; the media
notification simply cannot be shown.
