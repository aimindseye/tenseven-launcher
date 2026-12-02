package io.github.aimindseye.tenseven.ui

import android.appwidget.AppWidgetProviderInfo
import android.content.pm.ShortcutInfo
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.aimindseye.tenseven.model.AppEntry
import io.github.aimindseye.tenseven.model.HomeDropTarget
import io.github.aimindseye.tenseven.model.HomeEntry
import io.github.aimindseye.tenseven.model.HomeWidgetSpot
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.roundToInt

/** Where a lifted item came from, which decides what each drop does. */
internal sealed interface HomeDragSource {
    /** A shortcut or folder on this Home page. */
    data object Page : HomeDragSource

    /** An app in the open folder [id]. */
    data class Folder(
        val id: String,
    ) : HomeDragSource

    /** An app held in All Apps. */
    data class Drawer(
        val app: AppEntry,
    ) : HomeDragSource

    /** One of an app's shortcuts, from the menu held on its icon; pinned when dropped on Home. */
    data class NewShortcut(
        val info: ShortcutInfo,
    ) : HomeDragSource

    /** A widget from the widget sheet; added when dropped on Home. */
    data class NewWidget(
        val info: AppWidgetProviderInfo,
        val spanX: Int,
        val spanY: Int,
    ) : HomeDragSource

    /** A widget on this Home page, held at cell ([grabColumn], [grabRow]) of itself. */
    data class Widget(
        val id: Int,
        val spot: HomeWidgetSpot,
        val grabColumn: Int,
        val grabRow: Int,
    ) : HomeDragSource
}

/** What follows the finger: an icon (or a folder's first icons), or a widget's outline. */
internal sealed interface HomeGhost {
    data class Icons(
        val entries: List<HomeEntry>,
        val folder: Boolean,
    ) : HomeGhost

    data class Tile(
        val label: String,
        val spanX: Int,
        val spanY: Int,
        val grabColumn: Int,
        val grabRow: Int,
    ) : HomeGhost
}

/** The size and place of Home's cell grid, in root coordinates. */
internal data class HomeGridGeometry(
    val origin: Offset,
    val cellWidth: Float,
    val cellHeight: Float,
    val columns: Int,
)

/** What a long press on Home does with the rest of that touch. */
internal enum class HomeHold {
    /** Something was lifted: the drag layer keeps every later event of the gesture. */
    Drag,

    /** Handled (such as opening Edit Home): the rest of the touch is swallowed. */
    Taken,

    /** Not Home's: the touch goes on to whatever is under it. */
    Ignored,
}

/**
 * The lifted item on Home and everything the drag layer needs to place it: the finger, the target under it, and the
 * places it can land (cells, widgets, the open folder, the menus), all in root coordinates.
 */
@Stable
internal class HomeDragState {
    var key by mutableStateOf<String?>(null)
    var source by mutableStateOf<HomeDragSource>(HomeDragSource.Page)
    var ghost by mutableStateOf<HomeGhost?>(null)
    var finger by mutableStateOf(Offset.Zero)
    var target by mutableStateOf<HomeDropTarget?>(null)

    /** A widget drop under the finger, shown as an outline on the grid. */
    var widgetDrop by mutableStateOf<HomeWidgetSpot?>(null)

    /** True once the finger has moved since the lift. */
    var moved = false

    /** A side edge under the finger that becomes the target once the finger has rested there. */
    var pendingEdge by mutableStateOf<HomeDropTarget.Page?>(null)

    /** The shortcut area, in root coordinates. */
    var area by mutableStateOf(Rect.Zero)

    /** Home's own top-left in root coordinates: the drag layer's events are relative to it. */
    var layer by mutableStateOf(Offset.Zero)

    /** The Remove target while it shows, in root coordinates. */
    var remove: Rect? = null

    /** This page's free cells (not under a widget) by index, in root coordinates. */
    val cells = mutableMapOf<Int, Rect>()
    var grid: HomeGridGeometry? = null

    /** Widgets on this page, by id. */
    val widgets = mutableMapOf<Int, Rect>()

    /** The open folder and its apps' cells, by position. */
    var folderPanel: Rect? = null
    val folderCells = mutableMapOf<Int, Rect>()

    /** The menu held on an app, and its app shortcut rows, by shortcut key. */
    var popupPanel: Rect? = null
    val popupRows = mutableMapOf<String, Rect>()

    /** The widget sheet and its widget rows, by provider. */
    var sheetPanel: Rect? = null
    val sheetRows = mutableMapOf<String, Rect>()

    /** Places a long press must not lift from, such as a widget's resize handles. */
    val handles = mutableMapOf<String, Rect>()

    /** Set by Home while it shows, so a drag that started elsewhere (All Apps) can move and land on it. */
    var homeMove: (() -> Unit)? = null
    var homeRelease: ((Boolean) -> Unit)? = null

    fun lift(
        key: String,
        source: HomeDragSource,
        ghost: HomeGhost?,
        at: Offset,
    ) {
        this.source = source
        this.ghost = ghost
        this.finger = at
        this.target = null
        this.widgetDrop = null
        this.moved = false
        this.key = key
    }

    fun clear() {
        key = null
        target = null
        widgetDrop = null
        pendingEdge = null
        ghost = null
        source = HomeDragSource.Page
        moved = false
    }
}

/** Width of the side strip that sends a dragged shortcut to the next or previous page. */
internal val HOME_DRAG_EDGE = 28.dp

private const val EDGE_DWELL_MS = 600L
private const val LIFT_SCALE = 1.15f
private const val LIFT_ALPHA = 0.95f
private const val LIFT_ELEVATION = 16f
private const val FINGER_ABOVE = 0.9f
private const val TILE_ALPHA = 0.85f

/** The Remove (or Cancel) target, shown over the date at the top of Home while something is lifted. */
@Composable
internal fun HomeRemoveBar(
    drag: HomeDragState,
    modifier: Modifier = Modifier,
) {
    if (drag.key == null) return
    val selected = drag.target == HomeDropTarget.Remove
    val label =
        when (drag.source) {
            is HomeDragSource.Drawer, is HomeDragSource.NewShortcut, is HomeDragSource.NewWidget -> "Cancel"
            is HomeDragSource.Folder -> "Remove from folder"
            HomeDragSource.Page, is HomeDragSource.Widget -> "Remove from Home"
        }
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
        Text(label, color = Color.White, fontWeight = FontWeight.SemiBold)
    }
}

private val REMOVE_BAR_HEIGHT = 52.dp

/** The page edges over the shortcut area while something is lifted: rest there to move it to the next page. */
@Composable
internal fun BoxWithConstraintsScope.HomeDragEdges(
    drag: HomeDragState,
    page: Int,
    pages: Int,
) {
    if (drag.key == null) return
    val target = drag.target
    val edge = drag.pendingEdge
    androidx.compose.runtime.LaunchedEffect(edge) {
        if (edge != null) {
            kotlinx.coroutines.delay(EDGE_DWELL_MS)
            if (drag.pendingEdge == edge) drag.target = edge
        }
    }
    if (target !is HomeDropTarget.Page) return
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
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = Color.White,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.graphicsLayer { rotationZ = -90f },
        )
    }
}

/** The lifted item following the finger, slightly larger, over everything else on Home. */
@Composable
internal fun HomeDragGhost(
    drag: HomeDragState,
    iconSize: Int,
) {
    if (drag.key == null) return
    when (val ghost = drag.ghost ?: return) {
        is HomeGhost.Icons -> {
            val sizePx = with(LocalDensity.current) { iconSize.dp.toPx() }
            Box(
                Modifier
                    .offset {
                        IntOffset(
                            (drag.finger.x - drag.layer.x - sizePx / 2).roundToInt(),
                            (drag.finger.y - drag.layer.y - sizePx * FINGER_ABOVE).roundToInt(),
                        )
                    }.graphicsLayer {
                        scaleX = LIFT_SCALE
                        scaleY = LIFT_SCALE
                        alpha = LIFT_ALPHA
                        shadowElevation = LIFT_ELEVATION
                    },
            ) {
                if (ghost.folder) {
                    HomeFolderMark(ghost.entries.take(4), iconSize)
                } else {
                    ghost.entries.firstOrNull()?.let { HomeEntryMark(it, iconSize) }
                }
            }
        }

        is HomeGhost.Tile -> {
            val grid = drag.grid ?: return
            val density = LocalDensity.current
            val width = grid.cellWidth * ghost.spanX
            val height = grid.cellHeight * ghost.spanY
            Box(
                Modifier
                    .offset {
                        IntOffset(
                            (drag.finger.x - drag.layer.x - grid.cellWidth * (ghost.grabColumn + 0.5f)).roundToInt(),
                            (drag.finger.y - drag.layer.y - grid.cellHeight * (ghost.grabRow + 0.5f)).roundToInt(),
                        )
                    }.size(with(density) { width.toDp() }, with(density) { height.toDp() })
                    .graphicsLayer {
                        alpha = TILE_ALPHA
                        shadowElevation = LIFT_ELEVATION
                    }.background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))
                    .border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp))
                    .padding(8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    ghost.label,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

/**
 * Home's drag layer, modelled on Launcher3's DragLayer and DragController: one handler over all of Home (grid,
 * open folder, menus and sheets) sees each touch before anything under it. A quick tap or a swipe is left alone.
 * Once a finger has rested for the long-press time, [onHold] decides: it lifts what is under the finger
 * ([HomeHold.Drag]), and this handler then keeps every later event of the gesture, so no scroll, page swipe or click
 * underneath can cancel the drag halfway.
 */
internal fun Modifier.homeDragGestures(
    drag: HomeDragState,
    onHold: (Offset) -> HomeHold,
    onMove: () -> Unit,
    onRelease: (moved: Boolean) -> Unit,
): Modifier =
    composed {
        val hold by rememberUpdatedState(onHold)
        val move by rememberUpdatedState(onMove)
        val release by rememberUpdatedState(onRelease)
        onGloballyPositioned { drag.layer = it.positionInRoot() }.pointerInput(drag) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                val slop = viewConfiguration.touchSlop
                // Wait out the long-press time without taking anything, so taps and swipes still reach the icons.
                val interrupted =
                    withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                        var done = false
                        while (!done) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == down.id }
                            done = change == null || !change.pressed || (change.position - down.position).getDistance() > slop
                        }
                        true
                    }
                if (interrupted != null) return@awaitEachGesture
                val outcome = hold(drag.layer + down.position)
                if (outcome == HomeHold.Ignored) return@awaitEachGesture
                if (outcome == HomeHold.Drag) {
                    drag.finger = drag.layer + down.position
                    move()
                }
                var moved = false
                var lifted = true
                while (lifted) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id }
                    event.changes.forEach { it.consume() }
                    lifted = change != null && change.pressed
                    if (change != null && lifted && outcome == HomeHold.Drag) {
                        if (!moved && (change.position - down.position).getDistance() > slop) {
                            moved = true
                            drag.moved = true
                        }
                        drag.finger = drag.layer + change.position
                        move()
                    }
                }
                if (outcome == HomeHold.Drag) release(moved)
            }
        }
    }

/**
 * Carries an app held in All Apps over to Home, as Android's launcher does: once the held app moves, [onLeave]
 * closes All Apps and shows Home, and this handler (above both screens, so it outlives All Apps) keeps feeding the
 * finger to Home's drag until it lifts. Let go without moving and [onStay] gets the app instead.
 */
internal fun Modifier.homeCarry(
    drag: HomeDragState,
    onLeave: () -> Unit,
    onStay: (AppEntry) -> Unit,
): Modifier =
    composed {
        val leave by rememberUpdatedState(onLeave)
        val stay by rememberUpdatedState(onStay)
        val origin = remember { arrayOf(Offset.Zero) }
        onGloballyPositioned { origin[0] = it.positionInRoot() }.pointerInput(drag) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                val slop = viewConfiguration.touchSlop
                var carried: AppEntry? = null
                var moved = false
                var pressed = true
                while (pressed) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    pressed = change.pressed
                    if (carried == null) carried = (drag.source as? HomeDragSource.Drawer)?.app?.takeIf { drag.key != null }
                    if (carried == null) continue
                    event.changes.forEach { it.consume() }
                    drag.finger = origin[0] + change.position
                    if (!moved && (change.position - down.position).getDistance() > slop) {
                        moved = true
                        drag.moved = true
                        leave()
                    }
                    if (moved) drag.homeMove?.invoke()
                }
                val app = carried ?: return@awaitEachGesture
                val land = drag.homeRelease
                if (moved && land != null) {
                    land(true)
                } else {
                    drag.clear()
                    if (!moved) stay(app)
                }
            }
        }
    }
