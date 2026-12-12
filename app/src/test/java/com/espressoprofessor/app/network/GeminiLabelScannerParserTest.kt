package com.espressoprofessor.app.network

import com.espressoprofessor.app.data.local.entity.RoastLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
