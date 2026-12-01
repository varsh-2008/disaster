package com.example.data.ai

import android.graphics.Bitmap
import com.example.data.local.DemoScenarioProvider
import com.example.data.vision.VisionDetectorEngine
import com.example.domain.model.AgentPipelineResult
import com.example.domain.model.AgentStatus
import com.example.domain.model.AgentStepTrace
import com.example.domain.model.CoordinateSource
import com.example.domain.model.DetectionCategory
import com.example.domain.model.DisasterAssessmentOutput
import com.example.domain.model.EmergencyFacility
import com.example.domain.model.GeoPoint
import com.example.domain.model.GeospatialAgentOutput
import com.example.domain.model.RiskAssessmentOutput
import com.example.domain.model.RiskFactor
import com.example.domain.model.SeverityLevel
import com.example.domain.model.VideoFrameResult
import com.example.domain.model.VisionAgentOutput
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

class AgentOrchestrator(
  private val visionEngine: VisionDetectorEngine,
  private val aiService: DisasterAiService,
) {

  suspend fun runPipelineOnImage(
    bitmap: Bitmap,
    zoneName: String,
    geoPoint: GeoPoint?,
    onProgress: (String) -> Unit = {},
  ): AgentPipelineResult {
    val startVision = System.currentTimeMillis()
    onProgress("Vision Agent: Running object detection & flood pixel analysis...")
    val raw = visionEngine.detect(bitmap, frameTimestampMs = null)
    val visionDur = (System.currentTimeMillis() - startVision).coerceAtLeast(1L)

    val visionOutput =
      buildVisionOutput(
        detections = raw.detections,
        sceneLabels = raw.sceneLabels,
        metrics = raw.metrics,
        frameCount = 1,
      )

    return continueFromVision(
      visionOutput = visionOutput,
      visionDurationMs = visionDur,
      zoneName = zoneName,
      geoPoint = geoPoint,
      onProgress = onProgress,
    )
  }

  suspend fun runPipelineOnVideoFrames(
    frames: List<Pair<Long, Bitmap>>,
    zoneName: String,
    geoPoint: GeoPoint?,
    onProgress: (String) -> Unit = {},
  ): Pair<AgentPipelineResult, List<VideoFrameResult>> {
    val startVision = System.currentTimeMillis()
    val frameResults = mutableListOf<VideoFrameResult>()
    val allDetections = mutableListOf<com.example.domain.model.DetectedObject>()
    val labelMap = mutableMapOf<String, Float>()

    frames.forEachIndexed { idx, (timestampMs, bmp) ->
      onProgress("Vision Agent: Analyzing video keyframe ${idx + 1}/${frames.size}...")
      val raw = visionEngine.detect(bmp, frameTimestampMs = timestampMs)
      frameResults.add(
        VideoFrameResult(
          frameIndex = idx,
          timestampMs = timestampMs,
          detections = raw.detections,
          metrics = raw.metrics,
          previewBitmap = bmp,
        )
      )
      allDetections.addAll(raw.detections)
      raw.sceneLabels.forEach { (lbl, conf) ->
        labelMap[lbl] = maxOf(labelMap[lbl] ?: 0f, conf)
      }
    }

    val peakFrame =
      frameResults.maxByOrNull { it.metrics.floodWaterRatio + it.metrics.debrisEdgeDensity }
        ?: frameResults.first()

    val visionOutput =
      buildVisionOutput(
        detections = allDetections.take(30),
        sceneLabels = labelMap.entries.sortedByDescending { it.value }.take(8).map { it.key to it.value },
        metrics = peakFrame.metrics,
        frameCount = frames.size,
      )
    val visionDur = (System.currentTimeMillis() - startVision).coerceAtLeast(1L)

    val pipeline =
      continueFromVision(
        visionOutput = visionOutput,
        visionDurationMs = visionDur,
        zoneName = zoneName,
        geoPoint = geoPoint,
        onProgress = onProgress,
      )
    return pipeline to frameResults
  }

  suspend fun continueFromVision(
    visionOutput: VisionAgentOutput,
    visionDurationMs: Long,
    zoneName: String,
    geoPoint: GeoPoint?,
    onProgress: (String) -> Unit = {},
  ): AgentPipelineResult {
    val traces = mutableListOf<AgentStepTrace>()

    traces.add(
      AgentStepTrace(
        agentName = "1. Vision Agent",
        role = "Object Detection & Pixel Flood Telemetry",
        status = if (visionOutput.detections.isEmpty()) AgentStatus.UNCERTAIN else AgentStatus.COMPLETED,
        durationMs = visionDurationMs,
        summary =
          "Detected ${visionOutput.detections.size} region(s) across ${visionOutput.frameCountAnalyzed} frame(s): " +
            "${visionOutput.peopleCount} person, ${visionOutput.vehicleCount} vehicle, " +
            "${visionOutput.buildingCount} structure, ${visionOutput.boatCount} vessel.",
        structuredOutput =
          mapOf(
            "detections_total" to visionOutput.detections.size.toString(),
            "avg_confidence" to "${(visionOutput.averageConfidence * 100).roundToInt()}%",
            "flood_pixel_ratio" to "${(visionOutput.pixelMetrics.floodWaterRatio * 100).roundToInt()}%",
            "edge_disruption" to "${(visionOutput.pixelMetrics.debrisEdgeDensity * 100).roundToInt()}%",
          ),
      )
    )

    // 2. Disaster Assessment Agent
    onProgress("Disaster Assessment Agent: Classifying visible damage & uncertainty...")
    val t2 = System.currentTimeMillis()
    val disasterOutput = assessDisasterDamage(visionOutput)
    traces.add(
      AgentStepTrace(
        agentName = "2. Disaster Assessment Agent",
        role = "Inundation & Visible Infrastructure Assessment",
        status =
          if (disasterOutput.uncertaintyScore >= 0.45f) AgentStatus.UNCERTAIN else AgentStatus.COMPLETED,
        durationMs = (System.currentTimeMillis() - t2).coerceAtLeast(1L),
        summary =
          "Severity: ${disasterOutput.severity.label} | Flood Coverage: ${disasterOutput.floodCoveragePercent}% | Uncertainty: ${(disasterOutput.uncertaintyScore * 100).roundToInt()}%",
        structuredOutput =
          mapOf(
            "severity" to disasterOutput.severity.label,
            "flood_coverage_pct" to "${disasterOutput.floodCoveragePercent}%",
            "structural_disruption_pct" to "${disasterOutput.visibleStructuralDisruptionPercent}%",
            "uncertainty_score" to String.format("%.2f", disasterOutput.uncertaintyScore),
          ),
      )
    )

    // 3. Geospatial Agent
    onProgress("Geospatial Agent: Evaluating coordinates, facilities & route corridors...")
    val t3 = System.currentTimeMillis()
    val geoOutput = analyzeGeospatial(zoneName, geoPoint, visionOutput, disasterOutput)
    traces.add(
      AgentStepTrace(
        agentName = "3. Geospatial Agent",
        role = "Coordinate Verification & Facility Proximity",
        status = if (geoOutput.coordinates == null) AgentStatus.UNCERTAIN else AgentStatus.COMPLETED,
        durationMs = (System.currentTimeMillis() - t3).coerceAtLeast(1L),
        summary =
          if (geoOutput.coordinates != null) {
            "Coordinates (${geoOutput.coordinates.source.label}): ${String.format("%.4f", geoOutput.coordinates.latitude)}, ${String.format("%.4f", geoOutput.coordinates.longitude)}"
          } else {
            "No GPS metadata in media — coordinates withheld (never fabricated)."
          },
        structuredOutput =
          mapOf(
            "coordinate_source" to (geoOutput.coordinates?.source?.name ?: CoordinateSource.UNAVAILABLE.name),
            "nearest_facilities" to geoOutput.nearestFacilities.size.toString(),
            "blocked_routes" to geoOutput.potentiallyBlockedRoutes.size.toString(),
          ),
      )
    )

    // 4. Risk Assessment Agent
    onProgress("Risk Assessment Agent: Calculating multi-factor risk priority...")
    val t4 = System.currentTimeMillis()
    val riskOutput = calculateRisk(visionOutput, disasterOutput, geoOutput)
    traces.add(
      AgentStepTrace(
        agentName = "4. Risk Assessment Agent",
        role = "Multi-Factor Risk Scoring & Priority Ranking",
        status = AgentStatus.COMPLETED,
        durationMs = (System.currentTimeMillis() - t4).coerceAtLeast(1L),
        summary = "Risk Score ${riskOutput.totalRiskScore}/100 (${riskOutput.priorityRank} — ${riskOutput.severity.label})",
        structuredOutput =
          mapOf(
            "risk_score" to riskOutput.totalRiskScore.toString(),
            "priority" to riskOutput.priorityRank,
            "severity" to riskOutput.severity.label,
          ),
      )
    )

    // 5. Rescue Planning Agent
    onProgress("Rescue Planning Agent: Generating explainable rescue priorities...")
    val t5 = System.currentTimeMillis()
    val rescueRecs =
      aiService.synthesizeRescueRecommendations(
        zoneName = zoneName,
        vision = visionOutput,
        disaster = disasterOutput,
        geo = geoOutput,
        risk = riskOutput,
      )
    traces.add(
      AgentStepTrace(
        agentName = "5. Rescue Planning Agent",
        role = "Decision-Support Rescue Recommendations",
        status = AgentStatus.COMPLETED,
        durationMs = (System.currentTimeMillis() - t5).coerceAtLeast(1L),
        summary = "Generated ${rescueRecs.size} explainable decision-support action(s).",
        structuredOutput =
          mapOf(
            "recommendations_count" to rescueRecs.size.toString(),
            "decision_support_only" to "true",
          ),
      )
    )

    // 6. Resource Planning Agent
    onProgress("Resource Planning Agent: Optimizing emergency unit deployment...")
    val t6 = System.currentTimeMillis()
    val resources =
      aiService.allocateResources(
        zoneName = zoneName,
        vision = visionOutput,
        risk = riskOutput,
        geo = geoOutput,
      )
    traces.add(
      AgentStepTrace(
        agentName = "6. Resource Planning Agent",
        role = "Response Unit Allocation & Reserve Tracking",
        status = AgentStatus.COMPLETED,
        durationMs = (System.currentTimeMillis() - t6).coerceAtLeast(1L),
        summary = "Allocated ${resources.sumOf { it.allocatedUnits }} unit(s) across ${resources.size} asset class(es).",
        structuredOutput =
          mapOf(
            "asset_classes" to resources.size.toString(),
            "total_units_assigned" to resources.sumOf { it.allocatedUnits }.toString(),
          ),
      )
    )

    return AgentPipelineResult(
      visionOutput = visionOutput,
      disasterOutput = disasterOutput,
      geospatialOutput = geoOutput,
      riskOutput = riskOutput,
      rescueRecommendations = rescueRecs,
      resourceAllocations = resources,
      agentTraces = traces,
      aiModeNotice = aiService.modeNotice,
    )
  }

  private fun buildVisionOutput(
    detections: List<com.example.domain.model.DetectedObject>,
    sceneLabels: List<Pair<String, Float>>,
    metrics: com.example.domain.model.PixelDisasterMetrics,
    frameCount: Int,
  ): VisionAgentOutput {
    val avgConf =
      if (detections.isEmpty()) 0f
      else detections.map { it.confidence }.average().toFloat()
    return VisionAgentOutput(
      detections = detections,
      sceneLabels = sceneLabels,
      pixelMetrics = metrics,
      frameCountAnalyzed = frameCount,
      peopleCount = detections.count { it.category == DetectionCategory.PERSON },
      vehicleCount = detections.count { it.category == DetectionCategory.VEHICLE },
      buildingCount = detections.count { it.category == DetectionCategory.BUILDING },
      boatCount = detections.count { it.category == DetectionCategory.BOAT },
      debrisCount = detections.count { it.category == DetectionCategory.DEBRIS || it.category == DetectionCategory.FLOODWATER },
      averageConfidence = avgConf,
    )
  }

  fun assessDisasterDamage(vision: VisionAgentOutput): DisasterAssessmentOutput {
    val floodPct = (vision.pixelMetrics.floodWaterRatio * 100f).roundToInt().coerceIn(0, 100)
    val edgePct = (vision.pixelMetrics.debrisEdgeDensity * 100f).roundToInt().coerceIn(0, 100)

    val sceneBoost =
      vision.sceneLabels.any { (lbl, conf) ->
        conf >= 0.5f &&
          (lbl.contains("flood", true) ||
            lbl.contains("water", true) ||
            lbl.contains("disaster", true) ||
            lbl.contains("ruin", true))
      }

    val severityScore =
      floodPct * 0.65f +
        edgePct * 0.45f +
        vision.peopleCount * 10f +
        vision.vehicleCount * 4f +
        (if (sceneBoost) 12f else 0f)

    val severity =
      when {
        severityScore >= 58f || (floodPct >= 45 && vision.peopleCount >= 1) -> SeverityLevel.CRITICAL
        severityScore >= 38f || floodPct >= 30 -> SeverityLevel.HIGH
        severityScore >= 20f || floodPct >= 14 -> SeverityLevel.MODERATE
        else -> SeverityLevel.LOW
      }

    val reasons = mutableListOf<String>()
    reasons.add(
      "Pixel-level HSV/luminance segmentation estimates ~$floodPct% standing/turbid water coverage."
    )
    reasons.add(
      "Spatial gradient edge variance indicates ~$edgePct% high-contrast surface/debris complexity."
    )
    if (vision.peopleCount > 0 || vision.vehicleCount > 0) {
      reasons.add(
        "Object detection flagged ${vision.peopleCount} person indicator(s) and ${vision.vehicleCount} vehicle(s) in the frame."
      )
    }
    if (vision.sceneLabels.isNotEmpty()) {
      val topTags = vision.sceneLabels.take(3).joinToString { "${it.first} (${(it.second * 100).roundToInt()}%)" }
      reasons.add("On-device scene classifier tags: $topTags.")
    }

    // Honest uncertainty calculation
    var uncertainty = 0.15f
    val uncertaintyNotes = mutableListOf<String>()
    if (vision.detections.isEmpty()) {
      uncertainty += 0.35f
      uncertaintyNotes.add("No discrete bounding-box objects met detector confidence threshold")
    } else if (vision.averageConfidence < 0.62f) {
      uncertainty += 0.25f
      uncertaintyNotes.add("Mean detection confidence is moderate (${(vision.averageConfidence * 100).roundToInt()}%)")
    }
    if (vision.pixelMetrics.averageBrightness < 0.22f || vision.pixelMetrics.averageBrightness > 0.90f) {
      uncertainty += 0.22f
      uncertaintyNotes.add("Low-light or overexposed frame reduces visual reliability")
    }
    if (vision.pixelMetrics.resolutionWidth < 320 || vision.pixelMetrics.resolutionHeight < 240) {
      uncertainty += 0.18f
      uncertaintyNotes.add("Low source image resolution limits small-object recall")
    }

    val clampedUncertainty = uncertainty.coerceIn(0.1f, 0.95f)
    val uncertaintyMessage =
      if (clampedUncertainty >= 0.40f || uncertaintyNotes.isNotEmpty()) {
        "Elevated prediction uncertainty (${(clampedUncertainty * 100).roundToInt()}%): " +
          (if (uncertaintyNotes.isEmpty()) "Aerial/oblique occlusion requires human confirmation." else uncertaintyNotes.joinToString("; ") + ".")
      } else {
        null
      }

    val limitations =
      listOf(
        "RGB visual analysis cannot verify interior structural stability, electrical hazards, or floodwater depth.",
        "On-device base object detection may miss occluded or distant individuals without thermal/high-res UAV passes.",
      )

    return DisasterAssessmentOutput(
      severity = severity,
      floodCoveragePercent = floodPct,
      visibleStructuralDisruptionPercent = (edgePct * 1.4f).roundToInt().coerceIn(0, 100),
      evidenceReasons = reasons,
      capabilityLimitations = limitations,
      uncertaintyScore = clampedUncertainty,
      uncertaintyMessage = uncertaintyMessage,
    )
  }

  private fun analyzeGeospatial(
    zoneName: String,
    geoPoint: GeoPoint?,
    vision: VisionAgentOutput,
    disaster: DisasterAssessmentOutput,
  ): GeospatialAgentOutput {
    val facilities: List<EmergencyFacility> =
      if (geoPoint != null) {
        DemoScenarioProvider.demoFacilities
          .sortedBy { haversineKm(geoPoint.latitude, geoPoint.longitude, it.latitude, it.longitude) }
          .take(3)
      } else {
        emptyList()
      }

    val blockedRoutes = mutableListOf<String>()
    if (disaster.floodCoveragePercent >= 24) {
      blockedRoutes.add("$zoneName primary low-lying road corridor (surface water obstruction)")
    }
    if (vision.vehicleCount >= 2 && disaster.floodCoveragePercent >= 18) {
      blockedRoutes.add("$zoneName bridge / intersection approach (stranded vehicles)")
    }

    val notes =
      if (geoPoint == null) {
        "Uploaded media contains no EXIF GPS metadata. Coordinates are left null; specify verified sector coordinates manually if field geolocation is required."
      } else {
        "Geospatial context anchored via ${geoPoint.source.label}. Nearest facility distances are computed against reference scenario hubs."
      }

    return GeospatialAgentOutput(
      coordinates = geoPoint,
      zoneName = zoneName,
      nearestFacilities = facilities,
      potentiallyBlockedRoutes = blockedRoutes,
      spatialNotes = notes,
    )
  }

  fun calculateRisk(
    vision: VisionAgentOutput,
    disaster: DisasterAssessmentOutput,
    geo: GeospatialAgentOutput,
  ): RiskAssessmentOutput {
    val exposureScore = (vision.peopleCount * 12).coerceIn(0, 35)
    val floodScore = (disaster.floodCoveragePercent * 0.45f).roundToInt().coerceIn(0, 35)
    val structuralScore = (disaster.visibleStructuralDisruptionPercent * 0.25f).roundToInt().coerceIn(0, 20)
    val accessScore = (geo.potentiallyBlockedRoutes.size * 5).coerceIn(0, 10)

    val total = (exposureScore + floodScore + structuralScore + accessScore).coerceIn(5, 100)
    val severity =
      when {
        total >= 72 || disaster.severity == SeverityLevel.CRITICAL -> SeverityLevel.CRITICAL
        total >= 50 || disaster.severity == SeverityLevel.HIGH -> SeverityLevel.HIGH
        total >= 28 || disaster.severity == SeverityLevel.MODERATE -> SeverityLevel.MODERATE
        else -> SeverityLevel.LOW
      }

    val factors =
      listOf(
        RiskFactor(
          name = "Human Exposure",
          scoreContribution = exposureScore,
          maxScore = 35,
          explanation = "${vision.peopleCount} person indicator(s) detected in hazard proximity.",
        ),
        RiskFactor(
          name = "Flood Inundation",
          scoreContribution = floodScore,
          maxScore = 35,
          explanation = "${disaster.floodCoveragePercent}% estimated surface floodwater coverage.",
        ),
        RiskFactor(
          name = "Debris / Structure Complexity",
          scoreContribution = structuralScore,
          maxScore = 20,
          explanation = "${disaster.visibleStructuralDisruptionPercent}% edge/surface disruption index.",
        ),
        RiskFactor(
          name = "Corridor Access Obstruction",
          scoreContribution = accessScore,
          maxScore = 10,
          explanation = "${geo.potentiallyBlockedRoutes.size} potentially inaccessible approach route(s).",
        ),
      )

    return RiskAssessmentOutput(
      totalRiskScore = total,
      priorityRank = severity.priorityCode,
      severity = severity,
      factors = factors,
      summaryReason =
        "Classified ${severity.label} (${severity.priorityCode}, $total/100) due to ${disaster.floodCoveragePercent}% flood coverage, ${vision.peopleCount} person indicator(s), and ${geo.potentiallyBlockedRoutes.size} route warning(s).",
    )
  }

  private fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val r = 6371.0
    val dLat = Math.toRadians(lat2 - lat1)
    val dLon = Math.toRadians(lon2 - lon1)
    val a =
      sin(dLat / 2) * sin(dLat / 2) +
        cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2) * sin(dLon / 2)
    return 2 * r * atan2(sqrt(a), sqrt(1 - a))
  }
}
