package com.espressoprofessor.app.network

import com.espressoprofessor.app.data.local.entity.RoastLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class GeminiLabelScannerParserTest {

    @Test
    fun `parseGeminiResponse extracts structured fields from valid Gemini response`() {
        val rawResponse = """
            {
              "candidates": [
                {
                  "content": {
                    "parts": [
                      {
                        "text": "{\"roaster\":\"Quijote Kaffee\",\"name\":\"Oh Harvey\",\"roastLevel\":\"DARK\",\"roastDate\":\"2026-11-20\",\"tastingNotes\":\"Dunkle Schokolade, Haselnuss, Karamell\"}"
                      }
                    ]
                  }
                }
              ]
            }
        """.trimIndent()

        val parsed = GeminiLabelScanner.parseGeminiResponse(rawResponse)
        assertEquals("Quijote Kaffee", parsed.roaster)
        assertEquals("Oh Harvey", parsed.name)
        assertEquals(RoastLevel.DARK, parsed.roastLevel)
        assertEquals(LocalDate.of(2026, 11, 20), parsed.roastDate)
        assertEquals("Dunkle Schokolade, Haselnuss, Karamell", parsed.tastingNotes)
    }

    @Test
    fun `parseGeminiResponse skips thought parts in Gemini 4 thinking responses`() {
        val rawResponse = """
            {
              "candidates": [
                {
                  "content": {
                    "parts": [
                      {
                        "thought": true,
                        "text": "Ich lese gerade das Etikett auf dem Foto..."
                      },
                      {
                        "text": "{\"roaster\":\"Elbgold\",\"name\":\"Neunbar\",\"roastLevel\":\"MEDIUM\",\"roastDate\":\"2026-12-01\",\"tastingNotes\":\"Nuss, Schokolade\"}"
                      }
                    ]
                  }
                }
              ]
            }
        """.trimIndent()

        val parsed = GeminiLabelScanner.parseGeminiResponse(rawResponse)
        assertEquals("Elbgold", parsed.roaster)
        assertEquals("Neunbar", parsed.name)
        assertEquals(RoastLevel.MEDIUM, parsed.roastLevel)
        assertEquals(LocalDate.of(2026, 12, 1), parsed.roastDate)
        assertEquals("Nuss, Schokolade", parsed.tastingNotes)
    }

    @Test
    fun `buildRequestJson sets LOW thinkingLevel for Gemini 4 and omits temperature`() {
        val hydrogenPayload = GeminiLabelScanner.buildRequestJson(
            base64Image = "AAAA",
            mimeType = "image/webp",
            model = "gemini-4-hydrogen"
        )
        assertFalse(hydrogenPayload.contains("\"temperature\""))
        assertTrue(hydrogenPayload.contains("\"thinkingConfig\""))
        assertTrue(hydrogenPayload.contains("\"thinkingLevel\":\"LOW\""))
        assertTrue(hydrogenPayload.contains("\"responseMimeType\":\"application/json\""))

        val neonPayload = GeminiLabelScanner.buildRequestJson(
            base64Image = "AAAA",
            mimeType = "image/webp",
            model = "gemini-4-neon"
        )
        assertTrue(neonPayload.contains("\"thinkingLevel\":\"LOW\""))

        val legacyPayload = GeminiLabelScanner.buildRequestJson(
            base64Image = "AAAA",
            mimeType = "image/webp",
            model = "gemini-3.8-flash"
        )
        assertFalse(legacyPayload.contains("\"temperature\""))
        assertFalse(legacyPayload.contains("\"thinkingConfig\""))
    }

    @Test
    fun `parseScannedLabelJson strips markdown fences and handles lowercase and invalid date`() {
        val fenced = """
            ```json
            {
              "roaster": "Five Elephant",
              "name": "Bomba de Fruta",
              "roastLevel": "light",
              "roastDate": "ungültig",
              "tastingNotes": "null"
            }
            ```
        """.trimIndent()

        val parsed = GeminiLabelScanner.parseScannedLabelJson(fenced)
        assertEquals("Five Elephant", parsed.roaster)
        assertEquals("Bomba de Fruta", parsed.name)
        assertEquals(RoastLevel.LIGHT, parsed.roastLevel)
        assertNull(parsed.roastDate)
        assertNull(parsed.tastingNotes)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `parseGeminiResponse throws when candidates are missing`() {
        GeminiLabelScanner.parseGeminiResponse("""{"candidates": []}""")
    }
}
