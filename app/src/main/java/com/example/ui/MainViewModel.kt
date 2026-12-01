package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.ai.AgentOrchestrator
import com.example.data.ai.DisasterAiService
import com.example.data.ai.LocalFallbackDisasterAiService
import com.example.data.export.DataExporter
import com.example.data.local.DemoScenarioProvider
import com.example.data.local.IncidentRepository
import com.example.data.local.ResQDatabase
import com.example.data.vision.MediaExtractorHelper
import com.example.data.vision.PixelDisasterAnalyzer
import com.example.data.vision.VisionDetectorEngine
import com.example.data.vision.MlKitVisionDetectorEngine
import com.example.domain.model.AgentPipelineResult
import com.example.domain.model.BeforeAfterComparisonResult
import com.example.domain.model.CoordinateSource
import com.example.domain.model.GeoPoint
import com.example.domain.model.IncidentAssessment
import com.example.domain.model.MediaKind
import com.example.domain.model.SeverityLevel
import com.example.domain.model.VideoFrameResult
import com.example.security.MediaSecurityValidator
import com.example.security.ValidationResult
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

sealed interface AnalysisUiState {
  data object Idle : AnalysisUiState

  data class Loading(val statusMessage: String) : AnalysisUiState

  data class Success(
    val assessment: IncidentAssessment,
    val previewBitmap: Bitmap,
    val videoFrames: List<VideoFrameResult>,
    val pipelineResult: AgentPipelineResult,
  ) : AnalysisUiState

  data class Error(val message: String) : AnalysisUiState
}

sealed interface CompareUiState {
  data object Idle : CompareUiState

  data class Loading(val message: String) : CompareUiState

  data class Success(
    val beforeBitmap: Bitmap,
    val afterBitmap: Bitmap,
    val result: BeforeAfterComparisonResult,
  ) : CompareUiState

  data class Error(val message: String) : CompareUiState
}

data class TimelinePoint(
  val stepIndex: Int,
  val label: String,
  val floodPct: Float,
  val edgePct: Float,
  val deltaFromPreviousPct: Float,
)

sealed interface TimelineUiState {
  data object Idle : TimelineUiState

  data object Loading : TimelineUiState

  data class Success(val points: List<TimelinePoint>) : TimelineUiState

  data class Error(val message: String) : TimelineUiState
}

data class MapFilterState(
  val showIncidents: Boolean = true,
  val showZones: Boolean = true,
  val showFacilities: Boolean = true,
  val showRoads: Boolean = true,
  val selectedMarkerTitle: String? = null,
  val selectedMarkerBadge: String? = null,
  val selectedMarkerDetails: String? = null,
  val selectedMarkerCoords: String? = null,
)

data class DashboardMetrics(
  val totalIncidents: Int = 0,
  val criticalCount: Int = 0,
  val highCount: Int = 0,
  val totalPeopleDetected: Int = 0,
  val totalVehiclesDetected: Int = 0,
  val totalBuildingsDetected: Int = 0,
  val blockedRoadsCount: Int = 0,
  val averageRiskScore: Int = 0,
  val topSeverity: SeverityLevel = SeverityLevel.LOW,
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
  private val appContext = application.applicationContext
  private val repository = IncidentRepository(ResQDatabase.getInstance(appContext).incidentDao())
  private val visionEngine: VisionDetectorEngine = MlKitVisionDetectorEngine()
  private val aiService: DisasterAiService = LocalFallbackDisasterAiService()
  private val orchestrator = AgentOrchestrator(visionEngine, aiService)

  val aiModeNotice: String = aiService.modeNotice

  private val _includeDemoData = MutableStateFlow(true)
  val includeDemoData: StateFlow<Boolean> = _includeDemoData.asStateFlow()

  val allIncidents: StateFlow<List<IncidentAssessment>> =
    repository.allIncidents
      .combine(_includeDemoData) { list, showDemo ->
        if (showDemo) list else list.filter { !it.isDemoData }
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val dashboardMetrics: StateFlow<DashboardMetrics> =
    allIncidents
      .combine(_includeDemoData) { list, showDemo ->
        val blockedFromIncidents = list.flatMap { it.potentiallyBlockedRoutes }.distinct().size
        val demoRoadExtras = if (showDemo) DemoScenarioProvider.demoBlockedCorridors.size else 0
        val totalPeople = list.sumOf { inc -> inc.detections.count { it.category.name == "PERSON" } }
        val totalVehicles = list.sumOf { inc -> inc.detections.count { it.category.name == "VEHICLE" } }
        val totalBuildings = list.sumOf { inc -> inc.detections.count { it.category.name == "BUILDING" } }
        val avgRisk = if (list.isEmpty()) 0 else list.map { it.riskScore }.average().toInt()
        val topSev = list.maxByOrNull { it.severity.rank }?.severity ?: SeverityLevel.LOW
        DashboardMetrics(
          totalIncidents = list.size,
          criticalCount = list.count { it.severity == SeverityLevel.CRITICAL },
          highCount = list.count { it.severity == SeverityLevel.HIGH },
          totalPeopleDetected = totalPeople,
          totalVehiclesDetected = totalVehicles,
          totalBuildingsDetected = totalBuildings,
          blockedRoadsCount = maxOf(blockedFromIncidents, demoRoadExtras),
          averageRiskScore = avgRisk,
          topSeverity = topSev,
        )
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardMetrics())

  private val _analysisState = MutableStateFlow<AnalysisUiState>(AnalysisUiState.Idle)
  val analysisState: StateFlow<AnalysisUiState> = _analysisState.asStateFlow()

  private val _compareState = MutableStateFlow<CompareUiState>(CompareUiState.Idle)
  val compareState: StateFlow<CompareUiState> = _compareState.asStateFlow()

  private val _mapFilterState = MutableStateFlow(MapFilterState())
  val mapFilterState: StateFlow<MapFilterState> = _mapFilterState.asStateFlow()

  private val _selectedVideoFrameIdx = MutableStateFlow(0)
  val selectedVideoFrameIdx: StateFlow<Int> = _selectedVideoFrameIdx.asStateFlow()

  private val _timelineState = MutableStateFlow<TimelineUiState>(TimelineUiState.Idle)
  val timelineState: StateFlow<TimelineUiState> = _timelineState.asStateFlow()

  init {
    viewModelScope.launch {
      repository.seedDemoDataIfEmpty()
    }
  }

  fun toggleDemoData(enabled: Boolean) {
    _includeDemoData.value = enabled
  }

  fun restoreDemoScenarios() {
    viewModelScope.launch {
      repository.restoreDemoIncidents()
      _includeDemoData.value = true
    }
  }

  fun selectVideoFrame(index: Int) {
    _selectedVideoFrameIdx.value = index
  }

  fun analyzeUploadedMedia(
    uri: Uri,
    expectVideo: Boolean,
    zoneNameInput: String,
    attachManualCoords: Boolean,
    manualLatInput: String,
    manualLonInput: String,
  ) {
    viewModelScope.launch {
      _analysisState.value = AnalysisUiState.Loading("Validating file signature & size limits...")
      _selectedVideoFrameIdx.value = 0

      try {
        val cleanZone =
          MediaSecurityValidator.sanitizeTextInput(zoneNameInput, 80)
            .ifBlank { "Uploaded Incident Sector" }

        var manualGeo: GeoPoint? = null
        if (attachManualCoords) {
          when (val coordRes = MediaSecurityValidator.validateCoordinates(manualLatInput, manualLonInput)) {
            is ValidationResult.Invalid -> {
              _analysisState.value = AnalysisUiState.Error(coordRes.reason)
              return@launch
            }
            is ValidationResult.Valid -> {
              manualGeo =
                GeoPoint(
                  latitude = coordRes.value.first,
                  longitude = coordRes.value.second,
                  source = CoordinateSource.OPERATOR_VERIFIED,
                  note = "Entered by operator after media upload",
                )
            }
          }
        }

        val validation =
          withContext(Dispatchers.IO) {
            MediaSecurityValidator.validateMediaUri(
              appContext.contentResolver,
              uri,
              expectVideo = expectVideo,
            )
          }

        val mediaMeta =
          when (validation) {
            is ValidationResult.Invalid -> {
              _analysisState.value = AnalysisUiState.Error(validation.reason)
              return@launch
            }
            is ValidationResult.Valid -> validation.value
          }

        if (!mediaMeta.isVideo) {
          _analysisState.value = AnalysisUiState.Loading("Decoding image & inspecting EXIF GPS metadata...")
          val decoded =
            withContext(Dispatchers.IO) {
              val bmp = MediaExtractorHelper.decodeSafeBitmap(appContext.contentResolver, uri)
              val (exifGeo, exifTime) =
                MediaExtractorHelper.extractExifLocationAndTime(appContext.contentResolver, uri)
              Triple(bmp, exifGeo, exifTime)
            }

          val bitmap = decoded.first
          if (bitmap == null) {
            _analysisState.value = AnalysisUiState.Error("Unable to decode image bitmap safely.")
            return@launch
          }

          val finalGeo = decoded.second ?: manualGeo
          val pipeline =
            withContext(Dispatchers.Default) {
              orchestrator.runPipelineOnImage(
                bitmap = bitmap,
                zoneName = cleanZone,
                geoPoint = finalGeo,
                onProgress = { msg -> _analysisState.value = AnalysisUiState.Loading(msg) },
              )
            }

          val nowMs = System.currentTimeMillis()
          val iso = decoded.third ?: formatIsoUtc(nowMs)
          val assessment =
            buildAssessmentFromPipeline(
              title = mediaMeta.displayName,
              kind = MediaKind.IMAGE,
              timestampIso = iso,
              createdAtMs = nowMs,
              isDemo = false,
              zoneName = cleanZone,
              pipeline = pipeline,
              frameCount = 1,
            )
          repository.saveIncident(assessment)
          _analysisState.value =
            AnalysisUiState.Success(
              assessment = assessment,
              previewBitmap = bitmap,
              videoFrames = emptyList(),
              pipelineResult = pipeline,
            )
        } else {
          _analysisState.value = AnalysisUiState.Loading("Extracting video keyframes safely...")
          val frames =
            withContext(Dispatchers.IO) {
              MediaExtractorHelper.extractVideoKeyframes(appContext, uri)
            }
          if (frames.isEmpty()) {
            _analysisState.value =
              AnalysisUiState.Error("Could not extract decodable frames from the selected video.")
            return@launch
          }

          val (pipeline, frameResults) =
            withContext(Dispatchers.Default) {
              orchestrator.runPipelineOnVideoFrames(
                frames = frames,
                zoneName = cleanZone,
                geoPoint = manualGeo,
                onProgress = { msg -> _analysisState.value = AnalysisUiState.Loading(msg) },
              )
            }

          val nowMs = System.currentTimeMillis()
          val assessment =
            buildAssessmentFromPipeline(
              title = mediaMeta.displayName,
              kind = MediaKind.VIDEO,
              timestampIso = formatIsoUtc(nowMs),
              createdAtMs = nowMs,
              isDemo = false,
              zoneName = cleanZone,
              pipeline = pipeline,
              frameCount = frameResults.size,
            )
          repository.saveIncident(assessment)
          _analysisState.value =
            AnalysisUiState.Success(
              assessment = assessment,
              previewBitmap = frameResults.first().previewBitmap ?: frames.first().second,
              videoFrames = frameResults,
              pipelineResult = pipeline,
            )
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _analysisState.value =
          AnalysisUiState.Error(e.localizedMessage ?: "Analysis failed unexpectedly.")
      }
    }
  }

  fun analyzeBundledSampleImage() {
    viewModelScope.launch {
      _analysisState.value = AnalysisUiState.Loading("Running real CV & 6-Agent pipeline on demo flood sample...")
      _selectedVideoFrameIdx.value = 0
      try {
        val bitmap =
          withContext(Dispatchers.IO) {
            val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
            BitmapFactory.decodeResource(
              appContext.resources,
              R.drawable.img_sample_after_1796100111346,
              opts,
            )
          }
        if (bitmap == null) {
          _analysisState.value = AnalysisUiState.Error("Sample disaster image resource unavailable.")
          return@launch
        }

        val demoGeo =
          GeoPoint(
            latitude = 32.7768,
            longitude = -79.9278,
            source = CoordinateSource.DEMO_SCENARIO,
            note = "Demo flood exercise sector (not extracted from EXIF)",
          )
        val pipeline =
          withContext(Dispatchers.Default) {
            orchestrator.runPipelineOnImage(
              bitmap = bitmap,
              zoneName = "[DEMO] Harbor Bridge Flood Sample",
              geoPoint = demoGeo,
              onProgress = { msg -> _analysisState.value = AnalysisUiState.Loading(msg) },
            )
          }

        val nowMs = System.currentTimeMillis()
        val assessment =
          buildAssessmentFromPipeline(
            title = "[DEMO SAMPLE] Coastal Bridge Inundation",
            kind = MediaKind.IMAGE,
            timestampIso = formatIsoUtc(nowMs),
            createdAtMs = nowMs,
            isDemo = true,
            zoneName = "[DEMO] Harbor Bridge Flood Sample",
            pipeline = pipeline,
            frameCount = 1,
          )
        repository.saveIncident(assessment)
        _analysisState.value =
          AnalysisUiState.Success(
            assessment = assessment,
            previewBitmap = bitmap,
            videoFrames = emptyList(),
            pipelineResult = pipeline,
          )
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _analysisState.value =
          AnalysisUiState.Error(e.localizedMessage ?: "Sample analysis failed.")
      }
    }
  }

  fun compareUploadedImages(beforeUri: Uri, afterUri: Uri) {
    viewModelScope.launch {
      _compareState.value = CompareUiState.Loading("Validating & comparing Before/After imagery...")
      try {
        val v1 =
          withContext(Dispatchers.IO) {
            MediaSecurityValidator.validateMediaUri(appContext.contentResolver, beforeUri, expectVideo = false)
          }
        val v2 =
          withContext(Dispatchers.IO) {
            MediaSecurityValidator.validateMediaUri(appContext.contentResolver, afterUri, expectVideo = false)
          }
        if (v1 is ValidationResult.Invalid) {
          _compareState.value = CompareUiState.Error("Before image invalid: ${v1.reason}")
          return@launch
        }
        if (v2 is ValidationResult.Invalid) {
          _compareState.value = CompareUiState.Error("After image invalid: ${v2.reason}")
          return@launch
        }

        val beforeBmp =
          withContext(Dispatchers.IO) {
            MediaExtractorHelper.decodeSafeBitmap(appContext.contentResolver, beforeUri)
          }
        val afterBmp =
          withContext(Dispatchers.IO) {
            MediaExtractorHelper.decodeSafeBitmap(appContext.contentResolver, afterUri)
          }
        if (beforeBmp == null || afterBmp == null) {
          _compareState.value = CompareUiState.Error("Failed to decode one or both selected images.")
          return@launch
        }

        runComparison(
          beforeBmp = beforeBmp,
          afterBmp = afterBmp,
          beforeLabel = (v1 as ValidationResult.Valid).value.displayName,
          afterLabel = (v2 as ValidationResult.Valid).value.displayName,
          isDemo = false,
        )
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _compareState.value = CompareUiState.Error(e.localizedMessage ?: "Comparison failed.")
      }
    }
  }

  fun compareDemoPair() {
    viewModelScope.launch {
      _compareState.value = CompareUiState.Loading("Running pixel diff & CV detection on Demo Before/After pair...")
      try {
        val (beforeBmp, afterBmp) =
          withContext(Dispatchers.IO) {
            val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
            val b = BitmapFactory.decodeResource(appContext.resources, R.drawable.img_sample_before_1796100111059, opts)
            val a = BitmapFactory.decodeResource(appContext.resources, R.drawable.img_sample_after_1796100111346, opts)
            b to a
          }
        if (beforeBmp == null || afterBmp == null) {
          _compareState.value = CompareUiState.Error("Demo comparison images unavailable.")
          return@launch
        }
        runComparison(
          beforeBmp = beforeBmp,
          afterBmp = afterBmp,
          beforeLabel = "[DEMO] Pre-Storm Baseline",
          afterLabel = "[DEMO] Post-Surge Inundation",
          isDemo = true,
        )
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _compareState.value = CompareUiState.Error(e.localizedMessage ?: "Demo comparison failed.")
      }
    }
  }

  private suspend fun runComparison(
    beforeBmp: Bitmap,
    afterBmp: Bitmap,
    beforeLabel: String,
    afterLabel: String,
    isDemo: Boolean,
  ) {
    val result =
      withContext(Dispatchers.Default) {
        val pixelDiff = PixelDisasterAnalyzer.compareBeforeAfter(beforeBmp, afterBmp)
        val beforeVision = visionEngine.detect(beforeBmp)
        val afterVision = visionEngine.detect(afterBmp)

        val steps =
          listOf(
            "Baseline ($beforeLabel): ${String.format(Locale.US, "%.1f", pixelDiff.beforeMetrics.floodWaterRatio * 100)}% water-like pixels, ${beforeVision.detections.size} detected region(s).",
            "Follow-up ($afterLabel): ${String.format(Locale.US, "%.1f", pixelDiff.afterMetrics.floodWaterRatio * 100)}% water-like pixels, ${afterVision.detections.size} detected region(s).",
            "Change Magnitude: ${String.format(Locale.US, "%.1f", pixelDiff.changedPixelPercent)}% of normalized grid pixels shifted significantly.",
            if (pixelDiff.floodExpansionDeltaPercent >= 0f) {
              "Floodwater surface shift: +${String.format(Locale.US, "%.1f", pixelDiff.floodExpansionDeltaPercent)}% expansion detected."
            } else {
              "Floodwater surface shift: ${String.format(Locale.US, "%.1f", pixelDiff.floodExpansionDeltaPercent)}% recession detected."
            },
          )

        val uncertainty =
          "Pixel-diff comparison assumes similar camera framing/angle. Perspective shifts, cloud shadows, or seasonal lighting differences also contribute to changed-pixel %. Verify alignment visually."

        BeforeAfterComparisonResult(
          beforeLabel = beforeLabel,
          afterLabel = afterLabel,
          isDemoPair = isDemo,
          changedPixelPercent = pixelDiff.changedPixelPercent,
          floodExpansionDeltaPercent = pixelDiff.floodExpansionDeltaPercent,
          structuralEdgeDeltaPercent = pixelDiff.structuralEdgeDeltaPercent,
          beforeMetrics = pixelDiff.beforeMetrics,
          afterMetrics = pixelDiff.afterMetrics,
          beforeDetections = beforeVision.detections,
          afterDetections = afterVision.detections,
          progressionSteps = steps,
          uncertaintyNote = uncertainty,
          diffHeatmapBitmap = pixelDiff.heatmapBitmap,
        )
      }

    _compareState.value = CompareUiState.Success(beforeBmp, afterBmp, result)
  }

  fun analyzeTimelineSequence(uris: List<Uri>) {
    if (uris.size < 2) {
      _timelineState.value = TimelineUiState.Error("Select at least 2 images to track progression.")
      return
    }
    viewModelScope.launch {
      _timelineState.value = TimelineUiState.Loading
      try {
        val points = mutableListOf<TimelinePoint>()
        var prevFlood: Float? = null
        uris.take(5).forEachIndexed { idx, uri ->
          val validation =
            withContext(Dispatchers.IO) {
              MediaSecurityValidator.validateMediaUri(
                appContext.contentResolver,
                uri,
                expectVideo = false,
              )
            }
          when (validation) {
            is ValidationResult.Invalid -> {
              _timelineState.value =
                TimelineUiState.Error("Image ${idx + 1} rejected: ${validation.reason}")
              return@launch
            }
            is ValidationResult.Valid -> {
              val bmp =
                withContext(Dispatchers.IO) {
                  MediaExtractorHelper.decodeSafeBitmap(appContext.contentResolver, uri)
                }
                  ?: run {
                    _timelineState.value =
                      TimelineUiState.Error("Failed to decode image ${idx + 1}.")
                    return@launch
                  }
              val metrics =
                withContext(Dispatchers.Default) { PixelDisasterAnalyzer.analyzeMetrics(bmp) }
              val floodPct = metrics.floodWaterRatio * 100f
              val edgePct = metrics.debrisEdgeDensity * 100f
              val delta = prevFlood?.let { floodPct - it } ?: 0f
              prevFlood = floodPct
              points.add(
                TimelinePoint(
                  stepIndex = idx + 1,
                  label = validation.value.displayName,
                  floodPct = floodPct,
                  edgePct = edgePct,
                  deltaFromPreviousPct = delta,
                )
              )
            }
          }
        }
        _timelineState.value = TimelineUiState.Success(points)
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _timelineState.value =
          TimelineUiState.Error(e.localizedMessage ?: "Timeline progression analysis failed.")
      }
    }
  }

  fun updateMapFilter(
    showIncidents: Boolean = _mapFilterState.value.showIncidents,
    showZones: Boolean = _mapFilterState.value.showZones,
    showFacilities: Boolean = _mapFilterState.value.showFacilities,
    showRoads: Boolean = _mapFilterState.value.showRoads,
  ) {
    _mapFilterState.value =
      _mapFilterState.value.copy(
        showIncidents = showIncidents,
        showZones = showZones,
        showFacilities = showFacilities,
        showRoads = showRoads,
      )
  }

  fun onMapMarkerClicked(markerId: String) {
    val inc = allIncidents.value.firstOrNull { it.id == markerId }
    if (inc != null) {
      val coordText =
        inc.coordinates?.let {
          "${String.format(Locale.US, "%.4f", it.latitude)}, ${String.format(Locale.US, "%.4f", it.longitude)} (${it.source.label})"
        } ?: "No GPS metadata"
      _mapFilterState.value =
        _mapFilterState.value.copy(
          selectedMarkerTitle = inc.title,
          selectedMarkerBadge = "${inc.priority} • ${inc.severity.label}",
          selectedMarkerDetails =
            "Risk ${inc.riskScore}/100 • ${inc.detections.size} detections • ${inc.evidenceReasons.firstOrNull() ?: ""}",
          selectedMarkerCoords = coordText,
        )
      return
    }

    val zone = DemoScenarioProvider.demoAffectedZones.firstOrNull { it.id == markerId }
    if (zone != null) {
      _mapFilterState.value =
        _mapFilterState.value.copy(
          selectedMarkerTitle = zone.name,
          selectedMarkerBadge = "${zone.severity.label} AFFECTED ZONE",
          selectedMarkerDetails = zone.summary,
          selectedMarkerCoords = "${zone.centerLat}, ${zone.centerLon} (Demo Scenario)",
        )
      return
    }

    val fac = DemoScenarioProvider.demoFacilities.firstOrNull { it.id == markerId }
    if (fac != null) {
      _mapFilterState.value =
        _mapFilterState.value.copy(
          selectedMarkerTitle = fac.name,
          selectedMarkerBadge = fac.type.label,
          selectedMarkerDetails = fac.capacityNote,
          selectedMarkerCoords = "${fac.latitude}, ${fac.longitude} (Demo Scenario)",
        )
      return
    }

    val road = DemoScenarioProvider.demoBlockedCorridors.firstOrNull { it.id == markerId }
    if (road != null) {
      _mapFilterState.value =
        _mapFilterState.value.copy(
          selectedMarkerTitle = road.roadName,
          selectedMarkerBadge = "POTENTIALLY BLOCKED CORRIDOR",
          selectedMarkerDetails = road.reason,
          selectedMarkerCoords = "Corridor overlay (Demo Scenario)",
        )
    }
  }

  fun clearSelectedMarker() {
    _mapFilterState.value =
      _mapFilterState.value.copy(
        selectedMarkerTitle = null,
        selectedMarkerBadge = null,
        selectedMarkerDetails = null,
        selectedMarkerCoords = null,
      )
  }

  fun buildMapPayloadJson(
    incidents: List<IncidentAssessment>,
    filters: MapFilterState,
    showDemo: Boolean,
    recenter: Boolean = true,
  ): String {
    val root = JSONObject()
    root.put("showIncidents", filters.showIncidents)
    root.put("showZones", filters.showZones)
    root.put("showFacilities", filters.showFacilities)
    root.put("showRoads", filters.showRoads)
    root.put("recenter", recenter)

    val incArr = JSONArray()
    incidents
      .filter { it.coordinates != null }
      .forEach { inc ->
        val c = inc.coordinates!!
        incArr.put(
          JSONObject().apply {
            put("id", inc.id)
            put("title", inc.title)
            put("lat", c.latitude)
            put("lon", c.longitude)
            put("severity", inc.severity.name)
            put("priority", inc.priority)
            put("summary", "Risk ${inc.riskScore}/100 • ${inc.detections.size} detections")
          }
        )
      }
    root.put("incidents", incArr)

    val zonesArr = JSONArray()
    if (showDemo) {
      DemoScenarioProvider.demoAffectedZones.forEach { z ->
        zonesArr.put(
          JSONObject().apply {
            put("id", z.id)
            put("name", z.name)
            put("lat", z.centerLat)
            put("lon", z.centerLon)
            put("radiusMeters", z.radiusMeters)
            put("severity", z.severity.name)
            put("summary", z.summary)
          }
        )
      }
    }
    root.put("zones", zonesArr)

    val facArr = JSONArray()
    if (showDemo) {
      DemoScenarioProvider.demoFacilities.forEach { f ->
        facArr.put(
          JSONObject().apply {
            put("id", f.id)
            put("title", f.name)
            put("facilityType", f.type.label)
            put("lat", f.latitude)
            put("lon", f.longitude)
            put("capacityNote", f.capacityNote)
          }
        )
      }
    }
    root.put("facilities", facArr)

    val roadArr = JSONArray()
    if (showDemo) {
      DemoScenarioProvider.demoBlockedCorridors.forEach { r ->
        val pts = JSONArray()
        r.points.forEach { (lat, lon) -> pts.put(JSONArray().apply { put(lat); put(lon) }) }
        roadArr.put(
          JSONObject().apply {
            put("id", r.id)
            put("roadName", r.roadName)
            put("reason", r.reason)
            put("points", pts)
          }
        )
      }
    }
    root.put("roads", roadArr)

    return root.toString()
  }

  fun deleteIncident(id: String) {
    viewModelScope.launch { repository.deleteIncident(id) }
  }

  fun generateCsvExport(): String = DataExporter.exportToCsv(allIncidents.value)

  fun generateGeoJsonExport(): String = DataExporter.exportToGeoJson(allIncidents.value)

  fun createExportTempFile(fileName: String, content: String): File {
    val dir = File(appContext.cacheDir, "exports").apply { mkdirs() }
    val safeName = MediaSecurityValidator.sanitizeTextInput(fileName, 64).replace(Regex("[^a-zA-Z0-9._-]"), "_")
    val outFile = File(dir, safeName)
    outFile.writeText(content)
    return outFile
  }

  private fun buildAssessmentFromPipeline(
    title: String,
    kind: MediaKind,
    timestampIso: String,
    createdAtMs: Long,
    isDemo: Boolean,
    zoneName: String,
    pipeline: AgentPipelineResult,
    frameCount: Int,
  ): IncidentAssessment =
    IncidentAssessment(
      id = "inc_${UUID.randomUUID().toString().take(8)}",
      title = title,
      mediaKind = kind,
      timestampIso = timestampIso,
      createdAtEpochMs = createdAtMs,
      isDemoData = isDemo,
      zoneName = zoneName,
      coordinates = pipeline.geospatialOutput.coordinates,
      severity = pipeline.riskOutput.severity,
      priority = pipeline.riskOutput.priorityRank,
      riskScore = pipeline.riskOutput.totalRiskScore,
      detections = pipeline.visionOutput.detections,
      sceneLabels = pipeline.visionOutput.sceneLabels,
      pixelMetrics = pipeline.visionOutput.pixelMetrics,
      evidenceReasons = pipeline.disasterOutput.evidenceReasons,
      uncertaintyMessage = pipeline.disasterOutput.uncertaintyMessage,
      potentiallyBlockedRoutes = pipeline.geospatialOutput.potentiallyBlockedRoutes,
      rescueRecommendations = pipeline.rescueRecommendations,
      resourceAllocations = pipeline.resourceAllocations,
      agentTraces = pipeline.agentTraces,
      videoFrameCount = frameCount,
    )

  private fun formatIsoUtc(epochMs: Long): String {
    val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
    sdf.timeZone = TimeZone.getTimeZone("UTC")
    return sdf.format(Date(epochMs))
  }
}
