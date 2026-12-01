package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.DemoScenarioProvider
import com.example.data.local.IncidentEntity
import com.example.data.local.IncidentRepository
import com.example.data.local.ResQDatabase
import com.example.data.vision.PixelDisasterAnalyzer
import com.example.security.MediaSecurityValidator
import com.example.security.ValidationResult
import com.example.ui.ResQApp
import com.example.ui.theme.ResQTheme
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ResQRobolectricTests {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun `pixel analyzer detects floodwater surge and before-after heatmap delta on real bitmaps`() {
    val w = 160
    val h = 90
    val before = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val beforePixels = IntArray(w * h) { Color.rgb(210, 215, 220) }
    before.setPixels(beforePixels, 0, w, 0, 0, w, h)

    val after = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val afterPixels =
      IntArray(w * h) { idx ->
        val x = idx % w
        val y = idx / w
        if (x in 20..60 && y in 20..50) Color.rgb(35, 35, 35) else Color.rgb(138, 102, 58)
      }
    after.setPixels(afterPixels, 0, w, 0, 0, w, h)

    val diff = PixelDisasterAnalyzer.compareBeforeAfter(before, after)
    assertTrue("Expected high changed pixel %, got ${diff.changedPixelPercent}", diff.changedPixelPercent > 50f)
    assertTrue("Expected positive flood expansion delta, got ${diff.floodExpansionDeltaPercent}", diff.floodExpansionDeltaPercent > 20f)

    val clusters = PixelDisasterAnalyzer.extractFloodwaterZones(after)
    assertTrue("Expected floodwater cluster bounding boxes", clusters.isNotEmpty())
  }

  @Test
  fun `room sqlite repository seeds demo data, inserts, queries, and deletes cleanly`() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = Room.inMemoryDatabaseBuilder(context, ResQDatabase::class.java).allowMainThreadQueries().build()
    try {
      val repo = IncidentRepository(db.incidentDao())
      repo.seedDemoDataIfEmpty()
      val seeded = repo.allIncidents.first()
      assertEquals(3, seeded.size)
      assertTrue(seeded.all { it.isDemoData })

      val custom =
        DemoScenarioProvider.buildDemoIncidents().first().copy(
          id = "user_upload_1",
          title = "Real Field Photo",
          isDemoData = false,
          coordinates = null,
        )
      repo.saveIncident(custom)
      val afterInsert = repo.allIncidents.first()
      assertEquals(4, afterInsert.size)
      assertEquals(null, afterInsert.first { it.id == "user_upload_1" }.coordinates)

      repo.deleteIncident("user_upload_1")
      assertEquals(3, repo.allIncidents.first().size)
    } finally {
      db.close()
    }
  }

  @Test
  fun `upload security validator rejects invalid file types on content uri`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val tmpTxt = File(context.cacheDir, "evil.html").apply { writeText("<html>alert(1)</html>") }
    val uri = Uri.fromFile(tmpTxt)
    val result = MediaSecurityValidator.validateMediaUri(context.contentResolver, uri, expectVideo = false)
    assertTrue(result is ValidationResult.Invalid)
    tmpTxt.delete()
  }

  @Test
  @Config(qualifiers = "w412dp-h915dp")
  fun `compact mobile screen displays bottom navigation bar and navigates across all 6 screens`() {
    composeTestRule.setContent {
      ResQTheme {
        ResQApp()
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("bottom_navigation_bar").assertIsDisplayed()
    composeTestRule.onNodeWithTag("dashboard_screen").assertIsDisplayed()
    composeTestRule.onNodeWithTag("toggle_demo_switch").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("toggle_demo_switch").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("nav_analyze").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("analyze_screen").assertIsDisplayed()

    composeTestRule.onNodeWithTag("nav_agents").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("agents_screen").assertIsDisplayed()

    composeTestRule.onNodeWithTag("nav_compare").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("compare_screen").assertIsDisplayed()
    composeTestRule.onNodeWithTag("compare_demo_button").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("nav_export").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("export_screen").assertIsDisplayed()
    composeTestRule.onNodeWithTag("select_geojson_chip").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Save GEOJSON").assertIsDisplayed()
  }

  @Test
  @Config(qualifiers = "w900dp-h700dp")
  fun `expanded tablet desktop screen switches to sidebar navigation rail`() {
    composeTestRule.setContent {
      ResQTheme {
        ResQApp()
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("navigation_rail").assertIsDisplayed()
    composeTestRule.onNodeWithTag("dashboard_screen").assertIsDisplayed()
  }
}
