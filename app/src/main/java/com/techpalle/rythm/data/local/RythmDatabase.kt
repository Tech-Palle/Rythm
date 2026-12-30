package com.techpalle.rythm.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Rythm's Room database.
 *
 * SCHEMA CHANGE CHECKLIST — follow this every time you add/modify/remove an
 * entity, column, index, or relation:
 *
 *   1. Bump `version = N` to `N + 1` on the @Database annotation.
 *   2. Add a new `MIGRATION_N_(N+1)` object in the companion below with SQL
 *      that transforms the previous schema into the new one.
 *   3. Append the new migration to `ALL_MIGRATIONS` (in order).
 *   4. Run `./gradlew :app:kspDebugKotlin` (or `:app:kaptDebugKotlin`) to
 *      regenerate `app/schemas/com.techpalle.rythm.data.local.RythmDatabase/N+1.json`
 *      and COMMIT that JSON file.
 *   5. Run `./gradlew :app:testDebugUnitTest --tests "*MigrationRegistrationTest*"`
 *      and `./gradlew :app:connectedDebugAndroidTest --tests "*MigrationTest*"`.
 *      Both must be green.
 *
 * Never use fallbackToDestructiveMigration — existing user data must survive
 * every upgrade. Downgrades are refused by [DatabaseGate] before Room opens.
 *
 * `MigrationRegistrationTest` fails the build if step 2 or 3 is forgotten.
 */
@Database(
    entities = [
        FavoriteEntity::class,
        PlaylistEntity::class,
        PlaylistItemEntity::class,
        ArtistEntity::class,
        AlbumEntity::class,
        FolderEntity::class,
        GenreEntity::class,
        SongEntity::class,
        SongGenreEntity::class,
        SongStatsEntity::class,
        PlayEventEntity::class,
        DailyStatsEntity::class,
        SyncStateEntity::class,
    ],
    version = 4,
    exportSchema = true,
)
abstract class RythmDatabase : RoomDatabase() {
    abstract fun favoriteDao(): FavoriteDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun libraryDao(): LibraryDao
    abstract fun statsDao(): StatsDao
    abstract fun syncStateDao(): SyncStateDao

    companion object {
        const val DATABASE_NAME = "rythm.db"
        const val VERSION = 4

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE playlist ADD COLUMN artworkUri TEXT")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE playlist ADD COLUMN description TEXT NOT NULL DEFAULT ''")
            }
        }

        /**
         * v3 -> v4: Phase A library mirror + play statistics.
         *
         * Only adds tables/columns. Legacy `favorite.songId` and
         * `playlist_item.songId` stay untouched; the new nullable `song_id`
         * columns are backfilled in the background after the first sync.
         */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `artist` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`name` TEXT NOT NULL, " +
                        "`name_sort` TEXT NOT NULL, " +
                        "`name_letter` TEXT NOT NULL, " +
                        "`song_count` INTEGER NOT NULL, " +
                        "`album_count` INTEGER NOT NULL, " +
                        "`art_state` INTEGER NOT NULL)",
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_artist_name_sort` ON `artist` (`name_sort`)",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `album` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`title` TEXT NOT NULL, " +
                        "`title_sort` TEXT NOT NULL, " +
                        "`title_letter` TEXT NOT NULL, " +
                        "`album_artist_id` INTEGER, " +
                        "`year` INTEGER, " +
                        "`song_count` INTEGER NOT NULL, " +
                        "`total_duration_ms` INTEGER NOT NULL, " +
                        "`art_state` INTEGER NOT NULL, " +
                        "`media_store_album_id` INTEGER)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_album_title_album_artist_id_year` " +
                        "ON `album` (`title`, `album_artist_id`, `year`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_album_media_store_album_id` " +
                        "ON `album` (`media_store_album_id`)",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `folder` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`relative_path` TEXT NOT NULL, " +
                        "`name` TEXT NOT NULL, " +
                        "`song_count` INTEGER NOT NULL, " +
                        "`excluded` INTEGER NOT NULL)",
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_folder_relative_path` ON `folder` (`relative_path`)",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `genre` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`name` TEXT NOT NULL, " +
                        "`name_sort` TEXT NOT NULL)",
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_genre_name_sort` ON `genre` (`name_sort`)",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `song` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`media_store_id` INTEGER NOT NULL, " +
                        "`volume_name` TEXT NOT NULL, " +
                        "`stable_key` TEXT NOT NULL, " +
                        "`relative_path` TEXT NOT NULL, " +
                        "`display_name` TEXT NOT NULL, " +
                        "`folder_id` INTEGER NOT NULL, " +
                        "`title` TEXT NOT NULL, " +
                        "`title_sort` TEXT NOT NULL, " +
                        "`title_letter` TEXT NOT NULL, " +
                        "`artist_id` INTEGER NOT NULL, " +
                        "`album_id` INTEGER NOT NULL, " +
                        "`album_artist_id` INTEGER, " +
                        "`artist_name` TEXT NOT NULL, " +
                        "`album_title` TEXT NOT NULL, " +
                        "`track_no` INTEGER NOT NULL, " +
                        "`disc_no` INTEGER NOT NULL, " +
                        "`year` INTEGER, " +
                        "`duration_ms` INTEGER NOT NULL, " +
                        "`size_bytes` INTEGER NOT NULL, " +
                        "`mime_type` TEXT NOT NULL, " +
                        "`bitrate_kbps` INTEGER, " +
                        "`sample_rate_hz` INTEGER, " +
                        "`bit_depth` INTEGER, " +
                        "`tech_scanned` INTEGER NOT NULL, " +
                        "`kind` INTEGER NOT NULL, " +
                        "`date_added` INTEGER NOT NULL, " +
                        "`date_modified` INTEGER, " +
                        "`first_seen_at` INTEGER NOT NULL, " +
                        "`art_state` INTEGER NOT NULL, " +
                        "`is_available` INTEGER NOT NULL, " +
                        "`missing_since` INTEGER, " +
                        "`is_hidden` INTEGER NOT NULL, " +
                        "`is_visible` INTEGER NOT NULL, " +
                        "FOREIGN KEY(`folder_id`) REFERENCES `folder`(`id`) ON UPDATE NO ACTION ON DELETE NO ACTION, " +
                        "FOREIGN KEY(`artist_id`) REFERENCES `artist`(`id`) ON UPDATE NO ACTION ON DELETE NO ACTION, " +
                        "FOREIGN KEY(`album_id`) REFERENCES `album`(`id`) ON UPDATE NO ACTION ON DELETE NO ACTION)",
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_song_volume_name_media_store_id` " +
                        "ON `song` (`volume_name`, `media_store_id`)",
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_song_stable_key` ON `song` (`stable_key`)")
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_song_is_visible_title_sort` ON `song` (`is_visible`, `title_sort`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_song_is_visible_artist_name_album_title_disc_no_track_no` " +
                        "ON `song` (`is_visible`, `artist_name`, `album_title`, `disc_no`, `track_no`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_song_album_id_disc_no_track_no` " +
                        "ON `song` (`album_id`, `disc_no`, `track_no`)",
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_song_artist_id` ON `song` (`artist_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_song_folder_id` ON `song` (`folder_id`)")
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_song_is_visible_date_added` ON `song` (`is_visible`, `date_added`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_song_is_visible_title_letter_title_sort` " +
                        "ON `song` (`is_visible`, `title_letter`, `title_sort`)",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `song_genre` (" +
                        "`song_id` INTEGER NOT NULL, " +
                        "`genre_id` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`song_id`, `genre_id`), " +
                        "FOREIGN KEY(`song_id`) REFERENCES `song`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE, " +
                        "FOREIGN KEY(`genre_id`) REFERENCES `genre`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_song_genre_genre_id` ON `song_genre` (`genre_id`)",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `song_stats` (" +
                        "`song_id` INTEGER NOT NULL, " +
                        "`play_count` INTEGER NOT NULL, " +
                        "`skip_count` INTEGER NOT NULL, " +
                        "`total_listened_ms` INTEGER NOT NULL, " +
                        "`first_played_at` INTEGER, " +
                        "`last_played_at` INTEGER, " +
                        "`last_skipped_at` INTEGER, " +
                        "`rating` INTEGER, " +
                        "`liked_at` INTEGER, " +
                        "`resume_position_ms` INTEGER, " +
                        "`resume_updated_at` INTEGER, " +
                        "PRIMARY KEY(`song_id`), " +
                        "FOREIGN KEY(`song_id`) REFERENCES `song`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)",
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_song_stats_play_count` ON `song_stats` (`play_count`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_song_stats_last_played_at` ON `song_stats` (`last_played_at`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_song_stats_skip_count` ON `song_stats` (`skip_count`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_song_stats_rating` ON `song_stats` (`rating`)")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `play_event` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`song_id` INTEGER NOT NULL, " +
                        "`started_at` INTEGER NOT NULL, " +
                        "`listened_ms` INTEGER NOT NULL, " +
                        "`song_duration_ms` INTEGER NOT NULL, " +
                        "`counted` INTEGER NOT NULL, " +
                        "`end_reason` TEXT, " +
                        "`source_type` TEXT, " +
                        "`source_id` INTEGER, " +
                        "`output_category` TEXT, " +
                        "`day` INTEGER NOT NULL, " +
                        "`hour` INTEGER NOT NULL, " +
                        "`finalized` INTEGER NOT NULL, " +
                        "FOREIGN KEY(`song_id`) REFERENCES `song`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_play_event_song_id_started_at` ON `play_event` (`song_id`, `started_at`)",
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_play_event_started_at` ON `play_event` (`started_at`)")
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_play_event_counted_day_song_id` ON `play_event` (`counted`, `day`, `song_id`)",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `daily_stats` (" +
                        "`day` INTEGER NOT NULL, " +
                        "`song_id` INTEGER NOT NULL, " +
                        "`plays` INTEGER NOT NULL, " +
                        "`skips` INTEGER NOT NULL, " +
                        "`listened_ms` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`day`, `song_id`), " +
                        "FOREIGN KEY(`song_id`) REFERENCES `song`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)",
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_daily_stats_song_id` ON `daily_stats` (`song_id`)")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `sync_state` (" +
                        "`key` TEXT NOT NULL, " +
                        "`value` TEXT NOT NULL, " +
                        "PRIMARY KEY(`key`))",
                )
                db.execSQL("ALTER TABLE `favorite` ADD COLUMN `song_id` INTEGER")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_favorite_song_id` ON `favorite` (`song_id`)")
                db.execSQL("ALTER TABLE `playlist_item` ADD COLUMN `song_id` INTEGER")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_playlist_item_song_id` ON `playlist_item` (`song_id`)")
            }
        }

        /**
         * Every migration from version 1 up to the current DB version, in order.
         */
        val ALL_MIGRATIONS: Array<Migration> = arrayOf(
            MIGRATION_1_2,
            MIGRATION_2_3,
            MIGRATION_3_4,
        )
    }
}
