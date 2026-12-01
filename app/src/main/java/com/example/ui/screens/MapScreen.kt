package com.example.ui.screens

import android.annotation.SuppressLint
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.webkit.WebViewAssetLoader
import com.example.domain.model.IncidentAssessment
import com.example.ui.MapFilterState
import com.example.ui.components.CommandPanel
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.CommandNavy
import com.example.ui.theme.CriticalRed
import com.example.ui.theme.CyanBeacon
import com.example.ui.theme.SafeEmerald
import com.example.ui.theme.TacticalBlue
import org.json.JSONObject

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MapScreen(
  incidents: List<IncidentAssessment>,
  filterState: MapFilterState,
  includeDemoData: Boolean,
  payloadBuilder: (List<IncidentAssessment>, MapFilterState, Boolean, Boolean) -> String,
  onUpdateFilter: (Boolean, Boolean, Boolean, Boolean) -> Unit,
  onMarkerClicked: (String) -> Unit,
  onClearSelectedMarker: () -> Unit,
) {
  val context = LocalContext.current
  var webViewRef by remember { mutableStateOf<WebView?>(null) }
  var pageLoaded by remember { mutableStateOf(false) }

  val payloadJson =
    remember(incidents, filterState, includeDemoData) {
      payloadBuilder(incidents, filterState, includeDemoData, true)
    }

  LaunchedEffect(payloadJson, pageLoaded) {
    if (pageLoaded) {
      val quoted = JSONObject.quote(payloadJson)
      webViewRef?.evaluateJavascript("window.updateMapData($quoted);", null)
    }
  }

  Column(modifier = Modifier.fillMaxSize().testTag("map_screen")) {
    Surface(color = CommandNavy, modifier = Modifier.fillMaxWidth()) {
      Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
        Text(
          text = "INTERACTIVE LEAFLET + OPENSTREETMAP",
          style = MaterialTheme.typography.labelMedium,
          color = CyanBeacon,
        )
        Text(
          text = "Geospatial Disaster Map",
          style = MaterialTheme.typography.titleLarge,
        )
        Spacer(Modifier.height(6.dp))
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          FilterChip(
            selected = filterState.showIncidents,
            onClick = {
              onUpdateFilter(
                !filterState.showIncidents,
                filterState.showZones,
                filterState.showFacilities,
                filterState.showRoads,
              )
            },
            label = { Text("Incidents") },
          )
          FilterChip(
            selected = filterState.showZones,
            onClick = {
              onUpdateFilter(
                filterState.showIncidents,
                !filterState.showZones,
                filterState.showFacilities,
                filterState.showRoads,
              )
            },
            label = { Text("Zones") },
          )
          FilterChip(
            selected = filterState.showFacilities,
            onClick = {
              onUpdateFilter(
                filterState.showIncidents,
                filterState.showZones,
                !filterState.showFacilities,
                filterState.showRoads,
              )
            },
            label = { Text("Facilities") },
          )
          FilterChip(
            selected = filterState.showRoads,
            onClick = {
              onUpdateFilter(
                filterState.showIncidents,
                filterState.showZones,
                filterState.showFacilities,
                !filterState.showRoads,
              )
            },
            label = { Text("Blocked Roads") },
          )
        }
        val ungeolocatedCount = incidents.count { it.coordinates == null }
        if (ungeolocatedCount > 0) {
          Text(
            text =
              "$ungeolocatedCount uploaded incident(s) lack EXIF GPS metadata and are omitted from map pins (coordinates are never fabricated).",
            style = MaterialTheme.typography.labelSmall,
            color = AlertAmber,
          )
        }
      }
    }

    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
      AndroidView(
        modifier = Modifier.fillMaxSize().testTag("leaflet_webview"),
        factory = { ctx ->
          val assetLoader =
            WebViewAssetLoader.Builder()
              .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(ctx))
              .build()

          WebView(ctx).apply {
            @SuppressLint("SetJavaScriptEnabled")
            settings.javaScriptEnabled = true
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            @Suppress("DEPRECATION")
            settings.allowFileAccessFromFileURLs = false
            @Suppress("DEPRECATION")
            settings.allowUniversalAccessFromFileURLs = false
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            settings.domStorageEnabled = false

            addJavascriptInterface(
              object {
                @JavascriptInterface
                fun onMarkerSelected(markerId: String) {
                  post { onMarkerClicked(markerId) }
                }
              },
              "ResQMapBridge",
            )

            webViewClient =
              object : WebViewClient() {
                override fun shouldInterceptRequest(
                  view: WebView,
                  request: WebResourceRequest,
                ): WebResourceResponse? = assetLoader.shouldInterceptRequest(request.url)

                override fun onPageFinished(view: WebView?, url: String?) {
                  pageLoaded = true
                  val quoted = JSONObject.quote(payloadJson)
                  view?.evaluateJavascript("window.updateMapData($quoted);", null)
                }
              }

            loadUrl("https://appassets.androidplatform.net/assets/map/leaflet_map.html")
            webViewRef = this
          }
        },
      )

      // Map Legend Overlay
      Surface(
        modifier = Modifier.align(Alignment.BottomStart).padding(12.dp),
        color = CommandNavy.copy(alpha = 0.92f),
        shape = MaterialTheme.shapes.small,
      ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text("MAP LEGEND", style = MaterialTheme.typography.labelSmall, color = CyanBeacon)
          LegendDotRow(CriticalRed, "Critical / Blocked Road")
          LegendDotRow(AlertAmber, "High Risk / Zone")
          LegendDotRow(TacticalBlue, "Moderate Risk")
          LegendDotRow(SafeEmerald, "Emergency Facility")
        }
      }

      // Zoom & Recenter Controls
      Column(
        modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        SmallFloatingActionButton(
          onClick = { webViewRef?.evaluateJavascript("window.mapZoomIn();", null) },
          containerColor = CommandNavy,
          contentColor = CyanBeacon,
          modifier = Modifier.testTag("map_zoom_in"),
        ) {
          Icon(Icons.Filled.Add, contentDescription = "Zoom in")
        }
        SmallFloatingActionButton(
          onClick = { webViewRef?.evaluateJavascript("window.mapZoomOut();", null) },
          containerColor = CommandNavy,
          contentColor = CyanBeacon,
          modifier = Modifier.testTag("map_zoom_out"),
        ) {
          Icon(Icons.Filled.Remove, contentDescription = "Zoom out")
        }
        SmallFloatingActionButton(
          onClick = { webViewRef?.evaluateJavascript("window.mapRecenter();", null) },
          containerColor = CommandNavy,
          contentColor = CyanBeacon,
          modifier = Modifier.testTag("map_recenter"),
        ) {
          Icon(Icons.Filled.MyLocation, contentDescription = "Recenter map")
        }
      }
    }

    filterState.selectedMarkerTitle?.let { title ->
      CommandPanel(
        highlighted = true,
        modifier = Modifier.padding(12.dp).testTag("map_marker_detail"),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = filterState.selectedMarkerBadge.orEmpty(),
              style = MaterialTheme.typography.labelMedium,
              color = CyanBeacon,
            )
            Text(
              text = title,
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
            )
          }
          IconButton(onClick = onClearSelectedMarker) {
            Icon(Icons.Filled.Close, contentDescription = "Close marker details")
          }
        }
        Text(
          text = filterState.selectedMarkerDetails.orEmpty(),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(4.dp))
        Text(
          text = filterState.selectedMarkerCoords.orEmpty(),
          style = MaterialTheme.typography.labelSmall,
          color = SafeEmerald,
        )
      }
    }
  }
}

@Composable
private fun LegendDotRow(color: Color, label: String) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Box(modifier = Modifier.size(9.dp).background(color, CircleShape))
    Text(text = label, style = MaterialTheme.typography.labelSmall)
  }
}
