package com.espressoprofessor.app.data.backup

import kotlinx.serialization.Serializable

@Serializable
data class BackupPayload(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val exportedAt: Long,
    val beans: List<BeanBackupDto> = emptyList(),
    val shots: List<ShotBackupDto> = emptyList(),
    val settings: SettingsBackupDto? = null
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}

@Serializable
data class BeanBackupDto(
    val id: Long,
    val roaster: String,
    val name: String,
    val imagePath: String? = null,
    val roastLevel: String,
    val roastDate: String? = null,
    val tastingNotes: String? = null,
    val status: String,
    val godShotId: Long? = null,
    val createdAt: Long,
    val updatedAt: Long
)

@Serializable
data class ShotBackupDto(
    val id: Long,
    val beanId: Long,
    val timestamp: Long,
    val basketType: String,
    val innerBurr: Int,
    val grindSize: Int,
    val temperature: Int,
    val doseGrams: Double,
    val grindTimeSeconds: Double? = null,
    val yieldGrams: Double,
    val brewTimeSeconds: Int,
    val tasteScore: Int,
    val recommendation: String = "",
    val isGodShot: Boolean = false,
    val notes: String? = null
)

@Serializable
data class SettingsBackupDto(
    val themeMode: String,
    val geminiModel: String,
    val defaultInnerBurr: Int,
    val reactivatedBeanIds: List<Long> = emptyList()
)

data class BackupExportResult(
    val beanCount: Int,
    val shotCount: Int,
    val imageCount: Int
)

data class BackupImportResult(
    val beanCount: Int,
    val shotCount: Int,
    val imageCount: Int
)
