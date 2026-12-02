package io.github.aimindseye.tenseven.ui

import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetProviderInfo
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import io.github.aimindseye.tenseven.design.sableFocusRing
import io.github.aimindseye.tenseven.model.HomeDropTarget
import io.github.aimindseye.tenseven.model.HomeEntry
import io.github.aimindseye.tenseven.model.HomeGrid
import io.github.aimindseye.tenseven.model.HomeResize
import io.github.aimindseye.tenseven.model.HomeResizeEdge
import io.github.aimindseye.tenseven.model.HomeWidgetSpot
import io.github.aimindseye.tenseven.model.LauncherWorkspace
import io.github.aimindseye.tenseven.platform.WidgetHostController
import kotlin.math.roundToInt

/** Height of one Home cell: the icon, its label when labels are on, and some room around them. */
@Composable
internal fun homeCellHeight(
    iconSize: Int,
    labels: Boolean,
): Dp {
    val label =
        with(LocalDensity.current) {
            MaterialTheme.typography.labelMedium.lineHeight
                .toDp()
        }
    return maxOf(MIN_CELL, iconSize.dp + CELL_PADDING + if (labels) label + 4.dp else 0.dp)
}

private val MIN_CELL = 72.dp
private val CELL_PADDING = 16.dp

/** A widget on a Home page with its place on the grid. */
internal data class HomePlacedWidget(
    val id: Int,
    val spot: HomeWidgetSpot,
)

/** What Home does when a cell, widget or resize handle is used. */
internal class HomeGridEvents(
    val activate: (String) -> Unit,
    val menu: (String) -> Unit,
    val widgetTap: (Int) -> Unit,
    val widgetMenu: (Int) -> Unit,
    val resize: (Int, HomeWidgetSpot) -> Unit,
)

/**
 * Home's cell grid, as on Android: every shortcut and folder keeps its cell, widgets cover the cells they span, and
 * empty cells stay empty (outlined while editing or dragging). The grid tells [drag] where each cell and widget is.
 */
@Suppress("LongParameterList", "LongMethod", "CyclomaticComplexMethod")
@Composable
internal fun HomeCellGrid(
    slots: List<String>,
    folders: Map<String, io.github.aimindseye.tenseven.model.HomeFolder>,
    items: Map<String, HomeEntry>,
    widgets: List<HomePlacedWidget>,
    controller: WidgetHostController?,
    editing: Boolean,
    selectedWidget: Int?,
    drag: HomeDragState,
    columns: Int,
    iconSize: Int,
    labels: Boolean,
    focusedKey: String?,
    rememberFocus: (String) -> Unit,
    events: HomeGridEvents,
) {
    val focus = remember { mutableMapOf<String, FocusRequester>() }
    val accent = MaterialTheme.colorScheme.primary
    val outline = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
    LaunchedEffect(Unit) { focus[focusedKey]?.let { runCatching { it.requestFocus() } } }
    val covered = remember(widgets, columns) { widgets.flatMap { w -> w.spot.cells(columns).map { it to w.id } }.toMap() }
    val icons = slots.indices.filter { slots[it] != LauncherWorkspace.GAP }.toSet()
    // Edit Home adds one empty row, so there is always somewhere to drop. Lifting changes no layout: the icons must
    // not jump away from the finger.
    val rows = maxOf(HomeGrid.usedRows(icons, widgets.map { it.spot }, columns), 1) + if (editing) 1 else 0
    val showGrid = editing || drag.key != null
    val cellHeight = homeCellHeight(iconSize, labels)
    val density = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val cellWidth = maxWidth / columns
        Box(
            Modifier
                .fillMaxWidth()
                .height(cellHeight * rows)
                .onGloballyPositioned { coordinates ->
                    val origin = coordinates.positionInRoot()
                    val width = coordinates.size.width / columns.toFloat()
                    val height = with(density) { cellHeight.toPx() }
                    drag.grid = HomeGridGeometry(origin, width, height, columns)
                    drag.cells.clear()
                    for (index in 0 until rows * columns) {
                        if (index in covered) continue
                        val topLeft = origin + Offset(index % columns * width, index / columns * height)
                        drag.cells[index] = Rect(topLeft, Size(width, height))
                    }
                },
        ) {
            for (index in 0 until rows * columns) {
                if (index in covered) continue
                val key = slots.getOrNull(index)?.takeIf { it != LauncherWorkspace.GAP }
                androidx.compose.runtime.key(key ?: "cell#$index") {
                    DisposableEffect(key) { onDispose { key?.let(focus::remove) } }
                    val target = drag.target
                    val ring =
                        when {
                            key != null && target == HomeDropTarget.Folder(key) -> accent
                            drag.key != null && drag.widgetDrop == null && target == HomeDropTarget.Cell(index) -> accent
                            showGrid && key == null -> outline
                            else -> Color.Transparent
                        }
                    val cell =
                        Modifier
                            .offset(cellWidth * (index % columns), cellHeight * (index / columns))
                            .size(cellWidth, cellHeight)
                            .padding(2.dp)
                            .border(if (ring == outline) 1.dp else 2.dp, ring, RoundedCornerShape(8.dp))
                    if (key == null) {
                        Box(cell)
                    } else {
                        val folder = folders[key]
                        val entry = items[key]
                        val label = folder?.name ?: entry?.label.orEmpty()
                        Column(
                            cell
                                .graphicsLayer { alpha = if (drag.key == key && drag.source == HomeDragSource.Page) 0.3f else 1f }
                                .focusRequester(focus.getOrPut(key) { FocusRequester() })
                                .onFocusChanged { if (it.isFocused) rememberFocus(key) }
                                .homeMenuKey { events.menu(key) }
                                .sableFocusRing()
                                .combinedClickable(onClick = { events.activate(key) })
                                .semantics { contentDescription = label }
                                .padding(2.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            if (folder != null) {
                                HomeFolderMark(folder.members.mapNotNull(items::get), iconSize)
                            } else if (entry != null) {
                                HomeEntryMark(entry, iconSize)
                            }
                            if (labels || folder != null) {
                                Text(
                                    label,
                                    style = MaterialTheme.typography.labelMedium,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
            if (controller != null) {
                widgets.forEach { placed ->
                    androidx.compose.runtime.key("widget", placed.id) {
                        HomeWidgetTile(
                            controller = controller,
                            placed = placed,
                            others = widgets.filter { it.id != placed.id }.map { it.spot },
                            editing = editing,
                            selected = selectedWidget == placed.id,
                            lifted = drag.key == homeWidgetKey(placed.id),
                            drag = drag,
                            columns = columns,
                            cellWidth = cellWidth,
                            cellHeight = cellHeight,
                            events = events,
                        )
                    }
                }
            }
            drag.widgetDrop?.takeIf { drag.key != null }?.let { spot ->
                Box(
                    Modifier
                        .offset(cellWidth * spot.column(columns), cellHeight * spot.row(columns))
                        .size(cellWidth * spot.spanX, cellHeight * spot.spanY)
                        .padding(2.dp)
                        .background(accent.copy(alpha = 0.18f), RoundedCornerShape(12.dp))
                        .border(2.dp, accent, RoundedCornerShape(12.dp)),
                )
            }
        }
    }
}

internal fun homeWidgetKey(id: Int): String = "widget:$id"

/** The cells a widget asks for on this grid: Android's own cell counts when it gives them, else from its size. */
internal fun homeWidgetSpan(
    info: AppWidgetProviderInfo,
    density: Float,
    cellWidthDp: Float,
    cellHeightDp: Float,
    columns: Int,
): Pair<Int, Int> {
    val x =
        info.targetCellWidth.takeIf { it > 0 }
            ?: HomeGrid.span(info.minWidth / density, cellWidthDp)
    val y =
        info.targetCellHeight.takeIf { it > 0 }
            ?: HomeGrid.span(info.minHeight / density, cellHeightDp)
    return x.coerceIn(1, columns) to y.coerceAtLeast(1)
}

/** The smallest and largest cells a placed widget may be resized to, from what its provider allows. */
private fun resizeLimits(
    info: AppWidgetProviderInfo?,
    density: Float,
    cellWidthDp: Float,
    cellHeightDp: Float,
    spot: HomeWidgetSpot,
    columns: Int,
): IntArray {
    if (info == null) return intArrayOf(spot.spanX, spot.spanY, spot.spanX, spot.spanY)
    val horizontal = (info.resizeMode and AppWidgetProviderInfo.RESIZE_HORIZONTAL) != 0
    val vertical = (info.resizeMode and AppWidgetProviderInfo.RESIZE_VERTICAL) != 0
    val minX = if (horizontal) HomeGrid.span(info.minResizeWidth.coerceAtLeast(1) / density, cellWidthDp) else spot.spanX
    val minY = if (vertical) HomeGrid.span(info.minResizeHeight.coerceAtLeast(1) / density, cellHeightDp) else spot.spanY
    val maxX =
        when {
            !horizontal -> spot.spanX
            info.maxResizeWidth > 0 -> HomeGrid.span(info.maxResizeWidth / density, cellWidthDp).coerceAtLeast(minX)
            else -> columns
        }
    val maxY =
        when {
            !vertical -> spot.spanY
            info.maxResizeHeight > 0 -> HomeGrid.span(info.maxResizeHeight / density, cellHeightDp).coerceAtLeast(minY)
            else -> HomeGrid.maxRows(columns)
        }
    return intArrayOf(minOf(minX, spot.spanX), minOf(minY, spot.spanY), maxOf(maxX, spot.spanX), maxOf(maxY, spot.spanY))
}

/**
 * One widget on the grid. Live outside Edit Home; while editing a cover takes taps (select it, or Menu for its
 * options). Selected, it shows a frame with four handles that resize it cell by cell, as on Android.
 */
@Suppress("LongParameterList", "LongMethod")
@Composable
private fun HomeWidgetTile(
    controller: WidgetHostController,
    placed: HomePlacedWidget,
    others: List<HomeWidgetSpot>,
    editing: Boolean,
    selected: Boolean,
    lifted: Boolean,
    drag: HomeDragState,
    columns: Int,
    cellWidth: Dp,
    cellHeight: Dp,
    events: HomeGridEvents,
) {
    val id = placed.id
    val spot = placed.spot
    val info = rememberWidgetInfo(controller, id)
    val density = LocalDensity.current
    val accent = MaterialTheme.colorScheme.primary
    val context = androidx.compose.ui.platform.LocalContext.current
    val label = remember(info) { info?.let { runCatching { it.loadLabel(context.packageManager) }.getOrNull() } ?: "Widget" }
    DisposableEffect(id) {
        onDispose {
            drag.widgets.remove(id)
            HomeResizeEdge.entries.forEach { drag.handles.remove("$id:$it") }
        }
    }
    Box(
        Modifier
            .offset(cellWidth * spot.column(columns), cellHeight * spot.row(columns))
            .size(cellWidth * spot.spanX, cellHeight * spot.spanY)
            .padding(4.dp)
            .onGloballyPositioned { drag.widgets[id] = it.boundsInRoot() }
            .graphicsLayer { alpha = if (lifted) 0.3f else 1f },
    ) {
        val widthDp = (cellWidth * spot.spanX).value.toInt()
        val heightDp = (cellHeight * spot.spanY).value.toInt()
        androidx.compose.runtime.key(info?.provider, info?.profile) {
            if (info != null) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { context -> controller.createView(id) ?: FrameLayout(context) },
                    update = { view ->
                        if (view is AppWidgetHostView) {
                            runCatching {
                                view.updateAppWidgetSize(
                                    android.os.Bundle(),
                                    listOf(android.util.SizeF(widthDp.toFloat(), heightDp.toFloat())),
                                )
                            }
                        }
                    },
                )
            } else {
                Text(
                    "Widget unavailable · unlock its profile or remove it",
                    Modifier.padding(8.dp),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        if (editing || selected) {
            // While editing, touches must not reach the widget underneath.
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = if (selected) 0.1f else 0.25f), RoundedCornerShape(12.dp))
                    .homeMenuKey { events.widgetMenu(id) }
                    .sableFocusRing()
                    .clickable { events.widgetTap(id) }
                    .semantics { contentDescription = "Widget $label" },
            )
        }
        if (selected) {
            val limits =
                resizeLimits(info, density.density, cellWidth.value, cellHeight.value, spot, columns)
            ResizeFrame(
                id = id,
                spot = spot,
                others = others,
                limits = limits,
                drag = drag,
                columns = columns,
                cellWidthPx = with(density) { cellWidth.toPx() },
                cellHeightPx = with(density) { cellHeight.toPx() },
                accent = accent,
                onResize = { events.resize(id, it) },
            )
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun ResizeFrame(
    id: Int,
    spot: HomeWidgetSpot,
    others: List<HomeWidgetSpot>,
    limits: IntArray,
    drag: HomeDragState,
    columns: Int,
    cellWidthPx: Float,
    cellHeightPx: Float,
    accent: Color,
    onResize: (HomeWidgetSpot) -> Unit,
) {
    val resize by rememberUpdatedState(onResize)
    Box(Modifier.fillMaxSize().border(2.dp, accent, RoundedCornerShape(12.dp))) {
        HomeResizeEdge.entries.forEach { edge ->
            var pulled by remember(edge, spot) { mutableFloatStateOf(0f) }
            var preview by remember(edge, spot) { mutableStateOf<HomeWidgetSpot?>(null) }

            fun next(): HomeWidgetSpot {
                val step = if (edge == HomeResizeEdge.Left || edge == HomeResizeEdge.Right) cellWidthPx else cellHeightPx
                return HomeResize.resize(spot, edge, (pulled / step).roundToInt(), columns, limits[0], limits[1], limits[2], limits[3])
            }
            val align =
                when (edge) {
                    HomeResizeEdge.Left -> Alignment.CenterStart
                    HomeResizeEdge.Right -> Alignment.CenterEnd
                    HomeResizeEdge.Top -> Alignment.TopCenter
                    HomeResizeEdge.Bottom -> Alignment.BottomCenter
                }
            Box(
                Modifier
                    .align(align)
                    .size(HANDLE)
                    .onGloballyPositioned { drag.handles["$id:$edge"] = it.boundsInRoot() }
                    .background(accent, CircleShape)
                    .pointerInput(edge, spot) {
                        detectDragGestures(
                            onDragEnd = {
                                val target = next()
                                pulled = 0f
                                preview = null
                                if (target != spot && others.none { it.overlaps(target, columns) }) resize(target)
                            },
                            onDragCancel = {
                                pulled = 0f
                                preview = null
                            },
                        ) { change, amount ->
                            change.consume()
                            pulled +=
                                when (edge) {
                                    HomeResizeEdge.Left, HomeResizeEdge.Right -> amount.x
                                    HomeResizeEdge.Top, HomeResizeEdge.Bottom -> amount.y
                                }
                            preview = next()
                        }
                    }.semantics { contentDescription = "Resize ${edge.name.lowercase()}" },
            )
            preview?.let { shown ->
                val dx = (shown.column(columns) - spot.column(columns)) * cellWidthPx
                val dy = (shown.row(columns) - spot.row(columns)) * cellHeightPx
                val density = LocalDensity.current
                Box(
                    Modifier
                        .offset(with(density) { dx.toDp() }, with(density) { dy.toDp() })
                        .size(with(density) { (shown.spanX * cellWidthPx).toDp() }, with(density) { (shown.spanY * cellHeightPx).toDp() })
                        .border(2.dp, accent.copy(alpha = 0.6f), RoundedCornerShape(12.dp)),
                )
            }
        }
    }
}

private val HANDLE = 22.dp
