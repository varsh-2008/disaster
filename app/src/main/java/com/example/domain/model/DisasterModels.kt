package com.example.domain.model

import android.graphics.Bitmap

enum class SeverityLevel(val label: String, val priorityCode: String, val rank: Int) {
  LOW("Low", "P4", 1),
  MODERATE("Moderate", "P3", 2),
  HIGH("High", "P2", 3),
  CRITICAL("Critical", "P1", 4),
}

enum class MediaKind {
  IMAGE,
  VIDEO,
}

enum class CoordinateSource(val label: String) {
  EXIF_GPS("Verified EXIF GPS"),
  OPERATOR_VERIFIED("Operator-Specified Sector"),
  DEMO_SCENARIO("Demo Scenario Coordinates"),
  UNAVAILABLE("No GPS Metadata Available"),
}

data class GeoPoint(
  val latitude: Double,
  val longitude: Double,
  val source: CoordinateSource,
  val note: String = "",
)

enum class DetectionCategory(val displayName: String) {
  PERSON("Person"),
  VEHICLE("Vehicle"),
  BUILDING("Building / Structure"),
  BOAT("Rescue Vessel / Boat"),
  DEBRIS("Debris / Obstruction"),
  FLOODWATER("Floodwater Zone"),
  OTHER("Detected Object"),
}

data class BoundingBoxNorm(
  val left: Float,
  val top: Float,
  val right: Float,
  val bottom: Float,
)

data class DetectedObject(
  val id: String,
  val label: String,
  val category: DetectionCategory,
  val confidence: Float,
  val boundingBox: BoundingBoxNorm,
  val frameTimestampMs: Long? = null,
  val sourceEngine: String = "ML Kit + CV",
)

data class PixelDisasterMetrics(
  val floodWaterRatio: Float,
  val debrisEdgeDensity: Float,
  val darkSmokeOrShadowRatio: Float,
  val averageBrightness: Float,
  val resolutionWidth: Int,
  val resolutionHeight: Int,
)

data class VideoFrameResult(
  val frameIndex: Int,
  val timestampMs: Long,
  val detections: List<DetectedObject>,
  val metrics: PixelDisasterMetrics,
  val previewBitmap: Bitmap? = null,
)

enum class AgentStatus {
  PENDING,
  RUNNING,
  COMPLETED,
  UNCERTAIN,
}

data class AgentStepTrace(
  val agentName: String,
  val role: String,
  val status: AgentStatus,
  val durationMs: Long,
  val summary: String,
  val structuredOutput: Map<String, String>,
)

data class VisionAgentOutput(
  val detections: List<DetectedObject>,
  val sceneLabels: List<Pair<String, Float>>,
  val pixelMetrics: PixelDisasterMetrics,
  val frameCountAnalyzed: Int,
  val peopleCount: Int,
  val vehicleCount: Int,
  val buildingCount: Int,
  val boatCount: Int,
  val debrisCount: Int,
  val averageConfidence: Float,
)

data class DisasterAssessmentOutput(
  val severity: SeverityLevel,
  val floodCoveragePercent: Int,
  val visibleStructuralDisruptionPercent: Int,
  val evidenceReasons: List<String>,
  val capabilityLimitations: List<String>,
  val uncertaintyScore: Float,
  val uncertaintyMessage: String?,
)

data class GeospatialAgentOutput(
  val coordinates: GeoPoint?,
  val zoneName: String,
  val nearestFacilities: List<EmergencyFacility>,
  val potentiallyBlockedRoutes: List<String>,
  val spatialNotes: String,
)

data class RiskFactor(
  val name: String,
  val scoreContribution: Int,
  val maxScore: Int,
  val explanation: String,
)

data class RiskAssessmentOutput(
  val totalRiskScore: Int,
  val priorityRank: String,
  val severity: SeverityLevel,
  val factors: List<RiskFactor>,
  val summaryReason: String,
)

data class RescueRecommendation(
  val id: String,
  val title: String,
  val priority: String,
  val rationale: String,
  val targetZone: String,
  val inaccessibleRouteWarning: String?,
  val isDecisionSupportOnly: Boolean = true,
)

data class ResourceAllocation(
  val resourceType: String,
  val allocatedUnits: Int,
  val availableUnits: Int,
  val targetZone: String,
  val deploymentRationale: String,
)

data class AgentPipelineResult(
  val visionOutput: VisionAgentOutput,
  val disasterOutput: DisasterAssessmentOutput,
  val geospatialOutput: GeospatialAgentOutput,
  val riskOutput: RiskAssessmentOutput,
  val rescueRecommendations: List<RescueRecommendation>,
  val resourceAllocations: List<ResourceAllocation>,
  val agentTraces: List<AgentStepTrace>,
  val aiModeNotice: String,
)

data class IncidentAssessment(
  val id: String,
  val title: String,
  val mediaKind: MediaKind,
  val timestampIso: String,
  val createdAtEpochMs: Long,
  val isDemoData: Boolean,
  val zoneName: String,
  val coordinates: GeoPoint?,
  val severity: SeverityLevel,
  val priority: String,
  val riskScore: Int,
  val detections: List<DetectedObject>,
  val sceneLabels: List<Pair<String, Float>>,
  val pixelMetrics: PixelDisasterMetrics,
  val evidenceReasons: List<String>,
  val uncertaintyMessage: String?,
  val potentiallyBlockedRoutes: List<String>,
  val rescueRecommendations: List<RescueRecommendation>,
  val resourceAllocations: List<ResourceAllocation>,
  val agentTraces: List<AgentStepTrace>,
  val localImagePath: String? = null,
  val videoFrameCount: Int = 1,
)

enum class FacilityType(val label: String) {
  HOSPITAL("Hospital / Trauma"),
  FIRE_STATION("Fire & Rescue Station"),
  SHELTER("Emergency Shelter"),
  STAGING_HUB("Logistics Staging Hub"),
}

data class EmergencyFacility(
  val id: String,
  val name: String,
  val type: FacilityType,
  val latitude: Double,
  val longitude: Double,
  val capacityNote: String,
  val isDemoData: Boolean = true,
)

data class AffectedZone(
  val id: String,
  val name: String,
  val centerLat: Double,
  val centerLon: Double,
  val radiusMeters: Double,
  val severity: SeverityLevel,
  val summary: String,
  val isDemoData: Boolean = true,
)

data class BlockedCorridor(
  val id: String,
  val roadName: String,
  val points: List<Pair<Double, Double>>,
  val reason: String,
  val isDemoData: Boolean = true,
)

data class BeforeAfterComparisonResult(
  val beforeLabel: String,
  val afterLabel: String,
  val isDemoPair: Boolean,
  val changedPixelPercent: Float,
  val floodExpansionDeltaPercent: Float,
  val structuralEdgeDeltaPercent: Float,
  val beforeMetrics: PixelDisasterMetrics,
  val afterMetrics: PixelDisasterMetrics,
  val beforeDetections: List<DetectedObject>,
  val afterDetections: List<DetectedObject>,
  val progressionSteps: List<String>,
  val uncertaintyNote: String?,
  val diffHeatmapBitmap: Bitmap? = null,
)
