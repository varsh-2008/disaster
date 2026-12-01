package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.domain.model.AgentStatus
import com.example.domain.model.AgentStepTrace
import com.example.domain.model.BoundingBoxNorm
import com.example.domain.model.CoordinateSource
import com.example.domain.model.DetectedObject
import com.example.domain.model.DetectionCategory
import com.example.domain.model.GeoPoint
import com.example.domain.model.IncidentAssessment
import com.example.domain.model.MediaKind
import com.example.domain.model.PixelDisasterMetrics
import com.example.domain.model.RescueRecommendation
import com.example.domain.model.ResourceAllocation
import com.example.domain.model.SeverityLevel
import org.json.JSONArray
import org.json.JSONObject

@Entity(tableName = "incidents")
data class IncidentEntity(
  @PrimaryKey val id: String,
  val title: String,
  val mediaKind: String,
  val timestampIso: String,
  val createdAtEpochMs: Long,
  val isDemoData: Boolean,
  val zoneName: String,
  val latitude: Double?,
  val longitude: Double?,
  val coordinateSource: String,
  val coordinateNote: String,
  val severity: String,
  val priority: String,
  val riskScore: Int,
  val payloadJson: String,
  val localImagePath: String?,
  val videoFrameCount: Int,
) {
  fun toDomain(): IncidentAssessment {
    val root = JSONObject(payloadJson)
    val detections = mutableListOf<DetectedObject>()
    val detArr = root.optJSONArray("detections") ?: JSONArray()
    for (i in 0 until detArr.length()) {
      val o = detArr.getJSONObject(i)
      val cat =
        DetectionCategory.entries.firstOrNull { it.name == o.optString("category") }
          ?: DetectionCategory.OTHER
      detections.add(
        DetectedObject(
          id = o.optString("id"),
          label = o.optString("label"),
          category = cat,
          confidence = o.optDouble("confidence", 0.5).toFloat(),
          boundingBox =
            BoundingBoxNorm(
              left = o.optDouble("left", 0.0).toFloat(),
              top = o.optDouble("top", 0.0).toFloat(),
              right = o.optDouble("right", 0.1).toFloat(),
              bottom = o.optDouble("bottom", 0.1).toFloat(),
            ),
          frameTimestampMs = if (o.has("frameTs") && !o.isNull("frameTs")) o.optLong("frameTs") else null,
          sourceEngine = o.optString("engine", "ML Kit"),
        )
      )
    }

    val sceneLabels = mutableListOf<Pair<String, Float>>()
    val lblArr = root.optJSONArray("sceneLabels") ?: JSONArray()
    for (i in 0 until lblArr.length()) {
      val o = lblArr.getJSONObject(i)
      sceneLabels.add(o.optString("label") to o.optDouble("conf", 0.5).toFloat())
    }

    val pmObj = root.optJSONObject("pixelMetrics") ?: JSONObject()
    val pixelMetrics =
      PixelDisasterMetrics(
        floodWaterRatio = pmObj.optDouble("flood", 0.0).toFloat(),
        debrisEdgeDensity = pmObj.optDouble("edge", 0.0).toFloat(),
        darkSmokeOrShadowRatio = pmObj.optDouble("dark", 0.0).toFloat(),
        averageBrightness = pmObj.optDouble("bright", 0.5).toFloat(),
        resolutionWidth = pmObj.optInt("w", 0),
        resolutionHeight = pmObj.optInt("h", 0),
      )

    val reasons = mutableListOf<String>()
    val rArr = root.optJSONArray("reasons") ?: JSONArray()
    for (i in 0 until rArr.length()) reasons.add(rArr.getString(i))

    val blocked = mutableListOf<String>()
    val bArr = root.optJSONArray("blockedRoutes") ?: JSONArray()
    for (i in 0 until bArr.length()) blocked.add(bArr.getString(i))

    val recs = mutableListOf<RescueRecommendation>()
    val recArr = root.optJSONArray("rescueRecs") ?: JSONArray()
    for (i in 0 until recArr.length()) {
      val o = recArr.getJSONObject(i)
      recs.add(
        RescueRecommendation(
          id = o.optString("id"),
          title = o.optString("title"),
          priority = o.optString("priority"),
          rationale = o.optString("rationale"),
          targetZone = o.optString("targetZone"),
          inaccessibleRouteWarning =
            if (o.has("routeWarning") && !o.isNull("routeWarning")) o.optString("routeWarning")
            else null,
          isDecisionSupportOnly = o.optBoolean("decisionSupport", true),
        )
      )
    }

    val allocs = mutableListOf<ResourceAllocation>()
    val allocArr = root.optJSONArray("resourceAllocs") ?: JSONArray()
    for (i in 0 until allocArr.length()) {
      val o = allocArr.getJSONObject(i)
      allocs.add(
        ResourceAllocation(
          resourceType = o.optString("type"),
          allocatedUnits = o.optInt("allocated"),
          availableUnits = o.optInt("available"),
          targetZone = o.optString("zone"),
          deploymentRationale = o.optString("rationale"),
        )
      )
    }

    val traces = mutableListOf<AgentStepTrace>()
    val tArr = root.optJSONArray("traces") ?: JSONArray()
    for (i in 0 until tArr.length()) {
      val o = tArr.getJSONObject(i)
      val status =
        AgentStatus.entries.firstOrNull { it.name == o.optString("status") }
          ?: AgentStatus.COMPLETED
      val mapObj = o.optJSONObject("payload") ?: JSONObject()
      val kv = mutableMapOf<String, String>()
      mapObj.keys().forEach { k -> kv[k] = mapObj.optString(k) }
      traces.add(
        AgentStepTrace(
          agentName = o.optString("name"),
          role = o.optString("role"),
          status = status,
          durationMs = o.optLong("dur"),
          summary = o.optString("summary"),
          structuredOutput = kv,
        )
      )
    }

    val geo =
      if (latitude != null && longitude != null) {
        val src =
          CoordinateSource.entries.firstOrNull { it.name == coordinateSource }
            ?: CoordinateSource.UNAVAILABLE
        GeoPoint(latitude, longitude, src, coordinateNote)
      } else null

    val sev = SeverityLevel.entries.firstOrNull { it.name == severity } ?: SeverityLevel.MODERATE
    val kind = MediaKind.entries.firstOrNull { it.name == mediaKind } ?: MediaKind.IMAGE
    val uncertainty =
      if (root.has("uncertainty") && !root.isNull("uncertainty")) root.optString("uncertainty")
      else null

    return IncidentAssessment(
      id = id,
      title = title,
      mediaKind = kind,
      timestampIso = timestampIso,
      createdAtEpochMs = createdAtEpochMs,
      isDemoData = isDemoData,
      zoneName = zoneName,
      coordinates = geo,
      severity = sev,
      priority = priority,
      riskScore = riskScore,
      detections = detections,
      sceneLabels = sceneLabels,
      pixelMetrics = pixelMetrics,
      evidenceReasons = reasons,
      uncertaintyMessage = uncertainty,
      potentiallyBlockedRoutes = blocked,
      rescueRecommendations = recs,
      resourceAllocations = allocs,
      agentTraces = traces,
      localImagePath = localImagePath,
      videoFrameCount = videoFrameCount,
    )
  }

  companion object {
    fun fromDomain(domain: IncidentAssessment): IncidentEntity {
      val root = JSONObject()
      val detArr = JSONArray()
      domain.detections.forEach { d ->
        detArr.put(
          JSONObject().apply {
            put("id", d.id)
            put("label", d.label)
            put("category", d.category.name)
            put("confidence", d.confidence.toDouble())
            put("left", d.boundingBox.left.toDouble())
            put("top", d.boundingBox.top.toDouble())
            put("right", d.boundingBox.right.toDouble())
            put("bottom", d.boundingBox.bottom.toDouble())
            put("frameTs", d.frameTimestampMs ?: JSONObject.NULL)
            put("engine", d.sourceEngine)
          }
        )
      }
      root.put("detections", detArr)

      val lblArr = JSONArray()
      domain.sceneLabels.forEach { (l, c) ->
        lblArr.put(JSONObject().apply { put("label", l); put("conf", c.toDouble()) })
      }
      root.put("sceneLabels", lblArr)

      root.put(
        "pixelMetrics",
        JSONObject().apply {
          put("flood", domain.pixelMetrics.floodWaterRatio.toDouble())
          put("edge", domain.pixelMetrics.debrisEdgeDensity.toDouble())
          put("dark", domain.pixelMetrics.darkSmokeOrShadowRatio.toDouble())
          put("bright", domain.pixelMetrics.averageBrightness.toDouble())
          put("w", domain.pixelMetrics.resolutionWidth)
          put("h", domain.pixelMetrics.resolutionHeight)
        },
      )

      root.put("reasons", JSONArray(domain.evidenceReasons))
      root.put("blockedRoutes", JSONArray(domain.potentiallyBlockedRoutes))
      root.put("uncertainty", domain.uncertaintyMessage ?: JSONObject.NULL)

      val recArr = JSONArray()
      domain.rescueRecommendations.forEach { r ->
        recArr.put(
          JSONObject().apply {
            put("id", r.id)
            put("title", r.title)
            put("priority", r.priority)
            put("rationale", r.rationale)
            put("targetZone", r.targetZone)
            put("routeWarning", r.inaccessibleRouteWarning ?: JSONObject.NULL)
            put("decisionSupport", r.isDecisionSupportOnly)
          }
        )
      }
      root.put("rescueRecs", recArr)

      val allocArr = JSONArray()
      domain.resourceAllocations.forEach { a ->
        allocArr.put(
          JSONObject().apply {
            put("type", a.resourceType)
            put("allocated", a.allocatedUnits)
            put("available", a.availableUnits)
            put("zone", a.targetZone)
            put("rationale", a.deploymentRationale)
          }
        )
      }
      root.put("resourceAllocs", allocArr)

      val tArr = JSONArray()
      domain.agentTraces.forEach { t ->
        tArr.put(
          JSONObject().apply {
            put("name", t.agentName)
            put("role", t.role)
            put("status", t.status.name)
            put("dur", t.durationMs)
            put("summary", t.summary)
            put("payload", JSONObject(t.structuredOutput))
          }
        )
      }
      root.put("traces", tArr)

      return IncidentEntity(
        id = domain.id,
        title = domain.title,
        mediaKind = domain.mediaKind.name,
        timestampIso = domain.timestampIso,
        createdAtEpochMs = domain.createdAtEpochMs,
        isDemoData = domain.isDemoData,
        zoneName = domain.zoneName,
        latitude = domain.coordinates?.latitude,
        longitude = domain.coordinates?.longitude,
        coordinateSource = domain.coordinates?.source?.name ?: CoordinateSource.UNAVAILABLE.name,
        coordinateNote = domain.coordinates?.note ?: "",
        severity = domain.severity.name,
        priority = domain.priority,
        riskScore = domain.riskScore,
        payloadJson = root.toString(),
        localImagePath = domain.localImagePath,
        videoFrameCount = domain.videoFrameCount,
      )
    }
  }
}
