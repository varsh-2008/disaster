package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.RemoveRoad
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.IncidentAssessment
import com.example.ui.DashboardMetrics
import com.example.ui.components.CommandPanel
import com.example.ui.components.DataOriginBadge
import com.example.ui.components.DecisionSupportBanner
import com.example.ui.components.FirebaseFallbackBanner
import com.example.ui.components.SeverityBadge
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.CriticalRed
import com.example.ui.theme.CyanBeacon
import com.example.ui.theme.SafeEmerald
import com.example.ui.theme.TacticalBlue

@Composable
fun DashboardScreen(
  metrics: DashboardMetrics,
  incidents: List<IncidentAssessment>,
  includeDemoData: Boolean,
  aiModeNotice: String,
  onToggleDemoData: (Boolean) -> Unit,
  onRestoreDemoData: () -> Unit,
  onNavigateAnalyze: () -> Unit,
  onNavigateMap: () -> Unit,
  onNavigateAgents: () -> Unit,
  onNavigateCompare: () -> Unit,
) {
  LazyColumn(
    modifier = Modifier.fillMaxSize().testTag("dashboard_screen"),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item {
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "RESQ AI COMMAND CENTER",
              style = MaterialTheme.typography.labelMedium,
              color = CyanBeacon,
            )
            Text(
              text = "Disaster Intelligence Dashboard",
              style = MaterialTheme.typography.headlineMedium,
              color = MaterialTheme.colorScheme.onBackground,
            )
          }
          SeverityBadge(severity = metrics.topSeverity)
        }

        FirebaseFallbackBanner(notice = aiModeNotice)
      }
    }

    item {
      CommandPanel {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Include Demo Coastal Flood Scenario",
              style = MaterialTheme.typography.titleSmall,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text =
                if (includeDemoData) "Demo drill records shown with [DEMO] tags alongside real uploads."
                else "Showing only user-uploaded & analyzed media from SQLite.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Switch(
            checked = includeDemoData,
            onCheckedChange = onToggleDemoData,
            modifier = Modifier.testTag("toggle_demo_switch"),
          )
        }
        if (includeDemoData && incidents.none { it.isDemoData }) {
          Spacer(modifier = Modifier.height(8.dp))
          OutlinedButton(
            onClick = onRestoreDemoData,
            modifier = Modifier.testTag("restore_demo_button"),
          ) {
            Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.size(6.dp))
            Text("Restore Demo Scenario Records")
          }
        }
      }
    }

    item {
      BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val isWide = maxWidth >= 600.dp
        val statCards =
          listOf(
            StatSpec("People Flagged", metrics.totalPeopleDetected.toString(), Icons.Filled.Groups, CriticalRed),
            StatSpec("Vehicles", metrics.totalVehiclesDetected.toString(), Icons.Filled.DirectionsCar, AlertAmber),
            StatSpec("Structures", metrics.totalBuildingsDetected.toString(), Icons.Filled.Apartment, TacticalBlue),
            StatSpec("Blocked Corridors", metrics.blockedRoadsCount.toString(), Icons.Filled.RemoveRoad, CriticalRed),
          )
        if (isWide) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            statCards.forEach { stat ->
              StatCard(stat = stat, modifier = Modifier.weight(1f))
            }
          }
        } else {
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              StatCard(stat = statCards[0], modifier = Modifier.weight(1f))
              StatCard(stat = statCards[1], modifier = Modifier.weight(1f))
            }
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              StatCard(stat = statCards[2], modifier = Modifier.weight(1f))
              StatCard(stat = statCards[3], modifier = Modifier.weight(1f))
            }
          }
        }
      }
    }

    item {
      CommandPanel(highlighted = true) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column {
            Text(
              text = "Active Incidents & Risk Index",
              style = MaterialTheme.typography.titleMedium,
            )
            Text(
              text = "${metrics.totalIncidents} tracked • ${metrics.criticalCount} Critical • ${metrics.highCount} High",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Text(
            text = "${metrics.averageRiskScore}/100",
            style = MaterialTheme.typography.headlineSmall,
            color = CyanBeacon,
            fontWeight = FontWeight.Bold,
          )
        }
        Spacer(Modifier.height(10.dp))
        LinearProgressIndicator(
          progress = { (metrics.averageRiskScore / 100f).coerceIn(0f, 1f) },
          modifier = Modifier.fillMaxWidth().height(8.dp),
          color =
            when {
              metrics.averageRiskScore >= 70 -> CriticalRed
              metrics.averageRiskScore >= 45 -> AlertAmber
              else -> SafeEmerald
            },
        )
        Spacer(Modifier.height(12.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Button(
            onClick = onNavigateAnalyze,
            modifier = Modifier.weight(1f).testTag("dash_analyze_button"),
            colors = ButtonDefaults.buttonColors(containerColor = CyanBeacon),
          ) {
            Icon(Icons.Filled.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.size(6.dp))
            Text("Analyze Media")
          }
          OutlinedButton(
            onClick = onNavigateMap,
            modifier = Modifier.weight(1f).testTag("dash_map_button"),
          ) {
            Icon(Icons.Filled.Map, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.size(6.dp))
            Text("Tactical Map")
          }
        }
        Spacer(Modifier.height(8.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedButton(
            onClick = onNavigateAgents,
            modifier = Modifier.weight(1f).testTag("dash_agents_button"),
          ) {
            Icon(Icons.Filled.Hub, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.size(6.dp))
            Text("6-Agent Ops")
          }
          OutlinedButton(
            onClick = onNavigateCompare,
            modifier = Modifier.weight(1f).testTag("dash_compare_button"),
          ) {
            Icon(Icons.Filled.Compare, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.size(6.dp))
            Text("Before / After")
          }
        }
      }
    }

    item {
      DecisionSupportBanner()
    }

    item {
      Text(
        text = "Rescue Priority Queue",
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onBackground,
      )
    }

    if (incidents.isEmpty()) {
      item {
        CommandPanel {
          Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              Icons.Filled.Warning,
              contentDescription = null,
              tint = AlertAmber,
              modifier = Modifier.size(32.dp),
            )
            Text(
              text = "No analyzed incidents yet",
              style = MaterialTheme.typography.titleMedium,
            )
            Text(
              text = "Upload a disaster photo/video in Analyze Media or re-enable Demo Scenario data above.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    } else {
      items(incidents.sortedByDescending { it.riskScore }, key = { it.id }) { inc ->
        CommandPanel(modifier = Modifier.clickable { onNavigateAgents() }) {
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
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = "${inc.zoneName} • Risk ${inc.riskScore}/100 • ${inc.detections.size} detections",
            style = MaterialTheme.typography.bodySmall,
            color = CyanBeacon,
          )
          inc.evidenceReasons.firstOrNull()?.let { reason ->
            Spacer(Modifier.height(6.dp))
            Text(
              text = reason,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          inc.rescueRecommendations.firstOrNull()?.let { rec ->
            Spacer(Modifier.height(8.dp))
            Text(
              text = "Action (${rec.priority}): ${rec.title}",
              style = MaterialTheme.typography.labelMedium,
              color = AlertAmber,
            )
          }
        }
      }
    }
  }
}

private data class StatSpec(
  val title: String,
  val value: String,
  val icon: ImageVector,
  val accent: androidx.compose.ui.graphics.Color,
)

@Composable
private fun StatCard(stat: StatSpec, modifier: Modifier = Modifier) {
  CommandPanel(modifier = modifier) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(
        imageVector = stat.icon,
        contentDescription = stat.title,
        tint = stat.accent,
        modifier = Modifier.size(22.dp),
      )
      Text(
        text = stat.value,
        style = MaterialTheme.typography.headlineMedium,
        color = stat.accent,
        fontWeight = FontWeight.Bold,
      )
    }
    Spacer(Modifier.height(6.dp))
    Text(
      text = stat.title,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}
