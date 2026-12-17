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
 * every upgrade.
 *
 * `MigrationRegistrationTest` fails the build if step 2 or 3 is forgotten.
 */
@Database(
    entities = [
        FavoriteEntity::class,
        PlaylistEntity::class,
        PlaylistItemEntity::class,
    ],
    version = 3,
    exportSchema = true,
)
abstract class RythmDatabase : RoomDatabase() {
    abstract fun favoriteDao(): FavoriteDao
    abstract fun playlistDao(): PlaylistDao

    companion object {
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
         * Every migration from version 1 up to the current DB version, in order.
         *
         * RULE: whenever you bump `version =` on the @Database annotation, you MUST:
         *   1. Add a new MIGRATION_x_y object above.
         *   2. Append it to ALL_MIGRATIONS below.
         *   3. Commit the generated schema JSON under app/schemas/.
         *   4. Run ./gradlew :app:testDebugUnitTest --tests "*MigrationTest*" and confirm green.
         */
        val ALL_MIGRATIONS: Array<Migration> = arrayOf(
            MIGRATION_1_2,
            MIGRATION_2_3,
        )
    }
}
