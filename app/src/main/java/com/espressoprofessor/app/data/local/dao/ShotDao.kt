package com.espressoprofessor.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.espressoprofessor.app.data.local.entity.Shot
import kotlinx.coroutines.flow.Flow

@Dao
interface ShotDao {

    @Query("SELECT * FROM shots ORDER BY timestamp DESC, id DESC")
    fun observeAllShots(): Flow<List<Shot>>

    @Query("SELECT * FROM shots WHERE beanId = :beanId ORDER BY timestamp DESC, id DESC")
    fun observeShotsForBean(beanId: Long): Flow<List<Shot>>

    @Query("SELECT * FROM shots WHERE beanId = :beanId ORDER BY timestamp DESC, id DESC LIMIT 1")
    fun observeLatestShotForBean(beanId: Long): Flow<Shot?>

    @Query("SELECT * FROM shots WHERE beanId = :beanId ORDER BY timestamp DESC, id DESC LIMIT 1")
    suspend fun getLatestShotForBean(beanId: Long): Shot?

    @Query("SELECT * FROM shots WHERE id = :id LIMIT 1")
    suspend fun getShotById(id: Long): Shot?

    @Query("SELECT * FROM shots ORDER BY id ASC")
    suspend fun getAllShotsOnce(): List<Shot>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(shot: Shot): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(shots: List<Shot>)

    @Query("DELETE FROM shots WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM shots")
    suspend fun deleteAll()

    @Query("UPDATE shots SET isGodShot = 0 WHERE beanId = :beanId")
    suspend fun clearGodShotForBean(beanId: Long)

    @Query("UPDATE shots SET isGodShot = 1 WHERE id = :shotId")
    suspend fun markGodShot(shotId: Long)
}
