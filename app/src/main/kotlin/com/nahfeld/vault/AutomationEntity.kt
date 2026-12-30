package com.nahfeld.vault

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** An action chain that an automation tag refers to by [key]. */
@Entity(tableName = "automations", indices = [Index("key", unique = true)])
data class AutomationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** Random, see AutomationTrigger. */
    val key: String,
    val name: String,
    /** The ordered actions as a JSON array, see ActionCodec. */
    val actions: String,
)
