package com.espressoprofessor.app.domain.engine

import com.espressoprofessor.app.domain.model.calculateBrewRatio
import com.espressoprofessor.app.domain.model.formatBrewRatioGerman
import com.espressoprofessor.app.domain.model.formatDoseSummaryGerman
import com.espressoprofessor.app.domain.model.formatGramsGerman
import com.espressoprofessor.app.domain.model.formatSecondsGerman
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DialInRuleEngineTest {

    private fun baseInput(
        grindSize: Int = 14,
        innerBurr: Int = 6,
        temperature: Int = 0,
        doseGrams: Double = 18.0,
        yieldGrams: Double = 36.0,
        brewTimeSeconds: Int = 28,
        tasteScore: Int = 0,
        daysOffRoast: Int? = 14
    ) = DialInInput(
        grindSize = grindSize,
        innerBurr = innerBurr,
        temperature = temperature,
        doseGrams = doseGrams,
        yieldGrams = yieldGrams,
        brewTimeSeconds = brewTimeSeconds,
        tasteScore = tasteScore,
        daysOffRoast = daysOffRoast
    )

    @Test
    fun `balanced taste scores minus one zero and plus one suggest God Shot`() {
        for (score in listOf(-1, 0, 1)) {
            val result = DialInRuleEngine.evaluate(baseInput(tasteScore = score))
            assertEquals(RecommendationCategory.GOD_SHOT_CANDIDATE, result.category)
            assertTrue(result.suggestGodShot)
            assertTrue(result.recommendation.contains("God Shot"))
        }
    }

    @Test
    fun `fast and bitter triggers channeling protection instead of grinding coarser`() {
        val result21 = DialInRuleEngine.evaluate(
            baseInput(brewTimeSeconds = 21, tasteScore = 2, grindSize = 14)
        )
        assertEquals(RecommendationCategory.CHANNELING_SUSPECTED, result21.category)
        assertFalse(result21.suggestGodShot)
        assertTrue(result21.recommendation.contains("Verdacht auf Channeling"))
        assertTrue(result21.recommendation.contains("Nicht gröber mahlen"))

        val result17MaxBitter = DialInRuleEngine.evaluate(
            baseInput(brewTimeSeconds = 17, tasteScore = 5)
        )
        assertEquals(RecommendationCategory.CHANNELING_SUSPECTED, result17MaxBitter.category)
    }

    @Test
    fun `fast and sour does NOT trigger channeling protection and advises finer grind`() {
        val result = DialInRuleEngine.evaluate(
            baseInput(brewTimeSeconds = 19, tasteScore = -3, grindSize = 14, innerBurr = 6)
        )
        assertEquals(RecommendationCategory.GRIND_FINER, result.category)
        assertTrue(result.recommendation.contains("13 bis 12"))
        assertNull(result.innerBurrWarning)
    }

    @Test
    fun `bitter at exact boundary 22 seconds goes to bitter branch rather than channeling`() {
        val result = DialInRuleEngine.evaluate(
            baseInput(brewTimeSeconds = 22, tasteScore = 3, doseGrams = 18.0, yieldGrams = 40.0)
        )
        assertEquals(RecommendationCategory.ADJUST_YIELD, result.category)
        assertTrue(result.recommendation.contains("Yield verkürzen"))
    }

    @Test
    fun `sour with good time 24 to 32 and low ratio advises increasing yield`() {
        val result = DialInRuleEngine.evaluate(
            baseInput(
                brewTimeSeconds = 27,
                tasteScore = -2,
                doseGrams = 18.0,
                yieldGrams = 34.0 // ratio 1.89 < 2.2
            )
        )
        assertEquals(RecommendationCategory.ADJUST_YIELD, result.category)
        assertTrue(result.recommendation.contains("Yield erhöhen"))
    }

    @Test
    fun `sour with good time and high ratio advises raising temperature when below plus two`() {
        val result = DialInRuleEngine.evaluate(
            baseInput(
                brewTimeSeconds = 28,
                tasteScore = -3,
                doseGrams = 18.0,
                yieldGrams = 41.0, // ratio 2.28 >= 2.2
                temperature = 0
            )
        )
        assertEquals(RecommendationCategory.ADJUST_TEMPERATURE, result.category)
        assertTrue(result.recommendation.contains("+1"))
    }

    @Test
    fun `sour with good time high ratio and max temperature advises grinding finer`() {
        val result = DialInRuleEngine.evaluate(
            baseInput(
                brewTimeSeconds = 28,
                tasteScore = -3,
                doseGrams = 18.0,
                yieldGrams = 42.0,
                temperature = 2,
                grindSize = 10
            )
        )
        assertEquals(RecommendationCategory.GRIND_FINER, result.category)
        assertTrue(result.recommendation.contains("1 Stufe feiner"))
        assertTrue(result.recommendation.contains("9"))
    }

    @Test
    fun `sour and slow above 32 seconds advises checking puck prep or increasing ratio`() {
        val result = DialInRuleEngine.evaluate(
            baseInput(brewTimeSeconds = 35, tasteScore = -3)
        )
        assertEquals(RecommendationCategory.CHECK_PUCK_PREP, result.category)
        assertTrue(result.recommendation.contains("Läuft langsam, schmeckt aber sauer"))
    }

    @Test
    fun `bitter and slow above 33 seconds advises grinding coarser`() {
        val result = DialInRuleEngine.evaluate(
            baseInput(brewTimeSeconds = 38, tasteScore = 3, grindSize = 16, innerBurr = 6)
        )
        assertEquals(RecommendationCategory.GRIND_COARSER, result.category)
        assertTrue(result.recommendation.contains("17 bis 18"))
        assertNull(result.innerBurrWarning)
    }

    @Test
    fun `bitter with good time 24 to 33 and high ratio advises shortening yield`() {
        val result = DialInRuleEngine.evaluate(
            baseInput(
                brewTimeSeconds = 29,
                tasteScore = 2,
                doseGrams = 18.0,
                yieldGrams = 38.0 // ratio 2.11 > 1.9
            )
        )
        assertEquals(RecommendationCategory.ADJUST_YIELD, result.category)
        assertTrue(result.recommendation.contains("Yield verkürzen"))
    }

    @Test
    fun `bitter with good time and low ratio advises lowering temperature when above minus two`() {
        val result = DialInRuleEngine.evaluate(
            baseInput(
                brewTimeSeconds = 30,
                tasteScore = 3,
                doseGrams = 18.0,
                yieldGrams = 32.0, // ratio 1.78 <= 1.9
                temperature = 1
            )
        )
        assertEquals(RecommendationCategory.ADJUST_TEMPERATURE, result.category)
        assertTrue(result.recommendation.contains("Temperatur um -1"))
        assertTrue(result.recommendation.contains("0"))
    }

    @Test
    fun `bitter with good time low ratio and min temperature minus two advises grinding coarser`() {
        val result = DialInRuleEngine.evaluate(
            baseInput(
                brewTimeSeconds = 30,
                tasteScore = 3,
                doseGrams = 18.0,
                yieldGrams = 32.0,
                temperature = -2,
                grindSize = 15
            )
        )
        assertEquals(RecommendationCategory.GRIND_COARSER, result.category)
        assertTrue(result.recommendation.contains("1 Stufe gröber"))
        assertTrue(result.recommendation.contains("16"))
    }

    @Test
    fun `bitter at 22 to 23 seconds handles temperature fallback and puck prep`() {
        val tempFallback = DialInRuleEngine.evaluate(
            baseInput(
                brewTimeSeconds = 23,
                tasteScore = 3,
                doseGrams = 18.0,
                yieldGrams = 32.0,
                temperature = 0
            )
        )
        assertEquals(RecommendationCategory.ADJUST_TEMPERATURE, tempFallback.category)

        val puckPrepFallback = DialInRuleEngine.evaluate(
            baseInput(
                brewTimeSeconds = 22,
                tasteScore = 4,
                doseGrams = 18.0,
                yieldGrams = 32.0,
                temperature = -2
            )
        )
        assertEquals(RecommendationCategory.CHECK_PUCK_PREP, puckPrepFallback.category)
    }

    @Test
    fun `lower grind boundary triggers Inner Burr finer hint and clamps grind targets at 1`() {
        val atThree = DialInRuleEngine.evaluate(
            baseInput(brewTimeSeconds = 19, tasteScore = -3, grindSize = 3, innerBurr = 6)
        )
        assertNotNull(atThree.innerBurrWarning)
        assertTrue(atThree.innerBurrWarning!!.contains("5"))
        assertTrue(atThree.recommendation.contains("2 bis 1"))

        val atTwo = DialInRuleEngine.evaluate(
            baseInput(brewTimeSeconds = 19, tasteScore = -3, grindSize = 2, innerBurr = 6)
        )
        assertNotNull(atTwo.innerBurrWarning)
        assertTrue(atTwo.recommendation.contains("Richtung 1"))
        assertFalse(atTwo.recommendation.contains("bis 0"))

        val atOne = DialInRuleEngine.evaluate(
            baseInput(brewTimeSeconds = 19, tasteScore = -3, grindSize = 1, innerBurr = 6)
        )
        assertNotNull(atOne.innerBurrWarning)
        assertTrue(atOne.recommendation.contains("Stufe 1"))
        assertFalse(atOne.recommendation.contains("Richtung 0"))

        val atInnerBurrMin = DialInRuleEngine.evaluate(
            baseInput(brewTimeSeconds = 19, tasteScore = -3, grindSize = 2, innerBurr = 1)
        )
        assertNotNull(atInnerBurrMin.innerBurrWarning)
        assertTrue(atInnerBurrMin.innerBurrWarning!!.contains("bereits auf Stufe 1"))
    }

    @Test
    fun `upper grind boundary triggers Inner Burr coarser hint and clamps grind targets at 30`() {
        val at28 = DialInRuleEngine.evaluate(
            baseInput(brewTimeSeconds = 38, tasteScore = 3, grindSize = 28, innerBurr = 6)
        )
        assertNotNull(at28.innerBurrWarning)
        assertTrue(at28.innerBurrWarning!!.contains("7"))
        assertTrue(at28.recommendation.contains("29 bis 30"))

        val at29 = DialInRuleEngine.evaluate(
            baseInput(brewTimeSeconds = 38, tasteScore = 3, grindSize = 29, innerBurr = 6)
        )
        assertNotNull(at29.innerBurrWarning)
        assertTrue(at29.recommendation.contains("Richtung 30"))
        assertFalse(at29.recommendation.contains("31"))

        val at30 = DialInRuleEngine.evaluate(
            baseInput(brewTimeSeconds = 38, tasteScore = 3, grindSize = 30, innerBurr = 6)
        )
        assertNotNull(at30.innerBurrWarning)
        assertTrue(at30.recommendation.contains("Stufe 30"))
        assertFalse(at30.recommendation.contains("Richtung 31"))

        val atInnerBurrMax = DialInRuleEngine.evaluate(
            baseInput(brewTimeSeconds = 38, tasteScore = 3, grindSize = 29, innerBurr = 10)
        )
        assertNotNull(atInnerBurrMax.innerBurrWarning)
        assertTrue(atInnerBurrMax.innerBurrWarning!!.contains("bereits auf Stufe 10"))
    }

    @Test
    fun `freshness badges classify null too fresh optimal and old correctly`() {
        val unknown = DialInRuleEngine.evaluate(baseInput(daysOffRoast = null))
        assertEquals(FreshnessStatus.UNKNOWN, unknown.freshnessStatus)
        assertNull(unknown.freshnessHint)

        val dayZero = DialInRuleEngine.evaluate(baseInput(daysOffRoast = 0))
        assertEquals(FreshnessStatus.TOO_FRESH, dayZero.freshnessStatus)
        assertTrue(dayZero.freshnessHint!!.contains("< 7 Tage"))

        val daySix = DialInRuleEngine.evaluate(baseInput(daysOffRoast = 6))
        assertEquals(FreshnessStatus.TOO_FRESH, daySix.freshnessStatus)

        val daySeven = DialInRuleEngine.evaluate(baseInput(daysOffRoast = 7))
        assertEquals(FreshnessStatus.OPTIMAL, daySeven.freshnessStatus)
        assertNull(daySeven.freshnessHint)

        val dayNinety = DialInRuleEngine.evaluate(baseInput(daysOffRoast = 90))
        assertEquals(FreshnessStatus.OPTIMAL, dayNinety.freshnessStatus)
        assertNull(dayNinety.freshnessHint)

        val dayNinetyOne = DialInRuleEngine.evaluate(baseInput(daysOffRoast = 91))
        assertEquals(FreshnessStatus.OLD, dayNinetyOne.freshnessStatus)
        assertTrue(dayNinetyOne.freshnessHint!!.contains("Ältere Röstung"))
    }

    @Test
    fun `brew ratio calculation and German formatting handle standard and zero dose`() {
        val ratio = calculateBrewRatio(18.0, 37.8)
        assertEquals(2.1, ratio, 0.0001)
        assertEquals("1 : 2,1", formatBrewRatioGerman(ratio))
        assertEquals("18,0 g", formatGramsGerman(18.0))

        assertEquals(0.0, calculateBrewRatio(0.0, 36.0), 0.0001)
        assertEquals("1 : 0,0", formatBrewRatioGerman(0.0))
    }

    @Test
    fun `grind time formatting and combined dose summary work for single double and null`() {
        assertEquals("7,5 s", formatSecondsGerman(7.5))
        assertEquals("14,0 s", formatSecondsGerman(14.0))
        assertEquals("18,0 g (14,0 s)", formatDoseSummaryGerman(18.0, 14.0))
        assertEquals("9,5 g (7,5 s)", formatDoseSummaryGerman(9.5, 7.5))
        assertEquals("18,0 g", formatDoseSummaryGerman(18.0, null))
    }
}
