package com.ashcrest.sora

import android.app.Application
import androidx.room.Room
import com.ashcrest.sora.bookmarks.BookmarkRepository
import com.ashcrest.sora.data.SoraMigrations
import com.ashcrest.sora.data.SoraDatabase
import com.ashcrest.sora.data.preferences.SoraPreferences
import com.ashcrest.sora.downloads.DownloadRepository
import com.ashcrest.sora.history.HistoryRepository
import com.ashcrest.sora.scripts.GMValueStore
import com.ashcrest.sora.scripts.SharedPreferencesGMValueStore
import com.ashcrest.sora.scripts.UserScriptRepository
import com.ashcrest.sora.wallpaper.BingWallpaperRepository

class SoraApplication : Application() {

    lateinit var database: SoraDatabase
        private set
    lateinit var preferences: SoraPreferences
        private set
    lateinit var bookmarkRepository: BookmarkRepository
        private set
    lateinit var historyRepository: HistoryRepository
        private set
    lateinit var downloadRepository: DownloadRepository
        private set
    lateinit var userScriptRepository: UserScriptRepository
        private set
    lateinit var wallpaperRepository: BingWallpaperRepository
        private set
    lateinit var gmValueStore: GMValueStore
        private set

    override fun onCreate() {
        super.onCreate()
        database = Room.databaseBuilder(this, SoraDatabase::class.java, "sora.db")
            .addMigrations(SoraMigrations.MIGRATION_1_2)
            .build()
        preferences = SoraPreferences(this)
        bookmarkRepository = BookmarkRepository(database.bookmarkDao())
        historyRepository = HistoryRepository(database.historyDao())
        downloadRepository = DownloadRepository(database.downloadDao())
        userScriptRepository = UserScriptRepository(database.userScriptDao())
        wallpaperRepository = BingWallpaperRepository(this)
        gmValueStore = SharedPreferencesGMValueStore(this)
    }
}
