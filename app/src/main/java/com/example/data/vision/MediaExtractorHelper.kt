package com.example.data.vision

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import com.example.domain.model.CoordinateSource
import com.example.domain.model.GeoPoint
import com.example.security.MediaSecurityValidator
import kotlin.math.max

data class ExtractedMediaPayload(
  val primaryBitmap: Bitmap,
  val videoFrames: List<Pair<Long, Bitmap>>,
  val exifGeoPoint: GeoPoint?,
  val exifTimestamp: String?,
)

object MediaExtractorHelper {
  private const val MAX_DIMENSION = 1280
  private const val MAX_VIDEO_FRAMES = 5

  fun decodeSafeBitmap(contentResolver: ContentResolver, uri: Uri): Bitmap? {
    val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    contentResolver.openInputStream(uri)?.use { stream ->
      BitmapFactory.decodeStream(stream, null, boundsOpts)
    }
    if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return null

    var sampleSize = 1
    val maxSide = max(boundsOpts.outWidth, boundsOpts.outHeight)
    while (maxSide / sampleSize > MAX_DIMENSION) {
      sampleSize *= 2
    }

    val decodeOpts =
      BitmapFactory.Options().apply {
        inSampleSize = sampleSize
        inPreferredConfig = Bitmap.Config.ARGB_8888
      }
    return contentResolver.openInputStream(uri)?.use { stream ->
      BitmapFactory.decodeStream(stream, null, decodeOpts)
    }
  }

  /**
   * Reads actual EXIF GPS metadata if present. Returns null when unavailable —
   * never fabricates GPS coordinates from an image.
   */
  fun extractExifLocationAndTime(
    contentResolver: ContentResolver,
    uri: Uri,
  ): Pair<GeoPoint?, String?> {
    return try {
      contentResolver.openInputStream(uri)?.use { stream ->
        val exif = ExifInterface(stream)
        val latLong = exif.latLong
        val timestamp = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)
          ?: exif.getAttribute(ExifInterface.TAG_DATETIME)

        val geo =
          if (latLong != null && latLong.size == 2) {
            val validation =
              MediaSecurityValidator.validateCoordinates(
                latLong[0].toString(),
                latLong[1].toString(),
              )
            if (validation is com.example.security.ValidationResult.Valid) {
              GeoPoint(
                latitude = validation.value.first,
                longitude = validation.value.second,
                source = CoordinateSource.EXIF_GPS,
                note = "Extracted directly from image EXIF GPS tags",
              )
            } else {
              null
            }
          } else {
            null
          }
        geo to timestamp
      } ?: (null to null)
    } catch (_: Exception) {
      null to null
    }
  }

  fun extractVideoKeyframes(
    context: android.content.Context,
    uri: Uri,
  ): List<Pair<Long, Bitmap>> {
    val retriever = MediaMetadataRetriever()
    return try {
      retriever.setDataSource(context, uri)
      val durationMs =
        retriever
          .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
          ?.toLongOrNull()
          ?.coerceAtLeast(1000L) ?: 3000L

      val frameCount = MAX_VIDEO_FRAMES
      val frames = mutableListOf<Pair<Long, Bitmap>>()
      for (i in 0 until frameCount) {
        val timeMs = (durationMs * i) / frameCount
        val rawFrame =
          retriever.getFrameAtTime(timeMs * 1000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
        if (rawFrame != null) {
          val scaled = downscaleIfNeeded(rawFrame, MAX_DIMENSION)
          if (scaled !== rawFrame) rawFrame.recycle()
          frames.add(timeMs to scaled)
        }
      }
      frames
    } catch (_: Exception) {
      emptyList()
    } finally {
      try {
        retriever.release()
      } catch (_: Exception) {
      }
    }
  }

  fun downscaleIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
    val maxSide = max(bitmap.width, bitmap.height)
    if (maxSide <= maxDim) return bitmap
    val ratio = maxDim.toFloat() / maxSide.toFloat()
    val w = (bitmap.width * ratio).toInt().coerceAtLeast(1)
    val h = (bitmap.height * ratio).toInt().coerceAtLeast(1)
    return Bitmap.createScaledBitmap(bitmap, w, h, true)
  }
}
