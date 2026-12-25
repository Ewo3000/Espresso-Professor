package com.espressoprofessor.app.data.backup

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class BackupSerializationTest {

    private val json = Json {
        prettyPrint = true
        encodeDefaults = true
        ignoreUnknownKeys = true
    }

    @Test
    fun `BackupPayload round-trips cleanly with schemaVersion 1`() {
        val payload = BackupPayload(
            schemaVersion = BackupPayload.CURRENT_SCHEMA_VERSION,
            exportedAt = 1797033000000L,
            beans = listOf(
                BeanBackupDto(
                    id = 1L,
                    roaster = "Elbgold",
                    name = "Neunbar",
                    imagePath = "images/bean1.webp",
                    roastLevel = "MEDIUM",
                    roastDate = "2026-12-01",
                    tastingNotes = "Schokolade, Mandel",
                    status = "ACTIVE_HOPPER",
                    godShotId = 10L,
                    createdAt = 1797000000000L,
                    updatedAt = 1797030000000L
                )
            ),
            shots = listOf(
                ShotBackupDto(
                    id = 10L,
                    beanId = 1L,
                    timestamp = 1797030000000L,
                    basketType = "DOUBLE",
                    innerBurr = 6,
                    grindSize = 13,
                    temperature = 0,
                    doseGrams = 18.0,
                    grindTimeSeconds = 14.0,
                    yieldGrams = 36.5,
                    brewTimeSeconds = 29,
                    tasteScore = 0,
                    recommendation = "Ausgewogen! Als God Shot für diese Bohne speichern?",
                    isGodShot = true,
                    notes = "Cremig"
                )
            ),
            settings = SettingsBackupDto(
                themeMode = "DARK",
                geminiModel = "gemini-4-hydrogen",
                defaultInnerBurr = 6,
                reactivatedBeanIds = listOf(1L)
            )
        )

        val encoded = json.encodeToString(payload)
        val decoded = json.decodeFromString<BackupPayload>(encoded)

        assertEquals(1, decoded.schemaVersion)
        assertEquals(14.0, decoded.shots.first().grindTimeSeconds)
        assertEquals(payload, decoded)
    }

    @Test
    fun `legacy backup without grindTimeSeconds decodes with null grindTimeSeconds`() {
        val legacyJson = """
            {
              "schemaVersion": 1,
              "exportedAt": 1797033000000,
              "beans": [],
              "shots": [
                {
                  "id": 10,
                  "beanId": 1,
                  "timestamp": 1797030000000,
                  "basketType": "SINGLE",
                  "innerBurr": 6,
                  "grindSize": 13,
                  "temperature": 0,
                  "doseGrams": 9.5,
                  "yieldGrams": 20.0,
                  "brewTimeSeconds": 27,
                  "tasteScore": 0,
                  "recommendation": "",
                  "isGodShot": false
                }
              ]
            }
        """.trimIndent()

        val decoded = json.decodeFromString<BackupPayload>(legacyJson)
        assertEquals(1, decoded.shots.size)
        assertEquals(null, decoded.shots.first().grindTimeSeconds)
    }
}
