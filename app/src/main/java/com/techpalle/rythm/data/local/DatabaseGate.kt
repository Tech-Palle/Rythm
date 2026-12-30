package com.techpalle.rythm.data.local

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import android.util.Log
import androidx.room.Room
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

/** Result of the safe-open gate. */
sealed interface DatabaseState {
    /** Backup/verification is running. UI shows a loading state. */
    data object Opening : DatabaseState

    /** Room opened, integrity verified and legacy rows accounted for. */
    data class Ready(val database: RythmDatabase) : DatabaseState

    /**
     * Opening failed safely: the original database files were never deleted
     * or recreated. [backupPath] is the pre-migration copy kept on disk.
     */
    data class Failed(val message: String, val backupPath: String?) : DatabaseState
}

/**
 * Safe-open gate for [RythmDatabase]:
 *
 * 1. Copy the database (+ WAL + SHM) to `filesDir/db_backup/rythm-backup-<ts>/`
 *    before Room touches it. The backup is kept forever (never auto-deleted).
 * 2. Read `PRAGMA user_version` from a staged copy. A newer version than this
 *    build understands is a downgrade: refuse and leave everything untouched.
 * 3. Open with the full migration chain (no destructive fallback).
 * 4. Verify `PRAGMA integrity_check` and that the legacy tables
 *    (`favorite`, `playlist`, `playlist_item`) kept every row. Only then is a
 *    `verified` marker written into the backup folder.
 * 5. On any failure the original files are left alone; the UI shows a
 *    recoverable error with a Retry button and the backup path.
 */
class DatabaseHolder(
    context: Context,
    ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + ioDispatcher)
    private val _state = MutableStateFlow<DatabaseState>(DatabaseState.Opening)
    val state: StateFlow<DatabaseState> = _state.asStateFlow()

    private var openJob: Job? = null

    /** Only valid while [state] is [DatabaseState.Ready]. */
    val database: RythmDatabase?
        get() = (_state.value as? DatabaseState.Ready)?.database

    fun open() {
        if (openJob?.isActive == true) return
        if (_state.value is DatabaseState.Ready) return
        _state.value = DatabaseState.Opening
        openJob = scope.launch { runCatching { openInternal() } }
    }

    /** User-initiated retry after [DatabaseState.Failed]. */
    fun retry() {
        if (_state.value is DatabaseState.Opening) return
        openJob?.cancel()
        openJob = null
        open()
    }

    private fun openInternal() {
        val dbFile = appContext.getDatabasePath(RythmDatabase.DATABASE_NAME)
        val hadExistingDatabase = dbFile.exists() && dbFile.length() > 0
        var backupDir: File? = null
        try {
            if (hadExistingDatabase) {
                // Read the version from a throwaway staged copy first so the real
                // database files (including -wal/-shm) are never touched before the
                // downgrade check and, when a migration is needed, the backup exists.
                val existingVersion = readUserVersionFromLive(dbFile)
                Log.d(TAG, "existing userVersion=$existingVersion")
                when {
                    existingVersion > RythmDatabase.VERSION -> {
                        backupDir = createBackup(dbFile)
                        fail(
                            "This library was saved by a newer version of Rythm " +
                                "(database v$existingVersion). Install the newer app version to keep your data safe.",
                            backupDir,
                        )
                        return
                    }
                    existingVersion in 1 until RythmDatabase.VERSION -> {
                        // Mandatory pre-migration backup (db + WAL + SHM), kept forever.
                        backupDir = createBackup(dbFile)
                        Log.d(TAG, "pre-migration backup=${backupDir.absolutePath} userVersion=$existingVersion")
                    }
                }

                val db = buildRoom()
                db.openHelper.writableDatabase // force open + migrations on IO
                checkIntegrity(db.openHelper.writableDatabase)
                if (backupDir != null) {
                    verifyLegacyRows(backupDir, db.openHelper.writableDatabase)
                    File(backupDir, "verified").writeText(
                        "verified_at=${System.currentTimeMillis()}\n" +
                            "from_version=${existingVersion}\n" +
                            "to_version=${RythmDatabase.VERSION}\n",
                    )
                }
                _state.value = DatabaseState.Ready(db)
                Log.d(TAG, "database ready version=${RythmDatabase.VERSION}")
                return
            }

            // Fresh install: no user data exists yet, Room creates the schema.
            val db = buildRoom()
            db.openHelper.writableDatabase
            checkIntegrity(db.openHelper.writableDatabase)
            _state.value = DatabaseState.Ready(db)
            Log.d(TAG, "fresh database created version=${RythmDatabase.VERSION}")
        } catch (t: Throwable) {
            Log.e(TAG, "database open failed safely; original files untouched", t)
            if (hadExistingDatabase && backupDir == null) {
                // No migration ran, but keep a copy of the current files so the
                // user can still recover manually if the corruption is real.
                backupDir = runCatching { createBackup(dbFile) }.getOrNull()
            }
            fail(
                "Rythm couldn't safely open your library data. " +
                    "Your music files and saved lists were not deleted. " +
                    "You can retry; a backup copy was kept.",
                backupDir,
            )
        }
    }

    private fun buildRoom(): RythmDatabase = Room.databaseBuilder(
        appContext,
        RythmDatabase::class.java,
        RythmDatabase.DATABASE_NAME,
    )
        .addMigrations(*RythmDatabase.ALL_MIGRATIONS)
        .build()

    private fun fail(message: String, backupDir: File?) {
        _state.value = DatabaseState.Failed(message, backupDir?.absolutePath)
    }

    private fun createBackup(dbFile: File): File {
        val stamp = System.currentTimeMillis()
        val dir = File(appContext.filesDir, "db_backup/rythm-backup-$stamp")
        dir.mkdirs()
        for (suffix in listOf("", "-wal", "-shm")) {
            val source = File(dbFile.absolutePath + suffix)
            if (source.exists()) {
                source.copyTo(File(dir, source.name), overwrite = true)
            }
        }
        return dir
    }

    /**
     * Reads the schema version from a staged copy so SQLite never touches the
     * user's real files (including -wal/-shm) during the downgrade check.
     */
    private fun readUserVersionFromLive(dbFile: File): Int {
        val stageDir = File(appContext.cacheDir, "db_stage_${System.currentTimeMillis()}")
        stageDir.mkdirs()
        try {
            for (suffix in listOf("", "-wal", "-shm")) {
                val source = File(dbFile.absolutePath + suffix)
                if (source.exists()) {
                    source.copyTo(File(stageDir, source.name), overwrite = true)
                }
            }
            val staged = File(stageDir, RythmDatabase.DATABASE_NAME)
            if (!staged.exists()) return 0
            // Read-write on the throwaway staged copy so SQLite can replay a WAL
            // left by an unclean shutdown; the user's real files stay untouched.
            val db = SQLiteDatabase.openDatabase(
                staged.absolutePath,
                null,
                SQLiteDatabase.OPEN_READWRITE,
            )
            return try {
                db.version
            } finally {
                db.close()
            }
        } finally {
            stageDir.deleteRecursively()
        }
    }

    private fun checkIntegrity(db: SupportSQLiteDatabase) {
        db.query("PRAGMA integrity_check").use { cursor ->
            if (!cursor.moveToFirst()) error("integrity_check returned no rows")
            val result = cursor.getString(0)
            if (!result.equals("ok", ignoreCase = true)) {
                error("integrity_check failed: $result")
            }
        }
    }

    private fun verifyLegacyRows(backupDir: File, migrated: SupportSQLiteDatabase) {
        val stageDir = File(appContext.cacheDir, "db_verify_${System.currentTimeMillis()}")
        stageDir.mkdirs()
        try {
            backupDir.listFiles()?.forEach { file ->
                if (file.name == "rythm.db" || file.name == "rythm.db-wal" || file.name == "rythm.db-shm") {
                    file.copyTo(File(stageDir, file.name), overwrite = true)
                }
            }
            val staged = File(stageDir, RythmDatabase.DATABASE_NAME)
            val before = SQLiteDatabase.openDatabase(
                staged.absolutePath,
                null,
                SQLiteDatabase.OPEN_READWRITE,
            )
            try {
                for (table in LEGACY_TABLES) {
                    val oldCount = countRows(before, table)
                    val newCount = countRows(migrated, table)
                    if (oldCount != newCount) {
                        error("$table row count changed during migration: $oldCount -> $newCount")
                    }
                }
            } finally {
                before.close()
            }
        } finally {
            stageDir.deleteRecursively()
        }
    }

    private fun countRows(db: SQLiteDatabase, table: String): Long {
        db.rawQuery("SELECT COUNT(*) FROM `$table`", null).use { cursor ->
            return if (cursor.moveToFirst()) cursor.getLong(0) else 0L
        }
    }

    private fun countRows(db: SupportSQLiteDatabase, table: String): Long {
        db.query("SELECT COUNT(*) FROM `$table`").use { cursor ->
            return if (cursor.moveToFirst()) cursor.getLong(0) else 0L
        }
    }

    private companion object {
        const val TAG = "RythmDatabaseGate"
        val LEGACY_TABLES = listOf("favorite", "playlist", "playlist_item")
    }
}
