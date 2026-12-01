package com.example.data.vision

import android.graphics.Bitmap
import android.graphics.Color
import com.example.domain.model.BoundingBoxNorm
import com.example.domain.model.DetectedObject
import com.example.domain.model.DetectionCategory
import com.example.domain.model.PixelDisasterMetrics
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

data class PixelComparisonResult(
  val changedPixelPercent: Float,
  val floodExpansionDeltaPercent: Float,
  val structuralEdgeDeltaPercent: Float,
  val beforeMetrics: PixelDisasterMetrics,
  val afterMetrics: PixelDisasterMetrics,
  val heatmapBitmap: Bitmap,
)

object PixelDisasterAnalyzer {
  private const val GRID_W = 160
  private const val GRID_H = 90

  fun analyzeMetrics(bitmap: Bitmap): PixelDisasterMetrics {
    val scaled = Bitmap.createScaledBitmap(bitmap, GRID_W, GRID_H, true)
    val pixels = IntArray(GRID_W * GRID_H)
    scaled.getPixels(pixels, 0, GRID_W, 0, 0, GRID_W, GRID_H)

    var floodPixels = 0
    var darkPixels = 0
    var edgePixels = 0
    var brightnessSum = 0.0
    val hsv = FloatArray(3)

    for (y in 0 until GRID_H) {
      for (x in 0 until GRID_W) {
        val px = pixels[y * GRID_W + x]
        val r = Color.red(px)
        val g = Color.green(px)
        val b = Color.blue(px)
        val luma = (0.299f * r + 0.587f * g + 0.114f * b) / 255f
        brightnessSum += luma

        Color.RGBToHSV(r, g, b, hsv)
        val hue = hsv[0]
        val sat = hsv[1]
        val valB = hsv[2]

        // Muddy silt floodwater (ochre/brown/tan low-to-mid saturation) or turbid standing water
        val isMuddyFlood = hue in 18f..52f && sat in 0.14f..0.68f && valB in 0.22f..0.72f
        val isTurbidWater = hue in 170f..225f && sat in 0.15f..0.75f && valB in 0.18f..0.68f && y > GRID_H / 4
        if (isMuddyFlood || isTurbidWater) {
          floodPixels++
        }

        if (valB < 0.16f && sat < 0.35f) {
          darkPixels++
        }

        if (x < GRID_W - 1 && y < GRID_H - 1) {
          val pxRight = pixels[y * GRID_W + (x + 1)]
          val pxDown = pixels[(y + 1) * GRID_W + x]
          val lumaRight = (0.299f * Color.red(pxRight) + 0.587f * Color.green(pxRight) + 0.114f * Color.blue(pxRight)) / 255f
          val lumaDown = (0.299f * Color.red(pxDown) + 0.587f * Color.green(pxDown) + 0.114f * Color.blue(pxDown)) / 255f
          val grad = abs(luma - lumaRight) + abs(luma - lumaDown)
          if (grad > 0.22f) {
            edgePixels++
          }
        }
      }
    }

    val total = (GRID_W * GRID_H).toFloat()
    if (scaled !== bitmap) scaled.recycle()

    return PixelDisasterMetrics(
      floodWaterRatio = (floodPixels / total).coerceIn(0f, 1f),
      debrisEdgeDensity = (edgePixels / total).coerceIn(0f, 1f),
      darkSmokeOrShadowRatio = (darkPixels / total).coerceIn(0f, 1f),
      averageBrightness = (brightnessSum / total).toFloat().coerceIn(0f, 1f),
      resolutionWidth = bitmap.width,
      resolutionHeight = bitmap.height,
    )
  }

  /**
   * Computes spatial floodwater cluster bounding boxes using a 4x3 sector grid over actual pixels
   * so visual overlays reflect genuine pixel-level inundation density.
   */
  fun extractFloodwaterZones(bitmap: Bitmap): List<DetectedObject> {
    val scaled = Bitmap.createScaledBitmap(bitmap, GRID_W, GRID_H, true)
    val pixels = IntArray(GRID_W * GRID_H)
    scaled.getPixels(pixels, 0, GRID_W, 0, 0, GRID_W, GRID_H)

    val cols = 4
    val rows = 3
    val cellW = GRID_W / cols
    val cellH = GRID_H / rows
    val hsv = FloatArray(3)
    val detections = mutableListOf<DetectedObject>()

    for (rIdx in 0 until rows) {
      for (cIdx in 0 until cols) {
        var floodCount = 0
        val startX = cIdx * cellW
        val startY = rIdx * cellH
        for (y in startY until startY + cellH) {
          for (x in startX until startX + cellW) {
            val px = pixels[y * GRID_W + x]
            Color.RGBToHSV(Color.red(px), Color.green(px), Color.blue(px), hsv)
            val hue = hsv[0]
            val sat = hsv[1]
            val valB = hsv[2]
            val isMuddyFlood = hue in 18f..52f && sat in 0.14f..0.68f && valB in 0.22f..0.72f
            val isTurbidWater = hue in 170f..225f && sat in 0.15f..0.75f && valB in 0.18f..0.68f && y > GRID_H / 4
            if (isMuddyFlood || isTurbidWater) floodCount++
          }
        }
        val density = floodCount.toFloat() / (cellW * cellH).toFloat()
        if (density >= 0.32f) {
          val conf = (0.48f + density * 0.45f).coerceIn(0.45f, 0.94f)
          detections.add(
            DetectedObject(
              id = "cv_flood_${rIdx}_${cIdx}",
              label = "Floodwater Cluster",
              category = DetectionCategory.FLOODWATER,
              confidence = conf,
              boundingBox =
                BoundingBoxNorm(
                  left = cIdx.toFloat() / cols,
                  top = rIdx.toFloat() / rows,
                  right = (cIdx + 1).toFloat() / cols,
                  bottom = (rIdx + 1).toFloat() / rows,
                ),
              sourceEngine = "CV-HSV Cluster",
            )
          )
        }
      }
    }

    if (scaled !== bitmap) scaled.recycle()
    return detections.take(4)
  }

  fun compareBeforeAfter(before: Bitmap, after: Bitmap): PixelComparisonResult {
    val beforeMetrics = analyzeMetrics(before)
    val afterMetrics = analyzeMetrics(after)

    val w = GRID_W
    val h = GRID_H
    val bScaled = Bitmap.createScaledBitmap(before, w, h, true)
    val aScaled = Bitmap.createScaledBitmap(after, w, h, true)

    val bPx = IntArray(w * h)
    val aPx = IntArray(w * h)
    bScaled.getPixels(bPx, 0, w, 0, 0, w, h)
    aScaled.getPixels(aPx, 0, w, 0, 0, w, h)

    val outPx = IntArray(w * h)
    var changedCount = 0

    for (i in bPx.indices) {
      val bp = bPx[i]
      val ap = aPx[i]
      val dr = abs(Color.red(bp) - Color.red(ap))
      val dg = abs(Color.green(bp) - Color.green(ap))
      val db = abs(Color.blue(bp) - Color.blue(ap))
      val delta = (dr + dg + db) / (3f * 255f)

      outPx[i] =
        when {
          delta > 0.28f -> {
            changedCount++
            Color.argb(190, 255, 59, 92) // Critical red delta
          }
          delta > 0.16f -> {
            changedCount++
            Color.argb(150, 255, 145, 0) // Alert amber delta
          }
          delta > 0.10f -> {
            Color.argb(90, 0, 229, 255) // Cyan minor shift
          }
          else -> Color.argb(25, 11, 19, 34)
        }
    }

    if (bScaled !== before) bScaled.recycle()
    if (aScaled !== after) aScaled.recycle()

    val heatmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    heatmap.setPixels(outPx, 0, w, 0, 0, w, h)

    val changedPct = (changedCount.toFloat() / (w * h).toFloat()) * 100f
    val floodDeltaPct = (afterMetrics.floodWaterRatio - beforeMetrics.floodWaterRatio) * 100f
    val edgeDeltaPct = (afterMetrics.debrisEdgeDensity - beforeMetrics.debrisEdgeDensity) * 100f

    return PixelComparisonResult(
      changedPixelPercent = max(0f, min(100f, changedPct)),
      floodExpansionDeltaPercent = floodDeltaPct,
      structuralEdgeDeltaPercent = edgeDeltaPct,
      beforeMetrics = beforeMetrics,
      afterMetrics = afterMetrics,
      heatmapBitmap = heatmap,
    )
  }
}
