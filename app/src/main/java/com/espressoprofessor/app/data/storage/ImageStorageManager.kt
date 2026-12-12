package com.espressoprofessor.app.data.storage

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.UUID
import kotlin.math.max

class ImageStorageManager(private val context: Context) {

    private val appContext = context.applicationContext

    val beanImagesDir: File
        get() = File(appContext.filesDir, BEAN_IMAGES_DIR).apply { mkdirs() }

    private val cameraTempDir: File
        get() = File(appContext.cacheDir, CAMERA_TEMP_DIR).apply { mkdirs() }

    fun createTempCameraUri(): Uri {
        val tempFile = File.createTempFile("camera_", ".jpg", cameraTempDir)
        return FileProvider.getUriForFile(
            appContext,
            "${appContext.packageName}.fileprovider",
            tempFile
        )
    }

    suspend fun saveCompressedImage(sourceUri: Uri): String = withContext(Dispatchers.IO) {
        val bitmap = decodeAndNormalizeBitmap(sourceUri)
            ?: throw IOException("Bild konnte nicht gelesen werden.")

        val fileName = "${UUID.randomUUID()}.webp"
        val targetFile = File(beanImagesDir, fileName)
        try {
            FileOutputStream(targetFile).use { out ->
                val ok = bitmap.compress(Bitmap.CompressFormat.WEBP_LOSSY, WEBP_QUALITY, out)
                if (!ok) {
                    throw IOException("WebP-Komprimierung fehlgeschlagen.")
                }
            }
        } finally {
            bitmap.recycle()
        }
        "$BEAN_IMAGES_DIR/$fileName"
    }

    suspend fun readImageBytesForScan(
        sourceUri: Uri?,
        existingRelativePath: String?
    ): Pair<ByteArray, String>? = withContext(Dispatchers.IO) {
        if (sourceUri != null) {
            val bitmap = decodeAndNormalizeBitmap(sourceUri) ?: return@withContext null
            try {
                val baos = ByteArrayOutputStream()
                val ok = bitmap.compress(Bitmap.CompressFormat.WEBP_LOSSY, WEBP_QUALITY, baos)
                if (!ok) return@withContext null
                baos.toByteArray() to "image/webp"
            } finally {
                bitmap.recycle()
            }
        } else if (!existingRelativePath.isNullOrBlank()) {
            val file = resolveFile(existingRelativePath) ?: return@withContext null
            if (!file.exists()) return@withContext null
            file.readBytes() to "image/webp"
        } else {
            null
        }
    }

    fun resolveFile(relativePath: String?): File? {
        if (relativePath.isNullOrBlank()) return null
        val candidate = File(appContext.filesDir, relativePath)
        val rootCanonical = runCatching { appContext.filesDir.canonicalPath }.getOrNull() ?: return null
        val candidateCanonical = runCatching { candidate.canonicalPath }.getOrNull() ?: return null
        if (!candidateCanonical.startsWith("$rootCanonical${File.separator}")) {
            return null
        }
        return candidate
    }

    fun deleteImage(relativePath: String?) {
        val file = resolveFile(relativePath) ?: return
        if (file.exists()) {
            file.delete()
        }
    }

    fun cleanOrphanedImages(referencedRelativePaths: Set<String>) {
        val dir = beanImagesDir
        val files = dir.listFiles() ?: return
        files.forEach { file ->
            val rel = "$BEAN_IMAGES_DIR/${file.name}"
            if (rel !in referencedRelativePaths) {
                file.delete()
            }
        }
    }

    fun clearCameraTempFiles() {
        cameraTempDir.listFiles()?.forEach { it.delete() }
    }

    private fun decodeAndNormalizeBitmap(sourceUri: Uri): Bitmap? {
        val resolver = appContext.contentResolver

        val boundsOptions = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        resolver.openInputStream(sourceUri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOptions)
        } ?: return null

        if (boundsOptions.outWidth <= 0 || boundsOptions.outHeight <= 0) {
            return null
        }

        val sampleSize = calculateInSampleSize(
            width = boundsOptions.outWidth,
            height = boundsOptions.outHeight,
            maxDimension = MAX_EDGE_PX
        )

        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }

        val decoded = resolver.openInputStream(sourceUri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOptions)
        } ?: return null

        val orientation = resolver.openInputStream(sourceUri)?.use { stream ->
            runCatching {
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        } ?: ExifInterface.ORIENTATION_NORMAL

        val oriented = applyExifOrientation(decoded, orientation)
        if (oriented !== decoded) {
            decoded.recycle()
        }

        val maxSide = max(oriented.width, oriented.height)
        if (maxSide <= MAX_EDGE_PX) {
            return oriented
        }

        val scale = MAX_EDGE_PX.toFloat() / maxSide.toFloat()
        val targetWidth = (oriented.width * scale).toInt().coerceAtLeast(1)
        val targetHeight = (oriented.height * scale).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(oriented, targetWidth, targetHeight, true)
        if (scaled !== oriented) {
            oriented.recycle()
        }
        return scaled
    }

    private fun calculateInSampleSize(
        width: Int,
        height: Int,
        maxDimension: Int
    ): Int {
        var inSampleSize = 1
        var longest = max(width, height)
        while (longest / 2 >= maxDimension) {
            longest /= 2
            inSampleSize *= 2
        }
        return inSampleSize.coerceAtLeast(1)
    }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.setScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.setRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.setRotate(-90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(270f)
            else -> return bitmap
        }

        return Bitmap.createBitmap(
            bitmap,
            0,
            0,
            bitmap.width,
            bitmap.height,
            matrix,
            true
        )
    }

    companion object {
        const val BEAN_IMAGES_DIR = "bean_images"
        const val CAMERA_TEMP_DIR = "camera_temp"
        const val MAX_EDGE_PX = 1080
        const val WEBP_QUALITY = 80
    }
}
