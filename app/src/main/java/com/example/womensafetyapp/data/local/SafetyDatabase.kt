package com.example.womensafetyapp.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.womensafetyapp.data.local.dao.AlertDao
import com.example.womensafetyapp.data.local.dao.ContactDao
import com.example.womensafetyapp.data.local.dao.LocationDao
import com.example.womensafetyapp.data.local.dao.UserDao
import com.example.womensafetyapp.data.local.entity.AlertEntity
import com.example.womensafetyapp.data.local.entity.ContactEntity
import com.example.womensafetyapp.data.local.entity.LocationEntity
import com.example.womensafetyapp.data.local.entity.UserEntity

@Database(
    entities = [
        UserEntity::class,
        ContactEntity::class,
        AlertEntity::class,
        LocationEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class SafetyDatabase : RoomDatabase() {

    abstract fun userDao(): UserDao
    abstract fun contactDao(): ContactDao
    abstract fun alertDao(): AlertDao
    abstract fun locationDao(): LocationDao

    companion object {
        private const val DATABASE_NAME = "women_safety_database.db"

        @Volatile
        private var INSTANCE: SafetyDatabase? = null

        fun getInstance(context: Context): SafetyDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    SafetyDatabase::class.java,
                    DATABASE_NAME
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
