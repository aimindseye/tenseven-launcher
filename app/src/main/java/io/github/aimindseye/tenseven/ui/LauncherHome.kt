package io.github.aimindseye.tenseven.ui

import android.appwidget.AppWidgetProviderInfo
import android.content.Intent
import android.provider.MediaStore
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.DontMemoize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.aimindseye.tenseven.design.sableFocusRing
import io.github.aimindseye.tenseven.model.AppEntry
import io.github.aimindseye.tenseven.model.CompanionPackages
import io.github.aimindseye.tenseven.model.GreenPhoneAction
import io.github.aimindseye.tenseven.model.HomeDrop
import io.github.aimindseye.tenseven.model.HomeDropTarget
import io.github.aimindseye.tenseven.model.HomeEntry
import io.github.aimindseye.tenseven.model.HomeFolderGrouping
import io.github.aimindseye.tenseven.model.HomeGrid
import io.github.aimindseye.tenseven.model.HomeResize
import io.github.aimindseye.tenseven.model.HomeResizeEdge
import io.github.aimindseye.tenseven.model.HomeShortcutPlacement
import io.github.aimindseye.tenseven.model.HomeWidgetSpot
import io.github.aimindseye.tenseven.model.LauncherWorkspace
import io.github.aimindseye.tenseven.model.ShortcutKeys
import io.github.aimindseye.tenseven.model.TablerGlyphPaths
import io.github.aimindseye.tenseven.model.WidgetSizing
import io.github.aimindseye.tenseven.model.stableKey
import io.github.aimindseye.tenseven.platform.AppShortcuts
import io.github.aimindseye.tenseven.platform.CapabilityStatus
import io.github.aimindseye.tenseven.platform.StartStateRepository
import io.github.aimindseye.tenseven.platform.WidgetHostController
import io.github.aimindseye.tenseven.platform.WidgetHostStore
import io.github.aimindseye.tenseven.platform.WidgetTarget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID
import kotlin.math.abs

@Composable
internal fun rememberLauncherWorkspace(
    repository: StartStateRepository,
    apps: List<AppEntry>,
): LauncherWorkspace {
    val context = LocalContext.current
    var saved by remember(repository) { mutableStateOf(repository.loadWorkspace()) }
    DisposableEffect(repository) {
        val stop = repository.onWorkspaceChanged { saved = repository.loadWorkspace() }
        saved = repository.loadWorkspace()
        onDispose(stop)
    }

    // A new Home starts empty: the bottom bar already opens Phone, Messages and the rest, and the phone's own
    // default apps placed here duplicated (and fought with) the TenSeven ones.
    fun fromLegacy(favorites: List<String>) =
        LauncherWorkspace.fromLegacy(
            desktop = repository.loadBb7Desktop(),
            favorites = repository.loadHomeApps() ?: favorites,
            folderNames = Bb7Folders.names(context),
        ) { Bb7Folders.contents(context, it) }
    val legacy = remember(repository, apps, saved) { fromLegacy(emptyList()) }
    val workspace = (saved ?: legacy).withWidgetPage()
    val bootstrap by rememberUpdatedState(legacy)
    val currentApps by rememberUpdatedState(apps)
    LaunchedEffect(repository, saved, apps.isNotEmpty()) {
        // Read the stored value now: a workspace captured by an earlier composition must never overwrite a newer
        // change, such as a folder made a moment ago.
        var stored = repository.loadWorkspace()
        if (currentApps.isNotEmpty() && !repository.loadDefaultAppsCleared()) {
            // Once: a Home still exactly as an earlier release seeded it loses those default apps.
            val seeded = fromLegacy(defaultHomeApps(currentApps, context).map { it.stableKey() }).withWidgetPage()
            if (stored != null && LauncherWorkspace.unchangedSeed(stored, seeded)) stored = null
            repository.saveDefaultAppsCleared()
        }
        val wanted = (stored ?: bootstrap).withWidgetPage()
        val ready = stored != null || apps.isNotEmpty() || wanted.pages.first().isNotEmpty()
        if (ready && stored != wanted) repository.saveWorkspace(wanted)
    }
    return workspace
}

internal class LauncherHomeActions(
    val selectPage: (Int) -> Unit,
    val change: (LauncherWorkspace) -> Unit,
    val launch: (AppEntry) -> Unit,
    val allApps: () -> Unit,
    val peek: () -> Unit,
    val hub: () -> Unit,
    val settings: () -> Unit,
    val wallpaper: () -> Unit,
    val intent: (Intent) -> Unit,
    val doubleTapLock: (() -> Unit)? = null,
)

internal class LauncherHomeWidgets(
    val controller: WidgetHostController?,
    val homeIds: List<Int>,
    val legacyIds: List<Int>,
)

@Suppress("LongMethod", "LongParameterList", "CyclomaticComplexMethod")
@Composable
internal fun LauncherHome(
    workspace: LauncherWorkspace,
    page: Int,
    apps: List<AppEntry>,
    focusedKey: String?,
    rememberFocus: (String) -> Unit,
    columns: Int,
    iconSize: Int,
    labels: Boolean,
    refreshGeneration: Int,
    editRequest: Int,
    initialEditing: Boolean,
    widgets: LauncherHomeWidgets,
    actions: LauncherHomeActions,
    drag: HomeDragState = remember { HomeDragState() },
    /** Shown under the date: the Personal | Work switch while there is a work profile with apps. */
    profileSwitch: (@Composable () -> Unit)? = null,
) {
    val context = LocalContext.current
    val widgetStore = remember(context) { WidgetHostStore(context) }
    val shortcuts = remember(context) { AppShortcuts(context) }
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val appMap = remember(apps) { apps.associateBy { it.stableKey() } }
    val slots = workspace.pages[page]
    val controller = widgets.controller

    fun widgetIdsOn(target: Int): List<Int> =
        (
            widgets.homeIds.filter { widgetStore.page(it).coerceIn(workspace.pages.indices) == target } +
                widgets.legacyIds.filter { target == minOf(1, workspace.pages.lastIndex) }
        ).distinct()
    val widgetIds = if (controller != null) widgetIdsOn(page) else emptyList()
    var editing by rememberSaveable { mutableStateOf(initialEditing) }
    var contentPicker by remember { mutableStateOf(false) }
    var appPicker by remember { mutableStateOf(false) }
    var widgetSheet by remember { mutableStateOf(false) }
    var folder by rememberSaveable { mutableStateOf<String?>(null) }
    var folderPicker by remember { mutableStateOf(false) }
    var folderAction by remember { mutableStateOf<String?>(null) }
    var popup by remember { mutableStateOf<String?>(null) }
    var groupSource by remember { mutableStateOf<String?>(null) }
    var moveWidget by remember { mutableStateOf<Int?>(null) }
    var widgetMenu by remember { mutableStateOf<Int?>(null) }
    var selectedWidget by remember { mutableStateOf<Int?>(null) }
    var keyMove by remember { mutableStateOf<String?>(null) }
    var spotsVersion by remember { mutableIntStateOf(0) }

    // Pinned app shortcuts on Home and in folders, looked up off the main thread.
    val pinnedKeys =
        (workspace.pages.flatten() + workspace.folders.values.flatMap { it.members })
            .filter { it.startsWith(ShortcutKeys.PREFIX) }
            .toSet()
    val pinned by produceState(emptyMap<String, android.content.pm.ShortcutInfo>(), pinnedKeys, refreshGeneration) {
        value = if (pinnedKeys.isEmpty()) emptyMap() else withContext(Dispatchers.IO) { shortcuts.pinned(pinnedKeys) }
    }
    val items: Map<String, HomeEntry> =
        remember(appMap, pinned) { appMap.mapValues { HomeEntry.App(it.value) } + pinned.mapValues { HomeEntry.Shortcut(it.value) } }

    // Widgets take cells on the grid. Spots are read from the device-local widget store.
    fun spotsOn(target: Int): List<HomePlacedWidget> =
        widgetIdsOn(target).mapNotNull { id -> widgetStore.spot(id)?.let { HomePlacedWidget(id, HomeGrid.clamp(it, columns)) } }

    val placed = remember(widgetIds, spotsVersion, columns, page) { spotsOn(page) }

    fun blockedOn(target: Int): Set<Int> = (if (target == page) placed else spotsOn(target)).flatMap { it.spot.cells(columns) }.toSet()
    val blocked = remember(placed, columns) { placed.flatMap { it.spot.cells(columns) }.toSet() }

    fun change(next: LauncherWorkspace) {
        val before =
            (workspace.pages.flatten() + workspace.folders.values.flatMap { it.members }).filter {
                it.startsWith(
                    ShortcutKeys.PREFIX,
                )
            }
        val after = (next.pages.flatten() + next.folders.values.flatMap { it.members }).filter { it.startsWith(ShortcutKeys.PREFIX) }
        if (before.toSet() != after.toSet()) shortcuts.sync(before, after)
        actions.change(next)
    }

    fun cellDp(): Pair<Float, Float> {
        val grid = drag.grid ?: return DEFAULT_CELL_DP to DEFAULT_CELL_DP
        return grid.cellWidth / density.density to grid.cellHeight / density.density
    }

    fun spanOf(info: android.appwidget.AppWidgetProviderInfo): Pair<Int, Int> {
        val (width, height) = cellDp()
        return homeWidgetSpan(info, density.density, width, height, columns)
    }

    // Widgets with no place yet: those stacked above the shortcuts by earlier releases keep that order (full width,
    // shortcuts pushed down once); any other new widget takes the first free place, as on Android.
    LaunchedEffect(widgetIds, spotsVersion, page, columns) {
        if (controller == null) return@LaunchedEffect
        val unplaced = widgetIds.filter { widgetStore.spot(it) == null }
        if (unplaced.isEmpty()) {
            if (!widgetStore.gridPlaced(page)) widgetStore.saveGridPlaced(page)
            return@LaunchedEffect
        }
        var next = workspace
        if (!widgetStore.gridPlaced(page)) {
            var row = 0
            unplaced.forEach { id ->
                val info = controller.info(id)
                val suggested = WidgetSizing.heightDp(info?.minHeight ?: 0, density.density)
                val rows = HomeGrid.span(widgetStore.height(id, suggested).toFloat(), cellDp().second)
                widgetStore.saveSpot(id, HomeWidgetSpot(row * columns, columns, rows))
                row += rows
            }
            next = next.insertRows(page, row, columns)
        } else {
            val taken = placed.map { it.spot }.toMutableList()
            unplaced.forEach { id ->
                val (spanX, spanY) = controller.info(id)?.let(::spanOf) ?: (columns to 2)
                val icons =
                    next.pages[page]
                        .indices
                        .filter { next.pages[page][it] != LauncherWorkspace.GAP }
                        .toSet()
                val spot = HomeGrid.firstFree(spanX, spanY, columns, taken, icons) ?: return@forEach
                widgetStore.saveSpot(id, spot)
                taken += spot
            }
        }
        widgetStore.saveGridPlaced(page)
        if (next != workspace) change(next)
        spotsVersion++
    }
    // Nothing sits under a widget: shortcuts it covers (after a move, a resize or a new widget) move to free cells.
    LaunchedEffect(blocked, workspace) {
        val moved = workspace.relocate(page, blocked)
        if (moved != workspace) change(moved)
    }

    fun group(
        source: String,
        target: String,
        from: LauncherWorkspace = workspace,
    ) {
        if (target in from.folders) {
            val added = from.addToFolder(target, listOf(source))
            if (added != from) change(added)
            return
        }
        val id = "folder:" + UUID.randomUUID()
        val grouped = from.group(page, source, target, id)
        if (grouped == from) return
        change(grouped)
        // Open the folder straight away: it shows both apps and lets the person name it.
        folder = HomeFolderGrouping.opened(grouped, target, id)
    }

    fun otherPage(forward: Boolean): Pair<LauncherWorkspace, Int>? {
        val to = if (forward) page + 1 else page - 1
        val pages = if (to > workspace.pages.lastIndex) workspace.createPage() else workspace
        return if (to in pages.pages.indices) pages to to else null
    }

    fun saveSpot(
        id: Int,
        spot: HomeWidgetSpot,
    ) {
        widgetStore.saveSpot(id, spot)
        spotsVersion++
    }

    fun addWidget(
        offer: HomeWidgetOffer,
        spot: HomeWidgetSpot? = null,
    ) {
        widgetSheet = false
        val icons = slots.indices.filter { slots[it] != LauncherWorkspace.GAP }.toSet()
        val where = spot ?: HomeGrid.firstFree(offer.spanX, offer.spanY, columns, placed.map { it.spot }, icons)
        controller?.begin(offer.info, WidgetTarget.HOME, page, where)
    }

    @Suppress("CyclomaticComplexMethod", "LongMethod")
    fun drop(
        key: String,
        source: HomeDragSource,
        target: HomeDropTarget,
        spot: HomeWidgetSpot?,
    ) {
        when (source) {
            HomeDragSource.Page -> {
                when (target) {
                    is HomeDropTarget.Folder -> {
                        group(key, target.key)
                    }

                    is HomeDropTarget.Cell -> {
                        change(workspace.move(page, key, page, target.index, ::blockedOn))
                    }

                    HomeDropTarget.Remove -> {
                        change(workspace.remove(page, key))
                    }

                    is HomeDropTarget.Page -> {
                        otherPage(target.forward)?.let { (pages, to) ->
                            change(pages.move(page, key, to, pages.firstFreeCell(to, blockedOn(to)), ::blockedOn))
                            actions.selectPage(to)
                        }
                    }

                    is HomeDropTarget.FolderSlot -> {
                        Unit
                    }
                }
            }

            is HomeDragSource.Drawer, is HomeDragSource.NewShortcut -> {
                // From All Apps or an app's shortcut list: a new item on Home (a shortcut is pinned by change()).
                when (target) {
                    is HomeDropTarget.Folder -> {
                        group(key, target.key)
                    }

                    is HomeDropTarget.Cell -> {
                        change(workspace.place(page, key, target.index, blocked))
                    }

                    is HomeDropTarget.Page -> {
                        otherPage(target.forward)?.let { (pages, to) ->
                            change(pages.place(to, key, pages.firstFreeCell(to, blockedOn(to)), blockedOn(to)))
                            actions.selectPage(to)
                        }
                    }

                    HomeDropTarget.Remove, is HomeDropTarget.FolderSlot -> {
                        Unit
                    }
                }
            }

            is HomeDragSource.Folder -> {
                val id = source.id
                when (target) {
                    is HomeDropTarget.FolderSlot -> {
                        change(workspace.moveInFolderTo(id, key, target.index))
                    }

                    is HomeDropTarget.Cell -> {
                        change(workspace.takeOutOfFolder(id, key, page, target.index, blocked))
                    }

                    is HomeDropTarget.Folder -> {
                        if (target.key != id) group(key, target.key, workspace.deleteFromFolder(id, key))
                    }

                    HomeDropTarget.Remove -> {
                        change(workspace.deleteFromFolder(id, key))
                    }

                    is HomeDropTarget.Page -> {
                        otherPage(target.forward)?.let { (pages, to) ->
                            change(pages.takeOutOfFolder(id, key, to, pages.firstFreeCell(to, blockedOn(to)), blockedOn(to)))
                            actions.selectPage(to)
                        }
                    }
                }
            }

            is HomeDragSource.NewWidget -> {
                val offer = HomeWidgetOffer(key, source.info, "", "", source.spanX, source.spanY)
                when (target) {
                    is HomeDropTarget.Cell -> {
                        addWidget(offer, spot)
                    }

                    is HomeDropTarget.Page -> {
                        otherPage(target.forward)?.let { (pages, to) ->
                            if (pages != workspace) change(pages)
                            controller?.begin(source.info, WidgetTarget.HOME, to)
                            actions.selectPage(to)
                        }
                    }

                    else -> {
                        Unit
                    }
                }
            }

            is HomeDragSource.Widget -> {
                when (target) {
                    is HomeDropTarget.Cell -> {
                        spot?.let { saveSpot(source.id, it) }
                    }

                    HomeDropTarget.Remove -> {
                        controller?.remove(source.id)
                        selectedWidget = null
                    }

                    is HomeDropTarget.Page -> {
                        otherPage(target.forward)?.let { (pages, to) ->
                            if (pages != workspace) change(pages)
                            controller?.moveToHomePage(source.id, to, pages.pages.size)
                            actions.selectPage(to)
                        }
                    }

                    else -> {
                        Unit
                    }
                }
            }
        }
    }

    val edgePx = with(density) { HOME_DRAG_EDGE.toPx() }
    val shownSlots = slots.map { if (it in workspace.folders || it in items) it else LauncherWorkspace.GAP }
    val offered = remember { mutableStateOf<List<Pair<String, android.content.pm.ShortcutInfo>>>(emptyList()) }
    val widgetOffers = remember { mutableStateOf<List<HomeWidgetOffer>>(emptyList()) }

    fun ghostFor(key: String): HomeGhost? {
        val inFolder = workspace.folders[key]
        return when {
            inFolder != null -> HomeGhost.Icons(inFolder.members.mapNotNull(items::get), folder = true)
            items[key] != null -> HomeGhost.Icons(listOfNotNull(items[key]), folder = false)
            else -> null
        }
    }

    fun lifted(
        key: String,
        source: HomeDragSource,
        ghost: HomeGhost?,
        at: Offset,
    ): HomeHold {
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        drag.lift(key, source, ghost, at)
        return HomeHold.Drag
    }

    @Suppress("ReturnCount")
    fun hold(at: Offset): HomeHold {
        if (keyMove != null) return HomeHold.Taken
        drag.popupRows.entries.firstOrNull { it.value.contains(at) }?.let { (key, _) ->
            val info = offered.value.firstOrNull { it.first == key }?.second ?: return HomeHold.Taken
            return lifted(key, HomeDragSource.NewShortcut(info), HomeGhost.Icons(listOf(HomeEntry.Shortcut(info)), false), at)
        }
        if (drag.popupPanel != null) return HomeHold.Taken
        drag.sheetRows.entries.firstOrNull { it.value.contains(at) }?.let { (key, _) ->
            val offer = widgetOffers.value.firstOrNull { it.key == key } ?: return HomeHold.Taken
            val ghost = HomeGhost.Tile(offer.name, offer.spanX, offer.spanY, 0, 0)
            return lifted(key, HomeDragSource.NewWidget(offer.info, offer.spanX, offer.spanY), ghost, at)
        }
        if (drag.sheetPanel != null) return HomeHold.Taken
        val open = folder
        if (open != null) {
            val members = workspace.folders[open]?.members.orEmpty()
            drag.folderCells.entries.firstOrNull { it.value.contains(at) }?.let { (index, _) ->
                val key = members.getOrNull(index) ?: return HomeHold.Taken
                return lifted(key, HomeDragSource.Folder(open), ghostFor(key), at)
            }
            return HomeHold.Taken
        }
        if (drag.handles.values.any { it.contains(at) }) return HomeHold.Ignored
        drag.widgets.entries.firstOrNull { it.value.contains(at) }?.let { (id, rect) ->
            val spot = placed.firstOrNull { it.id == id }?.spot ?: return HomeHold.Taken
            val grid = drag.grid
            val grabColumn = if (grid != null) ((at.x - rect.left) / grid.cellWidth).toInt().coerceIn(0, spot.spanX - 1) else 0
            val grabRow = if (grid != null) ((at.y - rect.top) / grid.cellHeight).toInt().coerceIn(0, spot.spanY - 1) else 0
            selectedWidget = null
            val label = controller?.info(id)?.let { runCatching { it.loadLabel(context.packageManager) }.getOrNull() } ?: "Widget"
            val ghost = HomeGhost.Tile(label, spot.spanX, spot.spanY, grabColumn, grabRow)
            return lifted(homeWidgetKey(id), HomeDragSource.Widget(id, spot, grabColumn, grabRow), ghost, at)
        }
        val cell =
            drag.cells.entries
                .firstOrNull { it.value.contains(at) }
                ?.key
        val key = cell?.let { shownSlots.getOrNull(it) }?.takeIf { it != LauncherWorkspace.GAP }
        if (key != null) return lifted(key, HomeDragSource.Page, ghostFor(key), at)
        if (!drag.area.contains(at)) return HomeHold.Ignored
        // As on Android: holding an empty spot opens Edit Home.
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        selectedWidget = null
        editing = true
        return HomeHold.Taken
    }

    @Suppress("CyclomaticComplexMethod")
    fun retarget() {
        val key = drag.key ?: return
        val source = drag.source
        val finger = drag.finger
        // Leaving a menu or sheet closes it, as on Android, so the grid behind can take the drop.
        if (drag.moved) {
            if (source is HomeDragSource.NewShortcut) popup = null
            if (source is HomeDragSource.NewWidget) widgetSheet = false
        }
        if (source is HomeDragSource.Folder) {
            val panel = drag.folderPanel
            if (panel != null && panel.contains(finger)) {
                val slot =
                    drag.folderCells.entries
                        .minByOrNull { (it.value.center - finger).getDistanceSquared() }
                        ?.key
                drag.target = slot?.let { HomeDropTarget.FolderSlot(it) }
                return
            }
            if (drag.moved) folder = null
        }
        val area = drag.area
        val edgeHit =
            when {
                area.isEmpty -> null
                finger.x <= area.left + edgePx && page > 0 -> HomeDropTarget.Page(forward = false)
                finger.x >= area.right - edgePx -> HomeDropTarget.Page(forward = true)
                else -> null
            }
        drag.pendingEdge = edgeHit
        val widgetLike = source is HomeDragSource.Widget || source is HomeDragSource.NewWidget
        drag.widgetDrop = null
        val next =
            when {
                drag.remove?.contains(finger) == true -> {
                    HomeDropTarget.Remove
                }

                // A side edge counts only after the finger rests there (HomeDragEdges' timer), so something in the
                // outer column can be moved without flipping the page.
                edgeHit != null && drag.target == edgeHit -> {
                    edgeHit
                }

                widgetLike -> {
                    val grid = drag.grid
                    val (spanX, spanY, grab) =
                        when (source) {
                            is HomeDragSource.Widget -> Triple(source.spot.spanX, source.spot.spanY, source.grabColumn to source.grabRow)
                            is HomeDragSource.NewWidget -> Triple(source.spanX, source.spanY, 0 to 0)
                            else -> Triple(1, 1, 0 to 0)
                        }
                    if (grid == null) {
                        null
                    } else {
                        val spot =
                            HomeGrid.widgetDrop(
                                finger,
                                grid.origin,
                                grid.cellWidth,
                                grid.cellHeight,
                                columns,
                                spanX,
                                spanY,
                                grab.first,
                                grab.second,
                            )
                        val others = placed.filter { (source as? HomeDragSource.Widget)?.id != it.id }.map { it.spot }
                        if (HomeGrid.fits(spot, columns, others)) {
                            drag.widgetDrop = spot
                            HomeDropTarget.Cell(spot.cell)
                        } else {
                            null
                        }
                    }
                }

                else -> {
                    HomeDrop.target(
                        dragged = key,
                        draggedIsApp = key !in workspace.folders,
                        finger = finger,
                        cells = drag.cells,
                        occupant = { cell -> shownSlots.getOrNull(cell)?.takeIf { it != LauncherWorkspace.GAP } },
                        remove = null,
                        area = area,
                        edge = 0f,
                        hasPageBefore = page > 0,
                    )
                }
            }
        if (next != drag.target && next != null) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        drag.target = next
    }

    fun release(moved: Boolean) {
        val key = drag.key ?: return
        val source = drag.source
        val landing = drag.target
        val spot = drag.widgetDrop
        drag.clear()
        if (!moved) {
            // Let go without moving: the item's menu (or, for a widget, its resize frame), as on Android.
            when (source) {
                HomeDragSource.Page -> popup = key
                is HomeDragSource.Folder -> folderAction = key
                is HomeDragSource.Widget -> selectedWidget = source.id
                is HomeDragSource.NewWidget -> widgetOffers.value.firstOrNull { it.key == key }?.let { addWidget(it) }
                is HomeDragSource.Drawer, is HomeDragSource.NewShortcut -> Unit
            }
            return
        }
        if (landing != null) drop(key, source, landing, spot)
    }

    // A drag that started in All Apps lands here.
    DisposableEffect(drag) {
        onDispose {
            drag.homeMove = null
            drag.homeRelease = null
        }
    }
    // Assigned on every composition: these must always see the current page and workspace.
    SideEffect @DontMemoize {
        drag.homeMove = @DontMemoize { retarget() }
        drag.homeRelease = @DontMemoize { moved -> release(moved) }
    }

    fun startKeyMove(key: String) {
        val index = slots.indexOf(key).takeIf { it >= 0 } ?: return
        popup = null
        // As while dragging on Android, the grid shows its cells and an extra row to move into.
        editing = true
        keyMove = key
        drag.lift(key, HomeDragSource.Page, ghostFor(key), drag.cells[index]?.center ?: Offset.Zero)
        drag.moved = true
        drag.target = HomeDropTarget.Cell(index)
    }

    fun stepKeyMove(
        dx: Int,
        dy: Int,
    ) {
        val current = drag.target
        val index =
            when (current) {
                is HomeDropTarget.Cell -> current.index
                is HomeDropTarget.Page -> if (current.forward) columns - 1 else 0
                else -> 0
            }
        val column = index % columns
        val next =
            when {
                current is HomeDropTarget.Page && (dx > 0) != current.forward -> {
                    HomeDropTarget.Cell(index)
                }

                current is HomeDropTarget.Page -> {
                    current
                }

                dx < 0 && column == 0 -> {
                    if (page > 0) HomeDropTarget.Page(forward = false) else current
                }

                dx > 0 && column == columns - 1 -> {
                    HomeDropTarget.Page(forward = true)
                }

                else -> {
                    var candidate = index + dx + dy * columns
                    while (candidate in 0 until LauncherWorkspace.MAX_CELLS && candidate !in drag.cells) candidate += dx + dy * columns
                    if (candidate in drag.cells) HomeDropTarget.Cell(candidate) else current
                }
            }
        drag.target = next
        if (next is HomeDropTarget.Cell) drag.cells[next.index]?.let { drag.finger = it.center }
    }

    val moveFocus = remember { FocusRequester() }
    LaunchedEffect(keyMove) { if (keyMove != null) runCatching { moveFocus.requestFocus() } }

    BackHandler(enabled = keyMove != null || popup != null || widgetSheet || folder != null || selectedWidget != null || editing) {
        when {
            keyMove != null -> {
                keyMove = null
                drag.clear()
            }

            popup != null -> {
                popup = null
            }

            widgetSheet -> {
                widgetSheet = false
            }

            folder != null -> {
                folder = null
            }

            selectedWidget != null -> {
                selectedWidget = null
            }

            else -> {
                editing = false
            }
        }
    }
    LaunchedEffect(editRequest) { if (editRequest > 0) editing = true }

    val emptyPage = page > 0 && slots.isEmpty() && widgetIds.isEmpty()
    val horizontal by rememberUpdatedState<(Boolean) -> Unit> { right ->
        when {
            right && page == 0 -> actions.peek()
            right -> actions.selectPage(page - 1)
            page < workspace.pages.lastIndex -> actions.selectPage(page + 1)
        }
    }

    fun activate(key: String) {
        selectedWidget = null
        val entry = items[key]
        when {
            key in workspace.folders -> folder = key
            editing -> popup = key
            entry is HomeEntry.App -> actions.launch(entry.app)
            entry is HomeEntry.Shortcut -> shortcuts.start(entry.info)
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .homeDragGestures(
                drag,
                onHold = @DontMemoize { at -> hold(at) },
                onMove = @DontMemoize { retarget() },
                onRelease = @DontMemoize { moved -> release(moved) },
            ).focusRequester(moveFocus)
            .focusable(enabled = keyMove != null)
            .onPreviewKeyEvent @DontMemoize { event ->
                // Keyboard move mode: arrows pick a cell (or a side, for the next page), Enter drops, Back cancels.
                val moving = keyMove ?: return@onPreviewKeyEvent false
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent true
                when (event.nativeKeyEvent.keyCode) {
                    android.view.KeyEvent.KEYCODE_DPAD_LEFT -> {
                        stepKeyMove(-1, 0)
                    }

                    android.view.KeyEvent.KEYCODE_DPAD_RIGHT -> {
                        stepKeyMove(1, 0)
                    }

                    android.view.KeyEvent.KEYCODE_DPAD_UP -> {
                        stepKeyMove(0, -1)
                    }

                    android.view.KeyEvent.KEYCODE_DPAD_DOWN -> {
                        stepKeyMove(0, 1)
                    }

                    android.view.KeyEvent.KEYCODE_ENTER, android.view.KeyEvent.KEYCODE_DPAD_CENTER, android.view.KeyEvent.KEYCODE_NUMPAD_ENTER -> {
                        keyMove = null
                        val landing = drag.target
                        drag.clear()
                        if (landing != null) drop(moving, HomeDragSource.Page, landing, null)
                    }

                    android.view.KeyEvent.KEYCODE_ESCAPE, android.view.KeyEvent.KEYCODE_BACK -> {
                        keyMove = null
                        drag.clear()
                    }

                    else -> {
                        Unit
                    }
                }
                true
            },
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background.overBackground(LocalHomeBackground.current))
                .testTag("launcher-home")
                .pointerInput(Unit) {
                    var distance = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { distance = 0f },
                        onDragEnd = {
                            if (abs(distance) >= viewConfiguration.touchSlop * 2) horizontal(distance > 0)
                        },
                    ) { _, dx -> distance = if (drag.key == null) distance + dx else 0f }
                },
        ) {
            DateHeader(refreshGeneration, compact = true)
            profileSwitch?.invoke()
            BoxWithConstraints(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .onGloballyPositioned { drag.area = it.boundsInRoot() }
                    .pointerInput(actions.doubleTapLock) {
                        detectTapGestures(
                            onTap = { selectedWidget = null },
                            onDoubleTap = actions.doubleTapLock?.let { lock -> { lock() } },
                        )
                    },
            ) {
                // With no widget on the page, shortcuts sit just above the bottom bar, within thumb reach.
                Column(
                    Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState(), enabled = drag.key == null)
                        .heightIn(min = maxHeight)
                        .padding(horizontal = 8.dp),
                    verticalArrangement =
                        if (HomeShortcutPlacement.atBottom(placed.size, emptyPage && !editing)) {
                            Arrangement.Bottom
                        } else {
                            Arrangement.Top
                        },
                ) {
                    if (emptyPage && !editing) {
                        EmptyHomePage(
                            addWidget = controller?.let { { widgetSheet = true } },
                            addShortcuts = { appPicker = true },
                        )
                    }
                    HomeCellGrid(
                        slots = shownSlots,
                        folders = workspace.folders,
                        items = items,
                        widgets = placed,
                        controller = controller,
                        editing = editing,
                        selectedWidget = selectedWidget,
                        drag = drag,
                        columns = columns,
                        iconSize = iconSize,
                        labels = labels,
                        focusedKey = focusedKey,
                        rememberFocus = rememberFocus,
                        events =
                            HomeGridEvents(
                                activate = @DontMemoize { key -> activate(key) },
                                menu = { popup = it },
                                widgetTap = { id -> selectedWidget = if (selectedWidget == id) null else id },
                                widgetMenu = { widgetMenu = it },
                                resize = @DontMemoize { id, spot -> saveSpot(id, spot) },
                            ),
                    )
                }
                HomeDragEdges(drag, page, workspace.pages.size)
            }
            if (keyMove != null) {
                HomeHint(MOVE_HINT)
            } else if (editing) {
                HomeHint(HomeFolderGrouping.EDIT_HINT)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    listOf(
                        "Add" to { contentPicker = true },
                        "Wallpaper" to actions.wallpaper,
                        "Settings" to actions.settings,
                        "Done" to {
                            editing = false
                            selectedWidget = null
                        },
                    ).forEach { (label, click) ->
                        HomeActionButton(label, click)
                    }
                }
            }
            LauncherHomeDock(page, workspace.pages.size, actions, focusedKey = focusedKey, rememberFocus = rememberFocus)
        }
        // Over the date, never over the shortcuts: lifting a top-row icon must not land on Remove by accident.
        HomeRemoveBar(drag, Modifier.align(Alignment.TopCenter))

        folder?.let { id ->
            workspace.folders[id]?.let { value ->
                HomeFolderPanel(
                    folder = value,
                    items = items,
                    drag = drag,
                    iconSize = iconSize,
                    onDismiss = { folder = null },
                    onRename = @DontMemoize { change(workspace.rename(id, it)) },
                    onAddApps = { folderPicker = true },
                    onOpen = { key ->
                        folder = null
                        when (val entry = items[key]) {
                            is HomeEntry.App -> actions.launch(entry.app)
                            is HomeEntry.Shortcut -> shortcuts.start(entry.info)
                            null -> Unit
                        }
                    },
                    onMenu = { folderAction = it },
                )
            } ?: run { folder = null }
        }
        popup?.let { key ->
            val entry = items[key]
            LaunchedEffect(key) {
                val app = (entry as? HomeEntry.App)?.app
                offered.value =
                    if (app == null) {
                        emptyList()
                    } else {
                        withContext(Dispatchers.IO) { shortcuts.offered(app).map { shortcuts.keyOf(it) to it } }
                    }
            }
            DisposableEffect(key) { onDispose { offered.value = emptyList() } }
            HomeItemMenu(
                title = workspace.folders[key]?.name ?: entry?.label.orEmpty(),
                offered = offered.value,
                drag = drag,
                onDismiss = { popup = null },
                onShortcut = { info ->
                    popup = null
                    shortcuts.start(info)
                },
            ) {
                if (key in workspace.folders) {
                    HomeChoice("Open folder") {
                        popup = null
                        folder = key
                    }
                } else {
                    HomeChoice(HomeFolderGrouping.CREATE_ACTION) {
                        popup = null
                        groupSource = key
                    }
                }
                HomeChoice("Move", @DontMemoize { startKeyMove(key) })
                HomeChoice("Remove from Home") {
                    change(workspace.remove(page, key))
                    popup = null
                }
            }
        }
        if (widgetSheet && controller != null) {
            LaunchedEffect(Unit) {
                val providers = controller.providers()
                widgetOffers.value = withContext(Dispatchers.IO) { homeWidgetOffers(context, providers, ::spanOf) }
            }
            HomeWidgetSheet(widgetOffers.value, drag, onDismiss = { widgetSheet = false }, onAdd = @DontMemoize { addWidget(it) })
        }
        HomeDragGhost(drag, iconSize)
    }

    if (contentPicker) {
        HomeChoices("Add to Home", onDismiss = { contentPicker = false }) {
            HomeChoice("App shortcuts") {
                contentPicker = false
                appPicker = true
            }
            if (controller != null) {
                HomeChoice("Widgets") {
                    contentPicker = false
                    widgetSheet = true
                }
            }
            if (workspace.pages.size < LauncherWorkspace.MAX_PAGES) {
                HomeChoice("New page") {
                    change(workspace.createPage())
                    actions.selectPage(workspace.pages.size)
                    contentPicker = false
                }
            }
        }
    }
    if (appPicker) {
        HomeAppPicker(apps, slots, onDismiss = { appPicker = false }) {
            change(workspace.add(page, it, blocked))
            appPicker = false
        }
    }
    if (folderPicker) {
        folder?.let { workspace.folders[it] }?.let { value ->
            HomeAppPicker(apps, value.members, onDismiss = { folderPicker = false }) {
                folder?.let { id -> change(workspace.addToFolder(id, it)) }
                folderPicker = false
            }
        } ?: run { folderPicker = false }
    }
    folderAction?.let { key ->
        val id =
            folder ?: workspace.folders.entries
                .firstOrNull { key in it.value.members }
                ?.key
        val members = id?.let { workspace.folders[it]?.members }.orEmpty()
        val position = members.indexOf(key)
        HomeChoices(items[key]?.label ?: "Shortcut", onDismiss = { folderAction = null }) {
            if (id != null && position > 0) {
                HomeChoice("Move earlier") {
                    change(workspace.moveInFolder(id, key, -1))
                    folderAction = null
                }
            }
            if (id != null && position >= 0 && position < members.lastIndex) {
                HomeChoice("Move later") {
                    change(workspace.moveInFolder(id, key, 1))
                    folderAction = null
                }
            }
            if (id != null) {
                HomeChoice("Remove from folder") {
                    change(workspace.removeFromFolder(id, key))
                    folderAction = null
                }
            }
        }
    }
    widgetMenu?.let { id ->
        val spot = placed.firstOrNull { it.id == id }?.spot
        val others = placed.filter { it.id != id }.map { it.spot }

        fun resized(
            edge: HomeResizeEdge,
            cells: Int,
        ) {
            val next = spot?.let { HomeResize.resize(it, edge, cells, columns) }
            if (next != null && next != spot && HomeGrid.fits(next, columns, others)) saveSpot(id, next)
        }
        HomeChoices("Widget", onDismiss = { widgetMenu = null }) {
            if (spot != null) {
                HomeChoice("Wider", @DontMemoize { resized(HomeResizeEdge.Right, 1) })
                HomeChoice("Narrower", @DontMemoize { resized(HomeResizeEdge.Right, -1) })
                HomeChoice("Taller", @DontMemoize { resized(HomeResizeEdge.Bottom, 1) })
                HomeChoice("Shorter", @DontMemoize { resized(HomeResizeEdge.Bottom, -1) })
            }
            if (controller?.canReconfigure(id) == true) {
                HomeChoice("Widget settings") {
                    controller.reconfigure(id)
                    widgetMenu = null
                }
            }
            if (workspace.pages.size > 1) {
                HomeChoice("Move to Home page…") {
                    widgetMenu = null
                    moveWidget = id
                }
            }
            HomeChoice("Remove from Home") {
                controller?.remove(id)
                widgetMenu = null
            }
        }
    }
    moveWidget?.let { id ->
        HomeChoices("Move widget to…", onDismiss = { moveWidget = null }) {
            workspace.pages.indices.filter { it != page }.forEach { target ->
                HomeChoice("Home page ${target + 1}") {
                    controller?.moveToHomePage(id, target, workspace.pages.size)
                    moveWidget = null
                    actions.selectPage(target)
                }
            }
        }
    }
    groupSource?.let { source ->
        HomeChoices(HomeFolderGrouping.PICK_TITLE, onDismiss = { groupSource = null }) {
            slots.filter { it != source }.forEach { target ->
                val name = workspace.folders[target]?.name ?: items[target]?.label
                if (name != null) {
                    HomeChoice(
                        name,
                        @DontMemoize {
                            group(source, target)
                            groupSource = null
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeHint(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
    )
}

private const val MOVE_HINT = "Arrow keys pick a cell, or a side for another page. Enter drops it there; Back cancels."
private const val DEFAULT_CELL_DP = 80f

@Composable
private fun EmptyHomePage(
    addWidget: (() -> Unit)?,
    addShortcuts: () -> Unit,
) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (addWidget != null) HomeActionButton("Add widget", addWidget)
        Spacer(Modifier.height(8.dp))
        HomeActionButton("Add app shortcuts", addShortcuts)
    }
}

/**
 * A button drawn straight on Home. Over a wallpaper the accent text sank into the photo, so there it is white,
 * bold text on a dark translucent pill that reads over a bright sky as well as a dark one.
 */
@Composable
private fun HomeActionButton(
    label: String,
    onClick: () -> Unit,
) {
    val colors =
        if (LocalOverWallpaper.current) {
            ButtonDefaults.textButtonColors(
                containerColor = Color.Black.copy(alpha = WALLPAPER_PILL_ALPHA),
                contentColor = Color.White,
            )
        } else {
            ButtonDefaults.textButtonColors()
        }
    TextButton(onClick = onClick, colors = colors, modifier = Modifier.sableFocusRing()) {
        Text(label, fontWeight = FontWeight.SemiBold)
    }
}

private const val WALLPAPER_PILL_ALPHA = 0.5f

@Composable
internal fun LauncherHomeDock(
    page: Int,
    pages: Int,
    actions: LauncherHomeActions,
    preview: Boolean = false,
    focusedKey: String? = null,
    rememberFocus: (String) -> Unit = {},
) {
    val unread = rememberReferenceUnread()
    val status = rememberPlatformCapabilities().hubNotifications
    val context = LocalContext.current
    val (call, callBridge) = rememberDockCall(enabled = !preview)
    val accent = MaterialTheme.colorScheme.primary
    val openApps by rememberUpdatedState(actions.allApps)
    val drawerFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        if (focusedKey == DRAWER_FOCUS) runCatching { drawerFocus.requestFocus() }
    }
    Row(
        Modifier
            .fillMaxWidth()
            .testTag("launcher-dock")
            .background(
                MaterialTheme.colorScheme.surface
                    .copy(alpha = 0.94f)
                    .overBackground(LocalHomeBackground.current),
            ).pointerInput(preview) {
                if (preview) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val minimum = viewConfiguration.touchSlop * 2
                    var opened = false
                    do {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        val dx = change.position.x - down.position.x
                        val dy = change.position.y - down.position.y
                        if (!opened && -dy >= minimum && -dy > abs(dx)) {
                            opened = true
                            openApps()
                        }
                        if (opened) change.consume()
                    } while (change.pressed)
                }
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val hubLabel =
            when {
                status != CapabilityStatus.Ready -> "Hub · notification access unavailable"
                unread > 0 -> "Hub · $unread new"
                else -> "Hub · no new notifications"
            }
        DockButton(
            hubLabel,
            "mail",
            actions.hub.takeUnless { preview },
            actions.peek,
            tint = if (status == CapabilityStatus.Ready) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline,
            star = unread > 0 && !preview,
            modifier = Modifier.weight(1f),
        )
        DockButton(
            call.green.label,
            "phone",
            actions.intent.takeUnless { preview }?.let { start ->
                {
                    when (call.green) {
                        GreenPhoneAction.Answer -> {
                            if (!callBridge.perform(CompanionPackages.ANSWER)) callBridge.showCall(start)
                        }

                        GreenPhoneAction.ReturnToCall -> {
                            callBridge.showCall(start)
                        }

                        GreenPhoneAction.OpenDialer -> {
                            val intent = Intent(Intent.ACTION_DIAL)
                            val telecom = context.getSystemService(android.telecom.TelecomManager::class.java)
                            val dialer = telecom?.defaultDialerPackage
                            val explicit = dialer?.let { Intent(intent).setPackage(it) }
                            start(explicit?.takeIf { it.resolveActivity(context.packageManager) != null } ?: intent)
                        }
                    }
                }
            },
            // Brighter green over a wallpaper, where the darker call green sinks into the photo.
            tint = if (LocalOverWallpaper.current) Color(0xFF4CD07D) else Color(0xFF318955),
            modifier = Modifier.weight(1f),
        )
        Column(
            Modifier
                .weight(DRAWER_WEIGHT)
                .heightIn(min = DOCK_HEIGHT)
                .focusRequester(drawerFocus)
                .onFocusChanged { if (it.isFocused) rememberFocus(DRAWER_FOCUS) }
                .sableFocusRing()
                .clickable(enabled = !preview, onClick = actions.allApps)
                .semantics { contentDescription = "All apps, Home page ${page + 1} of $pages" },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            LineIcon(listOf("M7 14l5 -5l5 5"), Modifier.size(26.dp), MaterialTheme.colorScheme.onSurface)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                repeat(pages) { index ->
                    Box(
                        Modifier
                            .size(width = if (index == page) 14.dp else 5.dp, height = 5.dp)
                            .background(
                                if (index == page) accent else MaterialTheme.colorScheme.outline,
                                RoundedCornerShape(2.dp),
                            ).semantics { selected = index == page },
                    )
                }
            }
        }
        DockButton(
            call.end.label,
            "phone-off",
            call.end.method
                ?.takeUnless { preview }
                ?.let { method -> { callBridge.perform(method) } },
            tint = if (call.endEnabled) Color(0xFFD5453B) else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        DockButton(
            "Camera",
            "camera",
            actions.intent.takeUnless { preview }?.let { start ->
                { start(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)) }
            },
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun DockButton(
    label: String,
    icon: String,
    click: (() -> Unit)?,
    longClick: (() -> Unit)? = null,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    star: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val control =
        modifier.heightIn(min = DOCK_HEIGHT).semantics {
            contentDescription = label
            if (click == null) disabled()
        }
    Box(
        if (click == null) control else control.sableFocusRing().combinedClickable(onClick = click, onLongClick = longClick),
        contentAlignment = Alignment.Center,
    ) {
        LineIcon(
            when (icon) {
                "phone" -> LineIconPaths.PHONE
                "phone-off" -> LineIconPaths.END_CALL
                else -> TablerGlyphPaths.BY_NAME.getValue(icon)
            },
            Modifier.size(DOCK_ICON),
            if (click == null) tint.copy(alpha = 0.38f) else tint,
        )
        if (star) BbUnreadStar(Modifier.align(Alignment.TopEnd).padding(top = 8.dp, end = 10.dp))
    }
}

private const val DRAWER_FOCUS = "drawer"

// The bottom bar: larger targets and icons than Android's 48 dp minimum. The buttons share the width, so the bar
// always fits, even on a narrow square screen.
private val DOCK_HEIGHT = 60.dp
private const val DRAWER_WEIGHT = 1.4f
private val DOCK_ICON = 30.dp
