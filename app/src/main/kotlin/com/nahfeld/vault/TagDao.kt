package com.nahfeld.vault

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TagDao {
    /** Newest first. An empty [query] gives all tags. */
    @Query(
        "SELECT * FROM tags WHERE nickname LIKE '%' || :query || '%' OR folder LIKE '%' || :query || '%' " +
            "OR uid LIKE '%' || :query || '%' ORDER BY savedAt DESC",
    )
    fun observe(query: String = ""): Flow<List<TagEntity>>

    @Query("SELECT * FROM tags ORDER BY savedAt DESC")
    suspend fun all(): List<TagEntity>

    @Query("SELECT * FROM tags WHERE id = :id")
    fun observe(id: Long): Flow<TagEntity?>

    @Insert
    suspend fun insert(tag: TagEntity): Long

    @Insert
    suspend fun insertAll(tags: List<TagEntity>)

    @Update
    suspend fun update(tag: TagEntity)

    @Delete
    suspend fun delete(tag: TagEntity)
}
