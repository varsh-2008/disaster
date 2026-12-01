package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.RemoveRoad
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.AgentStatus
import com.example.domain.model.IncidentAssessment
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AgentsScreen(
  incidents: List<IncidentAssessment>,
  aiModeNotice: String,
) {
  var selectedIdx by rememberSaveable { mutableIntStateOf(0) }
  val activeIncident = incidents.getOrNull(selectedIdx.coerceIn(0, (incidents.size - 1).coerceAtLeast(0)))

  LazyColumn(
    modifier = Modifier.fillMaxSize().testTag("agents_screen"),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item {
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
          text = "MULTI-AGENT COORDINATION & DISPATCH",
          style = MaterialTheme.typography.labelMedium,
          color = CyanBeacon,
        )
        Text(
          text = "Agentic Pipeline & Response Plan",
          style = MaterialTheme.typography.headlineMedium,
        )
        FirebaseFallbackBanner(notice = aiModeNotice)
        DecisionSupportBanner()
      }
    }

    if (incidents.isEmpty()) {
      item {
        CommandPanel {
          Text(
            text = "No incident assessments available yet. Analyze an image or video first.",
            style = MaterialTheme.typography.bodyMedium,
          )
        }
      }
    } else {
      item {
        CommandPanel {
          Text(
            text = "Select Incident Context",
            style = MaterialTheme.typography.titleSmall,
          )
          Spacer(Modifier.height(6.dp))
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            incidents.take(6).forEachIndexed { idx, inc ->
              FilterChip(
                selected = idx == selectedIdx,
                onClick = { selectedIdx = idx },
                label = { Text("${inc.priority}: ${inc.title.take(22)}") },
              )
            }
          }
        }
      }

      activeIncident?.let { inc ->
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
            )
            Text(
              text = "Risk Score ${inc.riskScore}/100 • Zone: ${inc.zoneName}",
              style = MaterialTheme.typography.labelMedium,
              color = CyanBeacon,
            )
            Spacer(Modifier.height(8.dp))
            inc.evidenceReasons.forEach { reason ->
              Text(
                text = "• $reason",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 2.dp),
              )
            }
          }
        }

        if (inc.potentiallyBlockedRoutes.isNotEmpty()) {
          item {
            CommandPanel {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(Icons.Filled.RemoveRoad, contentDescription = null, tint = CriticalRed)
                Text(
                  text = "Potentially Inaccessible Routes",
                  style = MaterialTheme.typography.titleMedium,
                  color = CriticalRed,
                )
              }
              Spacer(Modifier.height(6.dp))
              inc.potentiallyBlockedRoutes.forEach { road ->
                Text(
                  text = "• $road",
                  style = MaterialTheme.typography.bodySmall,
                )
              }
            }
          }
        }

        item {
          Text(
            text = "6-Agent Structured Workflow Trace",
            style = MaterialTheme.typography.titleLarge,
          )
        }

        items(inc.agentTraces) { trace ->
          CommandPanel {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(
                  imageVector =
                    if (trace.status == AgentStatus.UNCERTAIN) Icons.Filled.HelpOutline
                    else Icons.Filled.CheckCircle,
                  contentDescription = trace.status.name,
                  tint = if (trace.status == AgentStatus.UNCERTAIN) AlertAmber else SafeEmerald,
                  modifier = Modifier.size(18.dp),
                )
                Column {
                  Text(trace.agentName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                  Text(trace.role, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
              }
              Text(
                text = "${trace.durationMs}ms",
                style = MaterialTheme.typography.labelSmall,
                color = CyanBeacon,
              )
            }
            Spacer(Modifier.height(6.dp))
            Text(text = trace.summary, style = MaterialTheme.typography.bodySmall)
            if (trace.structuredOutput.isNotEmpty()) {
              Spacer(Modifier.height(6.dp))
              Text(
                text = trace.structuredOutput.entries.joinToString(" | ") { "${it.key}=${it.value}" },
                style = MaterialTheme.typography.labelSmall,
                color = TacticalBlue,
              )
            }
          }
        }

        item {
          Text(
            text = "Emergency Rescue Recommendations (Decision Support)",
            style = MaterialTheme.typography.titleLarge,
          )
        }

        items(inc.rescueRecommendations) { rec ->
          CommandPanel {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(
                text = rec.title,
                style = MaterialTheme.typography.titleMedium,
                color = AlertAmber,
                modifier = Modifier.weight(1f),
              )
              Text(
                text = rec.priority,
                style = MaterialTheme.typography.labelMedium,
                color = CriticalRed,
                fontWeight = FontWeight.Bold,
              )
            }
            Spacer(Modifier.height(6.dp))
            Text(text = rec.rationale, style = MaterialTheme.typography.bodySmall)
            rec.inaccessibleRouteWarning?.let { warn ->
              Spacer(Modifier.height(6.dp))
              Text(
                text = "Route Caution: $warn",
                style = MaterialTheme.typography.labelSmall,
                color = CriticalRed,
              )
            }
          }
        }

        item {
          Text(
            text = "Resource Deployment Strategy",
            style = MaterialTheme.typography.titleLarge,
          )
        }

        items(inc.resourceAllocations) { alloc ->
          CommandPanel {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(alloc.resourceType, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
              Text(
                text = "${alloc.allocatedUnits} / ${alloc.availableUnits} units",
                style = MaterialTheme.typography.labelMedium,
                color = CyanBeacon,
              )
            }
            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(
              progress = {
                (alloc.allocatedUnits.toFloat() / alloc.availableUnits.coerceAtLeast(1).toFloat())
                  .coerceIn(0f, 1f)
              },
              modifier = Modifier.fillMaxWidth().height(6.dp),
              color = CyanBeacon,
            )
            Spacer(Modifier.height(6.dp))
            Text(
              text = alloc.deploymentRationale,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }
  }
}
