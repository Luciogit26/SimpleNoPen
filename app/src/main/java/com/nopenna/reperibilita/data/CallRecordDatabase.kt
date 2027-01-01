package com.nopenna.reperibilita.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [CallRecord::class], version = 1, exportSchema = false)
abstract class CallRecordDatabase : RoomDatabase() {
    abstract fun callRecordDao(): CallRecordDao

    companion object {
        @Volatile
        private var INSTANCE: CallRecordDatabase? = null

        fun getDatabase(context: Context): CallRecordDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    CallRecordDatabase::class.java,
                    "call_record_database"
                ).build()
                INSTANCE = instance
                instance
            }
        }
    }
}
