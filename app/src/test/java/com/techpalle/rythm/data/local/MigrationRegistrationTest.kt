package com.techpalle.rythm.data.local

import androidx.room.Database
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MigrationRegistrationTest {
    @Test
    fun allVersionStepsHaveARegisteredMigration() {
        val migrations = RythmDatabase.ALL_MIGRATIONS.toList()
        assertTrue("ALL_MIGRATIONS must not be empty.", migrations.isNotEmpty())

        val actual = migrations.map { it.startVersion to it.endVersion }
        val dbVersion = migrations.maxOf { it.endVersion }
        val expected = (1 until dbVersion).map { it to it + 1 }

        val missing = expected.toSet() - actual.toSet()
        val extra = actual.toSet() - expected.toSet()
        assertTrue(
            "Missing migrations: $missing. Add the Migration object(s) in RythmDatabase " +
                "and append them to ALL_MIGRATIONS.",
            missing.isEmpty(),
        )
        assertTrue(
            "Unexpected migrations registered: $extra. ALL_MIGRATIONS must contain exactly " +
                "one migration per version step from 1 to $dbVersion.",
            extra.isEmpty(),
        )
        assertEquals(
            "ALL_MIGRATIONS must be in order and contain exactly one step per version.",
            expected,
            actual,
        )

        // If the @Database annotation is visible at runtime, ensure it matches.
        val annotatedVersion = RythmDatabase::class.java
            .getAnnotation(Database::class.java)?.version
        if (annotatedVersion != null) {
            assertEquals(
                "ALL_MIGRATIONS end version must match @Database(version). " +
                    "Bump version/register migrations together.",
                annotatedVersion,
                dbVersion,
            )
        }
    }
}
