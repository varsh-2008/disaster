package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [IncidentEntity::class], version = 1, exportSchema = false)
abstract class ResQDatabase : RoomDatabase() {
  abstract fun incidentDao(): IncidentDao

  companion object {
    @Volatile private var INSTANCE: ResQDatabase? = null

    fun getInstance(context: Context): ResQDatabase =
      INSTANCE
        ?: synchronized(this) {
          INSTANCE
            ?: Room.databaseBuilder(
                context.applicationContext,
                ResQDatabase::class.java,
                "resq_command_db",
              )
              .build()
              .also { INSTANCE = it }
        }
  }
}
