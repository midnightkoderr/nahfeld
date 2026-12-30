package com.nahfeld.vault

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.edit
import androidx.core.net.toUri
import java.io.IOException
import java.security.GeneralSecurityException
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

enum class BackupProblem {
    /** The folder is gone, full, or not accessible any more. */
    FOLDER,

    /** The stored passphrase can't be read. Nothing is written then, and never without encryption. */
    PASSPHRASE,
}

/** @property lastBackup milliseconds since the epoch */
data class BackupState(
    val folder: Uri? = null,
    val folderName: String? = null,
    val automatic: Boolean = true,
    val encrypted: Boolean = false,
    val lastBackup: Long? = null,
    val problem: BackupProblem? = null,
)

/**
 * Writes backups to the folder that the user picked, and reads them.
 *
 * @param scope outlives the screens, so that a backup is finished when the user leaves the app
 * @param snapshot everything that belongs in a backup
 */
class BackupManager internal constructor(
    private val context: Context,
    private val scope: CoroutineScope,
    private val snapshot: suspend () -> BackupContent,
) {
    private val preferences = context.getSharedPreferences("backup", Context.MODE_PRIVATE)
    private val passphrases = PassphraseStore(preferences)
    private val mutex = Mutex()
    private val outdated = AtomicBoolean()

    private val current = MutableStateFlow(
        BackupState(
            folder = preferences.getString("folder", null)?.toUri(),
            folderName = preferences.getString("folder_name", null),
            automatic = preferences.getBoolean("automatic", true),
            encrypted = passphrases.isSet,
            lastBackup = preferences.getLong("last", 0).takeIf { it != 0L },
        ),
    )
    val state: StateFlow<BackupState> = current.asStateFlow()

    /** Call this after every change of the vault. Changes in quick succession share one backup. */
    fun onVaultChanged() {
        outdated.set(true)
        scope.launch {
            mutex.withLock {
                if (current.value.automatic && current.value.folder != null && outdated.getAndSet(false)) {
                    write(AUTOMATIC_NAME)
                }
            }
        }
    }

    fun setAutomatic(automatic: Boolean) {
        preferences.edit { putBoolean("automatic", automatic) }
        current.update { it.copy(automatic = automatic) }
        if (automatic) onVaultChanged()
    }

    /** Null turns encryption off. */
    suspend fun setPassphrase(passphrase: String?) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val problem = try {
                passphrases.save(passphrase)
                null
            } catch (_: GeneralSecurityException) {
                BackupProblem.PASSPHRASE
            }
            current.update { it.copy(encrypted = passphrases.isSet, problem = problem) }
        }
        onVaultChanged()
    }

    /**
     * Uses [tree] from now on. An automatic backup that is already there, maybe from another phone, is
     * copied to a file of its own first, because the next automatic backup replaces it.
     *
     * @return that copy, or null if there was no backup or the folder can't be used
     */
    suspend fun chooseFolder(tree: Uri): BackupFile? = withContext(Dispatchers.IO) {
        val copy = mutex.withLock {
            val old = current.value.folder
            if (tree == old && current.value.problem == null) return@withContext null
            try {
                context.contentResolver.takePersistableUriPermission(tree, PERMISSIONS)
                val folder = BackupFolder(context, tree)
                val existing = if (tree == old) null else folder.backups().find { it.name == AUTOMATIC_NAME }
                val copyName = "nahfeld-backup-${timestamp()}-found.json"
                if (existing != null) folder.write(copyName, folder.read(existing))
                val name = folder.name
                preferences.edit {
                    putString("folder", tree.toString())
                    putString("folder_name", name)
                }
                current.update { it.copy(folder = tree, folderName = name, problem = null) }
                if (old != null && old != tree) release(old)
                if (existing == null) null else folder.backups().find { it.name == copyName }
            } catch (_: IOException) {
                current.update { it.copy(problem = BackupProblem.FOLDER) }
                return@withContext null
            } catch (_: SecurityException) {
                current.update { it.copy(problem = BackupProblem.FOLDER) }
                return@withContext null
            }
        }
        onVaultChanged()
        copy
    }

    /** Writes a file with the date in its name, which later backups leave alone. */
    suspend fun backUpNow(): Boolean = withContext(Dispatchers.IO) {
        mutex.withLock { write("nahfeld-backup-${timestamp()}.json") }
    }

    /** The files in the folder, newest first, or null if it can't be read. */
    suspend fun files(): List<BackupFile>? = withContext(Dispatchers.IO) {
        try {
            current.value.folder?.let { BackupFolder(context, it).backups() }
        } catch (_: IOException) {
            current.update { it.copy(problem = BackupProblem.FOLDER) }
            null
        }
    }

    /**
     * @param passphrase null to try the stored one
     * @throws IOException if the file can't be read
     * @throws IllegalArgumentException if it is not a usable backup
     * @throws WrongPassphraseException if it needs another passphrase
     */
    internal suspend fun read(file: BackupFile, passphrase: String?): BackupContent = withContext(Dispatchers.IO) {
        val folder = current.value.folder ?: throw IOException("No folder")
        val known = passphrase ?: try {
            passphrases.load()
        } catch (_: GeneralSecurityException) {
            null
        }
        BackupCodec.decode(BackupFolder(context, folder).read(file), known)
    }

    /** Call this with the lock held. */
    private suspend fun write(name: String): Boolean {
        val folder = current.value.folder ?: return false
        val problem = try {
            BackupFolder(context, folder).write(name, BackupCodec.encode(snapshot(), passphrases.load()))
            null
        } catch (_: IOException) {
            BackupProblem.FOLDER
        } catch (_: GeneralSecurityException) {
            BackupProblem.PASSPHRASE
        }
        if (problem == null) {
            val now = System.currentTimeMillis()
            preferences.edit { putLong("last", now) }
            current.update { it.copy(lastBackup = now, problem = null) }
        } else {
            current.update { it.copy(problem = problem) }
        }
        return problem == null
    }

    private fun release(tree: Uri) {
        try {
            context.contentResolver.releasePersistableUriPermission(tree, PERMISSIONS)
        } catch (_: SecurityException) {
            // Already taken away.
        }
    }

    private fun timestamp(): String = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"))

    private companion object {
        const val AUTOMATIC_NAME = "nahfeld-backup.json"
        const val PERMISSIONS = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
    }
}
