package com.example.data.vision

import android.graphics.Bitmap
import com.example.domain.model.BoundingBoxNorm
import com.example.domain.model.DetectedObject
import com.example.domain.model.DetectionCategory
import com.example.domain.model.PixelDisasterMetrics
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.label.ImageLabel
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import com.google.mlkit.vision.objects.DetectedObject as MlKitDetectedObject
import com.google.mlkit.vision.objects.ObjectDetection
import com.google.mlkit.vision.objects.defaults.ObjectDetectorOptions
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeout

data class RawVisionResult(
  val detections: List<DetectedObject>,
  val sceneLabels: List<Pair<String, Float>>,
  val metrics: PixelDisasterMetrics,
)

interface VisionDetectorEngine {
  suspend fun detect(bitmap: Bitmap, frameTimestampMs: Long? = null): RawVisionResult
}

class MlKitVisionDetectorEngine : VisionDetectorEngine {
  private val objectDetector by lazy {
    val options =
      ObjectDetectorOptions.Builder()
        .setDetectorMode(ObjectDetectorOptions.SINGLE_IMAGE_MODE)
        .enableMultipleObjects()
        .enableClassification()
        .build()
    ObjectDetection.getClient(options)
  }

  private val imageLabeler by lazy {
    val options = ImageLabelerOptions.Builder().setConfidenceThreshold(0.45f).build()
    ImageLabeling.getClient(options)
  }

  override suspend fun detect(bitmap: Bitmap, frameTimestampMs: Long?): RawVisionResult {
    val metrics = PixelDisasterAnalyzer.analyzeMetrics(bitmap)
    val floodClusters = PixelDisasterAnalyzer.extractFloodwaterZones(bitmap)

    val inputImage = InputImage.fromBitmap(bitmap, 0)
    val mlObjects =
      try {
        withTimeout(15_000L) { objectDetector.process(inputImage).awaitTask() }
      } catch (_: Exception) {
        emptyList()
      }

    val labels =
      try {
        withTimeout(15_000L) { imageLabeler.process(inputImage).awaitTask() }
      } catch (_: Exception) {
        emptyList()
      }

    val width = bitmap.width.coerceAtLeast(1).toFloat()
    val height = bitmap.height.coerceAtLeast(1).toFloat()

    val mappedObjects =
      mlObjects.mapNotNull { obj ->
        val box = obj.boundingBox
        val left = (box.left / width).coerceIn(0f, 1f)
        val top = (box.top / height).coerceIn(0f, 1f)
        val right = (box.right / width).coerceIn(0f, 1f)
        val bottom = (box.bottom / height).coerceIn(0f, 1f)
        if (right <= left || bottom <= top) return@mapNotNull null

        val topLabel = obj.labels.maxByOrNull { it.confidence }
        val rawText = topLabel?.text ?: "Object"
        val confidence = topLabel?.confidence ?: 0.55f
        val mappedCategory = mapLabelToCategory(rawText, labels)

        DetectedObject(
          id = obj.trackingId?.toString() ?: UUID.randomUUID().toString().take(8),
          label =
            if (rawText == "Object" || rawText.equals("Place", true)) {
              inferDisasterLabelFromScene(labels, mappedCategory)
            } else {
              rawText
            },
          category = mappedCategory,
          confidence = confidence.coerceIn(0f, 1f),
          boundingBox = BoundingBoxNorm(left, top, right, bottom),
          frameTimestampMs = frameTimestampMs,
          sourceEngine = "ML Kit Vision",
        )
      }

    val scenePairs =
      labels
        .sortedByDescending { it.confidence }
        .take(8)
        .map { it.text to it.confidence }

    val combinedDetections =
      (mappedObjects +
        floodClusters.map { it.copy(frameTimestampMs = frameTimestampMs) })
        .take(16)

    return RawVisionResult(
      detections = combinedDetections,
      sceneLabels = scenePairs,
      metrics = metrics,
    )
  }

  private fun mapLabelToCategory(
    objectLabel: String,
    sceneLabels: List<ImageLabel>,
  ): DetectionCategory {
    val lower = objectLabel.lowercase()
    return when {
      "person" in lower || "people" in lower || "pedestrian" in lower || "fashion" in lower ->
        DetectionCategory.PERSON
      "car" in lower || "vehicle" in lower || "truck" in lower || "bus" in lower ->
        DetectionCategory.VEHICLE
      "boat" in lower || "ship" in lower || "raft" in lower -> DetectionCategory.BOAT
      "building" in lower || "house" in lower || "place" in lower || "bridge" in lower ->
        DetectionCategory.BUILDING
      "water" in lower || "flood" in lower -> DetectionCategory.FLOODWATER
      else -> {
        val sceneText = sceneLabels.joinToString(" ") { it.text.lowercase() }
        when {
          "boat" in sceneText || "watercraft" in sceneText -> DetectionCategory.BOAT
          "car" in sceneText || "vehicle" in sceneText -> DetectionCategory.VEHICLE
          else -> DetectionCategory.OTHER
        }
      }
    }
  }

  private fun inferDisasterLabelFromScene(
    sceneLabels: List<ImageLabel>,
    fallbackCategory: DetectionCategory,
  ): String {
    val topScene = sceneLabels.firstOrNull()?.text
    return when (fallbackCategory) {
      DetectionCategory.PERSON -> "Person / Survivor"
      DetectionCategory.VEHICLE -> "Vehicle"
      DetectionCategory.BUILDING -> "Structure / Zone"
      DetectionCategory.BOAT -> "Vessel"
      else -> topScene?.let { "Region ($it)" } ?: "Detected Object"
    }
  }
}

private suspend fun <T> Task<T>.awaitTask(): T =
  suspendCancellableCoroutine { cont ->
    addOnSuccessListener { result ->
      if (cont.isActive) cont.resume(result)
    }
    addOnFailureListener { exc ->
      if (cont.isActive) cont.resumeWithException(exc)
    }
    addOnCanceledListener {
      cont.cancel()
    }
  }
