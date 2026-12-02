package io.github.aimindseye.tenseven.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.aimindseye.tenseven.model.AppEntry
import io.github.aimindseye.tenseven.model.HomeDropTarget
import io.github.aimindseye.tenseven.model.LauncherWorkspace
import kotlin.math.roundToInt

/** A shortcut or folder lifted on Home: what it is, where the finger is, and what it would land on. */
@Stable
internal class HomeDragState {
    var key by mutableStateOf<String?>(null)
    var finger by mutableStateOf(Offset.Zero)
    var target by mutableStateOf<HomeDropTarget?>(null)

    /** A side edge under the finger that becomes the target once the finger has rested there. */
    var pendingEdge by mutableStateOf<HomeDropTarget.Page?>(null)

    /** The shortcut area, in root coordinates. */
    var area by mutableStateOf(Rect.Zero)

    /** The Remove target while it shows, in root coordinates. */
    var remove: Rect? = null

    /** This page's cells by index, in root coordinates. */
    val cells = mutableMapOf<Int, Rect>()
}

/** Width of the side strip that sends a dragged shortcut to the next or previous page. */
internal val HOME_DRAG_EDGE = 28.dp

private const val EDGE_DWELL_MS = 600L
private const val LIFT_SCALE = 1.15f
private const val LIFT_ALPHA = 0.95f
private const val LIFT_ELEVATION = 16f
private const val FINGER_ABOVE = 0.9f

/** The Remove target, shown over the date at the top of Home while something is lifted. */
@Composable
internal fun HomeRemoveBar(
    drag: HomeDragState,
    modifier: Modifier = Modifier,
) {
    if (drag.key == null) return
    val selected = drag.target == HomeDropTarget.Remove
    DisposableEffect(Unit) { onDispose { drag.remove = null } }
    Box(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .height(REMOVE_BAR_HEIGHT)
            .onGloballyPositioned { drag.remove = it.boundsInRoot() }
            .background(if (selected) MaterialTheme.colorScheme.error else Color.Black.copy(alpha = 0.6f), RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Text("Remove from Home", color = Color.White, fontWeight = FontWeight.SemiBold)
    }
}

private val REMOVE_BAR_HEIGHT = 52.dp

/**
 * Over the shortcut area while something is lifted: the page edges, and the shortcut itself following the finger,
 * slightly larger, as on Android.
 */
@Suppress("LongParameterList")
@Composable
internal fun BoxWithConstraintsScope.HomeDragOverlay(
    drag: HomeDragState,
    workspace: LauncherWorkspace,
    apps: Map<String, AppEntry>,
    iconSize: Int,
    page: Int,
    pages: Int,
) {
    val key = drag.key ?: return
    val target = drag.target
    val edge = drag.pendingEdge
    androidx.compose.runtime.LaunchedEffect(edge) {
        if (edge != null) {
            kotlinx.coroutines.delay(EDGE_DWELL_MS)
            if (drag.pendingEdge == edge) drag.target = edge
        }
    }
    val accent = MaterialTheme.colorScheme.primary
    if (target is HomeDropTarget.Page) {
        val label =
            when {
                !target.forward -> "Page $page"
                page + 1 < pages -> "Page ${page + 2}"
                else -> "New page"
            }
        Box(
            Modifier
                .align(if (target.forward) Alignment.CenterEnd else Alignment.CenterStart)
                .fillMaxHeight()
                .width(HOME_DRAG_EDGE)
                .background(accent.copy(alpha = 0.7f)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                label,
                color = Color.White,
                style = MaterialTheme.typography.labelSmall,
                modifier =
                    Modifier.graphicsLayer {
                        rotationZ =
                            -90f
                    },
            )
        }
    }
    val sizePx = with(LocalDensity.current) { iconSize.dp.toPx() }
    Box(
        Modifier
            .offset {
                IntOffset(
                    (drag.finger.x - drag.area.left - sizePx / 2).roundToInt(),
                    (drag.finger.y - drag.area.top - sizePx * FINGER_ABOVE).roundToInt(),
                )
            }.graphicsLayer {
                scaleX = LIFT_SCALE
                scaleY = LIFT_SCALE
                alpha = LIFT_ALPHA
                shadowElevation = LIFT_ELEVATION
            },
    ) {
        val folder = workspace.folders[key]
        val app = apps[key]
        when {
            folder != null -> HomeFolderMark(folder.members.mapNotNull(apps::get).take(4), iconSize)
            app != null -> AppMark(app, iconSize)
        }
    }
}
