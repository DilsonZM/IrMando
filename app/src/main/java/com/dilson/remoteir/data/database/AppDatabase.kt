package com.dilson.remoteir.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.dilson.remoteir.data.dao.CustomIconDao
import com.dilson.remoteir.data.dao.ElementDao
import com.dilson.remoteir.data.dao.MacroDao
import com.dilson.remoteir.data.dao.PageDao
import com.dilson.remoteir.data.dao.ProfileDao
import com.dilson.remoteir.data.dao.TestResultDao
import com.dilson.remoteir.data.entities.CustomIconEntity
import com.dilson.remoteir.data.entities.ElementEntity
import com.dilson.remoteir.data.entities.MacroEntity
import com.dilson.remoteir.data.entities.PageEntity
import com.dilson.remoteir.data.entities.ProfileEntity
import com.dilson.remoteir.data.entities.TestResultEntity

@Database(
    entities = [
        ProfileEntity::class,
        PageEntity::class,
        ElementEntity::class,
        TestResultEntity::class,
        CustomIconEntity::class,
        MacroEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun profileDao(): ProfileDao
    abstract fun pageDao(): PageDao
    abstract fun elementDao(): ElementDao
    abstract fun testResultDao(): TestResultDao
    abstract fun customIconDao(): CustomIconDao
    abstract fun macroDao(): MacroDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        fun get(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "dil_remote_ir.db"
                )
                    .fallbackToDestructiveMigrationOnDowngrade()
                    .build()
                    .also { instance = it }
            }
    }
}
