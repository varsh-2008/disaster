package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface IncidentDao {
  @Query("SELECT * FROM incidents ORDER BY createdAtEpochMs DESC")
  fun observeAllIncidents(): Flow<List<IncidentEntity>>

  @Query("SELECT COUNT(*) FROM incidents")
  suspend fun countAll(): Int

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertIncident(entity: IncidentEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertAll(entities: List<IncidentEntity>)

  @Query("DELETE FROM incidents WHERE id = :id")
  suspend fun deleteById(id: String)

  @Query("DELETE FROM incidents WHERE isDemoData = 1")
  suspend fun deleteDemoIncidents()
}
