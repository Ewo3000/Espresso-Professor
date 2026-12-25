package com.espressoprofessor.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Ignore
import androidx.room.Index
import androidx.room.PrimaryKey
import com.espressoprofessor.app.domain.model.calculateBrewRatio
import com.espressoprofessor.app.domain.model.calculateDaysOffRoast
import java.time.LocalDate

@Entity(
    tableName = "shots",
    foreignKeys = [
        ForeignKey(
            entity = Bean::class,
            parentColumns = ["id"],
            childColumns = ["beanId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["beanId"]),
        Index(value = ["timestamp"])
    ]
)
data class Shot(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val beanId: Long,
    val timestamp: Long = System.currentTimeMillis(),
    val basketType: BasketType = BasketType.DOUBLE,
    val innerBurr: Int = 6,
    val grindSize: Int = 14,
    val temperature: Int = 0,
    val doseGrams: Double = 18.0,
    val grindTimeSeconds: Double? = null,
    val yieldGrams: Double = 36.0,
    val brewTimeSeconds: Int = 28,
    val tasteScore: Int = 0,
    val recommendation: String = "",
    val isGodShot: Boolean = false,
    val notes: String? = null
) {
    @get:Ignore
    val brewRatio: Double
        get() = calculateBrewRatio(doseGrams, yieldGrams)

    fun daysOffRoast(roastDate: LocalDate?): Int? =
        calculateDaysOffRoast(roastDate, timestamp)

    companion object {
        const val MIN_GRIND_TIME_SECONDS = 3.0
        const val MAX_GRIND_TIME_SECONDS = 30.0
        const val DEFAULT_SINGLE_GRIND_TIME_SECONDS = 7.5
        const val DEFAULT_DOUBLE_GRIND_TIME_SECONDS = 14.0
    }
}
