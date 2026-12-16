package com.hyperbrowser.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        BookmarkEntity::class,
        BookmarkFolderEntity::class,
        HistoryEntity::class,
        DownloadEntity::class,
        ShortcutEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class HyperDatabase : RoomDatabase() {
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun folderDao(): BookmarkFolderDao
    abstract fun historyDao(): HistoryDao
    abstract fun downloadDao(): DownloadDao
    abstract fun shortcutDao(): ShortcutDao

    companion object {
        @Volatile
        private var instance: HyperDatabase? = null

        fun get(context: Context): HyperDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    HyperDatabase::class.java,
                    "hyper_browser.db"
                ).fallbackToDestructiveMigration().build().also { instance = it }
            }
    }
}
