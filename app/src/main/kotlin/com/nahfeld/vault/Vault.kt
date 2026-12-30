package com.nahfeld.vault

import android.content.Context
import com.nahfeld.automation.Action
import com.nahfeld.automation.ActionCodec
import com.nahfeld.automation.ImageStore
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

sealed interface RestoreResult {
    data class Restored(val tags: Int, val automations: Int) : RestoreResult

    data object NeedsPassphrase : RestoreResult

    /** Not a backup, damaged, or from a newer version of the app. */
    data object Unusable : RestoreResult

    data object Unreadable : RestoreResult
}

/** Saved tags and automations. Changes are finished even if the user leaves the screen or the app. */
class Vault private constructor(context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val database = VaultDatabase.get(context)

    val images = ImageStore(context)
    val backups = BackupManager(context, scope, ::snapshot)
    val automations: Flow<List<AutomationEntity>> = database.automations().observe()

    fun tags(query: String): Flow<List<TagEntity>> = database.tags().observe(query.trim())

    fun tag(id: Long): Flow<TagEntity?> = database.tags().observe(id)

    suspend fun automation(key: String): AutomationEntity? = database.automations().get(key)

    /** Adds [tag] if its ID is 0, or else updates it. */
    fun save(tag: TagEntity) = change {
        if (tag.id == 0L) database.tags().insert(tag) else database.tags().update(tag)
    }

    fun delete(tag: TagEntity) = change { database.tags().delete(tag) }

    fun save(automation: AutomationEntity) = change {
        val automations = database.automations()
        if (automation.id == 0L) automations.insert(automation) else automations.update(automation)
        removeUnusedImages()
    }

    fun delete(automation: AutomationEntity) = change {
        database.automations().delete(automation)
        removeUnusedImages()
    }

    /** Adds what is missing. Entries that are already there stay as they are. */
    suspend fun restore(file: BackupFile, passphrase: String?): RestoreResult = scope.async {
        val content = try {
            backups.read(file, passphrase)
        } catch (_: WrongPassphraseException) {
            return@async RestoreResult.NeedsPassphrase
        } catch (_: IllegalArgumentException) {
            return@async RestoreResult.Unusable
        } catch (_: IOException) {
            return@async RestoreResult.Unreadable
        }
        val knownTags = database.tags().all().map { it.uid to it.savedAt }.toSet()
        val tags = content.tags.filter { (it.uid to it.savedAt) !in knownTags }
        val knownKeys = database.automations().all().map { it.key }.toSet()
        val automations = content.automations.filter { it.key !in knownKeys }.distinctBy { it.key }
        try {
            imagesOf(automations).forEach { name -> content.images[name]?.let { images.put(name, it) } }
        } catch (_: IOException) {
            return@async RestoreResult.Unreadable
        }
        database.tags().insertAll(tags)
        database.automations().insertAll(automations)
        backups.onVaultChanged()
        RestoreResult.Restored(tags.size, automations.size)
    }.await()

    private fun change(block: suspend () -> Unit) {
        scope.launch {
            block()
            backups.onVaultChanged()
        }
    }

    private suspend fun removeUnusedImages() = images.retain(imagesOf(database.automations().all()))

    private suspend fun snapshot(): BackupContent {
        val automations = database.automations().all()
        return BackupContent(
            System.currentTimeMillis(),
            database.tags().all(),
            automations,
            imagesOf(automations).mapNotNull { name -> images.read(name)?.let { name to it } }.toMap(),
        )
    }

    private fun imagesOf(automations: List<AutomationEntity>): Set<String> = automations
        .flatMap { ActionCodec.decode(it.actions) }
        .filterIsInstance<Action.ShowImage>()
        .map { it.image }
        .toSet()

    companion object {
        @Volatile
        private var instance: Vault? = null

        fun get(context: Context): Vault = instance ?: synchronized(this) {
            instance ?: Vault(context.applicationContext).also { instance = it }
        }
    }
}
