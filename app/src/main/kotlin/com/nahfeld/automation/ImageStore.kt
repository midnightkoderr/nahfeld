package com.nahfeld.automation

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.util.UUID

/** The images that automations show, in app storage. All functions block. */
class ImageStore(context: Context) {
    private val resolver = context.contentResolver
    private val directory = File(context.filesDir, "images")

    /**
     * Copies an image, scaled down and without metadata such as the location.
     *
     * @return its name, or null if it can't be read
     */
    fun import(source: Uri): String? = try {
        val bitmap = decode(ImageDecoder.createSource(resolver, source))
        val bytes = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.WEBP_LOSSY, 90, bytes)
        UUID.randomUUID().toString().plus(".webp").also { put(it, bytes.toByteArray()) }
    } catch (_: IOException) {
        null
    } catch (_: SecurityException) {
        null
    }

    fun load(name: String): Bitmap? = try {
        file(name)?.let { decode(ImageDecoder.createSource(it)) }
    } catch (_: IOException) {
        null
    }

    fun read(name: String): ByteArray? = try {
        file(name)?.readBytes()
    } catch (_: IOException) {
        null
    }

    fun put(name: String, bytes: ByteArray) {
        require(Action.isImageName(name)) { "Bad image name" }
        directory.mkdirs()
        File(directory, name).writeBytes(bytes)
    }

    /** Deletes all images but these. */
    fun retain(names: Set<String>) {
        directory.listFiles()?.filter { it.name !in names }?.forEach { it.delete() }
    }

    private fun file(name: String): File? =
        if (Action.isImageName(name)) File(directory, name).takeIf { it.isFile } else null

    private fun decode(source: ImageDecoder.Source): Bitmap =
        ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            // A bitmap in graphics memory can't be compressed.
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val longest = maxOf(info.size.width, info.size.height)
            if (longest > MAX_SIDE) {
                decoder.setTargetSize(
                    (info.size.width.toLong() * MAX_SIDE / longest).toInt().coerceAtLeast(1),
                    (info.size.height.toLong() * MAX_SIDE / longest).toInt().coerceAtLeast(1),
                )
            }
        }

    private companion object {
        const val MAX_SIDE = 2000
    }
}
