package com.example.data.local

import com.example.domain.model.AffectedZone
import com.example.domain.model.AgentStatus
import com.example.domain.model.AgentStepTrace
import com.example.domain.model.BlockedCorridor
import com.example.domain.model.BoundingBoxNorm
import com.example.domain.model.CoordinateSource
import com.example.domain.model.DetectedObject
import com.example.domain.model.DetectionCategory
import com.example.domain.model.EmergencyFacility
import com.example.domain.model.FacilityType
import com.example.domain.model.GeoPoint
import com.example.domain.model.IncidentAssessment
import com.example.domain.model.MediaKind
import com.example.domain.model.PixelDisasterMetrics
import com.example.domain.model.RescueRecommendation
import com.example.domain.model.ResourceAllocation
import com.example.domain.model.SeverityLevel

/**
 * Clearly labeled DEMO SCENARIO dataset representing a simulated coastal flood exercise
 * (Charleston Harbor reference grid). Used only when demo mode is toggled on, and strictly
 * distinguished from real user-uploaded media analyses.
 */
object DemoScenarioProvider {

  val demoFacilities =
    listOf(
      EmergencyFacility(
        id = "fac_med_1",
        name = "[DEMO] Harbor Regional Trauma Center",
        type = FacilityType.HOSPITAL,
        latitude = 32.7854,
        longitude = -79.9489,
        capacityNote = "Simulated 42 ICU beds / Helipad active",
        isDemoData = true,
      ),
      EmergencyFacility(
        id = "fac_fire_1",
        name = "[DEMO] Station 04 Swift-Water Rescue",
        type = FacilityType.FIRE_STATION,
        latitude = 32.7791,
        longitude = -79.9354,
        capacityNote = "Simulated 3 inflatable boats staged",
        isDemoData = true,
      ),
      EmergencyFacility(
        id = "fac_shelter_1",
        name = "[DEMO] Civic Auditorium High-Ground Shelter",
        type = FacilityType.SHELTER,
        latitude = 32.7908,
        longitude = -79.9372,
        capacityNote = "Simulated 310/500 evacuees",
        isDemoData = true,
      ),
      EmergencyFacility(
        id = "fac_hub_1",
        name = "[DEMO] North Logistics Staging Depot",
        type = FacilityType.STAGING_HUB,
        latitude = 32.7982,
        longitude = -79.9430,
        capacityNote = "Simulated supply & generator staging",
        isDemoData = true,
      ),
    )

  val demoAffectedZones =
    listOf(
      AffectedZone(
        id = "zone_alpha",
        name = "[DEMO] Sector Alpha — East Causeway Bridge",
        centerLat = 32.7768,
        centerLon = -79.9278,
        radiusMeters = 420.0,
        severity = SeverityLevel.CRITICAL,
        summary = "Simulated storm-surge inundation over causeway approaches with stranded commuters.",
        isDemoData = true,
      ),
      AffectedZone(
        id = "zone_bravo",
        name = "[DEMO] Sector Bravo — Lower Market District",
        centerLat = 32.7815,
        centerLon = -79.9315,
        radiusMeters = 320.0,
        severity = SeverityLevel.HIGH,
        summary = "Simulated street-level flooding and stalled vehicles blocking north-south transit.",
        isDemoData = true,
      ),
      AffectedZone(
        id = "zone_charlie",
        name = "[DEMO] Sector Charlie — Calhoun Elevated Corridor",
        centerLat = 32.7875,
        centerLon = -79.9410,
        radiusMeters = 260.0,
        severity = SeverityLevel.MODERATE,
        summary = "Simulated partial drainage backup; passable for high-clearance vehicles.",
        isDemoData = true,
      ),
    )

  val demoBlockedCorridors =
    listOf(
      BlockedCorridor(
        id = "road_1",
        roadName = "[DEMO] East Bay Causeway Approach",
        points = listOf(32.7752 to -79.9265, 32.7774 to -79.9281, 32.7796 to -79.9293),
        reason = "Simulated 0.9m floodwater & submerged vehicles",
        isDemoData = true,
      ),
      BlockedCorridor(
        id = "road_2",
        roadName = "[DEMO] Lower Market St Connector",
        points = listOf(32.7805 to -79.9332, 32.7820 to -79.9301),
        reason = "Simulated storm debris & fallen utility poles",
        isDemoData = true,
      ),
    )

  fun buildDemoIncidents(): List<IncidentAssessment> =
    listOf(
      IncidentAssessment(
        id = "demo_inc_01",
        title = "[DEMO] East Causeway Bridge Surge",
        mediaKind = MediaKind.IMAGE,
        timestampIso = "2026-11-30T19:45:00Z",
        createdAtEpochMs = 1796067900000L,
        isDemoData = true,
        zoneName = "Sector Alpha — East Causeway",
        coordinates =
          GeoPoint(
            latitude = 32.7768,
            longitude = -79.9278,
            source = CoordinateSource.DEMO_SCENARIO,
            note = "Simulated coastal drill coordinate",
          ),
        severity = SeverityLevel.CRITICAL,
        priority = "P1",
        riskScore = 88,
        detections =
          listOf(
            DetectedObject("d1", "Stranded Residents", DetectionCategory.PERSON, 0.89f, BoundingBoxNorm(0.06f, 0.50f, 0.24f, 0.68f), sourceEngine = "Demo Scenario"),
            DetectedObject("d2", "Rescue Boat", DetectionCategory.BOAT, 0.91f, BoundingBoxNorm(0.28f, 0.62f, 0.41f, 0.80f), sourceEngine = "Demo Scenario"),
            DetectedObject("d3", "Submerged Sedan", DetectionCategory.VEHICLE, 0.86f, BoundingBoxNorm(0.34f, 0.52f, 0.42f, 0.61f), sourceEngine = "Demo Scenario"),
            DetectedObject("d4", "Flooded Bridge Span", DetectionCategory.BUILDING, 0.81f, BoundingBoxNorm(0.47f, 0.24f, 0.96f, 0.72f), sourceEngine = "Demo Scenario"),
            DetectedObject("d5", "Muddy Floodwater", DetectionCategory.FLOODWATER, 0.93f, BoundingBoxNorm(0.18f, 0.42f, 0.78f, 0.95f), sourceEngine = "Demo Scenario"),
          ),
        sceneLabels = listOf("Flood" to 0.94f, "Bridge" to 0.87f, "Boat" to 0.85f),
        pixelMetrics = PixelDisasterMetrics(0.54f, 0.31f, 0.14f, 0.48f, 1280, 720),
        evidenceReasons =
          listOf(
            "[DEMO DATA] High-density muddy floodwater covering ~54% of roadway & bridge approach.",
            "[DEMO DATA] Group of stranded pedestrians detected on elevated steps awaiting boat extraction.",
          ),
        uncertaintyMessage = null,
        potentiallyBlockedRoutes = listOf("[DEMO] East Bay Causeway Approach (submerged vehicles)"),
        rescueRecommendations =
          listOf(
            RescueRecommendation(
              id = "demo_rec_1",
              title = "[DEMO Decision Support] Swift-Water Extraction at Elevated Steps",
              priority = "P1",
              rationale = "Simulated stranded crowd on building steps surrounded by deep silt water; dispatch 2 swift-water boats from Station 04.",
              targetZone = "Sector Alpha — East Causeway",
              inaccessibleRouteWarning = "East Bay Causeway impassable to wheeled ambulances.",
              isDecisionSupportOnly = true,
            )
          ),
        resourceAllocations =
          listOf(
            ResourceAllocation("Swift-Water Rescue Boats", 2, 6, "Sector Alpha", "[DEMO] Primary extraction"),
            ResourceAllocation("Mobile Medical Triage Units", 1, 5, "Sector Alpha", "[DEMO] Staging at dry high ground"),
          ),
        agentTraces =
          listOf(
            AgentStepTrace("1. Vision Agent", "Object Detection", AgentStatus.COMPLETED, 142, "[DEMO] 5 detections (avg 88% conf)", mapOf("source" to "DEMO_SCENARIO")),
            AgentStepTrace("2. Disaster Assessment Agent", "Damage Classification", AgentStatus.COMPLETED, 48, "[DEMO] Critical flood surge", mapOf("severity" to "Critical")),
            AgentStepTrace("3. Geospatial Agent", "Spatial Mapping", AgentStatus.COMPLETED, 31, "[DEMO] 32.7768, -79.9278", mapOf("source" to "DEMO_SCENARIO")),
            AgentStepTrace("4. Risk Assessment Agent", "Risk Ranking", AgentStatus.COMPLETED, 22, "[DEMO] Risk 88/100 (P1)", mapOf("priority" to "P1")),
            AgentStepTrace("5. Rescue Planning Agent", "Action Synthesis", AgentStatus.COMPLETED, 55, "[DEMO] 1 P1 recommendation", mapOf("decision_support" to "true")),
            AgentStepTrace("6. Resource Planning Agent", "Unit Allocation", AgentStatus.COMPLETED, 29, "[DEMO] 3 units allocated", mapOf("units" to "3")),
          ),
        videoFrameCount = 1,
      ),
      IncidentAssessment(
        id = "demo_inc_02",
        title = "[DEMO] Market District Stalled Convoy",
        mediaKind = MediaKind.VIDEO,
        timestampIso = "2026-11-30T20:02:00Z",
        createdAtEpochMs = 1796068920000L,
        isDemoData = true,
        zoneName = "Sector Bravo — Lower Market",
        coordinates =
          GeoPoint(
            latitude = 32.7815,
            longitude = -79.9315,
            source = CoordinateSource.DEMO_SCENARIO,
            note = "Simulated coastal drill coordinate",
          ),
        severity = SeverityLevel.HIGH,
        priority = "P2",
        riskScore = 67,
        detections =
          listOf(
            DetectedObject("d6", "Stalled Delivery Truck", DetectionCategory.VEHICLE, 0.84f, BoundingBoxNorm(0.31f, 0.34f, 0.43f, 0.42f), sourceEngine = "Demo Scenario"),
            DetectedObject("d7", "Debris Cluster", DetectionCategory.DEBRIS, 0.76f, BoundingBoxNorm(0.45f, 0.40f, 0.65f, 0.65f), sourceEngine = "Demo Scenario"),
            DetectedObject("d8", "Commercial Block", DetectionCategory.BUILDING, 0.80f, BoundingBoxNorm(0.05f, 0.14f, 0.34f, 0.56f), sourceEngine = "Demo Scenario"),
          ),
        sceneLabels = listOf("Street" to 0.88f, "Flood" to 0.82f, "Truck" to 0.79f),
        pixelMetrics = PixelDisasterMetrics(0.36f, 0.27f, 0.11f, 0.52f, 1280, 720),
        evidenceReasons =
          listOf(
            "[DEMO DATA] Standing water (~36%) and floating timber debris obstructing arterial lanes.",
            "[DEMO DATA] 3-frame video sweep confirms rising water level around stalled vehicles.",
          ),
        uncertaintyMessage = "Moderate visibility under overcast glare; confirm occupants inside stalled vehicles.",
        potentiallyBlockedRoutes = listOf("[DEMO] Lower Market St Connector"),
        rescueRecommendations =
          listOf(
            RescueRecommendation(
              id = "demo_rec_2",
              title = "[DEMO Decision Support] High-Clearance Vehicle Sweep & Debris Clearing",
              priority = "P2",
              rationale = "Verify stalled vehicle occupancy and clear primary intersection for ambulance rerouting.",
              targetZone = "Sector Bravo — Lower Market",
              inaccessibleRouteWarning = "Lower Market St Connector partially obstructed by debris.",
              isDecisionSupportOnly = true,
            )
          ),
        resourceAllocations =
          listOf(
            ResourceAllocation("Urban Search & Rescue Squads", 2, 8, "Sector Bravo", "[DEMO] Vehicle occupancy sweep"),
            ResourceAllocation("Heavy Debris Clearing Unit", 1, 3, "Sector Bravo", "[DEMO] Corridor reopening"),
          ),
        agentTraces =
          listOf(
            AgentStepTrace("1. Vision Agent", "Video Frame Detection", AgentStatus.COMPLETED, 310, "[DEMO] 3 detections across 4 frames", mapOf("frames" to "4")),
            AgentStepTrace("2. Disaster Assessment Agent", "Damage Classification", AgentStatus.UNCERTAIN, 44, "[DEMO] High severity (moderate glare uncertainty)", mapOf("severity" to "High")),
            AgentStepTrace("3. Geospatial Agent", "Spatial Mapping", AgentStatus.COMPLETED, 28, "[DEMO] 32.7815, -79.9315", mapOf("source" to "DEMO_SCENARIO")),
            AgentStepTrace("4. Risk Assessment Agent", "Risk Ranking", AgentStatus.COMPLETED, 19, "[DEMO] Risk 67/100 (P2)", mapOf("priority" to "P2")),
            AgentStepTrace("5. Rescue Planning Agent", "Action Synthesis", AgentStatus.COMPLETED, 48, "[DEMO] 1 P2 recommendation", mapOf("decision_support" to "true")),
            AgentStepTrace("6. Resource Planning Agent", "Unit Allocation", AgentStatus.COMPLETED, 21, "[DEMO] 3 units allocated", mapOf("units" to "3")),
          ),
        videoFrameCount = 4,
      ),
      IncidentAssessment(
        id = "demo_inc_03",
        title = "[DEMO] Calhoun Corridor Drainage Watch",
        mediaKind = MediaKind.IMAGE,
        timestampIso = "2026-11-30T20:15:00Z",
        createdAtEpochMs = 1796069700000L,
        isDemoData = true,
        zoneName = "Sector Charlie — Calhoun Corridor",
        coordinates =
          GeoPoint(
            latitude = 32.7875,
            longitude = -79.9410,
            source = CoordinateSource.DEMO_SCENARIO,
            note = "Simulated coastal drill coordinate",
          ),
        severity = SeverityLevel.MODERATE,
        priority = "P3",
        riskScore = 38,
        detections =
          listOf(
            DetectedObject("d9", "Parked Vehicles", DetectionCategory.VEHICLE, 0.82f, BoundingBoxNorm(0.15f, 0.52f, 0.44f, 0.78f), sourceEngine = "Demo Scenario")
          ),
        sceneLabels = listOf("Road" to 0.90f, "Vehicle" to 0.84f),
        pixelMetrics = PixelDisasterMetrics(0.17f, 0.14f, 0.08f, 0.61f, 1280, 720),
        evidenceReasons =
          listOf(
            "[DEMO DATA] Minor curb pooling (~17%); main asphalt lanes remain passable."
          ),
        uncertaintyMessage = null,
        potentiallyBlockedRoutes = emptyList(),
        rescueRecommendations =
          listOf(
            RescueRecommendation(
              id = "demo_rec_3",
              title = "[DEMO Decision Support] Maintain Staging Corridor Open",
              priority = "P3",
              rationale = "Keep Calhoun Corridor open as primary emergency bypass to Trauma Center.",
              targetZone = "Sector Charlie — Calhoun Corridor",
              inaccessibleRouteWarning = null,
              isDecisionSupportOnly = true,
            )
          ),
        resourceAllocations =
          listOf(
            ResourceAllocation("Traffic Control / Recon Drone", 1, 4, "Sector Charlie", "[DEMO] Monitor water rise")
          ),
        agentTraces = emptyList(),
        videoFrameCount = 1,
      ),
    )
}
