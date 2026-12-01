package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.outlined.Compare
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.screens.AgentsScreen
import com.example.ui.screens.AnalyzeMediaScreen
import com.example.ui.screens.CompareScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ExportScreen
import com.example.ui.screens.MapScreen
import com.example.ui.theme.CommandNavy
import com.example.ui.theme.CommandVoid
import com.example.ui.theme.CyanBeacon
import com.example.ui.theme.CyanDim
import com.example.ui.theme.TextSecondary

enum class ResQDestination(
  val route: String,
  val compactLabel: String,
  val railLabel: String,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
  val testTag: String,
) {
  DASHBOARD("dashboard", "Ops", "Dashboard", Icons.Filled.Dashboard, Icons.Outlined.Dashboard, "nav_dashboard"),
  ANALYZE("analyze", "Scan", "Analyze Media", Icons.Filled.PhotoCamera, Icons.Outlined.PhotoCamera, "nav_analyze"),
  MAP("map", "Map", "Tactical Map", Icons.Filled.Map, Icons.Outlined.Map, "nav_map"),
  AGENTS("agents", "Agents", "Agent Ops", Icons.Filled.Hub, Icons.Outlined.Hub, "nav_agents"),
  COMPARE("compare", "Diff", "Before/After", Icons.Filled.Compare, Icons.Outlined.Compare, "nav_compare"),
  EXPORT("export", "Export", "Export", Icons.Filled.FileDownload, Icons.Outlined.FileDownload, "nav_export"),
}

@Composable
fun ResQApp(viewModel: MainViewModel = viewModel()) {
  var currentDest by rememberSaveable { mutableStateOf(ResQDestination.DASHBOARD) }

  val incidents by viewModel.allIncidents.collectAsStateWithLifecycle()
  val metrics by viewModel.dashboardMetrics.collectAsStateWithLifecycle()
  val includeDemoData by viewModel.includeDemoData.collectAsStateWithLifecycle()
  val analysisState by viewModel.analysisState.collectAsStateWithLifecycle()
  val compareState by viewModel.compareState.collectAsStateWithLifecycle()
  val mapFilterState by viewModel.mapFilterState.collectAsStateWithLifecycle()
  val selectedFrameIdx by viewModel.selectedVideoFrameIdx.collectAsStateWithLifecycle()
  val timelineState by viewModel.timelineState.collectAsStateWithLifecycle()

  if (currentDest != ResQDestination.DASHBOARD) {
    BackHandler { currentDest = ResQDestination.DASHBOARD }
  }

  BoxWithConstraints(
    modifier = Modifier.fillMaxSize().background(CommandVoid)
  ) {
    val useSidebarRail = maxWidth >= 600.dp

    if (useSidebarRail) {
      Row(
        modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)
      ) {
        NavigationRail(
          containerColor = CommandNavy,
          modifier = Modifier.fillMaxHeight().testTag("navigation_rail"),
          header = {
            Column(
              modifier = Modifier.padding(vertical = 12.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              Text(
                text = "RESQ",
                style = MaterialTheme.typography.labelLarge,
                color = CyanBeacon,
                fontWeight = FontWeight.Bold,
              )
              Text(
                text = "AI",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
              )
            }
          },
        ) {
          Spacer(Modifier.weight(0.2f))
          ResQDestination.entries.forEach { dest ->
            val selected = currentDest == dest
            NavigationRailItem(
              selected = selected,
              onClick = { currentDest = dest },
              icon = {
                Icon(
                  imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                  contentDescription = dest.railLabel,
                )
              },
              label = { Text(dest.railLabel, maxLines = 1, overflow = TextOverflow.Ellipsis) },
              modifier = Modifier.testTag(dest.testTag),
              colors =
                NavigationRailItemDefaults.colors(
                  selectedIconColor = CyanBeacon,
                  selectedTextColor = CyanBeacon,
                  indicatorColor = CyanDim,
                  unselectedIconColor = TextSecondary,
                  unselectedTextColor = TextSecondary,
                ),
            )
          }
          Spacer(Modifier.weight(1f))
        }

        Box(
          modifier = Modifier.weight(1f).fillMaxHeight(),
          contentAlignment = Alignment.TopCenter,
        ) {
          val contentModifier =
            if (currentDest == ResQDestination.MAP) Modifier.fillMaxSize()
            else Modifier.fillMaxSize().widthIn(max = 960.dp)
          Box(modifier = contentModifier) {
            DestinationHost(
              currentDest = currentDest,
              viewModel = viewModel,
              incidents = incidents,
              metrics = metrics,
              includeDemoData = includeDemoData,
              analysisState = analysisState,
              compareState = compareState,
              mapFilterState = mapFilterState,
              selectedFrameIdx = selectedFrameIdx,
              timelineState = timelineState,
              onNavigate = { currentDest = it },
            )
          }
        }
      }
    } else {
      Scaffold(
        containerColor = CommandVoid,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
          NavigationBar(
            containerColor = CommandNavy,
            windowInsets = WindowInsets.navigationBars,
            modifier = Modifier.testTag("bottom_navigation_bar"),
          ) {
            ResQDestination.entries.forEach { dest ->
              val selected = currentDest == dest
              NavigationBarItem(
                selected = selected,
                onClick = { currentDest = dest },
                icon = {
                  Icon(
                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                    contentDescription = dest.railLabel,
                  )
                },
                label = {
                  Text(
                    text = dest.compactLabel,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                  )
                },
                modifier = Modifier.testTag(dest.testTag),
                colors =
                  NavigationBarItemDefaults.colors(
                    selectedIconColor = CyanBeacon,
                    selectedTextColor = CyanBeacon,
                    indicatorColor = CyanDim,
                    unselectedIconColor = TextSecondary,
                    unselectedTextColor = TextSecondary,
                  ),
              )
            }
          }
        },
      ) { innerPadding ->
        Box(
          modifier =
            Modifier.fillMaxSize()
              .padding(innerPadding)
              .statusBarsPadding()
        ) {
          DestinationHost(
            currentDest = currentDest,
            viewModel = viewModel,
            incidents = incidents,
            metrics = metrics,
            includeDemoData = includeDemoData,
            analysisState = analysisState,
            compareState = compareState,
            mapFilterState = mapFilterState,
            selectedFrameIdx = selectedFrameIdx,
            timelineState = timelineState,
            onNavigate = { currentDest = it },
          )
        }
      }
    }
  }
}

@Composable
private fun DestinationHost(
  currentDest: ResQDestination,
  viewModel: MainViewModel,
  incidents: List<com.example.domain.model.IncidentAssessment>,
  metrics: DashboardMetrics,
  includeDemoData: Boolean,
  analysisState: AnalysisUiState,
  compareState: CompareUiState,
  mapFilterState: MapFilterState,
  selectedFrameIdx: Int,
  timelineState: TimelineUiState,
  onNavigate: (ResQDestination) -> Unit,
) {
  when (currentDest) {
    ResQDestination.DASHBOARD ->
      DashboardScreen(
        metrics = metrics,
        incidents = incidents,
        includeDemoData = includeDemoData,
        aiModeNotice = viewModel.aiModeNotice,
        onToggleDemoData = viewModel::toggleDemoData,
        onRestoreDemoData = viewModel::restoreDemoScenarios,
        onNavigateAnalyze = { onNavigate(ResQDestination.ANALYZE) },
        onNavigateMap = { onNavigate(ResQDestination.MAP) },
        onNavigateAgents = { onNavigate(ResQDestination.AGENTS) },
        onNavigateCompare = { onNavigate(ResQDestination.COMPARE) },
      )

    ResQDestination.ANALYZE ->
      AnalyzeMediaScreen(
        analysisState = analysisState,
        selectedFrameIndex = selectedFrameIdx,
        aiModeNotice = viewModel.aiModeNotice,
        onSelectFrame = viewModel::selectVideoFrame,
        onAnalyzeMedia = viewModel::analyzeUploadedMedia,
        onAnalyzeSample = viewModel::analyzeBundledSampleImage,
      )

    ResQDestination.MAP ->
      MapScreen(
        incidents = incidents,
        filterState = mapFilterState,
        includeDemoData = includeDemoData,
        payloadBuilder = viewModel::buildMapPayloadJson,
        onUpdateFilter = viewModel::updateMapFilter,
        onMarkerClicked = viewModel::onMapMarkerClicked,
        onClearSelectedMarker = viewModel::clearSelectedMarker,
      )

    ResQDestination.AGENTS ->
      AgentsScreen(
        incidents = incidents,
        aiModeNotice = viewModel.aiModeNotice,
      )

    ResQDestination.COMPARE ->
      CompareScreen(
        compareState = compareState,
        timelineState = timelineState,
        onCompareUris = viewModel::compareUploadedImages,
        onCompareDemoPair = viewModel::compareDemoPair,
        onAnalyzeTimeline = viewModel::analyzeTimelineSequence,
      )

    ResQDestination.EXPORT ->
      ExportScreen(
        incidents = incidents,
        generateCsv = viewModel::generateCsvExport,
        generateGeoJson = viewModel::generateGeoJsonExport,
        createTempFile = viewModel::createExportTempFile,
        onDeleteIncident = viewModel::deleteIncident,
      )
  }
}
