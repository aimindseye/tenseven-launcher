package io.github.aimindseye.tenseven.ui

import android.appwidget.AppWidgetProviderInfo
import android.content.Intent
import android.provider.MediaStore
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.aimindseye.tenseven.design.sableFocusRing
import io.github.aimindseye.tenseven.model.AppEntry
import io.github.aimindseye.tenseven.model.CompanionPackages
import io.github.aimindseye.tenseven.model.GreenPhoneAction
import io.github.aimindseye.tenseven.model.HomeDrop
import io.github.aimindseye.tenseven.model.HomeDropTarget
import io.github.aimindseye.tenseven.model.HomeFolderGrouping
import io.github.aimindseye.tenseven.model.HomeShortcutPlacement
import io.github.aimindseye.tenseven.model.LauncherWorkspace
import io.github.aimindseye.tenseven.model.TablerGlyphPaths
import io.github.aimindseye.tenseven.model.stableKey
import io.github.aimindseye.tenseven.platform.CapabilityStatus
import io.github.aimindseye.tenseven.platform.StartStateRepository
import io.github.aimindseye.tenseven.platform.WidgetHostController
import io.github.aimindseye.tenseven.platform.WidgetHostStore
import io.github.aimindseye.tenseven.platform.WidgetTarget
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
) {
    val context = LocalContext.current
    val widgetStore = remember(context) { WidgetHostStore(context) }
    val appMap = remember(apps) { apps.associateBy { it.stableKey() } }
    val slots = workspace.pages[page]
    val controller = widgets.controller
    val widgetIds =
        widgets.homeIds.filter { widgetStore.page(it).coerceIn(workspace.pages.indices) == page } +
            widgets.legacyIds.filter { page == minOf(1, workspace.pages.lastIndex) }
    var editing by rememberSaveable { mutableStateOf(initialEditing) }
    var contentPicker by remember { mutableStateOf(false) }
    var appPicker by remember { mutableStateOf(false) }
    var widgetPicker by remember { mutableStateOf<List<AppWidgetProviderInfo>?>(null) }
    var folder by rememberSaveable { mutableStateOf<String?>(null) }
    var shortcutMenu by remember { mutableStateOf<String?>(null) }
    var groupSource by remember { mutableStateOf<String?>(null) }
    var moveWidget by remember { mutableStateOf<Int?>(null) }
    val drag = remember { HomeDragState() }

    fun group(
        source: String,
        target: String,
    ) {
        val id = "folder:" + UUID.randomUUID()
        val grouped = workspace.group(page, source, target, id)
        if (grouped == workspace) return
        actions.change(grouped)
        // Open the folder straight away: it shows both apps and lets the person name it.
        folder = HomeFolderGrouping.opened(grouped, target, id)
    }

    fun drop(
        key: String,
        target: HomeDropTarget,
    ) {
        when (target) {
            is HomeDropTarget.Folder -> {
                group(key, target.key)
            }

            is HomeDropTarget.Cell -> {
                actions.change(workspace.move(page, key, page, target.index))
            }

            HomeDropTarget.Remove -> {
                actions.change(workspace.remove(page, key))
            }

            is HomeDropTarget.Page -> {
                val to = if (target.forward) page + 1 else page - 1
                val pages = if (to > workspace.pages.lastIndex) workspace.createPage() else workspace
                if (to in pages.pages.indices) {
                    actions.change(pages.move(page, key, to, pages.firstFreeCell(to)))
                    actions.selectPage(to)
                }
            }
        }
    }

    BackHandler(enabled = editing && !contentPicker && folder == null) {
        editing = false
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
    Box(Modifier.fillMaxSize()) {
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
            val shownWidgets = if (controller != null) widgetIds.distinct() else emptyList()
            BoxWithConstraints(
                Modifier
                    .weight(
                        1f,
                    ).fillMaxWidth()
                    .onGloballyPositioned { drag.area = it.boundsInRoot() }
                    .pointerInput(actions.doubleTapLock) {
                        detectTapGestures(
                            onLongPress = { editing = true },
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
                        if (HomeShortcutPlacement.atBottom(shownWidgets.size, emptyPage && !editing)) {
                            Arrangement.Bottom
                        } else {
                            Arrangement.Top
                        },
                ) {
                    if (controller != null) {
                        for (id in shownWidgets) {
                            androidx.compose.runtime.key(id) {
                                WidgetItem(
                                    controller,
                                    id,
                                    editing,
                                    onMovePage = if (workspace.pages.size > 1) ({ moveWidget = id }) else null,
                                )
                            }
                        }
                    }
                    if (emptyPage && !editing) {
                        EmptyHomePage(
                            addWidget = controller?.let { host -> { widgetPicker = host.providers() } },
                            addShortcuts = { appPicker = true },
                        )
                    }
                    HomeShortcuts(
                        slots = slots.map { if (it in workspace.folders || it in appMap) it else LauncherWorkspace.GAP },
                        workspace = workspace,
                        editing = editing,
                        drag = drag,
                        hasPageBefore = page > 0,
                        apps = appMap,
                        columns = columns,
                        iconSize = iconSize,
                        labels = labels,
                        focusedKey = focusedKey,
                        rememberFocus = rememberFocus,
                        onActivate = { key ->
                            when {
                                key in workspace.folders -> folder = key
                                editing -> shortcutMenu = key
                                else -> appMap[key]?.let(actions.launch)
                            }
                        },
                        onMenu = { shortcutMenu = it },
                        onLift = {},
                        onDrop = ::drop,
                    )
                }
                HomeDragOverlay(drag, workspace, appMap, iconSize, page, workspace.pages.size)
            }
            if (editing) {
                Text(
                    HomeFolderGrouping.EDIT_HINT,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                )
                // Over a wallpaper the accent-coloured buttons sank into the photo: white, bold text there instead.
                val editColors =
                    if (LocalOverWallpaper.current) {
                        androidx.compose.material3.ButtonDefaults
                            .textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface)
                    } else {
                        androidx.compose.material3.ButtonDefaults
                            .textButtonColors()
                    }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    listOf(
                        "Add" to { contentPicker = true },
                        "Wallpaper" to actions.wallpaper,
                        "Settings" to actions.settings,
                        "Done" to { editing = false },
                    ).forEach { (label, click) ->
                        TextButton(onClick = click, colors = editColors, modifier = Modifier.sableFocusRing()) {
                            Text(label, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                        }
                    }
                }
            }
            LauncherHomeDock(page, workspace.pages.size, actions, focusedKey = focusedKey, rememberFocus = rememberFocus)
        }
        // Over the date, never over the shortcuts: lifting a top-row icon must not land on Remove by accident.
        HomeRemoveBar(drag, Modifier.align(Alignment.TopCenter))
    }

    if (contentPicker) {
        HomeChoices("Add to Home", onDismiss = { contentPicker = false }) {
            HomeChoice("App shortcuts") {
                contentPicker = false
                appPicker = true
            }
            if (controller != null) {
                HomeChoice("Android widget") {
                    contentPicker = false
                    widgetPicker = controller.providers()
                }
            }
            if (workspace.pages.size < LauncherWorkspace.MAX_PAGES) {
                HomeChoice("New page") {
                    actions.change(workspace.createPage())
                    actions.selectPage(workspace.pages.size)
                    contentPicker = false
                }
            }
        }
    }
    if (appPicker) {
        HomeAppPicker(apps, slots, onDismiss = { appPicker = false }) {
            actions.change(workspace.add(page, it))
            appPicker = false
        }
    }
    widgetPicker?.let { providers ->
        WidgetPicker(providers, onPick = {
            widgetPicker = null
            controller?.begin(it, WidgetTarget.HOME, page)
        }, onDismiss = { widgetPicker = null })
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
    folder?.let { id ->
        workspace.folders[id]?.let { value ->
            HomeFolderDialog(value, apps, onDismiss = { folder = null }, onRename = {
                actions.change(workspace.rename(id, it))
            }, onAdd = {
                actions.change(workspace.addToFolder(id, it))
            }, onRemove = {
                actions.change(workspace.removeFromFolder(id, it))
            }, onMove = { key, delta ->
                actions.change(workspace.moveInFolder(id, key, delta))
            }, onLaunch = actions.launch)
        }
    }
    shortcutMenu?.let { key ->
        HomeChoices(workspace.folders[key]?.name ?: appMap[key]?.label.orEmpty(), onDismiss = { shortcutMenu = null }) {
            if (key !in workspace.folders) {
                HomeChoice(HomeFolderGrouping.CREATE_ACTION) {
                    shortcutMenu = null
                    groupSource = key
                }
            } else {
                HomeChoice("Edit folder") {
                    shortcutMenu = null
                    folder = key
                }
            }
            HomeChoice("Remove from Home") {
                actions.change(workspace.remove(page, key))
                shortcutMenu = null
            }
        }
    }
    groupSource?.let { source ->
        HomeChoices(HomeFolderGrouping.PICK_TITLE, onDismiss = { groupSource = null }) {
            slots.filter { it != source }.forEach { target ->
                val name = workspace.folders[target]?.name ?: appMap[target]?.label
                if (name != null) {
                    HomeChoice(name) {
                        group(source, target)
                        groupSource = null
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyHomePage(
    addWidget: (() -> Unit)?,
    addShortcuts: () -> Unit,
) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (addWidget != null) HomeChoice("Add widget", addWidget)
        HomeChoice("Add app shortcuts", addShortcuts)
    }
}

@Suppress("LongParameterList", "LongMethod", "CyclomaticComplexMethod")
@Composable
private fun HomeShortcuts(
    slots: List<String>,
    workspace: LauncherWorkspace,
    editing: Boolean,
    drag: HomeDragState,
    hasPageBefore: Boolean,
    apps: Map<String, AppEntry>,
    columns: Int,
    iconSize: Int,
    labels: Boolean,
    focusedKey: String?,
    rememberFocus: (String) -> Unit,
    onActivate: (String) -> Unit,
    onMenu: (String) -> Unit,
    onLift: () -> Unit,
    onDrop: (String, HomeDropTarget) -> Unit,
) {
    val focus = remember { mutableMapOf<String, FocusRequester>() }
    val showMenu by rememberUpdatedState(onMenu)
    val drop by rememberUpdatedState(onDrop)
    val lift by rememberUpdatedState(onLift)
    val current by rememberUpdatedState(slots)
    val folders by rememberUpdatedState(workspace.folders)
    val before by rememberUpdatedState(hasPageBefore)
    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    val edgePx = with(androidx.compose.ui.platform.LocalDensity.current) { HOME_DRAG_EDGE.toPx() }
    val accent = MaterialTheme.colorScheme.primary
    val outline = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
    LaunchedEffect(Unit) { focus[focusedKey]?.let { runCatching { it.requestFocus() } } }
    // Every cell of the last row is a real cell, and Edit Home adds one empty row, so there is always somewhere to drop.
    // Lifting a shortcut changes no layout: the icons must not jump away from the finger.
    val showGrid = editing || drag.key != null
    val rows = (slots.size + columns - 1) / columns + if (editing) 1 else 0
    val count = maxOf(rows, 1) * columns
    (0 until count).chunked(columns).forEach { row ->
        Row(Modifier.fillMaxWidth()) {
            for (index in row) {
                val key = slots.getOrNull(index)?.takeIf { it != LauncherWorkspace.GAP }
                androidx.compose.runtime.key(key ?: "cell#$index") {
                    val folder = key?.let { workspace.folders[it] }
                    val app = key?.let { apps[it] }
                    var origin by remember { mutableStateOf(Offset.Zero) }
                    DisposableEffect(index) { onDispose { drag.cells.remove(index) } }
                    DisposableEffect(key) { onDispose { key?.let(focus::remove) } }
                    val target = drag.target
                    val ring =
                        when {
                            key != null && target == HomeDropTarget.Folder(key) -> accent
                            drag.key != null && target == HomeDropTarget.Cell(index) -> accent
                            showGrid && key == null -> outline
                            else -> Color.Transparent
                        }
                    val cell =
                        Modifier
                            .weight(1f)
                            .heightIn(min = 72.dp)
                            .onGloballyPositioned { coordinates ->
                                origin = coordinates.positionInRoot()
                                drag.cells[index] = coordinates.boundsInRoot()
                            }.border(if (ring == outline) 1.dp else 2.dp, ring, RoundedCornerShape(8.dp))
                    if (key == null) {
                        Box(cell)
                    } else {
                        val menu = { showMenu(key) }
                        Column(
                            cell
                                .graphicsLayer { alpha = if (drag.key == key) 0.3f else 1f }
                                .focusRequester(focus.getOrPut(key) { FocusRequester() })
                                .onFocusChanged { if (it.isFocused) rememberFocus(key) }
                                .homeMenuKey(menu)
                                .sableFocusRing()
                                .combinedClickable(onClick = { onActivate(key) })
                                .pointerInput(key) {
                                    var moved = false

                                    fun reset() {
                                        drag.key = null
                                        drag.target = null
                                        drag.pendingEdge = null
                                    }
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = { at ->
                                            moved = false
                                            drag.key = key
                                            drag.finger = origin + at
                                            drag.target = null
                                            haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                                            lift()
                                        },
                                        onDragEnd = {
                                            val landing = drag.target
                                            reset()
                                            when {
                                                !moved -> showMenu(key)
                                                landing != null -> drop(key, landing)
                                            }
                                        },
                                        onDragCancel = ::reset,
                                    ) { change, _ ->
                                        change.consume()
                                        moved = true
                                        drag.finger = origin + change.position

                                        fun targetAt(edge: Float) =
                                            HomeDrop.target(
                                                dragged = key,
                                                draggedIsApp = key !in folders,
                                                finger = drag.finger,
                                                cells = drag.cells,
                                                occupant = { cell -> current.getOrNull(cell)?.takeIf { it != LauncherWorkspace.GAP } },
                                                remove = drag.remove,
                                                area = drag.area,
                                                edge = edge,
                                                hasPageBefore = before,
                                            )
                                        // A side edge counts only after the finger rests there (HomeDragOverlay's timer),
                                        // so a shortcut in the outer column can be moved without flipping the page.
                                        val edgeHit = targetAt(edgePx) as? HomeDropTarget.Page
                                        drag.pendingEdge = edgeHit
                                        val next = if (edgeHit != null && drag.target == edgeHit) edgeHit else targetAt(0f)
                                        if (next != drag.target && next != null) {
                                            haptics.performHapticFeedback(
                                                androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove,
                                            )
                                        }
                                        drag.target = next
                                    }
                                }.semantics { contentDescription = folder?.name ?: app?.label.orEmpty() }
                                .padding(4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            if (folder != null) {
                                HomeFolderMark(folder.members.mapNotNull(apps::get).take(4), iconSize)
                            } else if (app != null) {
                                AppMark(app, iconSize)
                            }
                            if (labels || folder != null) {
                                Text(
                                    folder?.name ?: app?.label.orEmpty(),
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
            repeat(columns - row.size) { Box(Modifier.weight(1f)) }
        }
    }
}

@Composable
internal fun HomeFolderMark(
    apps: List<AppEntry>,
    size: Int,
) {
    if (apps.isEmpty()) {
        FolderGlyph(size)
        return
    }
    Box(
        Modifier.size(size.dp).background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(6.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            apps.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    row.forEach { AppMark(it, (size - 6) / 2) }
                }
            }
        }
    }
}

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
