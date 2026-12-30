package com.nahfeld.vault

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

// Once a version is released, every schema change needs a new version and a migration.
@Database(entities = [TagEntity::class, AutomationEntity::class], version = 1, exportSchema = false)
abstract class VaultDatabase : RoomDatabase() {
    abstract fun tags(): TagDao
    abstract fun automations(): AutomationDao

    companion object {
        @Volatile
        private var instance: VaultDatabase? = null

        fun get(context: Context): VaultDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, VaultDatabase::class.java, "vault.db")
                .build()
                .also { instance = it }
        }
    }
}
