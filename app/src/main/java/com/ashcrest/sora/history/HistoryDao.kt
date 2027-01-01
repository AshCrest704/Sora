package com.ashcrest.sora.history

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface HistoryDao {

    @Query("SELECT * FROM browser_history ORDER BY visitedAt DESC")
    fun observeAll(): Flow<List<BrowserHistory>>

    @Query("SELECT * FROM browser_history WHERE url = :url LIMIT 1")
    suspend fun findByUrl(url: String): BrowserHistory?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: BrowserHistory): Long

    @Query("DELETE FROM browser_history WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM browser_history")
    suspend fun clear()
}
