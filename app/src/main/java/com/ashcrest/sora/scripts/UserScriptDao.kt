package com.ashcrest.sora.scripts

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface UserScriptDao {

    @Query("SELECT * FROM user_scripts ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<UserScript>>

    @Query("SELECT * FROM user_scripts WHERE enabled = 1")
    suspend fun getEnabled(): List<UserScript>

    @Query("SELECT * FROM user_scripts WHERE id = :id")
    suspend fun getById(id: Long): UserScript?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(script: UserScript): Long

    @Update
    suspend fun update(script: UserScript)

    @Query("DELETE FROM user_scripts WHERE id = :id")
    suspend fun deleteById(id: Long)
}
