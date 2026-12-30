package com.nahfeld.vault

import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import java.io.ByteArrayOutputStream
import java.io.FileNotFoundException
import java.io.IOException
import java.io.InputStream

/** A file in the backup folder. [modified] is in milliseconds since the epoch, or 0 if unknown. */
class BackupFile(val uri: Uri, val name: String, val modified: Long)

/**
 * A folder that the user picked. All functions block, and throw [IOException] if the folder is gone or
 * the permission was taken away.
 */
internal class BackupFolder(context: Context, tree: Uri) {
    private val resolver = context.contentResolver
    private val folder = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
    private val children =
        DocumentsContract.buildChildDocumentsUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))

    val name: String?
        get() = query(folder, arrayOf(Document.COLUMN_DISPLAY_NAME)) { it.getString(0) }.firstOrNull()

    /** The JSON files, newest first. */
    fun backups(): List<BackupFile> =
        query(
            children,
            arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_LAST_MODIFIED),
        ) { row ->
            BackupFile(
                DocumentsContract.buildDocumentUriUsingTree(folder, row.getString(0)),
                row.getString(1).orEmpty(),
                if (row.isNull(2)) 0 else row.getLong(2),
            )
        }.filter { it.name.endsWith(".json", ignoreCase = true) }.sortedByDescending { it.modified }

    fun read(file: BackupFile): ByteArray = checked {
        val stream = resolver.openInputStream(file.uri) ?: throw FileNotFoundException(file.name)
        val bytes = stream.use { it.readUpTo(MAX_SIZE + 1) }
        if (bytes.size > MAX_SIZE) throw IOException("File is too large")
        bytes
    }

    /** Replaces the file called [name] if there is one. */
    fun write(name: String, bytes: ByteArray) {
        val existing = backups().find { it.name == name }?.uri
        checked {
            val target = existing
                ?: DocumentsContract.createDocument(resolver, folder, "application/json", name)
                ?: throw FileNotFoundException(name)
            // "t" cuts off the rest of a longer old file.
            val stream = resolver.openOutputStream(target, "wt") ?: throw FileNotFoundException(name)
            stream.use { it.write(bytes) }
        }
    }

    private fun <T> query(uri: Uri, columns: Array<String>, read: (Cursor) -> T): List<T> = checked {
        val cursor = resolver.query(uri, columns, null, null, null) ?: throw FileNotFoundException("No answer")
        cursor.use { buildList { while (it.moveToNext()) add(read(it)) } }
    }

    /** Document providers are other apps, and report a missing folder or permission in many ways. */
    private fun <T> checked(block: () -> T): T = try {
        block()
    } catch (e: RuntimeException) {
        throw IOException(e)
    }

    private companion object {
        const val MAX_SIZE = 64 * 1024 * 1024
    }
}

/** InputStream.readNBytes needs Android 13. */
private fun InputStream.readUpTo(limit: Int): ByteArray {
    val out = ByteArrayOutputStream()
    val buffer = ByteArray(64 * 1024)
    while (out.size() < limit) {
        val count = read(buffer, 0, minOf(buffer.size, limit - out.size()))
        if (count < 0) break
        out.write(buffer, 0, count)
    }
    return out.toByteArray()
}
