package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface KeyboardDao {
    @Query("SELECT * FROM keyboards ORDER BY sortOrder ASC, updatedAt ASC")
    fun observeAll(): Flow<List<KeyboardEntity>>

    @Query("SELECT * FROM keyboards WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): KeyboardEntity?

    @Query("SELECT COUNT(*) FROM keyboards")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: KeyboardEntity)

    @Update
    suspend fun update(entity: KeyboardEntity)

    @Query("DELETE FROM keyboards WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("SELECT COALESCE(MAX(sortOrder), 0) FROM keyboards")
    suspend fun maxSortOrder(): Int
}
