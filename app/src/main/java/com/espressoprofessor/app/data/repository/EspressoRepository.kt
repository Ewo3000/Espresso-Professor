package com.espressoprofessor.app.data.repository

import androidx.room.withTransaction
import com.espressoprofessor.app.data.local.EspressoDatabase
import com.espressoprofessor.app.data.local.entity.BasketType
import com.espressoprofessor.app.data.local.entity.Bean
import com.espressoprofessor.app.data.local.entity.BeanStatus
import com.espressoprofessor.app.data.local.entity.RoastLevel
import com.espressoprofessor.app.data.local.entity.Shot
import com.espressoprofessor.app.data.preferences.AppSettings
import com.espressoprofessor.app.data.preferences.SettingsDataStore
import com.espressoprofessor.app.data.storage.ImageStorageManager
import com.espressoprofessor.app.domain.engine.DialInInput
import com.espressoprofessor.app.domain.engine.DialInRuleEngine
import com.espressoprofessor.app.domain.engine.FreshnessStatus
import com.espressoprofessor.app.domain.model.BaselineSource
import com.espressoprofessor.app.domain.model.BeanWithSummary
import com.espressoprofessor.app.domain.model.SavedShotFeedback
import com.espressoprofessor.app.domain.model.ShotBaseline
import com.espressoprofessor.app.domain.model.calculateDaysOffRoast
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import java.time.LocalDate

class EspressoRepository(
    private val database: EspressoDatabase,
    private val settingsDataStore: SettingsDataStore,
    private val imageStorageManager: ImageStorageManager
) {
    private val beanDao = database.beanDao()
    private val shotDao = database.shotDao()

    val settings: Flow<AppSettings> = settingsDataStore.settings

    val allBeansWithSummary: Flow<List<BeanWithSummary>> = combine(
        beanDao.observeAllBeans(),
        shotDao.observeAllShots(),
        settingsDataStore.settings
    ) { beans, shots, appSettings ->
        val shotsByBean = shots.groupBy { it.beanId }
        val today = LocalDate.now()

        beans.map { bean ->
            val beanShots = shotsByBean[bean.id].orEmpty()
            val latestShot = beanShots.firstOrNull()
            val godShot = bean.godShotId?.let { gid -> beanShots.firstOrNull { it.id == gid } }
                ?: beanShots.firstOrNull { it.isGodShot }
            val daysOffRoast = calculateDaysOffRoast(bean.roastDate, today)
            val (freshnessStatus, freshnessHint) = classifyFreshness(daysOffRoast)

            BeanWithSummary(
                bean = bean,
                latestShot = latestShot,
                godShot = godShot,
                shotCount = beanShots.size,
                isReactivatedPendingShot = bean.id in appSettings.reactivatedBeanIds,
                daysOffRoast = daysOffRoast,
                freshnessStatus = freshnessStatus,
                freshnessHint = freshnessHint
            )
        }
    }

    val activeHopperBeans: Flow<List<BeanWithSummary>> = allBeansWithSummary.combine(
        settingsDataStore.settings
    ) { list, _ ->
        list.filter { it.bean.status == BeanStatus.ACTIVE_HOPPER }
    }

    fun observeBean(beanId: Long): Flow<Bean?> = beanDao.observeBeanById(beanId)

    fun observeShotsForBean(beanId: Long): Flow<List<Shot>> = shotDao.observeShotsForBean(beanId)

    suspend fun getBean(beanId: Long): Bean? = beanDao.getBeanById(beanId)

    suspend fun saveBean(
        id: Long? = null,
        roaster: String,
        name: String,
        imagePath: String?,
        roastLevel: RoastLevel,
        roastDate: LocalDate?,
        tastingNotes: String?,
        status: BeanStatus
    ): Long {
        val now = System.currentTimeMillis()
        val trimmedNotes = tastingNotes?.trim()?.takeIf { it.isNotEmpty() }

        return if (id == null || id <= 0L) {
            val newBean = Bean(
                roaster = roaster.trim(),
                name = name.trim(),
                imagePath = imagePath,
                roastLevel = roastLevel,
                roastDate = roastDate,
                tastingNotes = trimmedNotes,
                status = status,
                createdAt = now,
                updatedAt = now
            )
            beanDao.insert(newBean)
        } else {
            val existing = beanDao.getBeanById(id)
            if (existing != null) {
                val oldImagePath = existing.imagePath
                val updated = existing.copy(
                    roaster = roaster.trim(),
                    name = name.trim(),
                    imagePath = imagePath,
                    roastLevel = roastLevel,
                    roastDate = roastDate,
                    tastingNotes = trimmedNotes,
                    status = status,
                    updatedAt = now
                )
                beanDao.update(updated)
                if (oldImagePath != null && oldImagePath != imagePath) {
                    imageStorageManager.deleteImage(oldImagePath)
                }
                existing.id
            } else {
                beanDao.insert(
                    Bean(
                        roaster = roaster.trim(),
                        name = name.trim(),
                        imagePath = imagePath,
                        roastLevel = roastLevel,
                        roastDate = roastDate,
                        tastingNotes = trimmedNotes,
                        status = status,
                        createdAt = now,
                        updatedAt = now
                    )
                )
            }
        }
    }

    suspend fun deleteBean(bean: Bean) {
        beanDao.deleteById(bean.id)
        settingsDataStore.clearBeanReactivated(bean.id)
        imageStorageManager.deleteImage(bean.imagePath)
    }

    suspend fun archiveBean(beanId: Long) {
        val bean = beanDao.getBeanById(beanId) ?: return
        beanDao.updateStatusAndRoastDate(
            beanId = beanId,
            status = BeanStatus.ARCHIVED,
            roastDate = bean.roastDate,
            updatedAt = System.currentTimeMillis()
        )
        settingsDataStore.clearBeanReactivated(beanId)
    }

    suspend fun reactivateBean(beanId: Long, newRoastDate: LocalDate?) {
        val bean = beanDao.getBeanById(beanId) ?: return
        val updatedRoastDate = newRoastDate ?: bean.roastDate
        beanDao.updateStatusAndRoastDate(
            beanId = beanId,
            status = BeanStatus.ACTIVE_HOPPER,
            roastDate = updatedRoastDate,
            updatedAt = System.currentTimeMillis()
        )
        if (bean.godShotId != null) {
            settingsDataStore.markBeanReactivated(beanId)
        }
    }

    suspend fun getShotBaseline(beanId: Long): ShotBaseline {
        val bean = beanDao.getBeanById(beanId)
        val appSettings = settingsDataStore.settings.first()
        val latestShot = shotDao.getLatestShotForBean(beanId)
        val godShot = bean?.godShotId?.let { shotDao.getShotById(it) }

        return when {
            beanId in appSettings.reactivatedBeanIds && godShot != null -> {
                ShotBaseline(
                    basketType = godShot.basketType,
                    innerBurr = godShot.innerBurr,
                    grindSize = godShot.grindSize,
                    temperature = godShot.temperature,
                    doseGrams = godShot.doseGrams,
                    grindTimeSeconds = godShot.grindTimeSeconds,
                    yieldGrams = godShot.yieldGrams,
                    brewTimeSeconds = godShot.brewTimeSeconds,
                    source = BaselineSource.REACTIVATED_GOD_SHOT
                )
            }

            latestShot != null -> {
                ShotBaseline(
                    basketType = latestShot.basketType,
                    innerBurr = latestShot.innerBurr,
                    grindSize = latestShot.grindSize,
                    temperature = latestShot.temperature,
                    doseGrams = latestShot.doseGrams,
                    grindTimeSeconds = latestShot.grindTimeSeconds,
                    yieldGrams = latestShot.yieldGrams,
                    brewTimeSeconds = latestShot.brewTimeSeconds,
                    source = BaselineSource.LAST_SHOT
                )
            }

            godShot != null -> {
                ShotBaseline(
                    basketType = godShot.basketType,
                    innerBurr = godShot.innerBurr,
                    grindSize = godShot.grindSize,
                    temperature = godShot.temperature,
                    doseGrams = godShot.doseGrams,
                    grindTimeSeconds = godShot.grindTimeSeconds,
                    yieldGrams = godShot.yieldGrams,
                    brewTimeSeconds = godShot.brewTimeSeconds,
                    source = BaselineSource.GOD_SHOT
                )
            }

            else -> {
                ShotBaseline(
                    basketType = BasketType.DOUBLE,
                    innerBurr = appSettings.defaultInnerBurr,
                    grindSize = 14,
                    temperature = 0,
                    doseGrams = 18.0,
                    grindTimeSeconds = null,
                    yieldGrams = 36.0,
                    brewTimeSeconds = 28,
                    source = BaselineSource.DEFAULT_BARISTA_PRO
                )
            }
        }
    }

    suspend fun logShot(
        beanId: Long,
        basketType: BasketType,
        innerBurr: Int,
        grindSize: Int,
        temperature: Int,
        doseGrams: Double,
        grindTimeSeconds: Double? = null,
        yieldGrams: Double,
        brewTimeSeconds: Int,
        tasteScore: Int,
        notes: String?
    ): SavedShotFeedback {
        val now = System.currentTimeMillis()
        val bean = beanDao.getBeanById(beanId)
        val daysOffRoast = calculateDaysOffRoast(bean?.roastDate, now)

        val dialInResult = DialInRuleEngine.evaluate(
            DialInInput(
                grindSize = grindSize,
                innerBurr = innerBurr,
                temperature = temperature,
                doseGrams = doseGrams,
                yieldGrams = yieldGrams,
                brewTimeSeconds = brewTimeSeconds,
                tasteScore = tasteScore,
                daysOffRoast = daysOffRoast
            )
        )

        val sanitizedGrindTime = grindTimeSeconds
            ?.takeIf { it.isFinite() && it > 0.0 }
            ?.coerceIn(Shot.MIN_GRIND_TIME_SECONDS, Shot.MAX_GRIND_TIME_SECONDS)

        val shotToInsert = Shot(
            beanId = beanId,
            timestamp = now,
            basketType = basketType,
            innerBurr = innerBurr.coerceIn(
                DialInRuleEngine.MIN_INNER_BURR,
                DialInRuleEngine.MAX_INNER_BURR
            ),
            grindSize = grindSize.coerceIn(
                DialInRuleEngine.MIN_GRIND_SIZE,
                DialInRuleEngine.MAX_GRIND_SIZE
            ),
            temperature = temperature.coerceIn(
                DialInRuleEngine.MIN_TEMPERATURE,
                DialInRuleEngine.MAX_TEMPERATURE
            ),
            doseGrams = doseGrams,
            grindTimeSeconds = sanitizedGrindTime,
            yieldGrams = yieldGrams,
            brewTimeSeconds = brewTimeSeconds.coerceAtLeast(1),
            tasteScore = tasteScore.coerceIn(-5, 5),
            recommendation = dialInResult.recommendation,
            isGodShot = false,
            notes = notes?.trim()?.takeIf { it.isNotEmpty() }
        )

        val insertedId = database.withTransaction {
            val id = shotDao.insert(shotToInsert)
            bean?.let {
                beanDao.update(it.copy(updatedAt = now))
            }
            id
        }

        settingsDataStore.clearBeanReactivated(beanId)

        return SavedShotFeedback(
            shot = shotToInsert.copy(id = insertedId),
            dialInResult = dialInResult
        )
    }

    suspend fun setGodShot(beanId: Long, shotId: Long) {
        val now = System.currentTimeMillis()
        database.withTransaction {
            shotDao.clearGodShotForBean(beanId)
            shotDao.markGodShot(shotId)
            beanDao.updateGodShotId(beanId = beanId, shotId = shotId, updatedAt = now)
        }
    }

    suspend fun deleteShot(shot: Shot) {
        val now = System.currentTimeMillis()
        database.withTransaction {
            val bean = beanDao.getBeanById(shot.beanId)
            shotDao.deleteById(shot.id)
            if (bean != null && bean.godShotId == shot.id) {
                beanDao.updateGodShotId(beanId = bean.id, shotId = null, updatedAt = now)
            }
        }
    }

    private fun classifyFreshness(daysOffRoast: Int?): Pair<FreshnessStatus, String?> {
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
