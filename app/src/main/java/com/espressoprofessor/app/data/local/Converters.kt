package com.espressoprofessor.app.data.local

import androidx.room.TypeConverter
import com.espressoprofessor.app.data.local.entity.BasketType
import com.espressoprofessor.app.data.local.entity.BeanStatus
import com.espressoprofessor.app.data.local.entity.RoastLevel
import java.time.LocalDate

class Converters {

    @TypeConverter
    fun fromLocalDate(value: LocalDate?): String? = value?.toString()

    @TypeConverter
    fun toLocalDate(value: String?): LocalDate? =
        value?.takeIf { it.isNotBlank() }?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

    @TypeConverter
    fun fromRoastLevel(value: RoastLevel): String = value.name

    @TypeConverter
    fun toRoastLevel(value: String): RoastLevel =
        runCatching { RoastLevel.valueOf(value) }.getOrDefault(RoastLevel.MEDIUM)

    @TypeConverter
    fun fromBeanStatus(value: BeanStatus): String = value.name

    @TypeConverter
    fun toBeanStatus(value: String): BeanStatus =
        runCatching { BeanStatus.valueOf(value) }.getOrDefault(BeanStatus.ACTIVE_HOPPER)

    @TypeConverter
    fun fromBasketType(value: BasketType): String = value.name

    @TypeConverter
    fun toBasketType(value: String): BasketType =
        runCatching { BasketType.valueOf(value) }.getOrDefault(BasketType.DOUBLE)
}
