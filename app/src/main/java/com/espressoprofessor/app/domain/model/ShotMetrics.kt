package com.espressoprofessor.app.domain.model

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

fun calculateBrewRatio(doseGrams: Double, yieldGrams: Double): Double {
    if (doseGrams <= 0.0 || yieldGrams < 0.0) return 0.0
    return yieldGrams / doseGrams
}

fun formatBrewRatioGerman(ratio: Double): String {
    val safeRatio = if (ratio.isFinite() && ratio >= 0.0) ratio else 0.0
    return String.format(Locale.GERMANY, "1 : %.1f", safeRatio)
}

fun formatGramsGerman(grams: Double): String {
    val safeGrams = if (grams.isFinite() && grams >= 0.0) grams else 0.0
    return String.format(Locale.GERMANY, "%.1f g", safeGrams)
}

fun formatSecondsGerman(seconds: Double): String {
    val safeSeconds = if (seconds.isFinite() && seconds >= 0.0) seconds else 0.0
    return String.format(Locale.GERMANY, "%.1f s", safeSeconds)
}

fun formatDoseSummaryGerman(doseGrams: Double, grindTimeSeconds: Double?): String {
    val gramsText = formatGramsGerman(doseGrams)
    return if (grindTimeSeconds != null && grindTimeSeconds.isFinite() && grindTimeSeconds > 0.0) {
        "$gramsText (${formatSecondsGerman(grindTimeSeconds)})"
    } else {
        gramsText
    }
}

fun formatTemperature(temp: Int): String = when {
    temp > 0 -> "+$temp"
    else -> temp.toString()
}

fun calculateDaysOffRoast(
    roastDate: LocalDate?,
    referenceDate: LocalDate = LocalDate.now()
): Int? {
    if (roastDate == null) return null
    return ChronoUnit.DAYS.between(roastDate, referenceDate).toInt()
}

fun calculateDaysOffRoast(
    roastDate: LocalDate?,
    shotTimestampMillis: Long,
    zoneId: ZoneId = ZoneId.systemDefault()
): Int? {
    if (roastDate == null) return null
    val shotDate = Instant.ofEpochMilli(shotTimestampMillis).atZone(zoneId).toLocalDate()
    return ChronoUnit.DAYS.between(roastDate, shotDate).toInt()
}

fun formatDaysOffRoastGerman(days: Int?): String? {
    if (days == null) return null
    return when {
        days < 0 -> "Röstung in ${-days} Tag(en)"
        days == 0 -> "Heute geröstet"
        days == 1 -> "1 Tag nach Röstung"
        else -> "$days Tage nach Röstung"
    }
}

fun formatGermanDate(date: LocalDate): String =
    date.format(DateTimeFormatter.ofPattern("dd.MM.yyyy", Locale.GERMANY))

fun formatShotTimestampGerman(
    timestampMillis: Long,
    zoneId: ZoneId = ZoneId.systemDefault()
): String {
    val dateTime = Instant.ofEpochMilli(timestampMillis).atZone(zoneId)
    return dateTime.format(DateTimeFormatter.ofPattern("dd.MM.yyyy · HH:mm", Locale.GERMANY))
}

fun tasteScoreLabel(score: Int): String = when (score) {
    -5 -> "Stark sauer"
    -4 -> "Deutlich sauer"
    -3 -> "Sauer"
    -2 -> "Leicht sauer"
    -1 -> "Minimal spritzig"
    0 -> "Ausgewogen"
    1 -> "Minimal herb"
    2 -> "Leicht bitter"
    3 -> "Bitter"
    4 -> "Deutlich bitter"
    5 -> "Stark bitter"
    else -> "Unbekannt"
}
