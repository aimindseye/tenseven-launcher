package io.github.aimindseye.tenseven.compass

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

private const val TICKS = 72
private const val TICK_STEP = 360f / TICKS
private const val MAJOR_EVERY = 6
private const val LABEL_STEP = 30
private const val LABEL_RADIUS = 0.74f
private const val CARDINAL_SP = 22f
private const val DEGREE_SP = 13f
private val HeadingYellow = Color(0xFFFFD60A)
private val NorthRed = Color(0xFFFF2020)
private val RimColor = Color(0xFF8E9399)
// The dial face is dark in every theme, as on the BlackBerry, so its lettering is white.
private val FaceColor = Color(0xFF14161A)
private val CARDINALS = mapOf(0 to "N", 90 to "E", 180 to "S", 270 to "W")

/**
 * The BlackBerry compass: the heading in large type with its name under it, then a tilted dial that turns so the marker at
 * the top always points where the phone points. North is red, the cardinal points are lettered and every 30 degrees
 * is numbered. The dial takes the room left under the text, so it fits a square screen.
 */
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
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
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
            "${reading.degrees}°",
            style = MaterialTheme.typography.displayMedium,
            fontWeight = FontWeight.Bold,
            color = HeadingYellow,
            modifier =
                Modifier.semantics {
                    contentDescription = CompassModel.spoken(reading.heading)
                    liveRegion = LiveRegionMode.Polite
                },
        )
        Text(
            reading.directionName,
            style = MaterialTheme.typography.titleMedium,
            color = colors.onBackground,
        )
        Text(
            if (reading.needsLocation) {
                "True north needs a location. Allow location, open Maps once, then press T."
            } else if (reading.calibrating) {
                "Calibrate north: point the phone at north, then press Space. Offset ${reading.offsetText}."
            } else {
                "${if (reading.trueNorth) "True" else "Magnetic"} north · Accuracy: ${reading.accuracy.status}"
            },
            style = MaterialTheme.typography.bodySmall,
            color = if (reading.accuracy.needsCalibration && !reading.calibrating) colors.error else colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxHeight().aspectRatio(1f)) {
                drawDial(reading.heading, reading.tilt, reading.lean, Color.White, colors.primary, NorthRed)
            }
        }
        Text(
            when {
                reading.calibrating -> "Space set north · J/K ±1° · R reset · C done"
                reading.held -> "T true north · C calibrate · H release · Back leaves"
                else -> "T true north · C calibrate · H hold · Back leaves"
            },
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

private fun DrawScope.drawDial(
    heading: Float,
    tilt: Float,
    lean: Float,
    ink: Color,
    accent: Color,
    north: Color,
) {
    val radius = size.minDimension / 2 - 12.dp.toPx()
    val depth = 10.dp.toPx()
    val rim = radius + 5.dp.toPx()
    rotate(lean) {
        // The disc lies back: a squashed circle with a rim under it, as the BlackBerry compass is drawn.
        scale(1f, tilt, pivot = center) {
            translate(top = depth / tilt) { drawCircle(RimColor, rim) }
            drawCircle(FaceColor, rim)
        }
        scale(1f, tilt, pivot = center) {
            drawCircle(ink.copy(alpha = 0.7f), radius, style = Stroke(1.5.dp.toPx()))
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
            rotate(-heading) {
                repeat(TICKS) { index ->
                    val major = index % MAJOR_EVERY == 0
                    rotate(index * TICK_STEP) {
                        drawLine(
                            color = ink.copy(alpha = if (major) 0.95f else 0.5f),
                            start = Offset(center.x, center.y - radius),
                            end = Offset(center.x, center.y - radius + (if (major) 14 else 7).dp.toPx()),
                            strokeWidth = (if (major) 2 else 1).dp.toPx(),
                        )
                    }
                }
                for (degrees in 0 until FULL_TURN step LABEL_STEP) {
                    val cardinal = CARDINALS[degrees]
                    paint.typeface = if (cardinal != null) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                    paint.textSize = (if (cardinal != null) CARDINAL_SP else DEGREE_SP).dp.toPx()
                    paint.color = (if (degrees == 0) north else ink).toArgb()
                    rotate(degrees.toFloat()) {
                        // Lettered upright against the rim, so each label reads when it is at the top of the dial.
                        drawContext.canvas.nativeCanvas.drawText(
                            cardinal ?: degrees.toString(),
                            center.x,
                            center.y - radius * LABEL_RADIUS + paint.textSize / 3,
                            paint,
                        )
                    }
                }
            }
        }
        // The fixed marker: the heading is where the phone points.
        val marker =
            Path().apply {
                moveTo(center.x, center.y - radius * tilt + 2.dp.toPx())
                lineTo(center.x + 8.dp.toPx(), center.y - radius * tilt - 12.dp.toPx())
                lineTo(center.x - 8.dp.toPx(), center.y - radius * tilt - 12.dp.toPx())
                close()
            }
        drawPath(marker, accent)
    }
}

private const val FULL_TURN = 360
