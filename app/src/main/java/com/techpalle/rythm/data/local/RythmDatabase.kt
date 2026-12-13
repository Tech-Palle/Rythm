package com.techpalle.rythm.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

/**
 * Version 1 is the first release. Every future schema change gets a real
 * Migration object; fallbackToDestructiveMigration is never used.
 */
@Database(
    entities = [
        FavoriteEntity::class,
        PlaylistEntity::class,
        PlaylistItemEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class RythmDatabase : RoomDatabase() {
    abstract fun favoriteDao(): FavoriteDao
    abstract fun playlistDao(): PlaylistDao
}
