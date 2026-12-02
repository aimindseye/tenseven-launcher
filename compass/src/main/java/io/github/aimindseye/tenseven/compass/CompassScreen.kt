package io.github.aimindseye.tenseven.compass

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

private const val TICKS = 72
private const val MAJOR_TICK = 18
private const val MINOR_TICK = 2

/** The dial turns so the top of the phone points at the heading shown in large text. */
@Composable
fun CompassScreen(
    reading: CompassReading,
    onToggleHold: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxSize()
            .background(colors.background)
            .safeDrawingPadding()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
    ) {
        if (!reading.available) {
            Text(
                "This phone has no compass sensor.",
                style = MaterialTheme.typography.titleMedium,
                color = colors.onBackground,
                textAlign = TextAlign.Center,
            )
            return@Column
        }
        Text(
            reading.text,
            style = MaterialTheme.typography.displayMedium,
            fontWeight = FontWeight.SemiBold,
            color = colors.onBackground,
            modifier =
                Modifier.semantics {
                    contentDescription = CompassModel.spoken(reading.heading)
                    liveRegion = LiveRegionMode.Polite
                },
        )
        Canvas(Modifier.fillMaxWidth().widthIn(max = 320.dp).aspectRatio(1f)) {
            val radius = size.minDimension / 2 - 8.dp.toPx()
            drawCircle(colors.outline, radius, style = Stroke(2.dp.toPx()))
            rotate(-reading.heading) {
                repeat(TICKS) { index ->
                    val major = index % MAJOR_TICK == 0
                    val length = (if (major) MAJOR_TICK else MINOR_TICK * 3).dp.toPx() / 2
                    rotate(index * 360f / TICKS) {
                        drawLine(
                            color = if (index == 0) colors.primary else colors.onBackground.copy(alpha = if (major) 0.9f else 0.4f),
                            start = Offset(center.x, center.y - radius),
                            end = Offset(center.x, center.y - radius + length),
                            strokeWidth = (if (major) 3 else 1).dp.toPx(),
                        )
                    }
                }
                val needle =
                    Path().apply {
                        moveTo(center.x, center.y - radius * 0.72f)
                        lineTo(center.x + radius * 0.09f, center.y)
                        lineTo(center.x - radius * 0.09f, center.y)
                        close()
                    }
                drawPath(needle, colors.primary)
            }
            drawLine(colors.onBackground, Offset(center.x, 0f), Offset(center.x, 14.dp.toPx()), 3.dp.toPx())
        }
        Text(
            reading.accuracy.label,
            style = MaterialTheme.typography.bodyLarge,
            color = if (reading.accuracy.needsCalibration) colors.error else colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        TextButton(onClick = onToggleHold) {
            Text(if (reading.held) "Release (Space)" else "Hold reading (Space)", style = MaterialTheme.typography.titleMedium)
        }
    }
}
