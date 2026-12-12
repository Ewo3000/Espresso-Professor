package com.espressoprofessor.app.network

import com.espressoprofessor.app.data.local.entity.RoastLevel
import com.espressoprofessor.app.data.preferences.AppSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.time.LocalDate
import java.util.Base64
import java.util.concurrent.TimeUnit

data class ScannedBeanLabel(
    val roaster: String? = null,
    val name: String? = null,
    val roastLevel: RoastLevel? = null,
    val roastDate: LocalDate? = null,
    val tastingNotes: String? = null
)

sealed interface ScanOutcome {
    data class Success(val label: ScannedBeanLabel) : ScanOutcome
    data object MissingApiKey : ScanOutcome
    data class NetworkError(val message: String) : ScanOutcome
    data class ApiError(val statusCode: Int, val message: String) : ScanOutcome
    data class ParseError(val message: String) : ScanOutcome
}

class GeminiLabelScanner(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()
) {

    suspend fun scanLabel(
        imageBytes: ByteArray,
        mimeType: String,
        apiKey: String,
        model: String
    ): ScanOutcome = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) {
            return@withContext ScanOutcome.MissingApiKey
        }

        val cleanModel = model.trim().ifBlank { AppSettings.DEFAULT_GEMINI_MODEL }
        val base64Image = Base64.getEncoder().encodeToString(imageBytes)
        val requestJson = buildRequestJson(
            base64Image = base64Image,
            mimeType = mimeType,
            model = cleanModel
        )
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$cleanModel:generateContent"

        val request = Request.Builder()
            .url(url)
            .addHeader("x-goog-api-key", cleanKey)
            .addHeader("Content-Type", "application/json")
            .post(requestJson.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        val response = try {
            client.newCall(request).execute()
        } catch (ioe: IOException) {
            return@withContext ScanOutcome.NetworkError(
                ioe.message ?: "Keine Netzwerkverbindung zur Gemini API."
            )
        }

        response.use { resp ->
            val bodyString = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                val apiErrorMsg = extractErrorMessage(bodyString)
                    ?: "HTTP ${resp.code}: Anfrage fehlgeschlagen."
                return@withContext ScanOutcome.ApiError(resp.code, apiErrorMsg)
            }

            return@withContext try {
                val label = parseGeminiResponse(bodyString)
                ScanOutcome.Success(label)
            } catch (t: Throwable) {
                ScanOutcome.ParseError(t.message ?: "Antwort konnte nicht verarbeitet werden.")
            }
        }
    }

    companion object {
        private val responseJson = Json {
            ignoreUnknownKeys = true
            isLenient = true
        }

        private val requestJsonFormat = Json {
            encodeDefaults = false
        }

        private const val EXTRACTION_PROMPT = """
Analysiere dieses Foto einer Kaffeebohnen-Verpackung und extrahiere die folgenden Felder als reines JSON-Objekt:
{
  "roaster": "Name der Rösterei / des Herstellers oder null",
  "name": "Sortenname / Bezeichnung des Kaffees oder null",
  "roastLevel": "LIGHT | MEDIUM | DARK oder null",
  "roastDate": "YYYY-MM-DD falls ein Röstdatum erkennbar ist, sonst null",
  "tastingNotes": "Kommagetrennte Geschmacksnoten auf Deutsch oder null"
}
Regeln:
- Gib ausschließlich gültiges JSON zurück, ohne Erklärungen.
- Bei roastLevel sind nur LIGHT, MEDIUM, DARK oder null erlaubt.
- Bei roastDate nur das ISO-Format YYYY-MM-DD (kein Mindesthaltbarkeitsdatum, falls eindeutig als MHD/Best Before gekennzeichnet).
"""

        internal fun buildRequestJson(
            base64Image: String,
            mimeType: String,
            model: String
        ): String {
            val isGemini4 = model.trim().startsWith("gemini-4", ignoreCase = true)
            val requestPayload = GeminiGenerateContentRequest(
                contents = listOf(
                    GeminiContent(
                        parts = listOf(
                            GeminiPart(text = EXTRACTION_PROMPT),
                            GeminiPart(
                                inlineData = GeminiInlineData(
                                    mimeType = mimeType,
                                    data = base64Image
                                )
                            )
                        )
                    )
                ),
                generationConfig = GeminiGenerationConfig(
                    responseMimeType = "application/json",
                    thinkingConfig = if (isGemini4) {
                        GeminiThinkingConfig(thinkingLevel = "LOW")
                    } else {
                        null
                    }
                )
            )
            return requestJsonFormat.encodeToString(requestPayload)
        }

        fun parseGeminiResponse(rawResponseJson: String): ScannedBeanLabel {
            val envelope = responseJson.decodeFromString<GeminiGenerateContentResponse>(rawResponseJson)
            val parts = envelope.candidates
                .firstOrNull()
                ?.content
                ?.parts
                .orEmpty()

            val candidateText = parts
                .firstOrNull { it.thought != true && !it.text.isNullOrBlank() }
                ?.text
                ?: parts.lastOrNull { !it.text.isNullOrBlank() }?.text
                ?: throw IllegalArgumentException("Keine Antwort-Kandidaten von Gemini erhalten.")

            return parseScannedLabelJson(candidateText)
        }

        fun parseScannedLabelJson(rawLabelJson: String): ScannedBeanLabel {
            val cleaned = stripMarkdownFences(rawLabelJson)
            val dto = responseJson.decodeFromString<GeminiLabelDto>(cleaned)
            return ScannedBeanLabel(
                roaster = dto.roaster?.trim()?.takeIf { it.isNotEmpty() && !it.equals("null", true) },
                name = dto.name?.trim()?.takeIf { it.isNotEmpty() && !it.equals("null", true) },
                roastLevel = parseRoastLevel(dto.roastLevel),
                roastDate = parseIsoDate(dto.roastDate),
                tastingNotes = dto.tastingNotes?.trim()?.takeIf { it.isNotEmpty() && !it.equals("null", true) }
            )
        }

        private fun stripMarkdownFences(raw: String): String {
            val trimmed = raw.trim()
            if (!trimmed.startsWith("```")) return trimmed
            val lines = trimmed.lines()
            val withoutOpening = if (lines.firstOrNull()?.startsWith("```") == true) {
                lines.drop(1)
            } else {
                lines
            }
            val withoutClosing = if (withoutOpening.lastOrNull()?.trim() == "```") {
                withoutOpening.dropLast(1)
            } else {
                withoutOpening
            }
            return withoutClosing.joinToString("\n").trim()
        }

        private fun parseRoastLevel(raw: String?): RoastLevel? {
            val normalized = raw?.trim()?.uppercase() ?: return null
            return when (normalized) {
                "LIGHT", "HELL" -> RoastLevel.LIGHT
                "MEDIUM", "MITTEL" -> RoastLevel.MEDIUM
                "DARK", "DUNKEL" -> RoastLevel.DARK
                else -> null
            }
        }

        private fun parseIsoDate(raw: String?): LocalDate? {
            val cleaned = raw?.trim() ?: return null
            if (cleaned.isEmpty() || cleaned.equals("null", ignoreCase = true)) return null
            return runCatching { LocalDate.parse(cleaned) }.getOrNull()
        }

        private fun extractErrorMessage(rawBody: String): String? {
            if (rawBody.isBlank()) return null
            return runCatching {
                responseJson.decodeFromString<GeminiErrorEnvelope>(rawBody).error?.message
            }.getOrNull()
        }
    }
}

@Serializable
private data class GeminiGenerateContentRequest(
    val contents: List<GeminiContent>,
    val generationConfig: GeminiGenerationConfig
)

@Serializable
private data class GeminiContent(
    val parts: List<GeminiPart>
)

@Serializable
private data class GeminiPart(
    val text: String? = null,
    @SerialName("inline_data")
    val inlineData: GeminiInlineData? = null
)

@Serializable
private data class GeminiInlineData(
    @SerialName("mime_type")
    val mimeType: String,
    val data: String
)

@Serializable
private data class GeminiGenerationConfig(
    val responseMimeType: String,
    val thinkingConfig: GeminiThinkingConfig? = null
)

@Serializable
private data class GeminiThinkingConfig(
    val thinkingLevel: String
)

@Serializable
private data class GeminiGenerateContentResponse(
    val candidates: List<GeminiResponseCandidate> = emptyList()
)

@Serializable
private data class GeminiResponseCandidate(
    val content: GeminiResponseContent? = null
)

@Serializable
private data class GeminiResponseContent(
    val parts: List<GeminiResponsePart> = emptyList()
)

@Serializable
private data class GeminiResponsePart(
    val text: String? = null,
    val thought: Boolean? = null
)

@Serializable
private data class GeminiLabelDto(
    val roaster: String? = null,
    val name: String? = null,
    val roastLevel: String? = null,
    val roastDate: String? = null,
    val tastingNotes: String? = null
)

@Serializable
private data class GeminiErrorEnvelope(
    val error: GeminiErrorDetail? = null
)

@Serializable
private data class GeminiErrorDetail(
    val message: String? = null
)
