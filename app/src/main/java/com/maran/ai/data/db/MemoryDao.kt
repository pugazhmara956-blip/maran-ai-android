package com.maran.ai.data.db

import androidx.room.*
import com.maran.ai.data.model.Memory
import kotlinx.coroutines.flow.Flow

@Dao
interface MemoryDao {

    @Query("SELECT * FROM memories ORDER BY created_at DESC")
    fun getAllMemories(): Flow<List<Memory>>

    @Query("SELECT * FROM memories WHERE content LIKE '%' || :query || '%' OR category LIKE '%' || :query || '%' ORDER BY created_at DESC")
    fun searchMemories(query: String): Flow<List<Memory>>

    @Query("SELECT * FROM memories WHERE category = :category ORDER BY created_at DESC")
    fun getMemoriesByCategory(category: String): Flow<List<Memory>>

    @Query("SELECT * FROM memories ORDER BY created_at DESC")
    suspend fun getAllMemoriesSync(): List<Memory>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMemory(memory: Memory): Long

    @Delete
    suspend fun deleteMemory(memory: Memory)

    @Query("DELETE FROM memories WHERE id = :id")
    suspend fun deleteMemoryById(id: Long)
}
