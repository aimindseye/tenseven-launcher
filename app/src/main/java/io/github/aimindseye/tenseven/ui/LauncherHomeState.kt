package io.github.aimindseye.tenseven.ui

import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import io.github.aimindseye.tenseven.model.AppEntry
import io.github.aimindseye.tenseven.model.Bb7IconSize
import io.github.aimindseye.tenseven.model.GridColumns
import io.github.aimindseye.tenseven.platform.StartStateRepository
import io.github.aimindseye.tenseven.platform.WidgetHostController
import io.github.aimindseye.tenseven.platform.WidgetTarget
import io.github.aimindseye.tenseven.runtime.LauncherRequest

/** Compose presentation state; Android registrations and inventory work live in LauncherRuntime. */
internal class LauncherHomeState {
    val appsState = mutableStateOf<List<AppEntry>>(emptyList())

    /** null: no private space; true: locked; false: unlocked. */
    val privateSpaceLockedState = mutableStateOf<Boolean?>(null)
    val workPausedState = mutableStateOf<Boolean?>(null)
    val doubleTapLockState = mutableStateOf(false)
    val liveRefreshGeneration = mutableIntStateOf(0)
    val homeGeneration = mutableIntStateOf(0)
    val backGeneration = mutableIntStateOf(0)

    /** "Show the Hub page" requests (ACTION_SHOW_HUB) and the tab each asked for. */
    val hubGeneration = mutableIntStateOf(0)
    val hubRequestFilter = mutableStateOf<String?>(null)

    /** Screen asked for by Settings (EDIT_HOME, EDIT_QUICK_BAR), and a serial so a repeat opens it again. */
    val startRequest = mutableStateOf(LauncherRequest())

    val bb7IconSize = mutableStateOf(Bb7IconSize.DEFAULT)
    val typeToSearch = mutableStateOf(true)
    val gridColumns = mutableIntStateOf(GridColumns.AUTO)
    val gridLabels = mutableStateOf(true)
    val widgetIds = mutableStateOf<List<Int>>(emptyList())
    val homeWidgetIds = mutableStateOf<List<Int>>(emptyList())
    val homeWallpaper = mutableStateOf(true)
    var canNavigateBack = false

    fun reload(
        store: StartStateRepository,
        widgets: WidgetHostController,
    ) {
        doubleTapLockState.value = store.loadDoubleTapLock()
        bb7IconSize.value = store.loadBb7IconSize()
        typeToSearch.value = store.loadTypeToSearch()
        gridColumns.intValue = store.loadGridColumns()
        gridLabels.value = store.loadGridLabels()
        widgetIds.value = widgets.load()
        homeWidgetIds.value = widgets.load(WidgetTarget.HOME)
        homeWallpaper.value = store.loadHomeWallpaper()
    }
}
