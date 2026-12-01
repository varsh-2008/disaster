package com.example.data.local

import com.example.domain.model.IncidentAssessment
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class IncidentRepository(private val dao: IncidentDao) {
  val allIncidents: Flow<List<IncidentAssessment>> =
    dao.observeAllIncidents().map { list -> list.map { it.toDomain() } }

  suspend fun seedDemoDataIfEmpty() {
    if (dao.countAll() == 0) {
      val demos = DemoScenarioProvider.buildDemoIncidents().map { IncidentEntity.fromDomain(it) }
      dao.insertAll(demos)
    }
  }

  suspend fun restoreDemoIncidents() {
    val demos = DemoScenarioProvider.buildDemoIncidents().map { IncidentEntity.fromDomain(it) }
    dao.insertAll(demos)
  }

  suspend fun saveIncident(assessment: IncidentAssessment) {
    dao.insertIncident(IncidentEntity.fromDomain(assessment))
  }

  suspend fun deleteIncident(id: String) {
    dao.deleteById(id)
  }

  suspend fun clearDemoIncidents() {
    dao.deleteDemoIncidents()
  }
}
