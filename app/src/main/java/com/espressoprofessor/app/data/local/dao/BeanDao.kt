package com.espressoprofessor.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.espressoprofessor.app.data.local.entity.Bean
import com.espressoprofessor.app.data.local.entity.BeanStatus
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

@Dao
interface BeanDao {

    @Query("SELECT * FROM beans ORDER BY CASE WHEN status = 'ACTIVE_HOPPER' THEN 0 ELSE 1 END, updatedAt DESC, id DESC")
    fun observeAllBeans(): Flow<List<Bean>>

    @Query("SELECT * FROM beans WHERE status = 'ACTIVE_HOPPER' ORDER BY updatedAt DESC, id DESC")
    fun observeActiveBeans(): Flow<List<Bean>>

    @Query("SELECT * FROM beans WHERE id = :id LIMIT 1")
    fun observeBeanById(id: Long): Flow<Bean?>

    @Query("SELECT * FROM beans WHERE id = :id LIMIT 1")
    suspend fun getBeanById(id: Long): Bean?

    @Query("SELECT * FROM beans ORDER BY id ASC")
    suspend fun getAllBeansOnce(): List<Bean>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(bean: Bean): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(beans: List<Bean>)

    @Update
    suspend fun update(bean: Bean)

    @Query("DELETE FROM beans WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM beans")
    suspend fun deleteAll()

    @Query("UPDATE beans SET godShotId = :shotId, updatedAt = :updatedAt WHERE id = :beanId")
    suspend fun updateGodShotId(beanId: Long, shotId: Long?, updatedAt: Long)

    @Query("UPDATE beans SET status = :status, roastDate = :roastDate, updatedAt = :updatedAt WHERE id = :beanId")
    suspend fun updateStatusAndRoastDate(
        beanId: Long,
        status: BeanStatus,
        roastDate: LocalDate?,
        updatedAt: Long
    )
}
