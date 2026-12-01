package com.example

import android.graphics.Bitmap
import com.example.data.ai.AgentOrchestrator
import com.example.data.ai.LocalFallbackDisasterAiService
import com.example.data.export.DataExporter
import com.example.data.vision.RawVisionResult
import com.example.data.vision.VisionDetectorEngine
import com.example.domain.model.BoundingBoxNorm
import com.example.domain.model.CoordinateSource
import com.example.domain.model.DetectedObject
import com.example.domain.model.DetectionCategory
import com.example.domain.model.GeoPoint
import com.example.domain.model.IncidentAssessment
import com.example.domain.model.MediaKind
import com.example.domain.model.PixelDisasterMetrics
import com.example.domain.model.SeverityLevel
import com.example.security.MediaSecurityValidator
import com.example.security.ValidationResult
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ResQCoreUnitTests {

  @Test
  fun `magic header validation accepts valid JPEG PNG WEBP MP4 and rejects spoofed ELF or HTML`() {
    assertTrue(MediaSecurityValidator.verifyMagicHeaderBytes(byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte()), false))
    assertTrue(MediaSecurityValidator.verifyMagicHeaderBytes(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47), false))
    assertTrue(MediaSecurityValidator.verifyMagicHeaderBytes("RIFF1234WEBP".toByteArray(), false))
    assertTrue(MediaSecurityValidator.verifyMagicHeaderBytes(byteArrayOf(0, 0, 0, 24, 'f'.code.toByte(), 't'.code.toByte(), 'y'.code.toByte(), 'p'.code.toByte()), true))

    // Reject ELF binary & HTML payload disguised as image or video
    assertFalse(MediaSecurityValidator.verifyMagicHeaderBytes(byteArrayOf(0x7F, 'E'.code.toByte(), 'L'.code.toByte(), 'F'.code.toByte()), false))
    assertFalse(MediaSecurityValidator.verifyMagicHeaderBytes("<script>".toByteArray(), false))
    assertFalse(MediaSecurityValidator.verifyMagicHeaderBytes("<html/>".toByteArray(), true))
  }

  @Test
  fun `input and coordinate validation blocks XSS tags, out-of-range GPS, and null island`() {
    val clean = MediaSecurityValidator.sanitizeTextInput("<b>Sector 7</b>\u0000 Flood", 40)
    assertEquals("Sector 7 Flood", clean)

    assertTrue(MediaSecurityValidator.validateCoordinates("32.7768", "-79.9278") is ValidationResult.Valid)
    assertTrue(MediaSecurityValidator.validateCoordinates("95.0", "-79.9278") is ValidationResult.Invalid)
    assertTrue(MediaSecurityValidator.validateCoordinates("32.7", "-181.0") is ValidationResult.Invalid)
    assertTrue(MediaSecurityValidator.validateCoordinates("0.0", "0.0") is ValidationResult.Invalid)
    assertTrue(MediaSecurityValidator.validateCoordinates("NaN", "10.0") is ValidationResult.Invalid)
  }

  @Test
  fun `csv formula injection neutralization prefixes dangerous leading characters`() {
    assertEquals("\"'=CMD('calc')\"", MediaSecurityValidator.sanitizeCsvCell("=CMD('calc')"))
    assertEquals("\"'+1+1\"", MediaSecurityValidator.sanitizeCsvCell("+1+1"))
    assertEquals("\"'@SUM(A1)\"", MediaSecurityValidator.sanitizeCsvCell("@SUM(A1)"))
    assertEquals("\"Normal Sector\"", MediaSecurityValidator.sanitizeCsvCell("Normal Sector"))
  }

  @Test
  fun `multi-agent pipeline classifies severity, explains risk, and never fabricates GPS`() = runTest {
    val fakeEngine =
      object : VisionDetectorEngine {
        override suspend fun detect(bitmap: Bitmap, frameTimestampMs: Long?): RawVisionResult =
          RawVisionResult(
            detections =
              listOf(
                DetectedObject(
                  id = "p1",
                  label = "Person",
                  category = DetectionCategory.PERSON,
                  confidence = 0.88f,
                  boundingBox = BoundingBoxNorm(0.1f, 0.2f, 0.25f, 0.5f),
                ),
                DetectedObject(
                  id = "v1",
                  label = "Vehicle",
                  category = DetectionCategory.VEHICLE,
                  confidence = 0.81f,
                  boundingBox = BoundingBoxNorm(0.4f, 0.4f, 0.6f, 0.65f),
                ),
              ),
            sceneLabels = listOf("Flood" to 0.92f, "Water" to 0.88f),
            metrics = PixelDisasterMetrics(0.48f, 0.30f, 0.10f, 0.50f, 1280, 720),
          )
      }

    val orchestrator = AgentOrchestrator(fakeEngine, LocalFallbackDisasterAiService())
    val dummyBitmap = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
    val result =
      orchestrator.runPipelineOnImage(
        bitmap = dummyBitmap,
        zoneName = "Test Sector",
        geoPoint = null, // No EXIF GPS
      )

    assertEquals(6, result.agentTraces.size)
    assertEquals(SeverityLevel.CRITICAL, result.riskOutput.severity)
    assertEquals("P1", result.riskOutput.priorityRank)
    assertNull(result.geospatialOutput.coordinates)
    assertTrue(result.geospatialOutput.potentiallyBlockedRoutes.isNotEmpty())
    assertTrue(result.rescueRecommendations.all { it.isDecisionSupportOnly })
    assertTrue(result.resourceAllocations.isNotEmpty())
    assertEquals(4, result.riskOutput.factors.size)
  }

  @Test
  fun `uncertainty rises when detections are empty and lighting is dark`() = runTest {
    val emptyDarkEngine =
      object : VisionDetectorEngine {
        override suspend fun detect(bitmap: Bitmap, frameTimestampMs: Long?): RawVisionResult =
          RawVisionResult(
            detections = emptyList(),
            sceneLabels = emptyList(),
            metrics = PixelDisasterMetrics(0.04f, 0.05f, 0.80f, 0.12f, 200, 150),
          )
      }
    val orchestrator = AgentOrchestrator(emptyDarkEngine, LocalFallbackDisasterAiService())
    val dummyBitmap = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
    val result = orchestrator.runPipelineOnImage(dummyBitmap, "Dark Alley", null)

    assertEquals(SeverityLevel.LOW, result.riskOutput.severity)
    assertTrue(result.disasterOutput.uncertaintyScore >= 0.6f)
    assertTrue(result.disasterOutput.uncertaintyMessage?.contains("uncertainty", ignoreCase = true) == true)
  }

  @Test
  fun `exporter emits valid CSV and RFC 7946 GeoJSON with null geometry when coordinates missing`() {
    val noGpsIncident =
      IncidentAssessment(
        id = "inc_nogps",
        title = "=MaliciousTitle",
        mediaKind = MediaKind.IMAGE,
        timestampIso = "2026-11-30T21:00:00Z",
        createdAtEpochMs = 1796072400000L,
        isDemoData = false,
        zoneName = "Ungeolocated Zone",
        coordinates = null,
        severity = SeverityLevel.HIGH,
        priority = "P2",
        riskScore = 64,
        detections =
          listOf(
            DetectedObject(
              id = "det1",
              label = "Car",
              category = DetectionCategory.VEHICLE,
              confidence = 0.79f,
              boundingBox = BoundingBoxNorm(0.1f, 0.2f, 0.3f, 0.4f),
            )
          ),
        sceneLabels = emptyList(),
        pixelMetrics = PixelDisasterMetrics(0.32f, 0.20f, 0.10f, 0.50f, 800, 600),
        evidenceReasons = listOf("32% floodwater"),
        uncertaintyMessage = null,
        potentiallyBlockedRoutes = emptyList(),
        rescueRecommendations = emptyList(),
        resourceAllocations = emptyList(),
        agentTraces = emptyList(),
      )

    val csv = DataExporter.exportToCsv(listOf(noGpsIncident))
    assertTrue(csv.contains("\"'=MaliciousTitle\""))
    assertTrue(csv.contains("\"UNAVAILABLE\""))

    val geoJsonStr = DataExporter.exportToGeoJson(listOf(noGpsIncident))
    val geoJson = JSONObject(geoJsonStr)
    assertEquals("FeatureCollection", geoJson.getString("type"))
    val features = geoJson.getJSONArray("features")
    assertEquals(1, features.length())
    val feature = features.getJSONObject(0)
    assertTrue(feature.isNull("geometry"))
    assertEquals("Vehicle", feature.getJSONObject("properties").getString("object_class"))
  }

  @Test
  fun `geojson emits Point geometry lon lat order when coordinates exist`() {
    val geoInc =
      IncidentAssessment(
        id = "inc_gps",
        title = "Bridge Surge",
        mediaKind = MediaKind.IMAGE,
        timestampIso = "2026-11-30T21:05:00Z",
        createdAtEpochMs = 1796072700000L,
        isDemoData = false,
        zoneName = "Bridge",
        coordinates = GeoPoint(32.7768, -79.9278, CoordinateSource.EXIF_GPS),
        severity = SeverityLevel.CRITICAL,
        priority = "P1",
        riskScore = 88,
        detections = emptyList(),
        sceneLabels = emptyList(),
        pixelMetrics = PixelDisasterMetrics(0.5f, 0.2f, 0.1f, 0.5f, 800, 600),
        evidenceReasons = emptyList(),
        uncertaintyMessage = null,
        potentiallyBlockedRoutes = emptyList(),
        rescueRecommendations = emptyList(),
        resourceAllocations = emptyList(),
        agentTraces = emptyList(),
      )

    val geoJson = JSONObject(DataExporter.exportToGeoJson(listOf(geoInc)))
    val geometry = geoJson.getJSONArray("features").getJSONObject(0).getJSONObject("geometry")
    assertEquals("Point", geometry.getString("type"))
    val coords = geometry.getJSONArray("coordinates")
    assertEquals(-79.9278, coords.getDouble(0), 0.0001)
    assertEquals(32.7768, coords.getDouble(1), 0.0001)
  }
}
