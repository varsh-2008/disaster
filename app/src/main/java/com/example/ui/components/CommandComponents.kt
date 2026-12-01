package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.DetectedObject
import com.example.domain.model.DetectionCategory
import com.example.domain.model.SeverityLevel
import com.example.ui.theme.AlertAmber
import com.example.ui.theme.AlertAmberDim
import com.example.ui.theme.CommandBorder
import com.example.ui.theme.CommandSurface
import com.example.ui.theme.CommandSurfaceHigh
import com.example.ui.theme.CriticalRed
import com.example.ui.theme.CriticalRedDim
import com.example.ui.theme.CyanBeacon
import com.example.ui.theme.CyanDim
import com.example.ui.theme.SafeEmerald
import com.example.ui.theme.SafeEmeraldDim
import com.example.ui.theme.TacticalBlue
import com.example.ui.theme.TacticalBlueDim
import kotlin.math.roundToInt

@Composable
fun CommandPanel(
  modifier: Modifier = Modifier,
  highlighted: Boolean = false,
  content: @Composable ColumnScope.() -> Unit,
) {
  Card(
    modifier = modifier.fillMaxWidth(),
    colors =
      CardDefaults.cardColors(
        containerColor = if (highlighted) CommandSurfaceHigh else CommandSurface
      ),
    border = BorderStroke(1.dp, if (highlighted) CyanBeacon.copy(alpha = 0.45f) else CommandBorder),
    shape = MaterialTheme.shapes.medium,
  ) {
    Column(modifier = Modifier.padding(16.dp), content = content)
  }
}

@Composable
fun SeverityBadge(severity: SeverityLevel, modifier: Modifier = Modifier) {
  val (bg, fg) =
    when (severity) {
      SeverityLevel.CRITICAL -> CriticalRedDim to CriticalRed
      SeverityLevel.HIGH -> AlertAmberDim to AlertAmber
      SeverityLevel.MODERATE -> TacticalBlueDim to TacticalBlue
      SeverityLevel.LOW -> SafeEmeraldDim to SafeEmerald
    }
  Surface(
    modifier = modifier,
    color = bg,
    shape = RoundedCornerShape(6.dp),
    border = BorderStroke(1.dp, fg.copy(alpha = 0.6f)),
  ) {
    Text(
      text = "${severity.priorityCode} • ${severity.label.uppercase()}",
      color = fg,
      style = MaterialTheme.typography.labelMedium,
      fontWeight = FontWeight.Bold,
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
    )
  }
}

@Composable
fun DataOriginBadge(isDemoData: Boolean, modifier: Modifier = Modifier) {
  val bg = if (isDemoData) AlertAmberDim else CyanDim
  val fg = if (isDemoData) AlertAmber else CyanBeacon
  val text =
    if (isDemoData) stringResource(R.string.demo_data_badge)
    else stringResource(R.string.live_analysis_badge)
  Surface(
    modifier = modifier,
    color = bg,
    shape = RoundedCornerShape(6.dp),
    border = BorderStroke(1.dp, fg.copy(alpha = 0.5f)),
  ) {
    Text(
      text = text,
      color = fg,
      style = MaterialTheme.typography.labelSmall,
      fontWeight = FontWeight.Bold,
      modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
    )
  }
}

@Composable
fun DecisionSupportBanner(modifier: Modifier = Modifier) {
  Surface(
    modifier = modifier.fillMaxWidth(),
    color = AlertAmberDim.copy(alpha = 0.7f),
    shape = MaterialTheme.shapes.small,
    border = BorderStroke(1.dp, AlertAmber.copy(alpha = 0.55f)),
  ) {
    Row(
      modifier = Modifier.padding(12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Icon(
        imageVector = Icons.Filled.Warning,
        contentDescription = "Decision support disclaimer",
        tint = AlertAmber,
        modifier = Modifier.size(20.dp),
      )
      Text(
        text = stringResource(R.string.ai_decision_support_notice),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurface,
      )
    }
  }
}

@Composable
fun FirebaseFallbackBanner(notice: String, modifier: Modifier = Modifier) {
  Surface(
    modifier = modifier.fillMaxWidth(),
    color = TacticalBlueDim.copy(alpha = 0.65f),
    shape = MaterialTheme.shapes.small,
    border = BorderStroke(1.dp, TacticalBlue.copy(alpha = 0.5f)),
  ) {
    Row(
      modifier = Modifier.padding(12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Icon(
        imageVector = Icons.Filled.Info,
        contentDescription = "AI mode notice",
        tint = CyanBeacon,
        modifier = Modifier.size(20.dp),
      )
      Text(
        text = notice,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
fun DetectionOverlayPreview(
  bitmap: Bitmap,
  detections: List<DetectedObject>,
  modifier: Modifier = Modifier,
) {
  val imageBitmap = remember(bitmap) { bitmap.asImageBitmap() }
  val ratio =
    remember(bitmap) {
      if (bitmap.height > 0) bitmap.width.toFloat() / bitmap.height.toFloat() else 16f / 9f
    }.coerceIn(0.6f, 2.4f)

  BoxWithConstraints(
    modifier =
      modifier
        .fillMaxWidth()
        .aspectRatio(ratio)
        .clip(MaterialTheme.shapes.medium)
        .background(Color.Black)
  ) {
    Image(
      bitmap = imageBitmap,
      contentDescription = "Analyzed disaster image preview",
      contentScale = ContentScale.FillBounds,
      modifier = Modifier.fillMaxSize(),
    )

    Canvas(modifier = Modifier.fillMaxSize()) {
      detections.forEach { det ->
        val boxColor = categoryColor(det.category)
        val x = det.boundingBox.left * size.width
        val y = det.boundingBox.top * size.height
        val w = (det.boundingBox.right - det.boundingBox.left) * size.width
        val h = (det.boundingBox.bottom - det.boundingBox.top) * size.height
        drawRect(
          color = boxColor.copy(alpha = 0.14f),
          topLeft = Offset(x, y),
          size = Size(w, h),
        )
        drawRect(
          color = boxColor,
          topLeft = Offset(x, y),
          size = Size(w, h),
          style = Stroke(width = 3.dp.toPx()),
        )
      }
    }

    val density = LocalDensity.current
    val maxW = constraints.maxWidth.toFloat()
    val maxH = constraints.maxHeight.toFloat()
    detections.take(10).forEach { det ->
      val boxColor = categoryColor(det.category)
      val xDp = with(density) { (det.boundingBox.left * maxW).toDp() }
      val yDp = with(density) { (det.boundingBox.top * maxH).toDp() }
      Box(
        modifier = Modifier.padding(start = xDp.coerceAtLeast(2.dp), top = yDp.coerceAtLeast(2.dp))
      ) {
        Surface(
          color = boxColor,
          shape = RoundedCornerShape(4.dp),
        ) {
          Text(
            text = "${det.label} ${(det.confidence * 100).roundToInt()}%",
            color = Color(0xFF060B14),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
          )
        }
      }
    }
  }
}

fun categoryColor(category: DetectionCategory): Color =
  when (category) {
    DetectionCategory.PERSON -> CriticalRed
    DetectionCategory.VEHICLE -> AlertAmber
    DetectionCategory.BOAT -> SafeEmerald
    DetectionCategory.BUILDING -> TacticalBlue
    DetectionCategory.FLOODWATER -> CyanBeacon
    DetectionCategory.DEBRIS -> AlertAmber
    DetectionCategory.OTHER -> CyanBeacon
  }
