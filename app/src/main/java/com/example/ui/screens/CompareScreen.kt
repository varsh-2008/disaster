package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.CompareUiState
import com.example.ui.TimelineUiState
import com.example.ui.components.CommandPanel
import com.example.ui.components.DataOriginBadge
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.CriticalRed
import com.example.ui.theme.CyanBeacon
import com.example.ui.theme.SafeEmerald
import java.util.Locale

@Composable
fun CompareScreen(
  compareState: CompareUiState,
  timelineState: TimelineUiState,
  onCompareUris: (Uri, Uri) -> Unit,
  onCompareDemoPair: () -> Unit,
  onAnalyzeTimeline: (List<Uri>) -> Unit,
) {
  var beforeUri by remember { mutableStateOf<Uri?>(null) }
  var afterUri by remember { mutableStateOf<Uri?>(null) }
  var heatmapOpacity by remember { mutableFloatStateOf(0.55f) }

  val beforePicker =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) beforeUri = uri
    }
  val afterPicker =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) afterUri = uri
    }
  val multiPicker =
    rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(5)) { uris ->
      if (uris.isNotEmpty()) onAnalyzeTimeline(uris)
    }

  LazyColumn(
    modifier = Modifier.fillMaxSize().testTag("compare_screen"),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item {
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
          text = "TEMPORAL PROGRESSION & PIXEL CHANGE DIFF",
          style = MaterialTheme.typography.labelMedium,
          color = CyanBeacon,
        )
        Text(
          text = "Before & After Comparison",
          style = MaterialTheme.typography.headlineMedium,
        )
      }
    }

    item {
      CommandPanel {
        Text(
          text = "Select Time-Series Imagery",
          style = MaterialTheme.typography.titleMedium,
        )
        Spacer(Modifier.height(8.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedButton(
            onClick = {
              beforePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            modifier = Modifier.weight(1f).testTag("pick_before_button"),
          ) {
            Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.size(6.dp))
            Text(if (beforeUri != null) "Before Selected" else "Pick Before")
          }
          OutlinedButton(
            onClick = {
              afterPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            modifier = Modifier.weight(1f).testTag("pick_after_button"),
          ) {
            Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.size(6.dp))
            Text(if (afterUri != null) "After Selected" else "Pick After")
          }
        }
        Spacer(Modifier.height(8.dp))
        Button(
          onClick = {
            val b = beforeUri
            val a = afterUri
            if (b != null && a != null) onCompareUris(b, a)
          },
          enabled = beforeUri != null && afterUri != null,
          modifier = Modifier.fillMaxWidth().testTag("run_compare_button"),
          colors = ButtonDefaults.buttonColors(containerColor = CyanBeacon),
        ) {
          Icon(Icons.Filled.Compare, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.size(6.dp))
          Text("Compare Uploaded Images")
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(
          onClick = onCompareDemoPair,
          modifier = Modifier.fillMaxWidth().testTag("compare_demo_button"),
        ) {
          Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.size(6.dp))
          Text("Compare Demo Coastal Flood Pair")
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(
          onClick = {
            multiPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
          },
          modifier = Modifier.fillMaxWidth().testTag("compare_multi_button"),
        ) {
          Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.size(6.dp))
          Text("Track Multi-Image Progression (2–5 Photos)")
        }
      }
    }

    when (compareState) {
      is CompareUiState.Idle -> {
        item {
          CommandPanel {
            Text(
              text = "Pick a Before/After image pair or run the Demo Coastal Flood Pair above to compute pixel-level change heatmaps and flood progression deltas.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      is CompareUiState.Loading -> {
        item {
          CommandPanel(highlighted = true) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              CircularProgressIndicator(color = CyanBeacon, modifier = Modifier.size(26.dp))
              Text(compareState.message, style = MaterialTheme.typography.bodyMedium)
            }
          }
        }
      }

      is CompareUiState.Error -> {
        item {
          CommandPanel {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = CriticalRed)
              Text(compareState.message, style = MaterialTheme.typography.bodySmall, color = CriticalRed)
            }
          }
        }
      }

      is CompareUiState.Success -> {
        val res = compareState.result
        val beforeImg = compareState.beforeBitmap.asImageBitmap()
        val afterImg = compareState.afterBitmap.asImageBitmap()
        val heatmapImg = res.diffHeatmapBitmap?.asImageBitmap()

        item {
          CommandPanel(highlighted = true) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              DataOriginBadge(isDemoData = res.isDemoPair)
              Text(
                text = "Changed Pixels: ${String.format(Locale.US, "%.1f", res.changedPixelPercent)}%",
                style = MaterialTheme.typography.labelMedium,
                color = CriticalRed,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.testTag("compare_changed_pct"),
              )
            }
            Spacer(Modifier.height(10.dp))

            Text("Side-by-Side Comparison", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(6.dp))
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text("BEFORE", style = MaterialTheme.typography.labelSmall, color = SafeEmerald)
                Image(
                  bitmap = beforeImg,
                  contentDescription = "Before disaster image",
                  contentScale = ContentScale.Crop,
                  modifier =
                    Modifier
                      .fillMaxWidth()
                      .aspectRatio(16f / 10f)
                      .clip(MaterialTheme.shapes.small),
                )
                Text(res.beforeLabel, style = MaterialTheme.typography.labelSmall)
              }
              Column(modifier = Modifier.weight(1f)) {
                Text("AFTER", style = MaterialTheme.typography.labelSmall, color = CriticalRed)
                Image(
                  bitmap = afterImg,
                  contentDescription = "After disaster image",
                  contentScale = ContentScale.Crop,
                  modifier =
                    Modifier
                      .fillMaxWidth()
                      .aspectRatio(16f / 10f)
                      .clip(MaterialTheme.shapes.small),
                )
                Text(res.afterLabel, style = MaterialTheme.typography.labelSmall)
              }
            }

            if (heatmapImg != null) {
              Spacer(Modifier.height(12.dp))
              Text(
                text = "Change Heatmap Overlay (Red = High Shift, Amber = Moderate)",
                style = MaterialTheme.typography.titleSmall,
              )
              Spacer(Modifier.height(6.dp))
              Box(
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(MaterialTheme.shapes.medium)
              ) {
                Image(
                  bitmap = afterImg,
                  contentDescription = "After base image",
                  contentScale = ContentScale.FillBounds,
                  modifier = Modifier.fillMaxSize(),
                )
                Image(
                  bitmap = heatmapImg,
                  contentDescription = "Pixel change diff heatmap",
                  contentScale = ContentScale.FillBounds,
                  modifier = Modifier.fillMaxSize().alpha(heatmapOpacity),
                )
              }
              Spacer(Modifier.height(4.dp))
              Text(
                text = "Heatmap Intensity: ${(heatmapOpacity * 100).toInt()}%",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Slider(
                value = heatmapOpacity,
                onValueChange = { heatmapOpacity = it },
                valueRange = 0f..1f,
              )
            }
          }
        }

        item {
          CommandPanel {
            Text(
              text = "Disaster Progression Breakdown",
              style = MaterialTheme.typography.titleMedium,
            )
            Spacer(Modifier.height(6.dp))
            res.progressionSteps.forEach { step ->
              Text(
                text = "• $step",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(vertical = 3.dp),
              )
            }
            res.uncertaintyNote?.let { note ->
              Spacer(Modifier.height(8.dp))
              Text(
                text = "Comparison Limitation: $note",
                style = MaterialTheme.typography.labelSmall,
                color = AlertAmber,
              )
            }
          }
        }
      }
    }

    when (timelineState) {
      is TimelineUiState.Idle -> Unit
      is TimelineUiState.Loading -> {
        item {
          CommandPanel {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              CircularProgressIndicator(color = CyanBeacon, modifier = Modifier.size(22.dp))
              Text("Analyzing multi-image progression sequence...", style = MaterialTheme.typography.bodySmall)
            }
          }
        }
      }
      is TimelineUiState.Error -> {
        item {
          CommandPanel {
            Text(timelineState.message, style = MaterialTheme.typography.bodySmall, color = CriticalRed)
          }
        }
      }
      is TimelineUiState.Success -> {
        item {
          CommandPanel(highlighted = true) {
            Text(
              text = "Multi-Image Disaster Progression (${timelineState.points.size} Frames)",
              style = MaterialTheme.typography.titleMedium,
            )
            Spacer(Modifier.height(8.dp))
            timelineState.points.forEach { pt ->
              val deltaText =
                if (pt.stepIndex == 1) "Baseline"
                else if (pt.deltaFromPreviousPct >= 0f) "+${String.format(Locale.US, "%.1f", pt.deltaFromPreviousPct)}% flood"
                else "${String.format(Locale.US, "%.1f", pt.deltaFromPreviousPct)}% flood"
              Text(
                text = "T${pt.stepIndex} (${pt.label}): ${String.format(Locale.US, "%.1f", pt.floodPct)}% water • ${String.format(Locale.US, "%.1f", pt.edgePct)}% edge complexity • $deltaText",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(vertical = 3.dp),
              )
            }
          }
        }
      }
    }
  }
}
