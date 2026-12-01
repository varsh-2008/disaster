package com.example.data.export

import com.example.domain.model.IncidentAssessment
import com.example.security.MediaSecurityValidator
import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject

object DataExporter {

  fun exportToCsv(incidents: List<IncidentAssessment>): String {
    val sb = StringBuilder()
    sb.appendLine(
      listOf(
        "incident_id",
        "title",
        "is_demo_data",
        "media_kind",
        "zone_name",
        "object_class",
        "confidence_score",
        "bbox_left",
        "bbox_top",
        "bbox_right",
        "bbox_bottom",
        "latitude",
        "longitude",
        "coordinate_source",
        "timestamp",
        "severity",
        "priority",
        "risk_score",
        "uncertainty_note",
      ).joinToString(",")
    )

    for (inc in incidents) {
      val latStr = inc.coordinates?.latitude?.let { String.format(Locale.US, "%.6f", it) } ?: ""
      val lonStr = inc.coordinates?.longitude?.let { String.format(Locale.US, "%.6f", it) } ?: ""
      val coordSrc = inc.coordinates?.source?.name ?: "UNAVAILABLE"
      val uncertainty = inc.uncertaintyMessage ?: "None"

      if (inc.detections.isEmpty()) {
        sb.appendLine(
          listOf(
            inc.id,
            inc.title,
            inc.isDemoData.toString(),
            inc.mediaKind.name,
            inc.zoneName,
            "NoObjectDetected",
            "0.00",
            "",
            "",
            "",
            "",
            latStr,
            lonStr,
            coordSrc,
            inc.timestampIso,
            inc.severity.label,
            inc.priority,
            inc.riskScore.toString(),
            uncertainty,
          ).joinToString(",") { MediaSecurityValidator.sanitizeCsvCell(it) }
        )
      } else {
        for (det in inc.detections) {
          sb.appendLine(
            listOf(
              inc.id,
              inc.title,
              inc.isDemoData.toString(),
              inc.mediaKind.name,
              inc.zoneName,
              "${det.category.displayName} (${det.label})",
              String.format(Locale.US, "%.3f", det.confidence),
              String.format(Locale.US, "%.3f", det.boundingBox.left),
              String.format(Locale.US, "%.3f", det.boundingBox.top),
              String.format(Locale.US, "%.3f", det.boundingBox.right),
              String.format(Locale.US, "%.3f", det.boundingBox.bottom),
              latStr,
              lonStr,
              coordSrc,
              inc.timestampIso,
              inc.severity.label,
              inc.priority,
              inc.riskScore.toString(),
              uncertainty,
            ).joinToString(",") { MediaSecurityValidator.sanitizeCsvCell(it) }
          )
        }
      }
    }
    return sb.toString()
  }

  /**
   * Exports incidents and detections as RFC 7946 GeoJSON FeatureCollection.
   * When coordinates are unavailable, geometry is explicitly JSONObject.NULL (never fabricated).
   */
  fun exportToGeoJson(incidents: List<IncidentAssessment>): String {
    val root = JSONObject()
    root.put("type", "FeatureCollection")

    val features = JSONArray()
    for (inc in incidents) {
      val geometry: Any =
        if (inc.coordinates != null) {
          JSONObject().apply {
            put("type", "Point")
            put(
              "coordinates",
              JSONArray().apply {
                put(inc.coordinates.longitude)
                put(inc.coordinates.latitude)
              },
            )
          }
        } else {
          JSONObject.NULL
        }

      if (inc.detections.isEmpty()) {
        val props =
          buildBaseProperties(inc).apply {
            put("object_class", "IncidentSummary")
            put("confidence_score", JSONObject.NULL)
            put("bounding_box", JSONObject.NULL)
          }
        features.put(
          JSONObject().apply {
            put("type", "Feature")
            put("geometry", geometry)
            put("properties", props)
          }
        )
      } else {
        for (det in inc.detections) {
          val bboxArr =
            JSONArray().apply {
              put(det.boundingBox.left.toDouble())
              put(det.boundingBox.top.toDouble())
              put(det.boundingBox.right.toDouble())
              put(det.boundingBox.bottom.toDouble())
            }
          val props =
            buildBaseProperties(inc).apply {
              put("detection_id", det.id)
              put("object_class", det.category.displayName)
              put("object_label", det.label)
              put("confidence_score", det.confidence.toDouble())
              put("bounding_box", bboxArr)
              put("detection_engine", det.sourceEngine)
            }
          features.put(
            JSONObject().apply {
              put("type", "Feature")
              put("geometry", geometry)
              put("properties", props)
            }
          )
        }
      }
    }

    root.put("features", features)
    return root.toString(2)
  }

  private fun buildBaseProperties(inc: IncidentAssessment): JSONObject =
    JSONObject().apply {
      put("incident_id", inc.id)
      put("title", inc.title)
      put("is_demo_data", inc.isDemoData)
      put("media_kind", inc.mediaKind.name)
      put("zone_name", inc.zoneName)
      put("coordinate_source", inc.coordinates?.source?.name ?: "UNAVAILABLE")
      put("timestamp", inc.timestampIso)
      put("severity", inc.severity.label)
      put("priority", inc.priority)
      put("risk_score", inc.riskScore)
      put("uncertainty_note", inc.uncertaintyMessage ?: JSONObject.NULL)
    }
}
