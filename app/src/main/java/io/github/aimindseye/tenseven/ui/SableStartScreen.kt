package io.github.aimindseye.tenseven.ui

import android.content.Intent
import android.graphics.Bitmap
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import io.github.aimindseye.tenseven.HubSettingsActivity
import io.github.aimindseye.tenseven.LauncherSettingsActivity
import io.github.aimindseye.tenseven.design.SableAppearance
import io.github.aimindseye.tenseven.design.SableFocusMemory
import io.github.aimindseye.tenseven.design.SableRefreshableSurface
import io.github.aimindseye.tenseven.model.AppEntry
import io.github.aimindseye.tenseven.model.AppGrid
import io.github.aimindseye.tenseven.model.AppProfiles
import io.github.aimindseye.tenseven.model.Bb7IconSize
import io.github.aimindseye.tenseven.model.GlanceWidgets
import io.github.aimindseye.tenseven.model.GridColumns
import io.github.aimindseye.tenseven.model.HomeApps
import io.github.aimindseye.tenseven.model.HomeEntry
import io.github.aimindseye.tenseven.model.HomeLayout
import io.github.aimindseye.tenseven.model.HomeProfile
import io.github.aimindseye.tenseven.model.HomeProfileSwitch
import io.github.aimindseye.tenseven.model.HomeViewport
import io.github.aimindseye.tenseven.model.HubFilter
import io.github.aimindseye.tenseven.model.QuickBar
import io.github.aimindseye.tenseven.model.StartPages
import io.github.aimindseye.tenseven.model.hasApp
import io.github.aimindseye.tenseven.model.inLauncherUser
import io.github.aimindseye.tenseven.model.stableKey
import io.github.aimindseye.tenseven.model.toggleOnHome
import io.github.aimindseye.tenseven.platform.CapabilityStatus
import io.github.aimindseye.tenseven.platform.LetterShortcutRepository
import io.github.aimindseye.tenseven.platform.LiveSurfaceRepository
import io.github.aimindseye.tenseven.platform.SpeedDialRepository
import io.github.aimindseye.tenseven.platform.StartStateRepository
import io.github.aimindseye.tenseven.platform.WidgetHostController
import kotlinx.coroutines.launch

@Suppress("CyclomaticComplexMethod", "LongMethod", "LongParameterList")
@Composable
fun SableStartScreen(
    apps: List<AppEntry>,
    liveSurfaceRepository: LiveSurfaceRepository,
    appearance: SableAppearance = SableAppearance(),
    refreshGeneration: Int = 0,
    homeGeneration: Int = 0,
    backGeneration: Int = 0,
    initialScreen: String = "start",
    onCanNavigateBackChanged: (Boolean) -> Unit = {},
    /** Back from the Hub or an app page is about to slide to the home page. */
    onBackToHomePage: () -> Unit = {},
    /** A visit from the BlackBerry 7 home: its Home page stays empty so the BlackBerry 10 cards never flash. */
    blankHomePage: Boolean = false,
    /** Start tiles chosen before Home became an ordered list; seeds the grid order with [initialHomeApps]. */
    initialStartTileKeys: Set<String>? = null,
    /** The three-page Home apps; they lead the app grid until the user orders it. */
    initialHomeApps: List<String>? = null,
    initialGridOrder: List<String>? = null,
    onGridOrderChanged: (List<String>?) -> Unit = {},
    initialQuickBar: List<String>? = null,
    onQuickBarChanged: (List<String>?) -> Unit = {},
    initialGlanceWidgets: List<String>? = null,
    /** Launcher Settings: whether typing on Home starts a search. */
    typeToSearch: Boolean = true,
    widgetsPage: Boolean = false,
    widgetsController: WidgetHostController? = null,
    widgetIds: List<Int> = emptyList(),
    homeWidgetIds: List<Int> = emptyList(),
    wallpaperBehind: Boolean = false,
    widgetsGeneration: Int = 0,
    showIconLabels: Boolean = true,
    gridColumnsSetting: Int = GridColumns.AUTO,
    gridIconSize: Bb7IconSize = Bb7IconSize.DEFAULT,
    onGlanceWidgetsChanged: (List<String>?) -> Unit = {},
    initialHiddenHomeSections: Set<String>? = null,
    onHiddenHomeSectionsChanged: (Set<String>?) -> Unit = {},
    framesState: io.github.aimindseye.tenseven.frames.FramesState =
        io.github.aimindseye.tenseven.frames
            .FramesState(),
    frameSnapshot: (io.github.aimindseye.tenseven.frames.FrameItem, Long) -> Bitmap? = { _, _ -> null },
    onResumeFrame: (io.github.aimindseye.tenseven.frames.FrameItem) -> Unit = {},
    onCloseFrame: (io.github.aimindseye.tenseven.frames.FrameItem) -> Unit = {},
    /** The Menu key's application menu on Start (a list of title and action pairs). */
    onOpenMenu: (List<Pair<String, () -> Unit>>) -> Unit = {},
    onOpenWallpaper: () -> Unit = {},
    onAllowUsageAccess: () -> Unit = {},
    onAppearanceChanged: (SableAppearance) -> Unit = {},
    onResetAppearance: () -> Unit = {},
    onLaunchApp: (AppEntry) -> Boolean,
    onOpenSystemSettings: () -> Unit,
    onOpenAppInfo: (AppEntry) -> Unit,
    onRequestLivePermissions: () -> Unit,
    onRefreshLive: () -> Unit,
    onOpenNotificationSettings: (AppEntry) -> Unit = onOpenAppInfo,
    onUninstallApp: (AppEntry) -> Unit = {},
    onStartIntent: (Intent) -> Unit = {},
    /** null: no private space on this device; true: locked; false: unlocked. */
    privateSpaceLocked: Boolean? = null,
    onTogglePrivateSpace: () -> Unit = {},
    workProfilePaused: Boolean? = null,
    onToggleWorkProfile: () -> Unit = {},
    onDoubleTapEmpty: (() -> Unit)? = null,
    /** Counts up for each "show the Hub page" request (org.sableos.start.action.SHOW_HUB). */
    hubGeneration: Int = 0,
    /** The tab that request asked for ([HubFilter] by name), or null for All. */
    hubRequestFilter: String? = null,
    /** The Contacts tab asks for READ_CONTACTS; the activity bumps [refreshGeneration] after. */
    onRequestContactsPermission: () -> Unit = {},
    /** Phone's speed dial: holding an assigned letter on Home calls it (null: no speed dial). */
    speedDial: SpeedDialRepository? = null,
    /** The apps held on a letter on Home; Peek ("More actions") sets and clears them. */
    letterShortcuts: LetterShortcutRepository? = null,
    launcherWorkspace: StartStateRepository? = null,
) {
    val redesigned = launcherWorkspace != null
    var homePage by rememberSaveable { mutableStateOf(0) }
    var homeFocus by rememberSaveable { mutableStateOf<String?>(null) }
    val workspaceState = rememberSaveableStateHolder()
    var editWorkspace by remember { mutableStateOf(0) }
    // One drag for Home and All Apps, so an app held in All Apps can be carried over and dropped on Home.
    val homeDrag = remember { HomeDragState() }
    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    val workspace =
        launcherWorkspace?.let {
            rememberLauncherWorkspace(
                it,
                apps.filterNot { app ->
                    app.profileLabel == PROFILE_PRIVATE_LABEL
                },
            )
        }
    val actualHomePage = homePage.coerceIn(workspace?.pages?.indices ?: 0..0)
    var shortcutVersion by remember { mutableStateOf(0) }
    val speedDialLetters by
        produceState(emptySet<Char>(), refreshGeneration, speedDial, shortcutVersion) {
            value = speedDial?.assignedLetters() ?: emptySet()
        }
    var hubPeek by remember { mutableStateOf(false) }
    var destination by remember(initialScreen) {
        mutableStateOf(destinationFor(if (redesigned && initialScreen == "home") "start" else initialScreen))
    }
    var returnDestination by remember { mutableStateOf(SableStartDestination.Start) }
    var selectedApp by remember { mutableStateOf<AppEntry?>(null) }
    var savedGridOrder by remember(initialGridOrder) { mutableStateOf(initialGridOrder) }
    var recentKeys by remember { mutableStateOf<List<String>>(emptyList()) }
    // Text typed on Start before Command/Search opened (type-to-launch).
    var searchSeed by remember { mutableStateOf("") }
    var quickBarTokens by remember(initialQuickBar) {
        mutableStateOf(QuickBar.normalize(initialQuickBar))
    }
    var glanceWidgets by remember(initialGlanceWidgets) {
        mutableStateOf(GlanceWidgets.normalize(initialGlanceWidgets))
    }
    var hiddenSections by remember(initialHiddenHomeSections) {
        mutableStateOf(HomeLayout.normalizeHidden(initialHiddenHomeSections))
    }
    var hubFilter by remember { mutableStateOf(HubFilter.All) }
    var editBackGeneration by remember { mutableStateOf(0) }
    // Survives Peek / App info / Search round trips (FOCUS_RESTORATION=REQUIRED).
    val focusMemory = remember { SableFocusMemory() }
    val (liveSnapshot, liveRefreshing) =
        rememberLiveSurface(liveSurfaceRepository, refreshGeneration, homeGeneration)

    val appByKey = apps.associateBy { it.stableKey() }
    // The grid holds every app except Private Space ones, which stay in All Apps behind its lock.
    val gridCandidates = apps.filterNot { it.profileLabel == PROFILE_PRIVATE_LABEL }
    // Personal | Work under the date on Home: the work profile's apps, read from this launcher's own inventory.
    var homeProfile by rememberSaveable { mutableStateOf(HomeProfile.Personal) }
    val workApps =
        remember(apps) {
            HomeProfileSwitch.workApps(gridCandidates, { it.profileLabel }, { it.label }, { it.stableKey() })
        }
    val (workIcons, workManager) = remember(workApps) { HomeProfileSwitch.split(workApps) { it.component.packageName } }
    val shownProfile = if (redesigned) HomeProfileSwitch.shown(homeProfile, workApps.size) else HomeProfile.Personal
    val drawerProfile = shownProfile.takeIf { redesigned && HomeProfileSwitch.visible(workApps.size) }
    val workPausable = shownProfile == HomeProfile.Work && workProfilePaused == false
    val homeContext = LocalContext.current
    val defaultHomeKeys = remember(apps) { defaultHomeApps(apps, homeContext).map { it.stableKey() } }
    val gridKeys =
        AppGrid.resolve(
            saved = savedGridOrder,
            preferredFirst = HomeApps.resolve(initialHomeApps, initialStartTileKeys, defaultHomeKeys),
            installed = gridCandidates.map { it.stableKey() },
        )
    val gridApps = gridKeys.mapNotNull(appByKey::get)
    val gridLabels = gridApps.mapTo(HashSet()) { it.label }
    val quickSlots =
        quickBarTokens.mapNotNull { token ->
            resolveQuickSlot(token, apps, appByKey)
        }
    val fontScale = androidx.compose.ui.platform.LocalDensity.current.fontScale
    val gridColumns = HomeViewport.columns(startGridWidthDp(), gridColumnsSetting, fontScale)
    val gridIconScale = AppGrid.iconScale(gridIconSize)
    val shortcutIconSize = (HOME_SHORTCUT_ICON_DP * gridIconScale).toInt()
    val gridRows = HomeViewport.rows(startGridHeightDp(), (GRID_CELL_MIN_DP * gridIconScale).toInt(), fontScale)
    val gridPerPage = AppGrid.perPage(gridRows, gridColumns)
    val gridPages = AppGrid.pageCount(gridApps.size, gridPerPage)
    // The Widgets page, when kept on, is one page left of Hub: every pager index is the page's own number plus lead.
    val lead = if (widgetsPage && !redesigned) 1 else 0
    val pageCount = if (redesigned) StartPages.HOME + 1 else StartPages.count(gridPages) + lead

    val startPager =
        rememberPagerState(
            initialPage =
                (StartPages.forScreen(initialScreen).let { if (it < 0 && lead == 0) StartPages.HOME else it } + lead)
                    .coerceIn(0, pageCount - 1),
        ) { pageCount }
    val currentPage = startPager.currentPage - lead
    val settledPage = startPager.settledPage - lead
    val pagerScope = rememberCoroutineScope()

    fun movePage(delta: Int) {
        if (redesigned && currentPage == StartPages.HOME && workspace != null) {
            homePage = (actualHomePage + delta).coerceIn(workspace.pages.indices)
            return
        }
        val target = (startPager.currentPage + delta).coerceIn(0, pageCount - 1)
        pagerScope.launch { startPager.animateScrollToPage(target) }
    }

    fun showPage(page: Int) {
        destination = SableStartDestination.Start
        pagerScope.launch { startPager.animateScrollToPage(page + lead) }
    }

    fun launchApp(entry: AppEntry) {
        if (
            entry.component.className == io.github.aimindseye.tenseven.SableStartActivity::class.java.name ||
            entry.component.className == "io.github.aimindseye.tenseven.LauncherEntry"
        ) {
            if (redesigned) {
                onStartIntent(Intent(homeContext, LauncherSettingsActivity::class.java))
            } else {
                showPage(StartPages.HOME)
            }
            return
        }
        if (onLaunchApp(entry)) {
            val key = entry.stableKey()
            recentKeys =
                (listOf(key) + recentKeys.filterNot { it == key })
                    .take(MAX_SESSION_RECENTS)
        }
    }

    fun editHome() {
        if (redesigned) {
            showPage(StartPages.HOME)
            editWorkspace += 1
        } else {
            destination = SableStartDestination.EditHome
        }
    }

    fun openNotificationApp(packageName: String) {
        apps.firstOrNull { it.inLauncherUser && it.component.packageName == packageName }?.let(::launchApp)
    }

    fun secondInstance(entry: AppEntry): AppEntry? =
        AppProfiles.secondInstance(
            app = entry,
            apps = apps,
            componentOf = { it.component.flattenToString() },
            profileOf = { it.profileLabel },
        )

    /** Shift+Enter: the Dual copy (or the personal app of a Dual copy); the app itself when it has none. */
    fun launchSecond(entry: AppEntry) = launchApp(secondInstance(entry) ?: entry)

    fun setGridOrder(next: List<String>) {
        savedGridOrder = next
        onGridOrderChanged(next)
    }

    fun openPeek(
        entry: AppEntry,
        from: SableStartDestination,
    ) {
        selectedApp = entry
        returnDestination = from
        destination = SableStartDestination.Peek
    }

    fun openSearch(
        from: SableStartDestination,
        seed: String = "",
    ) {
        searchSeed = seed
        returnDestination = from
        destination = SableStartDestination.Search
    }

    fun navigateBack() {
        destination = backDestination(destination, returnDestination)
    }

    val settingsContext = LocalContext.current

    /** The Hub's settings: the notification access step of Setup. */
    fun openHubSettings() {
        onStartIntent(Intent(settingsContext, HubSettingsActivity::class.java))
    }

    fun showHub(filter: HubFilter) {
        hubFilter = filter
        showPage(StartPages.HUB)
    }

    fun activateSlot(slot: QuickSlot) =
        activateQuickSlot(
            slot,
            QuickSlotActions(
                command = { openSearch(SableStartDestination.Start) },
                apps = { destination = SableStartDestination.Apps },
                hub = { showHub(HubFilter.All) },
                camera = { onStartIntent(Intent(android.provider.MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)) },
                launch = { launchApp(it) },
            ),
        )

    fun resumeFrame(frame: io.github.aimindseye.tenseven.frames.FrameItem) {
        onResumeFrame(frame)
    }

    LaunchedEffect(homeGeneration) {
        if (homeGeneration > 0) {
            destination = SableStartDestination.Start
            returnDestination = SableStartDestination.Start
            selectedApp = null
            hubPeek = false
            homePage = 0
            startPager.animateScrollToPage(StartPages.HOME + lead)
        }
    }

    LaunchedEffect(hubGeneration) {
        if (hubGeneration > 0) {
            destination = SableStartDestination.Start
            selectedApp = null
            hubFilter = HubFilter.fromName(hubRequestFilter) ?: HubFilter.All
            startPager.animateScrollToPage(StartPages.HUB + lead)
        }
    }

    LaunchedEffect(widgetsGeneration) {
        if (widgetsGeneration > 0 && lead > 0) {
            destination = SableStartDestination.Start
            selectedApp = null
            startPager.animateScrollToPage(StartPages.WIDGETS + lead)
        }
    }

    LaunchedEffect(backGeneration) {
        if (backGeneration > 0) {
            when {
                hubPeek -> {
                    hubPeek = false
                }

                // Edit Home decides: cancel the item being moved, else leave without saving.
                destination == SableStartDestination.EditHome -> {
                    editBackGeneration += 1
                }

                destination != SableStartDestination.Start -> {
                    navigateBack()
                }

                // Back on the Work view of Home returns to Personal.
                currentPage == StartPages.HOME && HomeProfileSwitch.back(shownProfile) != null -> {
                    homeProfile = HomeProfile.Personal
                }

                // Back on Hub or an app grid page returns to Active Frames.
                currentPage != StartPages.HOME -> {
                    onBackToHomePage()
                    startPager.animateScrollToPage(StartPages.HOME + lead)
                }
            }
        }
    }

    LaunchedEffect(destination, currentPage, hubPeek, shownProfile) {
        val offStart = destination != SableStartDestination.Start || currentPage != StartPages.HOME
        onCanNavigateBackChanged(offStart || hubPeek || shownProfile == HomeProfile.Work)
    }

    LaunchedEffect(settledPage) {
        if (settledPage == StartPages.HUB) onRefreshLive()
    }

    SableThemeWithWidgets(
        appearance,
        widgetsController,
        homeWidgetIds,
        if (wallpaperBehind) HomeBackground.Wallpaper else HomeBackground.Solid,
    ) {
        // Home, Hub and app grid must use the same safe reading scale as Settings.
        ScaledLauncherTextTheme {
            val seeThrough = wallpaperBehind && destination == SableStartDestination.Start
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = if (seeThrough) Color.Transparent else MaterialTheme.colorScheme.background,
            ) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .windowInsetsPadding(WindowInsets.safeDrawing)
                            .onPreviewKeyEvent { event ->
                                // BBOS 10 Menu key: the application menu on the Start pages.
                                val native = event.nativeKeyEvent
                                if (native.keyCode == android.view.KeyEvent.KEYCODE_MENU &&
                                    destination == SableStartDestination.Start && !hubPeek && !redesigned
                                ) {
                                    if (event.type == KeyEventType.KeyUp && !native.isCanceled) {
                                        val items =
                                            buildList {
                                                add("Edit Home" to { destination = SableStartDestination.EditHome })
                                                add("Search" to { openSearch(SableStartDestination.Start) })
                                                if (io.github.aimindseye.tenseven.platform.MediaFavourites
                                                        .available(homeContext)
                                                ) {
                                                    add(
                                                        "Favourites" to {
                                                            io.github.aimindseye.tenseven.platform.MediaFavourites
                                                                .open(homeContext)
                                                        },
                                                    )
                                                }
                                                add("Wallpaper" to onOpenWallpaper)
                                                add(
                                                    "Settings" to {
                                                        onStartIntent(
                                                            Intent(homeContext, LauncherSettingsActivity::class.java),
                                                        )
                                                    },
                                                )
                                                if (currentPage == StartPages.HOME && framesState.items.isNotEmpty()) {
                                                    val closeAll = { framesState.items.toList().forEach(onCloseFrame) }
                                                    add("Close All" to closeAll)
                                                }
                                            }
                                        onOpenMenu(items)
                                    }
                                    true
                                } else {
                                    false
                                }
                            }.homeCarry(
                                homeDrag,
                                onLeave = { showPage(StartPages.HOME) },
                                onStay = { app -> openPeek(app, SableStartDestination.Apps) },
                            ).pointerInput(onDoubleTapEmpty, destination) {
                                // Home only, and only empty space: taps on tiles and rows are consumed by them first.
                                if (!redesigned && onDoubleTapEmpty != null && destination == SableStartDestination.Start) {
                                    detectTapGestures(onDoubleTap = { onDoubleTapEmpty() })
                                }
                            },
                ) {
                    when (destination) {
                        SableStartDestination.Start -> {
                            Bb10ThemeWithPeek(
                                appearance = appearance,
                                peekOpen = hubPeek,
                                edgeEnabled = currentPage == StartPages.HOME,
                                onPeekChange = { hubPeek = it },
                                launcherHome = redesigned,
                                onOpenHub = {
                                    pagerScope.launch {
                                        startPager.animateScrollToPage(
                                            StartPages.HUB +
                                                lead,
                                        )
                                    }
                                },
                            ) {
                                StartStrip(
                                    state = startPager,
                                    pageCount = pageCount,
                                    pageLead = lead,
                                    quickSlots = if (redesigned) emptyList() else quickSlots,
                                    onMovePage = ::movePage,
                                    onShowPage = { page -> pagerScope.launch { startPager.animateScrollToPage(page) } },
                                    onQuickSlot = ::activateSlot,
                                    onHubPeek = { hubPeek = true },
                                    onTypeToSearch = { seed -> if (typeToSearch) openSearch(SableStartDestination.Start, seed) },
                                    speedDialLetters = speedDialLetters,
                                    onSpeedDial = { letter -> speedDial?.call(letter) },
                                    onCommand = { openSearch(SableStartDestination.Start) },
                                    onEditHome = ::editHome,
                                    launcherHome = redesigned,
                                    restoreWorkspaceFocus = redesigned && homeFocus != null,
                                ) { pagerIndex ->
                                    val page = pagerIndex - lead
                                    StartPageBackdrop(hub = page == StartPages.HUB, wallpaper = wallpaperBehind) {
                                        when {
                                            page == StartPages.WIDGETS -> {
                                                WidgetsPage(
                                                    controller = widgetsController,
                                                    ids = widgetIds,
                                                    builtIn =
                                                        if (glanceWidgets.isEmpty()) {
                                                            null
                                                        } else {
                                                            {
                                                                BuiltInWidgets(
                                                                    widgets = glanceWidgets,
                                                                    snapshot = liveSnapshot,
                                                                    apps = apps,
                                                                    refreshGeneration = refreshGeneration,
                                                                    onLaunchApp = ::launchApp,
                                                                    onStartIntent = onStartIntent,
                                                                    onRequestPermissions = onRequestLivePermissions,
                                                                    onShowHub = { showHub(HubFilter.All) },
                                                                )
                                                            }
                                                        },
                                                )
                                            }

                                            page == StartPages.HUB -> {
                                                SableRefreshableSurface(
                                                    isRefreshing = liveRefreshing,
                                                    onRefresh = onRefreshLive,
                                                ) {
                                                    HubPage(
                                                        model =
                                                            HubPageModel(
                                                                snapshot = liveSnapshot,
                                                                apps = apps,
                                                                filter = hubFilter,
                                                                active = settledPage == StartPages.HUB,
                                                                refreshGeneration = refreshGeneration,
                                                            ),
                                                        events =
                                                            HubPageEvents(
                                                                onFilter = { hubFilter = it },
                                                                onLaunchApp = ::launchApp,
                                                                onOpenHubSettings = ::openHubSettings,
                                                                onStartIntent = onStartIntent,
                                                                onRequestContactsPermission = onRequestContactsPermission,
                                                            ),
                                                        onReturnHome = {
                                                            pagerScope.launch {
                                                                startPager.animateScrollToPage(StartPages.HOME + lead)
                                                            }
                                                        },
                                                    )
                                                }
                                            }

                                            page == StartPages.HOME && launcherWorkspace != null && workspace != null -> {
                                                val homeActions =
                                                    LauncherHomeActions(
                                                        selectPage = { homePage = it },
                                                        change = launcherWorkspace::saveWorkspace,
                                                        launch = ::launchApp,
                                                        allApps = { destination = SableStartDestination.Apps },
                                                        peek = { hubPeek = true },
                                                        hub = { showHub(HubFilter.All) },
                                                        settings = {
                                                            onStartIntent(
                                                                Intent(homeContext, LauncherSettingsActivity::class.java),
                                                            )
                                                        },
                                                        wallpaper = onOpenWallpaper,
                                                        intent = onStartIntent,
                                                        doubleTapLock = onDoubleTapEmpty,
                                                    )
                                                val profileSwitch: (@Composable () -> Unit)? =
                                                    if (HomeProfileSwitch.visible(workApps.size)) {
                                                        {
                                                            HomeProfileChips(
                                                                shown = shownProfile,
                                                                onSelect = { homeProfile = it },
                                                                onPause = onToggleWorkProfile.takeIf { workPausable },
                                                            )
                                                        }
                                                    } else {
                                                        null
                                                    }
                                                if (shownProfile == HomeProfile.Work && profileSwitch != null) {
                                                    WorkHomePage(
                                                        apps = workIcons,
                                                        addApps = workManager,
                                                        columns = gridColumns,
                                                        iconSize = shortcutIconSize,
                                                        labels = showIconLabels,
                                                        refreshGeneration = refreshGeneration,
                                                        paused = workProfilePaused,
                                                        onTogglePause = onToggleWorkProfile,
                                                        actions = homeActions,
                                                        chips = profileSwitch,
                                                    )
                                                } else {
                                                    workspaceState.SaveableStateProvider(actualHomePage) {
                                                        LauncherHome(
                                                            workspace = workspace,
                                                            page = actualHomePage,
                                                            apps = gridCandidates,
                                                            focusedKey = homeFocus,
                                                            rememberFocus = { homeFocus = it },
                                                            columns = gridColumns,
                                                            iconSize = shortcutIconSize,
                                                            labels = showIconLabels,
                                                            refreshGeneration = refreshGeneration,
                                                            editRequest = editWorkspace,
                                                            initialEditing = initialScreen == "home",
                                                            widgets = LauncherHomeWidgets(widgetsController, homeWidgetIds, widgetIds),
                                                            actions = homeActions,
                                                            drag = homeDrag,
                                                            profileSwitch = profileSwitch,
                                                        )
                                                    }
                                                }
                                            }

                                            page == StartPages.HOME && blankHomePage -> {
                                                Spacer(Modifier.fillMaxSize())
                                            }

                                            page == StartPages.HOME -> {
                                                ActiveFramesPage(
                                                    state = framesState,
                                                    apps = apps,
                                                    hiddenSections = hiddenSections,
                                                    onOpenSettings = {
                                                        onStartIntent(
                                                            Intent(
                                                                homeContext,
                                                                LauncherSettingsActivity::class
                                                                    .java,
                                                            ),
                                                        )
                                                    },
                                                    onSearch = { openSearch(SableStartDestination.Start) },
                                                    snapshot = liveSnapshot,
                                                    refreshGeneration = refreshGeneration,
                                                    frameSnapshot = frameSnapshot,
                                                    active = settledPage == StartPages.HOME,
                                                    onResume = ::resumeFrame,
                                                    onClose = onCloseFrame,
                                                    onShowHub = { showHub(HubFilter.All) },
                                                    onOpenNotificationApp = ::openNotificationApp,
                                                    onAllowUsageAccess = onAllowUsageAccess,
                                                )
                                            }

                                            else -> {
                                                val index = page - StartPages.FIRST_GRID
                                                AppGridPage(
                                                    apps = AppGrid.page(gridApps, index, gridPerPage),
                                                    rows = gridRows,
                                                    columns = gridColumns,
                                                    iconScale = gridIconScale,
                                                    gridLabels = gridLabels,
                                                    active = settledPage == page,
                                                    onLaunchApp = ::launchApp,
                                                    onLaunchSecond = ::launchSecond,
                                                    onOpenPeek = { app -> openPeek(app, SableStartDestination.Start) },
                                                    onEditHome = { destination = SableStartDestination.EditHome },
                                                    showLabels = showIconLabels,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        SableStartDestination.SlotPicker -> {
                            val app = selectedApp
                            if (app == null) {
                                destination = SableStartDestination.Start
                            } else {
                                SlotPickerScreen(
                                    app = app,
                                    tokens = quickBarTokens,
                                    apps = apps,
                                    appByKey = appByKey,
                                    onBack = { destination = SableStartDestination.Peek },
                                    onReplace = { index ->
                                        val next = QuickBar.replace(quickBarTokens, index, QuickBar.appToken(app.stableKey()))
                                        if (next != quickBarTokens) {
                                            quickBarTokens = next
                                            onQuickBarChanged(next)
                                        }
                                        destination = SableStartDestination.Peek
                                    },
                                )
                            }
                        }

                        SableStartDestination.EditHome -> {
                            EditHomeScreen(
                                showFrameOptions =
                                    !blankHomePage &&
                                        rememberPlatformCapabilities(refreshGeneration).hubNotifications ==
                                        CapabilityStatus.Ready,
                                apps = apps,
                                initial =
                                    HomeEdit(
                                        gridOrder = gridKeys,
                                        quickBar = quickBarTokens,
                                        glanceWidgets = glanceWidgets,
                                        hiddenSections = hiddenSections,
                                    ),
                                defaults =
                                    HomeEdit(
                                        gridOrder =
                                            AppGrid.resolve(
                                                saved = null,
                                                preferredFirst = defaultHomeKeys,
                                                installed = gridCandidates.map { it.stableKey() },
                                            ),
                                        quickBar = QuickBar.DEFAULT,
                                        glanceWidgets = GlanceWidgets.DEFAULT,
                                        hiddenSections = HomeLayout.DEFAULT_HIDDEN,
                                    ),
                                backGeneration = editBackGeneration,
                                onCancel = { destination = SableStartDestination.Start },
                                onDone = { edit ->
                                    setGridOrder(edit.gridOrder)
                                    quickBarTokens = QuickBar.normalize(edit.quickBar)
                                    onQuickBarChanged(if (quickBarTokens == QuickBar.DEFAULT) null else quickBarTokens)
                                    glanceWidgets = edit.glanceWidgets
                                    onGlanceWidgetsChanged(edit.glanceWidgets)
                                    hiddenSections = edit.hiddenSections
                                    onHiddenHomeSectionsChanged(edit.hiddenSections)
                                    destination = SableStartDestination.Start
                                    pagerScope.launch { startPager.scrollToPage(StartPages.HOME + lead) }
                                },
                                onAppearance = {
                                    returnDestination = SableStartDestination.Start
                                    destination = SableStartDestination.Appearance
                                },
                            )
                        }

                        SableStartDestination.Apps -> {
                            AppsScreen(
                                apps = apps,
                                focusMemory = focusMemory,
                                onBack = ::navigateBack,
                                onSearch = { seed -> openSearch(SableStartDestination.Apps, seed) },
                                onLaunchApp = ::launchApp,
                                onLaunchSecond = ::launchSecond,
                                onOpenPeek = { app ->
                                    openPeek(app, SableStartDestination.Apps)
                                },
                                onOpenAppInfo = onOpenAppInfo,
                                privateSpaceLocked = privateSpaceLocked,
                                onTogglePrivateSpace = onTogglePrivateSpace,
                                workPaused = workProfilePaused,
                                onToggleWork = onToggleWorkProfile,
                                profile = drawerProfile,
                                drawer = AppDrawerLayout(gridColumns, shortcutIconSize),
                                onLift =
                                    if (redesigned) {
                                        { app ->
                                            haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                                            homeDrag.lift(
                                                app.stableKey(),
                                                HomeDragSource.Drawer(app),
                                                HomeGhost.Icons(listOf(HomeEntry.App(app)), folder = false),
                                                homeDrag.finger,
                                            )
                                        }
                                    } else {
                                        null
                                    },
                            )
                        }

                        SableStartDestination.Search -> {
                            SearchScreen(
                                apps = apps,
                                recentKeys = recentKeys,
                                letterShortcuts = letterShortcuts,
                                initialQuery = searchSeed,
                                privateSpaceLocked = privateSpaceLocked,
                                onTogglePrivateSpace = onTogglePrivateSpace,
                                workProfilePaused = workProfilePaused,
                                onToggleWorkProfile = onToggleWorkProfile,
                                onBack = ::navigateBack,
                                onLaunchApp = ::launchApp,
                                secondInstanceOf = ::secondInstance,
                                onOpenAppInfo = onOpenAppInfo,
                                onOpenPeek = { app ->
                                    openPeek(app, SableStartDestination.Search)
                                },
                                onAllApps = {
                                    destination = SableStartDestination.Apps
                                },
                                onAppearance = {
                                    returnDestination = SableStartDestination.Start
                                    destination = SableStartDestination.Appearance
                                },
                                onFrames = if (blankHomePage || redesigned) null else ({ showPage(StartPages.HOME) }),
                                onGrid = {
                                    if (redesigned) destination = SableStartDestination.Apps else showPage(StartPages.FIRST_GRID)
                                },
                                onHub = ::showHub,
                                onEditHome = ::editHome,
                                onOpenSettings = onOpenSystemSettings,
                                onStartIntent = onStartIntent,
                            )
                        }

                        SableStartDestination.Appearance -> {
                            AppearanceScreen(
                                appearance = appearance,
                                onBack = ::navigateBack,
                                onAppearanceChanged = onAppearanceChanged,
                                onReset = onResetAppearance,
                            )
                        }

                        SableStartDestination.Peek -> {
                            val app = selectedApp
                            if (app == null) {
                                destination = returnDestination
                            } else {
                                val key = app.stableKey()
                                val barIndex = quickSlots.indexOfFirst { it.app?.stableKey() == key }
                                SablePeekScreen(
                                    model =
                                        PeekAppState(
                                            app = app,
                                            // With the new Home the base bar is not offered; apps go on Home instead.
                                            inBaseBar =
                                                if (workspace == null) QuickBar.appState(app.inLauncherUser, barIndex >= 0) else null,
                                            onHome =
                                                workspace?.takeIf { app.inLauncherUser }?.let { it.hasApp(key) },
                                            hasSecondInstance = secondInstance(app) != null,
                                            letterShortcut =
                                                remember(app, shortcutVersion) {
                                                    letterShortcuts?.load()?.letterOf(app.component.flattenToString())
                                                },
                                            shortcutsAvailable = letterShortcuts != null && app.inLauncherUser,
                                        ),
                                    navigation =
                                        PeekNavigation(
                                            onClose = ::navigateBack,
                                            onOpen = { launchApp(app) },
                                            onOpenSecond = { launchSecond(app) },
                                            onOpenAppInfo = { onOpenAppInfo(app) },
                                            onOpenNotificationSettings = { onOpenNotificationSettings(app) },
                                        ),
                                    edits =
                                        PeekEdits(
                                            onToggleBaseBar = {
                                                val slotToken = quickSlots.getOrNull(barIndex)?.token
                                                if (slotToken == null && QuickBar.needsSlotPicker(quickBarTokens)) {
                                                    destination = SableStartDestination.SlotPicker
                                                } else {
                                                    val next = QuickBar.toggleApp(quickBarTokens, slotToken, key)
                                                    if (next != quickBarTokens) {
                                                        quickBarTokens = next
                                                        onQuickBarChanged(next)
                                                    }
                                                }
                                            },
                                            onToggleHome = {
                                                if (workspace != null && launcherWorkspace != null) {
                                                    launcherWorkspace.saveWorkspace(workspace.toggleOnHome(key, actualHomePage))
                                                }
                                            },
                                            onUninstall = { onUninstallApp(app) },
                                            onSetLetterShortcut = { letter ->
                                                if (letter == null) {
                                                    letterShortcuts?.remove(app.component)
                                                } else {
                                                    letterShortcuts?.assign(letter, app.component)
                                                }
                                                shortcutVersion += 1
                                            },
                                        ),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/*
 * The BB10 look over the Start pages, in the user's Dark theme and Sable accent: the
 * focus fill and rings are the accent ([startPalette]).
 */

private const val HOME_SHORTCUT_ICON_DP = 32
