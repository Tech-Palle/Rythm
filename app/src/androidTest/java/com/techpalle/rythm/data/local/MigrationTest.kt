package com.techpalle.rythm.data.local

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MigrationTest {
    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        RythmDatabase::class.java,
    )

    @Test
    fun migrateAllVersionsToLatest() {
        val migrations = RythmDatabase.ALL_MIGRATIONS.toList()
        val currentVersion = migrations.maxOf { it.endVersion }

        for (from in 1 until currentVersion) {
            val dbName = "migration-test-$from-to-$currentVersion"
            helper.createDatabase(dbName, from).apply {
                // Insert one row per table that exists at version `from`.
                // v1 schema: favorites(songId, addedAt), playlist(id, name, createdAt, sortOrder),
                // playlist_item(playlistId, songId, position).
                execSQL("INSERT INTO favorites(songId, addedAt) VALUES (1, 1000)")
                execSQL(
                    "INSERT INTO playlist(id, name, createdAt, sortOrder) VALUES (1, 'Test', 1000, 0)",
                )
                execSQL(
                    "INSERT INTO playlist_item(playlistId, songId, position) VALUES (1, 1, 0)",
                )
                close()
            }

            helper.runMigrationsAndValidate(
                dbName,
                currentVersion,
                true,
                *RythmDatabase.ALL_MIGRATIONS,
            )
        }
    }
}
