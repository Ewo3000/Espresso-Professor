package com.espressoprofessor.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.espressoprofessor.app.data.local.dao.BeanDao
import com.espressoprofessor.app.data.local.dao.ShotDao
import com.espressoprofessor.app.data.local.entity.Bean
import com.espressoprofessor.app.data.local.entity.Shot

@Database(
    entities = [Bean::class, Shot::class],
    version = 1,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class EspressoDatabase : RoomDatabase() {
    abstract fun beanDao(): BeanDao
    abstract fun shotDao(): ShotDao

    companion object {
        private const val DATABASE_NAME = "espresso_professor.db"

        fun create(context: Context): EspressoDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                EspressoDatabase::class.java,
                DATABASE_NAME
            )
                .fallbackToDestructiveMigration(dropAllTables = false)
                .build()
    }
}
