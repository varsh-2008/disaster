package com.example.data.ai

import com.example.domain.model.DisasterAssessmentOutput
import com.example.domain.model.GeospatialAgentOutput
import com.example.domain.model.RescueRecommendation
import com.example.domain.model.ResourceAllocation
import com.example.domain.model.RiskAssessmentOutput
import com.example.domain.model.SeverityLevel
import com.example.domain.model.VisionAgentOutput

/**
 * Single AI synthesis gateway. When Firebase AI Logic is enabled, a Gemini implementation can back
 * this interface; when Firebase setup is declined, [LocalFallbackDisasterAiService] provides
 * clearly labeled sample decision-support synthesis anchored in on-device CV & risk telemetry.
 */
interface DisasterAiService {
  val modeNotice: String

  suspend fun synthesizeRescueRecommendations(
    zoneName: String,
    vision: VisionAgentOutput,
    disaster: DisasterAssessmentOutput,
    geo: GeospatialAgentOutput,
    risk: RiskAssessmentOutput,
  ): List<RescueRecommendation>

  suspend fun allocateResources(
    zoneName: String,
    vision: VisionAgentOutput,
    risk: RiskAssessmentOutput,
    geo: GeospatialAgentOutput,
  ): List<ResourceAllocation>
}

class LocalFallbackDisasterAiService : DisasterAiService {
  override val modeNotice: String =
    "Firebase AI Logic is not enabled — multi-agent decision support uses on-device ML Kit / CV metrics and clearly labeled sample synthesis. Enable Firebase to connect live Gemini reasoning."

  override suspend fun synthesizeRescueRecommendations(
    zoneName: String,
    vision: VisionAgentOutput,
    disaster: DisasterAssessmentOutput,
    geo: GeospatialAgentOutput,
    risk: RiskAssessmentOutput,
  ): List<RescueRecommendation> {
    val recs = mutableListOf<RescueRecommendation>()
    val routeWarning =
      geo.potentiallyBlockedRoutes.firstOrNull()?.let {
        "Potentially inaccessible corridor: $it — verify passability before ground dispatch."
      }

    if (vision.peopleCount > 0 || risk.severity == SeverityLevel.CRITICAL) {
      recs.add(
        RescueRecommendation(
          id = "rec_evac_${zoneName.hashCode()}",
          title = "[Sample Decision Support] Prioritized Life-Safety Extraction",
          priority = risk.priorityRank,
          rationale =
            "Vision detected ${vision.peopleCount} person indicator(s) alongside ${disaster.floodCoveragePercent}% estimated floodwater coverage (Risk ${risk.totalRiskScore}/100). Recommend immediate staging of shallow-draft extraction teams.",
          targetZone = zoneName,
          inaccessibleRouteWarning = routeWarning,
          isDecisionSupportOnly = true,
        )
      )
    }

    if (disaster.floodCoveragePercent >= 25 || vision.vehicleCount > 0) {
      recs.add(
        RescueRecommendation(
          id = "rec_route_${zoneName.hashCode()}",
          title = "[Sample Decision Support] Flooded Corridor Containment & Detour",
          priority = if (risk.severity.rank >= 3) "P2" else "P3",
          rationale =
            "${vision.vehicleCount} vehicle(s) and ${disaster.floodCoveragePercent}% surface inundation detected. Establish perimeter barricades and route emergency vehicles via elevated arterial roads.",
          targetZone = zoneName,
          inaccessibleRouteWarning = routeWarning,
          isDecisionSupportOnly = true,
        )
      )
    }

    if (disaster.uncertaintyScore >= 0.4f || recs.isEmpty()) {
      recs.add(
        RescueRecommendation(
          id = "rec_recon_${zoneName.hashCode()}",
          title = "[Sample Decision Support] Aerial / Ground Verification Recon",
          priority = if (risk.severity == SeverityLevel.LOW) "P4" else "P2",
          rationale =
            "Visual assessment uncertainty is ${(disaster.uncertaintyScore * 100).toInt()}%. Dispatch recon drone or field observer to confirm structural status and survivor presence before committing heavy assets.",
          targetZone = zoneName,
          inaccessibleRouteWarning = routeWarning,
          isDecisionSupportOnly = true,
        )
      )
    }

    return recs
  }

  override suspend fun allocateResources(
    zoneName: String,
    vision: VisionAgentOutput,
    risk: RiskAssessmentOutput,
    geo: GeospatialAgentOutput,
  ): List<ResourceAllocation> {
    val boatsNeeded =
      when {
        risk.severity == SeverityLevel.CRITICAL -> 3
        risk.severity == SeverityLevel.HIGH -> 2
        vision.peopleCount > 0 -> 1
        else -> 0
      }
    val sarTeams =
      when (risk.severity) {
        SeverityLevel.CRITICAL -> 4
        SeverityLevel.HIGH -> 2
        SeverityLevel.MODERATE -> 1
        SeverityLevel.LOW -> 1
      }
    val medicalUnits = if (vision.peopleCount > 0 || risk.severity.rank >= 3) 2 else 1
    val droneUnits = if (geo.coordinates == null || risk.severity.rank >= 2) 1 else 0

    val allocations = mutableListOf<ResourceAllocation>()
    if (boatsNeeded > 0) {
      allocations.add(
        ResourceAllocation(
          resourceType = "Swift-Water Rescue Boats",
          allocatedUnits = boatsNeeded,
          availableUnits = 6,
          targetZone = zoneName,
          deploymentRationale =
            "[Sample Plan] Assigned $boatsNeeded boat(s) based on ${risk.severity.label} flood risk and ${vision.peopleCount} detected person indicator(s).",
        )
      )
    }
    allocations.add(
      ResourceAllocation(
        resourceType = "Urban Search & Rescue Squads",
        allocatedUnits = sarTeams,
        availableUnits = 8,
        targetZone = zoneName,
        deploymentRationale =
          "[Sample Plan] $sarTeams squad(s) staged for ${risk.priorityRank} sector sweep and stranded vehicle checks.",
      )
    )
    allocations.add(
      ResourceAllocation(
        resourceType = "Mobile Medical Triage Units",
        allocatedUnits = medicalUnits,
        availableUnits = 5,
        targetZone = zoneName,
        deploymentRationale =
          "[Sample Plan] Nearest hub: ${geo.nearestFacilities.firstOrNull()?.name ?: "Requires verified GPS coordinates"}.",
      )
    )
    if (droneUnits > 0) {
      allocations.add(
        ResourceAllocation(
          resourceType = "Thermal / Mapping Recon Drones",
          allocatedUnits = droneUnits,
          availableUnits = 4,
          targetZone = zoneName,
          deploymentRationale =
            if (geo.coordinates == null) {
              "[Sample Plan] Priority geotagged sweep requested because uploaded imagery lacked EXIF GPS metadata."
            } else {
              "[Sample Plan] Corridor passability verification over ${geo.potentiallyBlockedRoutes.size} flagged route(s)."
            },
        )
      )
    }
    return allocations
  }
}
