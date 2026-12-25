package com.espressoprofessor.app.domain.model

import com.espressoprofessor.app.data.local.entity.BasketType
import com.espressoprofessor.app.data.local.entity.Bean
import com.espressoprofessor.app.data.local.entity.Shot
import com.espressoprofessor.app.domain.engine.DialInResult
import com.espressoprofessor.app.domain.engine.FreshnessStatus

data class BeanWithSummary(
    val bean: Bean,
    val latestShot: Shot?,
    val godShot: Shot?,
    val shotCount: Int,
    val isReactivatedPendingShot: Boolean,
    val daysOffRoast: Int?,
    val freshnessStatus: FreshnessStatus,
    val freshnessHint: String?
) {
    val targetRecipeShot: Shot?
        get() = if (isReactivatedPendingShot && godShot != null) {
            godShot
        } else {
            latestShot ?: godShot
        }
}

enum class BaselineSource(val labelDe: String) {
    REACTIVATED_GOD_SHOT("God Shot (Wiederkauf)"),
    LAST_SHOT("Letzter Bezug (Delta)"),
    GOD_SHOT("Gespeicherter God Shot"),
    DEFAULT_BARISTA_PRO("Barista Pro Standard")
}

data class ShotBaseline(
    val basketType: BasketType,
    val innerBurr: Int,
    val grindSize: Int,
    val temperature: Int,
    val doseGrams: Double,
    val grindTimeSeconds: Double? = null,
    val yieldGrams: Double,
    val brewTimeSeconds: Int,
    val source: BaselineSource
)

data class SavedShotFeedback(
    val shot: Shot,
    val dialInResult: DialInResult
)
