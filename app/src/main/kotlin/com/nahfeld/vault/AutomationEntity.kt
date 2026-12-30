package com.nahfeld.vault

import androidx.room.Entity
import androidx.room.PrimaryKey

/** An action chain that an automation tag refers to by [id]. */
@Entity(tableName = "automations")
data class AutomationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** The ordered actions as a JSON array. */
    val actions: String,
)
