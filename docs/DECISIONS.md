# Decisions (feat/m7-home-stats)

## DB v4 / identity
- Room stays on **2.8.5** (no KMP migration).
- Added Phase A stats/library mirror tables (`song`, `artist`, `album`, `genre`, `song_genre`, `folder`, `sync_state`, `song_stats`, `play_event`, `daily_stats`) in `RythmDatabase` v4 with explicit migration SQL for v1/v2/v3 -> v4.
- Old `favorite.songId` and `playlist_item.songId` columns are **kept**. New nullable `song_id` (internal `song.id`) columns are added and backfilled after sync; repos resolve internal id first, then legacy MediaStore id. Unmatched legacy rows remain in DB and are reported via `sync_state` (`unmatched_favorites`, `unmatched_playlist_items`) but unresolved favorites do not appear in resolved favorite lists.
- `Song.id` is now the internal Room `song.id`; `Song.mediaStoreId` + `volumeName` are kept only for playback/content URIs and MediaStore matching. Playback snapshot restore matches internal id first, then MediaStore id.

## Safe upgrade / backup gate
- `DatabaseHolder` is the only DB opener. Before opening a DB whose on-disk version is 1..3 (or on downgrade), it copies the DB + WAL/SHM to `filesDir/db_backup/rythm-backup-<ts>/` (persistent, never deleted by code) and writes a `verified` marker only after the migrated copy passes `PRAGMA integrity_check` and legacy row-count checks.
- Same-version opens skip backup/verification. Fresh install creates schema normally.
- On migration/open failure the app does **not** delete/recreate the DB; it makes a recovery backup if none exists and shows a recoverable retry screen (`DatabaseGateScreen`). Downgrade is blocked with a message (backup kept).

## Visibility / sync
- `VisibleRule` is the single visibility rule: available + not hidden + not folder-excluded + duration passes "Ignore short clips" + passes "Skip call recordings".
- "Skip call recordings" is a new DataStore toggle (default ON) in Settings > Library & Scanning; `CallRecordingDetector` is heuristic (folder/name patterns). Call-like song titles such as "Call Me Maybe" are intentionally not matched.
- Visibility is recomputed when filter settings change and during MediaStore sync. Sync is generation-aware and full-diff; missing MediaStore rows are marked unavailable (not deleted). MediaStore generation query cannot report deletions, so the diff compares current ids.

## Play stats
- `PlayTracker` records `play_event` rows and updates `song_stats`/`daily_stats` atomically in one transaction on finalize. Count threshold is `min(30s, 50% duration)`. Listened time is checkpointed periodically (5s) and finalized on pause/stop/replace/end/app kill recovery; recovery never double-counts an event already counted/finalized by a live session.
- Crossfade handoff is treated as a source replacement (`CROSSFADE`) so the outgoing track finalizes once and the incoming track starts once. Repeat-one is deduped (900ms window) and not double-counted.
- "Do not record history" skips recording/counting; "Clear history" wipes play events/stats/daily stats and play counts (favourites/playlists/library rows are not deleted).

## Home
- Library tab order is `For You, Songs, Albums, Artists, Genres, Files` (For You default). For You is native Compose using `HomePalette` from `LocalRythmAppTheme` tokens (supports 11 palettes; HTML was Coral reference).
- Lists use real DB/library data only. Rediscover = played before and not in last 60 days (oldest first, cap 25). Most played = top 30 by play count then last played. Recents = last 50 played. Top tracks = top 25 by play count (preview 4). Top albums = top 12 by summed counted plays. Recently added = latest 18 by date added; "NEW" when added within last 7 days. Recent artists = last 8 distinct artists played.
- Show-all routes: Rediscover/Most played/Recents/Top tracks/Top albums/Recently added/Recent artists open `HomeListScreen`; Favourites card opens existing Favourites tab.

## Misc
- `android:allowBackup` set to `false` to avoid Auto Backup restoring an incompatible DB snapshot outside the app's migration/backup gate.
- `versionCode`/`versionName` bumped to `2` / `1.1.0`.
- `QueueSource.HOME` added for home-initiated playback.
