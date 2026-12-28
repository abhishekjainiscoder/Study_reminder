package com.example.studyreminder

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.File
import java.util.UUID

/** Private copies of the chosen images and audio files. */
object Media {
    private const val MAX_BYTES = 50L * 1024 * 1024

    private fun dir(c: Context) = File(Store.protectedContext(c).filesDir, "media").apply { mkdirs() }

    fun file(c: Context, name: String) = File(dir(c), name)

    /** Returns the new file name, or null if it could not be copied. Call off the main thread. */
    fun copy(c: Context, uri: Uri): String? {
        val name = UUID.randomUUID().toString()
        val target = file(c, name)
        return try {
            c.contentResolver.openInputStream(uri)!!.use { input ->
                target.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var total = 0L
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        total += n
                        require(total <= MAX_BYTES)
                        output.write(buffer, 0, n)
                    }
                }
            }
            name
        } catch (e: Exception) {
            target.delete()
            null
        }
    }

    fun displayName(c: Context, uri: Uri): String =
        runCatching {
            c.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { if (it.moveToFirst()) it.getString(0) else null }
        }.getOrNull() ?: "My audio file"

    /** Downsampled and rotated according to the photo's EXIF data. */
    fun loadBitmap(c: Context, name: String, maxSide: Int): ImageBitmap? {
        if (name.isEmpty()) return null
        return runCatching {
            val f = file(c, name)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(f.path, bounds)
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / sample > maxSide) sample *= 2
            val raw = BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = sample })
                ?: return null
            val degrees = runCatching {
                when (ExifInterface(f.path).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            }.getOrDefault(0f)
            val bitmap = if (degrees == 0f) raw else Bitmap.createBitmap(
                raw, 0, 0, raw.width, raw.height, Matrix().apply { postRotate(degrees) }, true
            )
            bitmap.asImageBitmap()
        }.getOrNull()
    }

    /** Deletes copies that no reminder uses any more. */
    fun cleanup(c: Context) {
        val used = Store.allIncludingDraft(c).flatMap { listOf(it.image, it.audioFile) }.toSet()
        dir(c).listFiles()?.filter { it.name !in used }?.forEach { it.delete() }
    }
}
