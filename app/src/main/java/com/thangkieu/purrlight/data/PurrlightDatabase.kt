package com.thangkieu.purrlight.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [BookEntity::class, HighlightEntity::class], version = 1, exportSchema = true)
abstract class PurrlightDatabase : RoomDatabase() {
    abstract fun dao(): PurrlightDao

    companion object {
        @Volatile private var instance: PurrlightDatabase? = null

        fun get(context: Context): PurrlightDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, PurrlightDatabase::class.java, "purrlight.db")
                .build().also { instance = it }
        }
    }
}
