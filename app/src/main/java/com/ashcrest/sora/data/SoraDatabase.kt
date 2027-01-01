package com.ashcrest.sora.data

import androidx.room.Database
import androidx.room.migration.Migration
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.sqlite.db.SupportSQLiteDatabase
import com.ashcrest.sora.bookmarks.Bookmark
import com.ashcrest.sora.bookmarks.BookmarkDao
import com.ashcrest.sora.downloads.DownloadDao
import com.ashcrest.sora.downloads.DownloadRecord
import com.ashcrest.sora.history.BrowserHistory
import com.ashcrest.sora.history.HistoryDao
import com.ashcrest.sora.scripts.UserScript
import com.ashcrest.sora.scripts.UserScriptDao

class StringListConverter {
    @TypeConverter
    fun fromList(value: List<String>): String = value.joinToString("\n")

    @TypeConverter
    fun toList(value: String): List<String> =
        if (value.isBlank()) emptyList() else value.split("\n")
}

@Database(
    entities = [Bookmark::class, BrowserHistory::class, DownloadRecord::class, UserScript::class],
    version = 2,
    exportSchema = true,
)
@TypeConverters(StringListConverter::class)
abstract class SoraDatabase : RoomDatabase() {
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun historyDao(): HistoryDao
    abstract fun downloadDao(): DownloadDao
    abstract fun userScriptDao(): UserScriptDao
}

object SoraMigrations {
    val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE downloads ADD COLUMN downloadedBytes INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE downloads ADD COLUMN downloadId INTEGER")
            db.execSQL("ALTER TABLE downloads ADD COLUMN failureReason TEXT")
            db.execSQL("ALTER TABLE downloads ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE user_scripts ADD COLUMN requireUrls TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE user_scripts ADD COLUMN updateUrl TEXT")
        }
    }
}
