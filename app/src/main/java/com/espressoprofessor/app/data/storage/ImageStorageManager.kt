package com.espressoprofessor.app.data.storage

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorSpace
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.util.UUID
import kotlin.math.max

class ImageStorageManager(private val context: Context) {

    private val appContext = context.applicationContext

    val beanImagesDir: File
        get() = File(appContext.filesDir, BEAN_IMAGES_DIR).apply { mkdirs() }

    private val cameraTempDir: File
        get() = File(appContext.cacheDir, CAMERA_TEMP_DIR).apply { mkdirs() }

    private val decodeTempDir: File
        get() = File(appContext.cacheDir, DECODE_TEMP_DIR).apply { mkdirs() }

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
    ): Result<Pair<ByteArray, String>> = withContext(Dispatchers.IO) {
        runCatching {
            when {
                sourceUri != null -> {
                    val bitmap = decodeAndNormalizeBitmap(sourceUri)
                    try {
                        val baos = ByteArrayOutputStream()
                        val ok = bitmap.compress(Bitmap.CompressFormat.JPEG, SCAN_JPEG_QUALITY, baos)
                        if (!ok) {
                            throw IOException("JPEG-Kodierung für Scan fehlgeschlagen.")
                        }
                        val bytes = baos.toByteArray()
                        if (bytes.isEmpty()) {
                            throw IOException("Kodiertes Bild ist leer.")
                        }
                        bytes to "image/jpeg"
                    } finally {
                        bitmap.recycle()
                    }
                }

                !existingRelativePath.isNullOrBlank() -> {
                    val file = resolveFile(existingRelativePath)
                        ?: throw IOException("Ungültiger Bildpfad.")
                    if (!file.exists()) {
                        throw IOException("Gespeicherte Bilddatei wurde nicht gefunden.")
                    }
                    val bytes = file.readBytes()
                    if (bytes.isEmpty()) {
                        throw IOException("Gespeicherte Bilddatei ist leer.")
                    }
                    bytes to "image/webp"
                }

                else -> throw IOException("Kein Foto ausgewählt.")
            }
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
        decodeTempDir.listFiles()?.forEach { it.delete() }
    }

    private fun decodeAndNormalizeBitmap(sourceUri: Uri): Bitmap {
        val primaryError = runCatching {
            val source = ImageDecoder.createSource(appContext.contentResolver, sourceUri)
            decodeWithImageDecoder(source)
        }

        val rawBitmap = primaryError.getOrElse { primaryThrowable ->
            decodeViaTempFileFallback(sourceUri, primaryThrowable)
        }

        return ensureEncodableArgb8888(rawBitmap)
    }

    private fun decodeWithImageDecoder(source: ImageDecoder.Source): Bitmap {
        return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.setTargetColorSpace(ColorSpace.get(ColorSpace.Named.SRGB))

            val srcWidth = info.size.width
            val srcHeight = info.size.height
            val maxSide = max(srcWidth, srcHeight)
            if (maxSide > MAX_EDGE_PX && srcWidth > 0 && srcHeight > 0) {
                val scale = MAX_EDGE_PX.toFloat() / maxSide.toFloat()
                val targetWidth = (srcWidth * scale).toInt().coerceAtLeast(1)
                val targetHeight = (srcHeight * scale).toInt().coerceAtLeast(1)
                decoder.setTargetSize(targetWidth, targetHeight)
            }
        }
    }

    private fun decodeViaTempFileFallback(sourceUri: Uri, primaryCause: Throwable): Bitmap {
        val tempFile = File.createTempFile("decode_", ".tmp", decodeTempDir)
        try {
            openUriStream(sourceUri).use { input ->
                FileOutputStream(tempFile).use { output ->
                    input.copyTo(output)
                }
            }
            if (tempFile.length() <= 0L) {
                throw IOException("Bilddaten sind leer.", primaryCause)
            }

            return runCatching {
                decodeWithImageDecoder(ImageDecoder.createSource(tempFile))
            }.getOrElse {
                decodeFileWithBitmapFactory(tempFile, primaryCause)
            }
        } finally {
            tempFile.delete()
        }
    }

    private fun openUriStream(sourceUri: Uri): InputStream {
        val resolver = appContext.contentResolver
        resolver.openInputStream(sourceUri)?.let { return it }
        resolver.openAssetFileDescriptor(sourceUri, "r")?.let { afd ->
            return afd.createInputStream()
        }
        throw IOException("URI konnte nicht geöffnet werden: $sourceUri")
    }

    private fun decodeFileWithBitmapFactory(file: File, primaryCause: Throwable): Bitmap {
        val boundsOptions = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        BitmapFactory.decodeFile(file.absolutePath, boundsOptions)
        if (boundsOptions.outWidth <= 0 || boundsOptions.outHeight <= 0) {
            throw IOException(
                "Bildformat konnte nicht dekodiert werden (${primaryCause.message ?: "unbekannt"}).",
                primaryCause
            )
        }

        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = calculateInSampleSize(
                width = boundsOptions.outWidth,
                height = boundsOptions.outHeight,
                maxDimension = MAX_EDGE_PX
            )
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }

        val decoded = BitmapFactory.decodeFile(file.absolutePath, decodeOptions)
            ?: throw IOException("BitmapFactory konnte Datei nicht dekodieren.", primaryCause)

        val orientation = runCatching {
            ExifInterface(file.absolutePath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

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

    private fun ensureEncodableArgb8888(bitmap: Bitmap): Bitmap {
        val hasGainmap = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
            bitmap.hasGainmap()
        val isNonSrgb = bitmap.colorSpace?.isSrgb == false

        if (bitmap.config == Bitmap.Config.ARGB_8888 && !hasGainmap && !isNonSrgb) {
            return bitmap
        }

        val normalized = Bitmap.createBitmap(
            bitmap.width.coerceAtLeast(1),
            bitmap.height.coerceAtLeast(1),
            Bitmap.Config.ARGB_8888
        )
        Canvas(normalized).drawBitmap(bitmap, 0f, 0f, null)
        bitmap.recycle()
        return normalized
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
        const val DECODE_TEMP_DIR = "decode_temp"
        const val MAX_EDGE_PX = 1080
        const val WEBP_QUALITY = 80
        const val SCAN_JPEG_QUALITY = 85
    }
}
