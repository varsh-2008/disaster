package com.example.security

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import java.io.InputStream

sealed class ValidationResult<out T> {
  data class Valid<T>(val value: T) : ValidationResult<T>()

  data class Invalid(val reason: String) : ValidationResult<Nothing>()
}

data class ValidatedMediaMeta(
  val uri: Uri,
  val mimeType: String,
  val sizeBytes: Long,
  val displayName: String,
  val isVideo: Boolean,
)

object MediaSecurityValidator {
  const val MAX_IMAGE_BYTES: Long = 15L * 1024L * 1024L // 15 MB
  const val MAX_VIDEO_BYTES: Long = 50L * 1024L * 1024L // 50 MB
  const val MAX_TEXT_LENGTH: Int = 200

  val ALLOWED_IMAGE_MIMES = setOf("image/jpeg", "image/jpg", "image/png", "image/webp")
  val ALLOWED_VIDEO_MIMES = setOf("video/mp4", "video/webm", "video/3gpp", "video/quicktime")

  private val CONTROL_CHAR_REGEX = Regex("[\\p{Cntrl}&&[^\n\t]]")
  private val HTML_TAG_REGEX = Regex("<[^>]*>")
  private val FORMULA_PREFIXES = setOf('=', '+', '-', '@', '\t', '\r')

  fun validateMediaUri(
    contentResolver: ContentResolver,
    uri: Uri,
    expectVideo: Boolean? = null,
  ): ValidationResult<ValidatedMediaMeta> {
    val mime = contentResolver.getType(uri)?.lowercase()?.trim()
      ?: return ValidationResult.Invalid("Unable to verify file MIME type.")

    val isImage = mime in ALLOWED_IMAGE_MIMES
    val isVideo = mime in ALLOWED_VIDEO_MIMES

    if (!isImage && !isVideo) {
      return ValidationResult.Invalid(
        "Unsupported file type '$mime'. Allowed images: JPEG, PNG, WEBP. Allowed videos: MP4, WEBM, 3GP, MOV."
      )
    }

    if (expectVideo == true && !isVideo) {
      return ValidationResult.Invalid("Expected a video file (MP4, WEBM, 3GP, MOV), got '$mime'.")
    }
    if (expectVideo == false && !isImage) {
      return ValidationResult.Invalid("Expected an image file (JPEG, PNG, WEBP), got '$mime'.")
    }

    var reportedSize = -1L
    var displayName = "uploaded_media"
    contentResolver.query(uri, arrayOf(OpenableColumns.SIZE, OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
      if (cursor.moveToFirst()) {
        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
        if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
          reportedSize = cursor.getLong(sizeIdx)
        }
        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (nameIdx >= 0 && !cursor.isNull(nameIdx)) {
          displayName = sanitizeTextInput(cursor.getString(nameIdx), 80)
        }
      }
    }

    val maxBytes = if (isVideo) MAX_VIDEO_BYTES else MAX_IMAGE_BYTES
    if (reportedSize > maxBytes) {
      val maxMb = maxBytes / (1024 * 1024)
      return ValidationResult.Invalid("File exceeds maximum allowed size of ${maxMb} MB.")
    }

    val headerValid =
      try {
        contentResolver.openInputStream(uri)?.use { stream ->
          verifyMagicHeader(stream, isVideo)
        } ?: false
      } catch (_: SecurityException) {
        return ValidationResult.Invalid("Access denied while reading selected media URI.")
      } catch (_: Exception) {
        return ValidationResult.Invalid("Failed to read file header for security verification.")
      }

    if (!headerValid) {
      return ValidationResult.Invalid(
        "File content signature does not match declared media type '$mime'. Upload rejected."
      )
    }

    return ValidationResult.Valid(
      ValidatedMediaMeta(
        uri = uri,
        mimeType = mime,
        sizeBytes = reportedSize.coerceAtLeast(0L),
        displayName = displayName.ifBlank { "uploaded_media" },
        isVideo = isVideo,
      )
    )
  }

  fun verifyMagicHeader(inputStream: InputStream, isVideo: Boolean): Boolean {
    val header = ByteArray(12)
    val read = inputStream.read(header)
    if (read < 4) return false
    return verifyMagicHeaderBytes(header.copyOf(read), isVideo)
  }

  fun verifyMagicHeaderBytes(header: ByteArray, isVideo: Boolean): Boolean {
    if (header.size < 4) return false
    return if (!isVideo) {
      // JPEG: FF D8 FF
      val isJpeg =
        header[0] == 0xFF.toByte() && header[1] == 0xD8.toByte() && header[2] == 0xFF.toByte()
      // PNG: 89 50 4E 47
      val isPng =
        header[0] == 0x89.toByte() &&
          header[1] == 0x50.toByte() &&
          header[2] == 0x4E.toByte() &&
          header[3] == 0x47.toByte()
      // WEBP: RIFF....WEBP
      val isWebp =
        header.size >= 12 &&
          header[0] == 'R'.code.toByte() &&
          header[1] == 'I'.code.toByte() &&
          header[2] == 'F'.code.toByte() &&
          header[3] == 'F'.code.toByte() &&
          header[8] == 'W'.code.toByte() &&
          header[9] == 'E'.code.toByte() &&
          header[10] == 'B'.code.toByte() &&
          header[11] == 'P'.code.toByte()
      isJpeg || isPng || isWebp
    } else {
      // MP4 / MOV / 3GP: "ftyp" at offset 4..7
      val isIsoBaseMedia =
        header.size >= 8 &&
          header[4] == 'f'.code.toByte() &&
          header[5] == 't'.code.toByte() &&
          header[6] == 'y'.code.toByte() &&
          header[7] == 'p'.code.toByte()
      // WEBM / MKV: 1A 45 DF A3
      val isEbml =
        header[0] == 0x1A.toByte() &&
          header[1] == 0x45.toByte() &&
          header[2] == 0xDF.toByte() &&
          header[3] == 0xA3.toByte()
      isIsoBaseMedia || isEbml
    }
  }

  fun sanitizeTextInput(raw: String, maxLength: Int = MAX_TEXT_LENGTH): String {
    val stripped = raw
      .replace(CONTROL_CHAR_REGEX, "")
      .replace(HTML_TAG_REGEX, "")
      .trim()
    return if (stripped.length > maxLength) stripped.substring(0, maxLength) else stripped
  }

  fun validateCoordinates(latRaw: String, lonRaw: String): ValidationResult<Pair<Double, Double>> {
    val lat = latRaw.trim().toDoubleOrNull()
      ?: return ValidationResult.Invalid("Latitude must be a valid decimal number.")
    val lon = lonRaw.trim().toDoubleOrNull()
      ?: return ValidationResult.Invalid("Longitude must be a valid decimal number.")
    if (lat.isNaN() || lat.isInfinite() || lon.isNaN() || lon.isInfinite()) {
      return ValidationResult.Invalid("Coordinates cannot be NaN or infinite.")
    }
    if (lat < -90.0 || lat > 90.0) {
      return ValidationResult.Invalid("Latitude must be between -90.0 and 90.0.")
    }
    if (lon < -180.0 || lon > 180.0) {
      return ValidationResult.Invalid("Longitude must be between -180.0 and 180.0.")
    }
    if (lat == 0.0 && lon == 0.0) {
      return ValidationResult.Invalid("Coordinates (0.0, 0.0) rejected to avoid null-island placeholder.")
    }
    return ValidationResult.Valid(lat to lon)
  }

  /** Neutralizes CSV formula injection (=, +, -, @, tab, CR) and quotes RFC 4180 safely. */
  fun sanitizeCsvCell(raw: String): String {
    val cleaned = raw.replace("\r\n", " ").replace("\n", " ").replace("\r", " ")
    val neutralized =
      if (cleaned.isNotEmpty() && cleaned[0] in FORMULA_PREFIXES) {
        "'$cleaned"
      } else {
        cleaned
      }
    val escaped = neutralized.replace("\"", "\"\"")
    return "\"$escaped\""
  }
}
