package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.LocationOff
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.AnalysisUiState
import com.example.ui.components.CommandPanel
import com.example.ui.components.DataOriginBadge
import com.example.ui.components.DecisionSupportBanner
import com.example.ui.components.DetectionOverlayPreview
import com.example.ui.components.FirebaseFallbackBanner
import com.example.ui.components.SeverityBadge
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.CriticalRed
import com.example.ui.theme.CyanBeacon
import com.example.ui.theme.SafeEmerald
import kotlin.math.roundToInt

@Composable
fun AnalyzeMediaScreen(
  analysisState: AnalysisUiState,
  selectedFrameIndex: Int,
  aiModeNotice: String,
  onSelectFrame: (Int) -> Unit,
  onAnalyzeMedia: (
    uri: android.net.Uri,
    expectVideo: Boolean,
    zoneName: String,
    attachManualCoords: Boolean,
    lat: String,
    lon: String,
  ) -> Unit,
  onAnalyzeSample: () -> Unit,
) {
  var zoneName by rememberSaveable { mutableStateOf("Sector North Assessment") }
  var attachManualCoords by rememberSaveable { mutableStateOf(false) }
  var manualLat by rememberSaveable { mutableStateOf("") }
  var manualLon by rememberSaveable { mutableStateOf("") }

  val imagePicker =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) {
        onAnalyzeMedia(uri, false, zoneName, attachManualCoords, manualLat, manualLon)
      }
    }

  val videoPicker =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) {
        onAnalyzeMedia(uri, true, zoneName, attachManualCoords, manualLat, manualLon)
      }
    }

  LazyColumn(
    modifier = Modifier.fillMaxSize().testTag("analyze_screen"),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item {
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
          text = "COMPUTER VISION & 6-AGENT INGESTION",
          style = MaterialTheme.typography.labelMedium,
          color = CyanBeacon,
        )
        Text(
          text = "Image & Video Disaster Analysis",
          style = MaterialTheme.typography.headlineMedium,
        )
        FirebaseFallbackBanner(notice = aiModeNotice)
      }
    }

    item {
      CommandPanel {
        Text(
          text = "Incident Sector Metadata & Security Gate",
          style = MaterialTheme.typography.titleMedium,
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
          value = zoneName,
          onValueChange = { if (it.length <= 80) zoneName = it },
          label = { Text("Sector / Location Label") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("zone_name_input"),
        )
        Spacer(Modifier.height(10.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Attach Verified Sector Coordinates (Optional)",
              style = MaterialTheme.typography.titleSmall,
            )
            Text(
              text = "EXIF GPS is read automatically if present. Coordinates are never fabricated.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Switch(
            checked = attachManualCoords,
            onCheckedChange = { attachManualCoords = it },
            modifier = Modifier.testTag("manual_coords_switch"),
          )
        }

        if (attachManualCoords) {
          Spacer(Modifier.height(8.dp))
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            OutlinedTextField(
              value = manualLat,
              onValueChange = { manualLat = it },
              label = { Text("Latitude (-90..90)") },
              singleLine = true,
              modifier = Modifier.weight(1f).testTag("manual_lat_input"),
            )
            OutlinedTextField(
              value = manualLon,
              onValueChange = { manualLon = it },
              label = { Text("Longitude (-180..180)") },
              singleLine = true,
              modifier = Modifier.weight(1f).testTag("manual_lon_input"),
            )
          }
        }

        Spacer(Modifier.height(12.dp))
        Text(
          text = "Allowed: JPEG/PNG/WEBP (<=15MB) • MP4/WEBM/3GP/MOV (<=50MB)",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(10.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Button(
            onClick = {
              imagePicker.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
              )
            },
            modifier = Modifier.weight(1f).testTag("upload_image_button"),
            colors = ButtonDefaults.buttonColors(containerColor = CyanBeacon),
          ) {
            Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.size(6.dp))
            Text("Upload Image")
          }
          OutlinedButton(
            onClick = {
              videoPicker.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
              )
            },
            modifier = Modifier.weight(1f).testTag("upload_video_button"),
          ) {
            Icon(Icons.Filled.VideoFile, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.size(6.dp))
            Text("Upload Video")
          }
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(
          onClick = onAnalyzeSample,
          modifier = Modifier.fillMaxWidth().testTag("analyze_sample_button"),
        ) {
          Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.size(6.dp))
          Text("Run Live CV Pipeline on Bundled Flood Sample")
        }
      }
    }

    when (analysisState) {
      is AnalysisUiState.Idle -> {
        item {
          CommandPanel {
            Text(
              text = "Ready for Media Ingestion",
              style = MaterialTheme.typography.titleMedium,
            )
            Spacer(Modifier.height(4.dp))
            Text(
              text =
                "Select a disaster photo or video via Android Photo Picker, or run the real on-device ML Kit + pixel CV analyzer on the bundled sample above.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      is AnalysisUiState.Loading -> {
        item {
          CommandPanel(highlighted = true) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
              modifier = Modifier.testTag("analysis_loading"),
            ) {
              CircularProgressIndicator(
                color = CyanBeacon,
                modifier = Modifier.size(28.dp),
                strokeWidth = 3.dp,
              )
              Column {
                Text(
                  text = "Executing Multi-Agent Pipeline...",
                  style = MaterialTheme.typography.titleMedium,
                  color = CyanBeacon,
                )
                Text(
                  text = analysisState.statusMessage,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }

      is AnalysisUiState.Error -> {
        item {
          CommandPanel {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              modifier = Modifier.testTag("analysis_error"),
            ) {
              Icon(
                Icons.Filled.ErrorOutline,
                contentDescription = "Error",
                tint = CriticalRed,
                modifier = Modifier.size(24.dp),
              )
              Column {
                Text(
                  text = "Validation / Analysis Error",
                  style = MaterialTheme.typography.titleMedium,
                  color = CriticalRed,
                )
                Text(
                  text = analysisState.message,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }

      is AnalysisUiState.Success -> {
        val inc = analysisState.assessment
        val frames = analysisState.videoFrames
        val activeFrame = frames.getOrNull(selectedFrameIndex)
        val displayBitmap = activeFrame?.previewBitmap ?: analysisState.previewBitmap
        val displayDetections = activeFrame?.detections ?: inc.detections

        item {
          CommandPanel(highlighted = true) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              DataOriginBadge(isDemoData = inc.isDemoData)
              SeverityBadge(severity = inc.severity)
            }
            Spacer(Modifier.height(8.dp))
            Text(
              text = inc.title,
              style = MaterialTheme.typography.titleLarge,
              modifier = Modifier.testTag("analysis_success_title"),
            )
            Text(
              text = "Risk Score: ${inc.riskScore}/100 • Saved to SQLite",
              style = MaterialTheme.typography.labelMedium,
              color = SafeEmerald,
            )
            Spacer(Modifier.height(10.dp))

            DetectionOverlayPreview(
              bitmap = displayBitmap,
              detections = displayDetections,
              modifier = Modifier.testTag("detection_overlay_preview"),
            )

            if (frames.isNotEmpty()) {
              Spacer(Modifier.height(10.dp))
              Text(
                text = "Video Keyframes Analyzed (${frames.size})",
                style = MaterialTheme.typography.titleSmall,
              )
              Spacer(Modifier.height(6.dp))
              LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(frames) { idx, frame ->
                  FilterChip(
                    selected = idx == selectedFrameIndex,
                    onClick = { onSelectFrame(idx) },
                    label = { Text("Frame ${idx + 1} (${frame.timestampMs / 1000.0}s)") },
                  )
                }
              }
            }

            Spacer(Modifier.height(10.dp))
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              if (inc.coordinates != null) {
                Icon(Icons.Filled.LocationOn, contentDescription = null, tint = SafeEmerald, modifier = Modifier.size(18.dp))
                Text(
                  text =
                    "${inc.coordinates.source.label}: ${String.format("%.4f", inc.coordinates.latitude)}, ${String.format("%.4f", inc.coordinates.longitude)}",
                  style = MaterialTheme.typography.labelMedium,
                  color = SafeEmerald,
                )
              } else {
                Icon(Icons.Filled.LocationOff, contentDescription = null, tint = AlertAmber, modifier = Modifier.size(18.dp))
                Text(
                  text = "No EXIF GPS metadata in media — coordinates omitted (never fabricated).",
                  style = MaterialTheme.typography.bodySmall,
                  color = AlertAmber,
                )
              }
            }
          }
        }

        item {
          CommandPanel {
            Text(
              text = "Detections & Confidence Scores (${displayDetections.size})",
              style = MaterialTheme.typography.titleMedium,
            )
            Spacer(Modifier.height(8.dp))
            if (displayDetections.isEmpty()) {
              Text(
                text = "No discrete bounding boxes met detector threshold on this frame.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            } else {
              displayDetections.forEach { det ->
                Row(
                  modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = "${det.category.displayName} • ${det.label}",
                      style = MaterialTheme.typography.bodyMedium,
                      fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                      text =
                        "Engine: ${det.sourceEngine} • Box [${String.format("%.2f", det.boundingBox.left)}, ${String.format("%.2f", det.boundingBox.top)}, ${String.format("%.2f", det.boundingBox.right)}, ${String.format("%.2f", det.boundingBox.bottom)}]",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  Text(
                    text = "${(det.confidence * 100).roundToInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = CyanBeacon,
                    fontWeight = FontWeight.Bold,
                  )
                }
              }
            }
          }
        }

        item {
          CommandPanel {
            Text(
              text = "Explainable Damage Assessment & Limitations",
              style = MaterialTheme.typography.titleMedium,
            )
            Spacer(Modifier.height(6.dp))
            inc.evidenceReasons.forEach { reason ->
              Row(
                modifier = Modifier.padding(vertical = 3.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = CyanBeacon, modifier = Modifier.size(16.dp))
                Text(reason, style = MaterialTheme.typography.bodySmall)
              }
            }

            inc.uncertaintyMessage?.let { unc ->
              Spacer(Modifier.height(8.dp))
              Text(
                text = "Uncertainty Warning: $unc",
                style = MaterialTheme.typography.bodySmall,
                color = AlertAmber,
                fontWeight = FontWeight.SemiBold,
              )
            }

            Spacer(Modifier.height(8.dp))
            analysisState.pipelineResult.disasterOutput.capabilityLimitations.forEach { lim ->
              Text(
                text = "• Limitation: $lim",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }

        item {
          DecisionSupportBanner()
        }
      }
    }
  }
}
