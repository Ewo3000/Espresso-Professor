package com.espressoprofessor.app.data.backup

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.espressoprofessor.app.data.local.EspressoDatabase
import com.espressoprofessor.app.data.local.entity.BasketType
import com.espressoprofessor.app.data.local.entity.Bean
import com.espressoprofessor.app.data.local.entity.BeanStatus
import com.espressoprofessor.app.data.local.entity.RoastLevel
import com.espressoprofessor.app.data.local.entity.Shot
import com.espressoprofessor.app.data.local.entity.ThemeMode
import com.espressoprofessor.app.data.preferences.AppSettings
import com.espressoprofessor.app.data.preferences.SettingsDataStore
import com.espressoprofessor.app.data.storage.ImageStorageManager
import com.espressoprofessor.app.domain.engine.DialInRuleEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.time.LocalDate
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class BackupManager(
    private val context: Context,
    private val database: EspressoDatabase,
    private val settingsDataStore: SettingsDataStore,
    private val imageStorageManager: ImageStorageManager
) {

    private val json = Json {
        prettyPrint = true
        encodeDefaults = true
        ignoreUnknownKeys = true
    }

    suspend fun exportBackup(destinationUri: Uri): BackupExportResult = withContext(Dispatchers.IO) {
        val beans = database.beanDao().getAllBeansOnce()
        val shots = database.shotDao().getAllShotsOnce()
        val settings = settingsDataStore.settings.first()

        val payload = BackupPayload(
            schemaVersion = BackupPayload.CURRENT_SCHEMA_VERSION,
            exportedAt = System.currentTimeMillis(),
            beans = beans.map { bean ->
                val archivedImageRelPath = bean.imagePath
                    ?.let { imageStorageManager.resolveFile(it) }
                    ?.takeIf { it.exists() }
                    ?.let { "$IMAGES_ZIP_DIR/${it.name}" }
                BeanBackupDto(
                    id = bean.id,
                    roaster = bean.roaster,
                    name = bean.name,
                    imagePath = archivedImageRelPath,
                    roastLevel = bean.roastLevel.name,
                    roastDate = bean.roastDate?.toString(),
                    tastingNotes = bean.tastingNotes,
                    status = bean.status.name,
                    godShotId = bean.godShotId,
                    createdAt = bean.createdAt,
                    updatedAt = bean.updatedAt
                )
            },
            shots = shots.map { shot ->
                ShotBackupDto(
                    id = shot.id,
                    beanId = shot.beanId,
                    timestamp = shot.timestamp,
                    basketType = shot.basketType.name,
                    innerBurr = shot.innerBurr,
                    grindSize = shot.grindSize,
                    temperature = shot.temperature,
                    doseGrams = shot.doseGrams,
                    grindTimeSeconds = shot.grindTimeSeconds,
                    yieldGrams = shot.yieldGrams,
                    brewTimeSeconds = shot.brewTimeSeconds,
                    tasteScore = shot.tasteScore,
                    recommendation = shot.recommendation,
                    isGodShot = shot.isGodShot,
                    notes = shot.notes
                )
            },
            settings = SettingsBackupDto(
                themeMode = settings.themeMode.name,
                geminiModel = settings.geminiModel,
                defaultInnerBurr = settings.defaultInnerBurr,
                reactivatedBeanIds = settings.reactivatedBeanIds.toList().sorted()
            )
        )

        val outputStream = context.contentResolver.openOutputStream(destinationUri)
            ?: throw IOException("Backup-Datei konnte nicht geöffnet werden.")

        var exportedImagesCount = 0
        val writtenImageNames = mutableSetOf<String>()

        outputStream.use { rawOut ->
            ZipOutputStream(rawOut).use { zip ->
                val jsonBytes = json.encodeToString(payload).toByteArray(Charsets.UTF_8)
                zip.putNextEntry(ZipEntry(BACKUP_JSON_ENTRY))
                zip.write(jsonBytes)
                zip.closeEntry()

                beans.forEach { bean ->
                    val file = imageStorageManager.resolveFile(bean.imagePath) ?: return@forEach
                    if (!file.exists() || !writtenImageNames.add(file.name)) return@forEach
                    zip.putNextEntry(ZipEntry("$IMAGES_ZIP_DIR/${file.name}"))
                    file.inputStream().use { input ->
                        input.copyTo(zip)
                    }
                    zip.closeEntry()
                    exportedImagesCount++
                }
            }
        }

        BackupExportResult(
            beanCount = beans.size,
            shotCount = shots.size,
            imageCount = exportedImagesCount
        )
    }

    suspend fun importBackup(sourceUri: Uri): BackupImportResult = withContext(Dispatchers.IO) {
        val stagingDir = File(context.cacheDir, "restore_staging_${UUID.randomUUID()}").apply {
            mkdirs()
        }
        val stagedImagesDir = File(stagingDir, IMAGES_ZIP_DIR).apply { mkdirs() }
        val copiedTargetFiles = mutableListOf<File>()

        try {
            val inputStream = context.contentResolver.openInputStream(sourceUri)
                ?: throw IOException("Backup-Archiv konnte nicht geöffnet werden.")

            var backupJsonText: String? = null
            var entryCount = 0

            inputStream.use { rawIn ->
                ZipInputStream(rawIn).use { zip ->
                    var entry = zip.nextEntry
                    while (entry != null) {
                        entryCount++
                        if (entryCount > MAX_ZIP_ENTRIES) {
                            throw IOException("Backup enthält zu viele Einträge.")
                        }

                        if (!entry.isDirectory) {
                            val normalizedName = entry.name.replace('\\', '/').trimStart('/')
                            when {
                                normalizedName == BACKUP_JSON_ENTRY -> {
                                    backupJsonText = readEntryUtf8Bounded(zip, MAX_JSON_BYTES)
                                }

                                normalizedName.startsWith("$IMAGES_ZIP_DIR/") -> {
                                    val relative = normalizedName.removePrefix("$IMAGES_ZIP_DIR/")
                                    if (isSafeSingleFileName(relative)) {
                                        val outFile = File(stagedImagesDir, relative)
                                        copyEntryBounded(zip, outFile, MAX_IMAGE_BYTES)
                                    }
                                }
                            }
                        }
                        zip.closeEntry()
                        entry = zip.nextEntry
                    }
                }
            }

            val rawJson = backupJsonText
                ?: throw IOException("Ungültiges Backup: $BACKUP_JSON_ENTRY fehlt.")

            val payload = runCatching {
                json.decodeFromString<BackupPayload>(rawJson)
            }.getOrElse { error ->
                throw IOException("Backup-JSON konnte nicht gelesen werden: ${error.message}", error)
            }

            if (payload.schemaVersion != BackupPayload.CURRENT_SCHEMA_VERSION) {
                throw IOException(
                    "Nicht unterstützte Backup-Version: ${payload.schemaVersion}"
                )
            }

            val restoredFileNameMap = mutableMapOf<String, String>()
            var restoredImagesCount = 0

            val validBeanIds = payload.beans.map { it.id }.toSet()
            val validShotIdsByBean = payload.shots.groupBy { it.beanId }
                .mapValues { (_, list) -> list.map { it.id }.toSet() }

            val restoredBeans = payload.beans.map { dto ->
                val rawImageName = dto.imagePath
                    ?.replace('\\', '/')
                    ?.substringAfterLast('/')
                    ?.takeIf { isSafeSingleFileName(it) }

                val newRelativeImagePath = if (rawImageName != null) {
                    val existingMapping = restoredFileNameMap[rawImageName]
                    if (existingMapping != null) {
                        existingMapping
                    } else {
                        val stagedFile = File(stagedImagesDir, rawImageName)
                        if (stagedFile.exists() && stagedFile.isFile) {
                            val ext = stagedFile.extension
                                .lowercase()
                                .takeIf { it in setOf("webp", "jpg", "jpeg", "png") }
                                ?: "webp"
                            val newName = "${UUID.randomUUID()}.$ext"
                            val targetFile = File(imageStorageManager.beanImagesDir, newName)
                            stagedFile.copyTo(targetFile, overwrite = true)
                            copiedTargetFiles.add(targetFile)
                            restoredImagesCount++
                            val rel = "${ImageStorageManager.BEAN_IMAGES_DIR}/$newName"
                            restoredFileNameMap[rawImageName] = rel
                            rel
                        } else {
                            null
                        }
                    }
                } else {
                    null
                }

                val shotIdsForBean = validShotIdsByBean[dto.id].orEmpty()
                val safeGodShotId = dto.godShotId?.takeIf { it in shotIdsForBean }

                Bean(
                    id = dto.id,
                    roaster = dto.roaster,
                    name = dto.name,
                    imagePath = newRelativeImagePath,
                    roastLevel = runCatching { RoastLevel.valueOf(dto.roastLevel) }
                        .getOrDefault(RoastLevel.MEDIUM),
                    roastDate = dto.roastDate
                        ?.takeIf { it.isNotBlank() }
                        ?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
                    tastingNotes = dto.tastingNotes,
                    status = runCatching { BeanStatus.valueOf(dto.status) }
                        .getOrDefault(BeanStatus.ACTIVE_HOPPER),
                    godShotId = safeGodShotId,
                    createdAt = dto.createdAt,
                    updatedAt = dto.updatedAt
                )
            }

            val restoredShots = payload.shots
                .filter { it.beanId in validBeanIds }
                .map { dto ->
                    Shot(
                        id = dto.id,
                        beanId = dto.beanId,
                        timestamp = dto.timestamp,
                        basketType = runCatching { BasketType.valueOf(dto.basketType) }
                            .getOrDefault(BasketType.DOUBLE),
                        innerBurr = dto.innerBurr.coerceIn(
                            DialInRuleEngine.MIN_INNER_BURR,
                            DialInRuleEngine.MAX_INNER_BURR
                        ),
                        grindSize = dto.grindSize.coerceIn(
                            DialInRuleEngine.MIN_GRIND_SIZE,
                            DialInRuleEngine.MAX_GRIND_SIZE
                        ),
                        temperature = dto.temperature.coerceIn(
                            DialInRuleEngine.MIN_TEMPERATURE,
                            DialInRuleEngine.MAX_TEMPERATURE
                        ),
                        doseGrams = dto.doseGrams.coerceAtLeast(1.0),
                        grindTimeSeconds = dto.grindTimeSeconds
                            ?.takeIf { it.isFinite() && it > 0.0 }
                            ?.coerceIn(Shot.MIN_GRIND_TIME_SECONDS, Shot.MAX_GRIND_TIME_SECONDS),
                        yieldGrams = dto.yieldGrams.coerceAtLeast(1.0),
                        brewTimeSeconds = dto.brewTimeSeconds.coerceAtLeast(1),
                        tasteScore = dto.tasteScore.coerceIn(-5, 5),
                        recommendation = dto.recommendation,
                        isGodShot = dto.isGodShot,
                        notes = dto.notes
                    )
                }

            database.withTransaction {
                database.shotDao().deleteAll()
                database.beanDao().deleteAll()
                if (restoredBeans.isNotEmpty()) {
                    database.beanDao().insertAll(restoredBeans)
                }
                if (restoredShots.isNotEmpty()) {
                    database.shotDao().insertAll(restoredShots)
                }
            }

            payload.settings?.let { restoredSettings ->
                val theme = runCatching { ThemeMode.valueOf(restoredSettings.themeMode) }
                    .getOrDefault(ThemeMode.DARK)
                val model = restoredSettings.geminiModel
                    .takeIf { it.isNotBlank() }
                    ?: AppSettings.DEFAULT_GEMINI_MODEL
                settingsDataStore.applyRestoredSettings(
                    themeMode = theme,
                    geminiModel = model,
                    defaultInnerBurr = restoredSettings.defaultInnerBurr,
                    reactivatedBeanIds = restoredSettings.reactivatedBeanIds
                        .filter { it in validBeanIds }
                        .toSet()
                )
            }

            val referencedPaths = restoredBeans.mapNotNull { it.imagePath }.toSet()
            imageStorageManager.cleanOrphanedImages(referencedPaths)

            BackupImportResult(
                beanCount = restoredBeans.size,
                shotCount = restoredShots.size,
                imageCount = restoredImagesCount
            )
        } catch (t: Throwable) {
            copiedTargetFiles.forEach { file ->
                runCatching { file.delete() }
            }
            throw t
        } finally {
            stagingDir.deleteRecursively()
        }
    }

    private fun isSafeSingleFileName(name: String): Boolean {
        if (name.isBlank() || name == "." || name == "..") return false
        if (name.contains('/') || name.contains('\\') || name.contains("..")) return false
        return true
    }

    private fun readEntryUtf8Bounded(zip: ZipInputStream, maxBytes: Long): String {
        val baos = ByteArrayOutputStream()
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var total = 0L
        while (true) {
            val read = zip.read(buffer)
            if (read <= 0) break
            total += read
            if (total > maxBytes) {
                throw IOException("backup.json überschreitet die maximale Größe.")
            }
            baos.write(buffer, 0, read)
        }
        return baos.toString(Charsets.UTF_8.name())
    }

    private fun copyEntryBounded(zip: ZipInputStream, target: File, maxBytes: Long) {
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var total = 0L
        FileOutputStream(target).use { out ->
            while (true) {
                val read = zip.read(buffer)
                if (read <= 0) break
                total += read
                if (total > maxBytes) {
                    throw IOException("Bild im Backup überschreitet die maximale Größe.")
                }
                out.write(buffer, 0, read)
            }
        }
    }

    companion object {
        const val BACKUP_JSON_ENTRY = "backup.json"
        const val IMAGES_ZIP_DIR = "images"
        private const val MAX_ZIP_ENTRIES = 2000
        private const val MAX_JSON_BYTES = 20L * 1024L * 1024L
        private const val MAX_IMAGE_BYTES = 15L * 1024L * 1024L
    }
}
