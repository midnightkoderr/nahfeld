package com.nahfeld.vault

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AutomationDao {
    @Query("SELECT * FROM automations ORDER BY name")
    fun observe(): Flow<List<AutomationEntity>>

    @Query("SELECT * FROM automations")
    suspend fun all(): List<AutomationEntity>

    @Query("SELECT * FROM automations WHERE id = :id")
    suspend fun get(id: Long): AutomationEntity?

    @Insert
    suspend fun insert(automation: AutomationEntity): Long

    @Update
    suspend fun update(automation: AutomationEntity)

    @Delete
    suspend fun delete(automation: AutomationEntity)
}
