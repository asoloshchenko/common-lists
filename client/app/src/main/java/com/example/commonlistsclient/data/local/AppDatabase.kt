package com.example.commonlistsclient.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * Локальная база — единственный источник истины для UI (требование T1).
 * Сеть, когда появится, будет писать сюда же, а не в состояние экрана.
 */
@Database(
    entities = [ListEntity::class, CategoryEntity::class, ItemEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun listDao(): ListDao
    abstract fun categoryDao(): CategoryDao
    abstract fun itemDao(): ItemDao

    companion object {
        private const val DATABASE_NAME = "common-lists.db"

        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                DATABASE_NAME,
            ).build()
    }
}
