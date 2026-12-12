package com.espressoprofessor.app.domain.engine

import com.espressoprofessor.app.domain.model.calculateBrewRatio
import com.espressoprofessor.app.domain.model.formatTemperature

data class DialInInput(
    val grindSize: Int,
    val innerBurr: Int,
    val temperature: Int,
    val doseGrams: Double,
    val yieldGrams: Double,
    val brewTimeSeconds: Int,
    val tasteScore: Int,
    val daysOffRoast: Int? = null
)

enum class RecommendationCategory {
    GOD_SHOT_CANDIDATE,
    CHANNELING_SUSPECTED,
    GRIND_FINER,
    GRIND_COARSER,
    ADJUST_YIELD,
    ADJUST_TEMPERATURE,
    CHECK_PUCK_PREP
}

enum class FreshnessStatus {
    UNKNOWN,
    TOO_FRESH,
    OPTIMAL,
    OLD
}

data class DialInResult(
    val category: RecommendationCategory,
    val recommendation: String,
    val suggestGodShot: Boolean,
    val innerBurrWarning: String? = null,
    val freshnessStatus: FreshnessStatus,
    val freshnessHint: String? = null,
    val brewRatio: Double
)

object DialInRuleEngine {

    const val MIN_GRIND_SIZE = 1
    const val MAX_GRIND_SIZE = 30
    const val MIN_INNER_BURR = 1
    const val MAX_INNER_BURR = 10
    const val MIN_TEMPERATURE = -2
    const val MAX_TEMPERATURE = 2

    fun evaluate(input: DialInInput): DialInResult {
        val grindSize = input.grindSize.coerceIn(MIN_GRIND_SIZE, MAX_GRIND_SIZE)
        val innerBurr = input.innerBurr.coerceIn(MIN_INNER_BURR, MAX_INNER_BURR)
        val temperature = input.temperature.coerceIn(MIN_TEMPERATURE, MAX_TEMPERATURE)
        val brewRatio = calculateBrewRatio(input.doseGrams, input.yieldGrams)

        val (freshnessStatus, freshnessHint) = evaluateFreshness(input.daysOffRoast)

        // 1. Treffer (tasteScore in -1..+1)
        if (input.tasteScore in -1..1) {
            return DialInResult(
                category = RecommendationCategory.GOD_SHOT_CANDIDATE,
                recommendation = "Ausgewogen! Als God Shot für diese Bohne speichern?",
                suggestGodShot = true,
                innerBurrWarning = null,
                freshnessStatus = freshnessStatus,
                freshnessHint = freshnessHint,
                brewRatio = brewRatio
            )
        }

        // 2. Channeling-Schutz (schnell + bitter)
        if (input.brewTimeSeconds < 22 && input.tasteScore >= 2) {
            return DialInResult(
                category = RecommendationCategory.CHANNELING_SUSPECTED,
                recommendation = "Verdacht auf Channeling: Nicht gröber mahlen. Puck-Prep (Verteilung/Tampen) prüfen und ggf. 1 Stufe feiner testen.",
                suggestGodShot = false,
                innerBurrWarning = null,
                freshnessStatus = freshnessStatus,
                freshnessHint = freshnessHint,
                brewRatio = brewRatio
            )
        }

        // 3. Sauer (tasteScore <= -2)
        if (input.tasteScore <= -2) {
            return evaluateSour(
                grindSize = grindSize,
                innerBurr = innerBurr,
                temperature = temperature,
                brewTimeSeconds = input.brewTimeSeconds,
                brewRatio = brewRatio,
                freshnessStatus = freshnessStatus,
                freshnessHint = freshnessHint
            )
        }

        // 4. Bitter (tasteScore >= 2, brewTimeSeconds >= 22)
        return evaluateBitter(
            grindSize = grindSize,
            innerBurr = innerBurr,
            temperature = temperature,
            brewTimeSeconds = input.brewTimeSeconds,
            brewRatio = brewRatio,
            freshnessStatus = freshnessStatus,
            freshnessHint = freshnessHint
        )
    }

    private fun evaluateSour(
        grindSize: Int,
        innerBurr: Int,
        temperature: Int,
        brewTimeSeconds: Int,
        brewRatio: Double,
        freshnessStatus: FreshnessStatus,
        freshnessHint: String?
    ): DialInResult {
        return when {
            brewTimeSeconds < 24 -> {
                val innerBurrWarning = buildFinerInnerBurrWarning(grindSize, innerBurr)
                val baseRecommendation = when {
                    grindSize <= 1 -> "Mahlgrad ist am feinsten Limit (Stufe 1)."
                    grindSize == 2 -> "1 Stufe feiner mahlen (Richtung 1)."
                    else -> "1–2 Stufen feiner mahlen (Richtung ${grindSize - 1} bis ${grindSize - 2})."
                }
                DialInResult(
                    category = RecommendationCategory.GRIND_FINER,
                    recommendation = appendWarning(baseRecommendation, innerBurrWarning),
                    suggestGodShot = false,
                    innerBurrWarning = innerBurrWarning,
                    freshnessStatus = freshnessStatus,
                    freshnessHint = freshnessHint,
                    brewRatio = brewRatio
                )
            }

            brewTimeSeconds in 24..32 -> {
                when {
                    brewRatio < 2.2 -> DialInResult(
                        category = RecommendationCategory.ADJUST_YIELD,
                        recommendation = "Zeit passt – Yield erhöhen (Richtung 1:2,3–1:2,5).",
                        suggestGodShot = false,
                        innerBurrWarning = null,
                        freshnessStatus = freshnessStatus,
                        freshnessHint = freshnessHint,
                        brewRatio = brewRatio
                    )

                    temperature < MAX_TEMPERATURE -> DialInResult(
                        category = RecommendationCategory.ADJUST_TEMPERATURE,
                        recommendation = "Temperatur um +1 Stufe erhöhen (auf ${formatTemperature(temperature + 1)}).",
                        suggestGodShot = false,
                        innerBurrWarning = null,
                        freshnessStatus = freshnessStatus,
                        freshnessHint = freshnessHint,
                        brewRatio = brewRatio
                    )

                    else -> {
                        val innerBurrWarning = buildFinerInnerBurrWarning(grindSize, innerBurr)
                        val baseRecommendation = if (grindSize > MIN_GRIND_SIZE) {
                            "1 Stufe feiner mahlen (Richtung ${grindSize - 1})."
                        } else {
                            "1 Stufe feiner mahlen."
                        }
                        DialInResult(
                            category = RecommendationCategory.GRIND_FINER,
                            recommendation = appendWarning(baseRecommendation, innerBurrWarning),
                            suggestGodShot = false,
                            innerBurrWarning = innerBurrWarning,
                            freshnessStatus = freshnessStatus,
                            freshnessHint = freshnessHint,
                            brewRatio = brewRatio
                        )
                    }
                }
            }

            else -> DialInResult(
                category = RecommendationCategory.CHECK_PUCK_PREP,
                recommendation = "Läuft langsam, schmeckt aber sauer (mögliches Channeling oder sehr helle Röstung): Puck-Prep prüfen oder Ratio Richtung 1:2,5 erhöhen.",
                suggestGodShot = false,
                innerBurrWarning = null,
                freshnessStatus = freshnessStatus,
                freshnessHint = freshnessHint,
                brewRatio = brewRatio
            )
        }
    }

    private fun evaluateBitter(
        grindSize: Int,
        innerBurr: Int,
        temperature: Int,
        brewTimeSeconds: Int,
        brewRatio: Double,
        freshnessStatus: FreshnessStatus,
        freshnessHint: String?
    ): DialInResult {
        return when {
            brewTimeSeconds > 33 -> {
                val innerBurrWarning = buildCoarserInnerBurrWarning(grindSize, innerBurr)
                val baseRecommendation = when {
                    grindSize >= MAX_GRIND_SIZE -> "Mahlgrad ist am gröbsten Limit (Stufe 30)."
                    grindSize == 29 -> "1 Stufe gröber mahlen (Richtung 30)."
                    else -> "1–2 Stufen gröber mahlen (Richtung ${grindSize + 1} bis ${grindSize + 2})."
                }
                DialInResult(
                    category = RecommendationCategory.GRIND_COARSER,
                    recommendation = appendWarning(baseRecommendation, innerBurrWarning),
                    suggestGodShot = false,
                    innerBurrWarning = innerBurrWarning,
                    freshnessStatus = freshnessStatus,
                    freshnessHint = freshnessHint,
                    brewRatio = brewRatio
                )
            }

            brewTimeSeconds in 24..33 -> {
                when {
                    brewRatio > 1.9 -> DialInResult(
                        category = RecommendationCategory.ADJUST_YIELD,
                        recommendation = "Zeit passt – Yield verkürzen (Richtung 1:1,8–1:2,0).",
                        suggestGodShot = false,
                        innerBurrWarning = null,
                        freshnessStatus = freshnessStatus,
                        freshnessHint = freshnessHint,
                        brewRatio = brewRatio
                    )

                    temperature > MIN_TEMPERATURE -> DialInResult(
                        category = RecommendationCategory.ADJUST_TEMPERATURE,
                        recommendation = "Temperatur um -1 Stufe senken (auf ${formatTemperature(temperature - 1)}).",
                        suggestGodShot = false,
                        innerBurrWarning = null,
                        freshnessStatus = freshnessStatus,
                        freshnessHint = freshnessHint,
                        brewRatio = brewRatio
                    )

                    else -> {
                        val innerBurrWarning = buildCoarserInnerBurrWarning(grindSize, innerBurr)
                        val baseRecommendation = if (grindSize < MAX_GRIND_SIZE) {
                            "1 Stufe gröber mahlen (Richtung ${grindSize + 1})."
                        } else {
                            "1 Stufe gröber mahlen."
                        }
                        DialInResult(
                            category = RecommendationCategory.GRIND_COARSER,
                            recommendation = appendWarning(baseRecommendation, innerBurrWarning),
                            suggestGodShot = false,
                            innerBurrWarning = innerBurrWarning,
                            freshnessStatus = freshnessStatus,
                            freshnessHint = freshnessHint,
                            brewRatio = brewRatio
                        )
                    }
                }
            }

            else -> {
                // 22..23 Sekunden: Grenzbereich schnell & bitter
                when {
                    brewRatio > 1.9 -> DialInResult(
                        category = RecommendationCategory.ADJUST_YIELD,
                        recommendation = "Bezug recht schnell und bitter – Yield verkürzen (Richtung 1:1,8–1:2,0) und Puck-Prep prüfen.",
                        suggestGodShot = false,
                        innerBurrWarning = null,
                        freshnessStatus = freshnessStatus,
                        freshnessHint = freshnessHint,
                        brewRatio = brewRatio
                    )

                    temperature > MIN_TEMPERATURE -> DialInResult(
                        category = RecommendationCategory.ADJUST_TEMPERATURE,
                        recommendation = "Bezug recht schnell und bitter – Temperatur um -1 Stufe senken (auf ${formatTemperature(temperature - 1)}) und Puck-Prep prüfen.",
                        suggestGodShot = false,
                        innerBurrWarning = null,
                        freshnessStatus = freshnessStatus,
                        freshnessHint = freshnessHint,
                        brewRatio = brewRatio
                    )

                    else -> DialInResult(
                        category = RecommendationCategory.CHECK_PUCK_PREP,
                        recommendation = "Bezug recht schnell und bitter – Puck-Prep (Verteilung/Tampen) prüfen.",
                        suggestGodShot = false,
                        innerBurrWarning = null,
                        freshnessStatus = freshnessStatus,
                        freshnessHint = freshnessHint,
                        brewRatio = brewRatio
                    )
                }
            }
        }
    }

    private fun buildFinerInnerBurrWarning(grindSize: Int, innerBurr: Int): String? {
        if (grindSize > 3) return null
        return if (innerBurr > MIN_INNER_BURR) {
            "Hinweis: Mahlgrad sehr niedrig – Inner Burr 1 Stufe feiner stellen (auf ${innerBurr - 1})."
        } else {
            "Hinweis: Inner Burr bereits auf Stufe 1 (feinstes Limit). Ggf. Dosis leicht erhöhen."
        }
    }

    private fun buildCoarserInnerBurrWarning(grindSize: Int, innerBurr: Int): String? {
        if (grindSize < 28) return null
        return if (innerBurr < MAX_INNER_BURR) {
            "Hinweis: Mahlgrad sehr grob – Inner Burr 1 Stufe gröber stellen (auf ${innerBurr + 1})."
        } else {
            "Hinweis: Inner Burr bereits auf Stufe 10 (gröbstes Limit). Ggf. Dosis leicht reduzieren."
        }
    }

    private fun appendWarning(base: String, warning: String?): String {
        return if (warning != null) "$base $warning" else base
    }

    private fun evaluateFreshness(daysOffRoast: Int?): Pair<FreshnessStatus, String?> {
        if (daysOffRoast == null) return FreshnessStatus.UNKNOWN to null
        return when {
            daysOffRoast < 7 -> FreshnessStatus.TOO_FRESH to
                "Sehr frisch (< 7 Tage) – viel CO₂, Bezug kann unruhig laufen."
            daysOffRoast > 90 -> FreshnessStatus.OLD to
                "Ältere Röstung – ggf. etwas feiner mahlen oder Dosis leicht erhöhen."
            else -> FreshnessStatus.OPTIMAL to null
        }
    }
}
