package com.espressoprofessor.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.LocalDate

@Entity(tableName = "beans")
data class Bean(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val roaster: String,
    val name: String,
    val imagePath: String? = null,
    val roastLevel: RoastLevel = RoastLevel.MEDIUM,
    val roastDate: LocalDate? = null,
    val tastingNotes: String? = null,
    val status: BeanStatus = BeanStatus.ACTIVE_HOPPER,
    val godShotId: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
