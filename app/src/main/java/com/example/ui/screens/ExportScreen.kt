package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.domain.model.IncidentAssessment
import com.example.ui.components.CommandPanel
import com.example.ui.components.DataOriginBadge
import com.example.ui.components.SeverityBadge
import com.example.ui.theme.CommandVoid
import com.example.ui.theme.CriticalRed
import com.example.ui.theme.CyanBeacon
import com.example.ui.theme.SafeEmerald
import java.io.File

@Composable
fun ExportScreen(
  incidents: List<IncidentAssessment>,
  generateCsv: () -> String,
  generateGeoJson: () -> String,
  createTempFile: (String, String) -> File,
  onDeleteIncident: (String) -> Unit,
) {
  val context = LocalContext.current
  var selectedFormat by remember { mutableStateOf("CSV") }
  var exportFeedback by remember { mutableStateOf<String?>(null) }

  val csvContent = remember(incidents) { generateCsv() }
  val geoJsonContent = remember(incidents) { generateGeoJson() }
  val activePreview = if (selectedFormat == "CSV") csvContent else geoJsonContent

  val saveCsvLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
      if (uri != null) {
        try {
          context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(csvContent.toByteArray(Charsets.UTF_8))
          }
          exportFeedback = "CSV report saved successfully."
        } catch (e: Exception) {
          exportFeedback = "Failed to save CSV: ${e.localizedMessage}"
        }
      }
    }

  val saveGeoJsonLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/geo+json")) { uri ->
      if (uri != null) {
        try {
          context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(geoJsonContent.toByteArray(Charsets.UTF_8))
          }
          exportFeedback = "GeoJSON FeatureCollection saved successfully."
        } catch (e: Exception) {
          exportFeedback = "Failed to save GeoJSON: ${e.localizedMessage}"
        }
      }
    }

  fun shareActiveExport() {
    try {
      val ext = if (selectedFormat == "CSV") "csv" else "geojson"
      val mime = if (selectedFormat == "CSV") "text/csv" else "application/geo+json"
      val file = createTempFile("resq_ai_report.$ext", activePreview)
      val uri =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
      val intent =
        Intent(Intent.ACTION_SEND).apply {
          type = mime
          putExtra(Intent.EXTRA_STREAM, uri)
          addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
      context.startActivity(Intent.createChooser(intent, "Share $selectedFormat Report"))
    } catch (e: Exception) {
      exportFeedback = "Share failed: ${e.localizedMessage}"
    }
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize().testTag("export_screen"),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item {
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
          text = "SQLITE INCIDENT STORE & GEOSPATIAL EXPORT",
          style = MaterialTheme.typography.labelMedium,
          color = CyanBeacon,
        )
        Text(
          text = "Reports & Data Export",
          style = MaterialTheme.typography.headlineMedium,
        )
      }
    }

    item {
      CommandPanel(highlighted = true) {
        Text(
          text = "Export Format & Actions (${incidents.size} Incident(s))",
          style = MaterialTheme.typography.titleMedium,
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          FilterChip(
            selected = selectedFormat == "CSV",
            onClick = { selectedFormat = "CSV" },
            label = { Text("CSV (RFC 4180)") },
            modifier = Modifier.testTag("select_csv_chip"),
          )
          FilterChip(
            selected = selectedFormat == "GEOJSON",
            onClick = { selectedFormat = "GEOJSON" },
            label = { Text("GeoJSON (RFC 7946)") },
            modifier = Modifier.testTag("select_geojson_chip"),
          )
        }
        Spacer(Modifier.height(10.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Button(
            onClick = {
              if (selectedFormat == "CSV") saveCsvLauncher.launch("resq_ai_export.csv")
              else saveGeoJsonLauncher.launch("resq_ai_export.geojson")
            },
            modifier = Modifier.weight(1f).testTag("save_export_button"),
            colors = ButtonDefaults.buttonColors(containerColor = CyanBeacon),
          ) {
            Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.size(6.dp))
            Text("Save $selectedFormat")
          }
          OutlinedButton(
            onClick = { shareActiveExport() },
            modifier = Modifier.weight(1f).testTag("share_export_button"),
          ) {
            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.size(6.dp))
            Text("Share")
          }
        }
        exportFeedback?.let { msg ->
          Spacer(Modifier.height(8.dp))
          Text(msg, style = MaterialTheme.typography.labelMedium, color = SafeEmerald)
        }
        Spacer(Modifier.height(10.dp))
        Text(
          text = "$selectedFormat Live Payload Preview",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(4.dp))
        Surface(
          color = CommandVoid,
          shape = MaterialTheme.shapes.small,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = activePreview.take(1400) + if (activePreview.length > 1400) "\n..." else "",
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
            color = CyanBeacon,
            modifier = Modifier.padding(10.dp).testTag("export_preview_text"),
          )
        }
      }
    }

    item {
      Text(
        text = "Stored Incident Records (Room SQLite)",
        style = MaterialTheme.typography.titleLarge,
      )
    }

    items(incidents, key = { it.id }) { inc ->
      CommandPanel {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            DataOriginBadge(isDemoData = inc.isDemoData)
            SeverityBadge(severity = inc.severity)
          }
          IconButton(
            onClick = { onDeleteIncident(inc.id) },
            modifier = Modifier.testTag("delete_incident_${inc.id}"),
          ) {
            Icon(Icons.Filled.Delete, contentDescription = "Delete incident", tint = CriticalRed)
          }
        }
        Text(inc.title, style = MaterialTheme.typography.titleMedium)
        Text(
          text =
            "${inc.timestampIso} • ${inc.detections.size} detections • " +
              (inc.coordinates?.let { "${String.format("%.4f", it.latitude)}, ${String.format("%.4f", it.longitude)}" }
                ?: "No GPS"),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}
