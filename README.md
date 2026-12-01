# RESQ AI — Agentic Disaster Assessment & Emergency Response System

## 1. Project Overview
**RESQ AI** is an Android-first disaster intelligence command center built with Kotlin and Jetpack Compose. It ingests disaster photos and videos, runs on-device computer vision (ML Kit Object Detection, ML Kit Image Labeling, and pixel-level flood/structural heuristics), executes a 6-agent coordinated assessment workflow, plots verified/demo locations on an interactive Leaflet + OpenStreetMap view, performs pixel-diff Before & After progression comparisons, and exports RFC 4180 CSV and RFC 7946 GeoJSON reports.

## 2. Problem Statement
During floods and severe infrastructure emergencies, first responders receive large volumes of unorganized drone photos, bystander clips, and partial field reports. Rapidly triaging where survivors are stranded, which corridors are impassable, and how to allocate scarce rescue assets requires combining visual detection, geospatial verification, risk explainability, and temporal change tracking—without fabricating coordinates or hiding model uncertainty.

## 3. Solution
RESQ AI provides a unified tactical command center that:
- Validates media uploads strictly (MIME + magic-byte signature + size caps) via Android's zero-permission Photo Picker.
- Runs real on-device object detection (`ML Kit`) + HSV/edge computer vision analysis (`PixelDisasterAnalyzer`) across images and extracted video keyframes (`MediaMetadataRetriever`).
- Coordinates **6 specialized AI/heuristic agents** with structured outputs and transparent uncertainty reporting.
- Visualizes geolocated incidents, affected zones, blocked corridors, and emergency facilities on an interactive **Leaflet + OpenStreetMap** map.
- Persists incident history locally in **SQLite (Room)** and exports sanitized **CSV** and **GeoJSON** payloads.

## 4. Core Features
1. **Disaster Command Dashboard**: Dynamic metrics computed from SQLite (`People Flagged`, `Vehicles`, `Structures`, `Blocked Corridors`, `Risk Index`), Rescue Priority Queue, and an explicit toggle separating `[DEMO]` Coastal Flood Scenario records from real user uploads.
2. **Image & Video Analysis**: Zero-permission Photo Picker for images (JPEG/PNG/WEBP <= 15 MB) and videos (MP4/WEBM/3GP/MOV <= 50 MB), bounding-box overlays with confidence scores, video keyframe scrubber, and bundled flood sample analysis.
3. **Disaster Damage Assessment & Uncertainty**: Severity classification (`Low`, `Moderate`, `High`, `Critical`), pixel-coverage and edge-disruption evidence, explicit capability limitations, and elevated uncertainty warnings for dark/low-res/ambiguous frames.
4. **Interactive Geographic Map**: Hardened WebView hosting Leaflet + OpenStreetMap with layer filters (`Incidents`, `Zones`, `Facilities`, `Blocked Roads`), legend, zoom/recenter controls, clickable marker details, and an offline tactical grid fallback.
5. **6-Agent Coordinated Workflow**:
   - `1. Vision Agent`: Object detection, scene labeling, and floodwater pixel clustering.
   - `2. Disaster Assessment Agent`: Damage severity, evidence rationale, and uncertainty scoring.
   - `3. Geospatial Agent`: EXIF GPS extraction (`ExifInterface`) — **never fabricates GPS** — facility proximity, and blocked route flagging.
   - `4. Risk Assessment Agent`: Multi-factor weighted risk score (`0–100`) and priority rank (`P1–P4`).
   - `5. Rescue Planning Agent`: Explainable decision-support rescue actions and inaccessible route cautions.
   - `6. Resource Planning Agent`: Unit deployment recommendations across swift-water boats, SAR squads, medical units, and drones.
6. **Before & After Comparison**: Side-by-side layout, interactive pixel-diff heatmap overlay slider, quantitative changed-pixel % and floodwater expansion delta, and progression timeline.
7. **Data Export**: Live preview, Android SAF download, and `FileProvider` share for **CSV** (with formula-injection neutralization) and **GeoJSON** (`geometry: null` when GPS is absent).
8. **Responsive UI**: Dark tactical command theme (`Space Grotesk`, `Inter`, `JetBrains Mono`) adapting between a **Bottom NavigationBar** on phones (`< 600dp`) and a **Sidebar NavigationRail** on tablets/desktops (`>= 600dp`).

## 5. Architecture
```text
UI Layer (Jetpack Compose + Material 3 Adaptive Shell)
  ├── DashboardScreen / AnalyzeMediaScreen / MapScreen / AgentsScreen / CompareScreen / ExportScreen
  └── MainViewModel (StateFlow + Coroutines)
        ├── Security Layer: MediaSecurityValidator (MIME, magic bytes, size caps, CSV/input sanitization)
        ├── Vision & Media Layer: MlKitVisionDetectorEngine + PixelDisasterAnalyzer + MediaExtractorHelper
        ├── Agentic Workflow: AgentOrchestrator -> 6 Specialized Agents -> DisasterAiService
        ├── Persistence Layer: Room SQLite (ResQDatabase, IncidentDao, IncidentRepository)
        └── Export Layer: DataExporter (RFC 4180 CSV & RFC 7946 GeoJSON)
```

## 6. Technology Stack
- **Language & UI**: Kotlin, Jetpack Compose, Material Design 3, WindowSizeClass adaptive layouts
- **Computer Vision**: Google ML Kit (`object-detection`, `image-labeling`) + custom `PixelDisasterAnalyzer` + `MediaMetadataRetriever`
- **Geospatial & Mapping**: `Leaflet 1.9.4` + `OpenStreetMap` via hardened `WebViewAssetLoader` + `androidx.exifinterface`
- **Database**: SQLite via Android Jetpack Room + KSP
- **Testing**: JUnit 4, Kotlinx Coroutines Test, Robolectric 4.16.1, Compose UI Test

## 7. Installation Instructions
1. Clone or download this repository and open it in **Android Studio** (or **VS Code** with Android/Gradle extensions).
2. Ensure **JDK 17+** and the **Android SDK (API 36)** are installed (`ANDROID_SDK_ROOT` set).
3. **Do not create a `local.properties` file** if using a containerized build; Gradle reads `ANDROID_SDK_ROOT` automatically.
4. *(Optional AI Upgrade)*: Currently `DisasterAiService` runs `LocalFallbackDisasterAiService` (deterministic on-device synthesis & clearly labeled sample decision support) because Firebase AI Logic was not enabled. To connect live Gemini reasoning, provision Firebase AI Logic in AI Studio and swap `DisasterAiService` without changing any UI/Agent code.

## 8. Run Instructions
- **Build Debug APK**:
  ```bash
  gradle :app:assembleDebug
  ```
- **Install on Emulator/Device**:
  ```bash
  gradle :app:installDebug
  ```

## 9. Internal Component / API Reference
Because this is a self-contained Android application (no external Python backend required), core pipelines are exposed via Kotlin interfaces:
- `MediaSecurityValidator.validateMediaUri(contentResolver, uri, expectVideo)`: Validates MIME, magic header bytes, and size limits (`15 MB` image / `50 MB` video).
- `AgentOrchestrator.runPipelineOnImage(bitmap, zoneName, geoPoint)` & `runPipelineOnVideoFrames(...)`: Executes all 6 agents and returns `AgentPipelineResult`.
- `PixelDisasterAnalyzer.compareBeforeAfter(beforeBitmap, afterBitmap)`: Returns `PixelComparisonResult` with changed pixel %, flood delta %, and diff heatmap `Bitmap`.
- `DataExporter.exportToCsv(incidents)` & `exportToGeoJson(incidents)`: Generates RFC 4180 CSV and RFC 7946 GeoJSON outputs.

## 10. Testing Instructions
Run the full unit, security, CV, SQLite, and Compose UI Robolectric test suite on the JVM (no emulator required):
```bash
gradle :app:testDebugUnitTest
```

## 11. Security Protections Implemented
- **File Upload Validation**: Allowlisted MIME types + 12-byte magic-header verification (`JPEG`, `PNG`, `WEBP`, `MP4/MOV`, `WEBM`) + byte-size caps.
- **No Broad Storage Permissions**: Uses zero-permission Android Photo Picker (`PickVisualMedia`) and Storage Access Framework (`CreateDocument`).
- **CSV Formula Injection Protection**: Prefixes leading `=`, `+`, `-`, `@`, `\t`, `\r` characters before quoting.
- **Hardened WebView**: `allowFileAccess = false`, `mixedContentMode = MIXED_CONTENT_NEVER_ALLOW`, `WebViewAssetLoader` origin isolation, and XSS-safe DOM `textContent` rendering inside Leaflet popups.
- **Zero Hardcoded Secrets**: No API keys or credentials in source code.

## 12. Limitations
- **AI Synthesis Mode**: With Firebase AI Logic declined, `RescuePlanningAgent` and `ResourcePlanningAgent` use on-device CV/risk rules and clearly labeled sample decision-support templates (`LocalFallbackDisasterAiService`) rather than live cloud Gemini LLM calls.
- **RGB Vision Boundaries**: On-device ML Kit base object detection + HSV flood heuristics cannot detect sub-surface structural fractures, interior occupancy, or chemical hazards.
- **Before/After Alignment**: Pixel-diff comparison assumes comparable framing between Before and After images; camera angle shifts increase changed-pixel percentages.
- **OpenStreetMap Tiles**: Live street map tiles require internet connectivity; offline mode falls back to the built-in interactive coordinate grid.

## 13. Future Improvements
- Connect `DisasterAiService` to **Firebase AI Logic (`Firebase.ai` Gemini 3.8 Flash)** for multimodal semantic damage reasoning.
- Add homography/feature-point image registration before computing Before/After pixel diffs.
- Add custom TFLite/YOLO disaster-trained weights (`.tflite`) for specialized collapsed-structure and submerged-vehicle classes.
