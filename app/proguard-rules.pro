# Keep rules required by Media3's notification / session intents.
-keep class androidx.media3.session.MediaSessionService { *; }

# Room generated implementations are referenced reflectively in some paths.
-keep class com.techpalle.rythm.data.local.** { *; }
