package io.github.aimindseye.tenseven.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.aimindseye.tenseven.R
import io.github.aimindseye.tenseven.design.SableAlphabetIndex
import io.github.aimindseye.tenseven.design.SableAlphabetRail
import io.github.aimindseye.tenseven.design.SableAlphabetRailWidth
import io.github.aimindseye.tenseven.design.SableFocusMemory
import io.github.aimindseye.tenseven.design.sableFocusRing
import io.github.aimindseye.tenseven.model.AppEntry
import io.github.aimindseye.tenseven.model.AppProfiles
import io.github.aimindseye.tenseven.model.HomeProfile
import io.github.aimindseye.tenseven.model.HomeProfileSwitch
import io.github.aimindseye.tenseven.model.StartText.t
import io.github.aimindseye.tenseven.model.StartTypeToSearch
import io.github.aimindseye.tenseven.model.stableKey
import io.github.aimindseye.tenseven.privacy.AllAppsKeyAction
import io.github.aimindseye.tenseven.privacy.AllAppsKeyPolicy
import io.github.aimindseye.tenseven.privacy.PrivacyFilter
import kotlinx.coroutines.launch
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed

private fun Modifier.drawerKeyboardSearch(
    focus: FocusRequester,
    onSearch: (String) -> Unit,
): Modifier =
    onPreviewKeyEvent { event ->
        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
        val key = event.nativeKeyEvent
        val seed = StartTypeToSearch.seed(key.unicodeChar, key.metaState, key.repeatCount > 0)
        if (seed != null) onSearch(seed.toString())
        seed != null
    }.focusRequester(focus).focusable()

internal data class AppDrawerLayout(
    val columns: Int,
    val iconSize: Int,
)

@Composable
internal fun AppsScreen(
    apps: List<AppEntry>,
    focusMemory: SableFocusMemory,
    onBack: () -> Unit,
    onSearch: (String) -> Unit,
    onLaunchApp: (AppEntry) -> Unit,
    onLaunchSecond: (AppEntry) -> Unit,
    onOpenPeek: (AppEntry) -> Unit,
    onOpenAppInfo: (AppEntry) -> Unit,
    privateSpaceLocked: Boolean?,
    onTogglePrivateSpace: () -> Unit,
    drawer: AppDrawerLayout,
    /** Hold an app to lift it, to drag it onto Home; null keeps holding as "show its actions". */
    onLift: ((AppEntry) -> Unit)? = null,
    /** Work apps paused (true), running (false) or no work profile (null). */
    workPaused: Boolean? = null,
    onToggleWork: () -> Unit = {},
    /** The side Home shows (Personal or Work), which All Apps follows; null lists both. */
    profile: HomeProfile? = null,
) {
    val (personalSide, workSide) = HomeProfileSwitch.drawer(profile)
    // Private Space apps live in their own section at the end, never in the A-Z list.
    val (privateApps, ownApps) = remember(apps) { apps.partition { it.profileLabel == PROFILE_PRIVATE_LABEL } }
    // Work apps have their own section too, before Private Space, with Pause and Resume.
    val (allWorkApps, ownListed) = remember(ownApps) { ownApps.partition { it.profileLabel == AppProfiles.WORK } }
    val listedApps = if (personalSide) ownListed else emptyList()
    val workApps = if (workSide) allWorkApps else emptyList()
    val privateLocked = privateSpaceLocked.takeIf { personalSide }
    var filter by remember { mutableStateOf(PrivacyFilter.All) }
    val rows = remember(listedApps, filter) { buildRailRows(listedApps.filter { filter.matches(it.privacy) }) }
    val workRows =
        remember(workApps, filter) {
            HomeProfileSwitch.workApps(
                apps = workApps.filter { filter.matches(it.privacy) },
                profileOf = { it.profileLabel },
                labelOf = { it.label },
                keyOf = { it.stableKey() },
            )
        }
    // TenSeven Spaces' copy in the work profile is the section's Add apps button, not one of its apps.
    val (workIcons, workManager) = remember(workRows) { HomeProfileSwitch.split(workRows) { it.component.packageName } }
    val keys = remember(rows) { rows.map { it.app.stableKey() } }
    val labels = remember(rows) { rows.map { it.app.label } }
    // The rail uses the same app order as the drawer grid.
    val alphabet = remember(labels) { SableAlphabetIndex.build(labels) }
    val drawerState = rememberLazyGridState()
    val scope = rememberCoroutineScope()
    val drawerFocus = remember { FocusRequester() }
    val requesters = remember { mutableMapOf<String, FocusRequester>() }
    var focusedIndex by remember { mutableStateOf(-1) }
    var restoreDone by remember { mutableStateOf(false) }

    fun requesterFor(key: String): FocusRequester = requesters.getOrPut(key) { FocusRequester() }

    fun focusIndex(index: Int) {
        val key = keys.getOrNull(index) ?: return
        scope.launch {
            drawerState.scrollToItem(index)
            withFrameNanos { }
            runCatching { requesterFor(key).requestFocus() }
        }
    }

    // FOCUS_RESTORATION: back from Peek / App info / Search lands on the same app
    // (or the app now at its old position if it was removed). Runs once per visit
    // so inventory refreshes never move focus under the user.
    LaunchedEffect(Unit) { drawerFocus.requestFocus() }
    LaunchedEffect(keys.isNotEmpty()) {
        if (!restoreDone && keys.isNotEmpty()) {
            restoreDone = true
            focusMemory.restore(FOCUS_SURFACE_ALL_APPS, keys)?.let(::focusIndex)
        }
    }

    fun openActions(index: Int) {
        val row = rows.getOrNull(index) ?: return
        focusMemory.remember(FOCUS_SURFACE_ALL_APPS, keys[index], index)
        onOpenPeek(row.app)
    }

    fun onRowKey(
        index: Int,
        event: KeyEvent,
    ): Boolean {
        val native = event.nativeKeyEvent
        val decision =
            AllAppsKeyPolicy.decide(
                keyCode = native.keyCode,
                unicode = native.unicodeChar,
                metaState = native.metaState,
                repeat = native.repeatCount > 0,
            )
        if (!decision.consumed) return false
        // Act on key down only; swallow the matching key up so clickable does not fire twice.
        if (event.type != KeyEventType.KeyDown) return true
        val row = rows.getOrNull(index) ?: return true
        when (decision.action) {
            AllAppsKeyAction.Open -> {
                focusMemory.remember(FOCUS_SURFACE_ALL_APPS, keys[index], index)
                onLaunchApp(row.app)
            }

            AllAppsKeyAction.OpenSecond -> {
                focusMemory.remember(FOCUS_SURFACE_ALL_APPS, keys[index], index)
                onLaunchSecond(row.app)
            }

            AllAppsKeyAction.ToggleDetail, AllAppsKeyAction.Actions -> {
                openActions(index)
            }

            AllAppsKeyAction.AppInfo -> {
                focusMemory.remember(FOCUS_SURFACE_ALL_APPS, keys[index], index)
                onOpenAppInfo(row.app)
            }

            AllAppsKeyAction.Search -> {
                focusMemory.remember(FOCUS_SURFACE_ALL_APPS, keys[index], index)
                onSearch("")
            }

            AllAppsKeyAction.TypeToJump, AllAppsKeyAction.IgnoreRepeat, AllAppsKeyAction.PassThrough -> {}
        }
        return true
    }

    fun focusModifier(index: Int): Modifier {
        val key = keys[index]
        return Modifier
            .focusRequester(requesterFor(key))
            .onFocusChanged { state ->
                if (state.hasFocus) {
                    focusedIndex = index
                    focusMemory.remember(FOCUS_SURFACE_ALL_APPS, key, index)
                }
            }.onPreviewKeyEvent { onRowKey(index, it) }
    }

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .padding(vertical = 6.dp)
                .drawerKeyboardSearch(drawerFocus, onSearch),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(start = 20.dp, end = if (alphabet.isEmpty) 20.dp else SableAlphabetRailWidth + 4.dp),
        ) {
            MetroHeader(
                title = t("all_apps_2"),
                onBack = onBack,
            )
            Spacer(Modifier.height(8.dp))
            PrivacyFilterChips(selected = filter, onSelect = { filter = it })
            Spacer(Modifier.height(8.dp))

            if (rows.isEmpty() && workRows.isEmpty() && filter != PrivacyFilter.All) {
                EmptyState(t("no_apps_match", filter.label))
            } else if (rows.isEmpty() && workRows.isEmpty() && privateLocked == null) {
                EmptyState(t("no_launchable_apps_are_available"))
            } else {
                val privateSpace: (@Composable () -> Unit)? =
                    privateLocked?.let { locked ->
                        { PrivateSpaceSection(locked, privateApps, onTogglePrivateSpace, onLaunchApp, onOpenPeek) }
                    }
                val work: WorkDrawerSection? =
                    workRows.takeIf { it.isNotEmpty() }?.let {
                        WorkDrawerSection(
                            apps = workIcons,
                            paused = workPaused,
                            onToggle = onToggleWork,
                            onAddApps = workManager?.let { manager -> { onLaunchApp(manager) } },
                            shortcut = { app ->
                                // Held, a work app shows its actions: Home's own pages are the personal side.
                                AppDrawerShortcut(app, drawer.iconSize, Modifier, { onLaunchApp(app) }) {
                                    onOpenPeek(app)
                                }
                            },
                        )
                    }
                AppDrawerGrid(
                    drawer,
                    drawerState,
                    rows,
                    shortcut = { index, app ->
                        AppDrawerShortcut(app, drawer.iconSize, focusModifier(index), { onLaunchApp(app) }) {
                            val lift = onLift
                            if (lift != null) {
                                focusMemory.remember(FOCUS_SURFACE_ALL_APPS, keys[index], index)
                                lift(app)
                            } else {
                                openActions(index)
                            }
                        }
                    },
                    sections = DrawerProfileSections(work, privateSpace),
                )
            }
        }

        if (!alphabet.isEmpty) {
            val firstVisible by remember(drawerState) { derivedStateOf { drawerState.firstVisibleItemIndex } }
            SableAlphabetRail(
                index = alphabet,
                activeKey = alphabet.sectionKeyAt(if (focusedIndex >= 0) focusedIndex else firstVisible),
                onJump = { target ->
                    scope.launch {
                        drawerState.animateScrollToItem(target)
                    }
                },
                modifier = Modifier.align(Alignment.CenterEnd),
            )
        }
    }
}

@Composable
private fun AppDrawerGrid(
    layout: AppDrawerLayout,
    state: LazyGridState,
    rows: List<AppRailRow>,
    shortcut: @Composable (Int, AppEntry) -> Unit,
    sections: DrawerProfileSections,
) {
    val (work, privateSpace) = sections
    LazyVerticalGrid(
        columns = GridCells.Fixed(layout.columns),
        modifier = Modifier.fillMaxSize(),
        state = state,
        contentPadding = PaddingValues(bottom = 18.dp),
    ) {
        gridItemsIndexed(rows, key = { _, row -> row.app.stableKey() }) { index, row -> shortcut(index, row.app) }
        if (work != null) {
            item(key = "work-header", span = { GridItemSpan(maxLineSpan) }) {
                WorkSectionHeader(work.paused, work.onToggle, work.onAddApps)
            }
            gridItems(work.apps, key = { "work:" + it.stableKey() }) { app -> work.shortcut(app) }
        }
        if (privateSpace != null) {
            item(key = "private-space", span = { GridItemSpan(maxLineSpan) }) { privateSpace() }
        }
    }
}

@Composable
private fun AppDrawerShortcut(
    app: AppEntry,
    iconSize: Int,
    modifier: Modifier,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    Column(
        modifier
            .sableFocusRing()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .heightIn(min = 64.dp)
            .padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        AppMark(app, iconSize)
        Text(app.label, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * All Apps privacy filters (Sensitive · All · No sensitive): Left/Right move
 * between the chips, Enter applies; the applied chip is filled.
 */
@Composable
internal fun PrivacyFilterChips(
    selected: PrivacyFilter,
    onSelect: (PrivacyFilter) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PrivacyFilter.entries.forEach { chip ->
            val on = chip == selected
            Text(
                text = chip.label,
                modifier =
                    Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(6.dp))
                        .sableFocusRing()
                        .clickable { onSelect(chip) }
                        .semantics { contentDescription = t("filter", chip.label) + if (on) t("applied") else "" }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                style = MaterialTheme.typography.labelLarge,
                color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
    Text(
        text = t("filters_enter_applies"),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** The profile sections after the A-Z list: Work, then Private Space. */
internal data class DrawerProfileSections(
    val work: WorkDrawerSection?,
    val privateSpace: (@Composable () -> Unit)?,
)

/** The Work section of All Apps: its apps, and Pause or Resume while there is a work profile. */
internal class WorkDrawerSection(
    val apps: List<AppEntry>,
    val paused: Boolean?,
    val onToggle: () -> Unit,
    /** Opens TenSeven Spaces in the work profile; null when it is not there. */
    val onAddApps: (() -> Unit)?,
    val shortcut: @Composable (AppEntry) -> Unit,
)

@Composable
private fun WorkSectionHeader(
    paused: Boolean?,
    onToggle: () -> Unit,
    onAddApps: (() -> Unit)?,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LineIcon(WORK_BRIEFCASE_PATHS, Modifier.size(26.dp), MaterialTheme.colorScheme.primary)
        Text(
            text = stringResource(R.string.work_section),
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f).padding(start = 8.dp).semantics { heading() },
        )
        if (onAddApps != null) {
            WorkSectionButton(stringResource(R.string.work_add_apps), onAddApps)
            Spacer(Modifier.width(8.dp))
        }
        if (paused != null) {
            WorkSectionButton(stringResource(if (paused) R.string.work_resume else R.string.work_pause), onToggle)
        }
    }
}

@Composable
private fun WorkSectionButton(
    text: String,
    onClick: () -> Unit,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        modifier =
            Modifier
                .clip(RoundedCornerShape(6.dp))
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(6.dp))
                .sableFocusRing()
                .clickable(onClick = onClick)
                .padding(horizontal = 12.dp, vertical = 6.dp),
    )
}

/**
 * Private Space at the end of All Apps: one row that locks or unlocks it
 * (the system asks for its credential), and its apps only while unlocked.
 */
@Composable
internal fun PrivateSpaceSection(
    locked: Boolean,
    apps: List<AppEntry>,
    onToggle: () -> Unit,
    onLaunchApp: (AppEntry) -> Unit,
    onOpenPeek: (AppEntry) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(top = 18.dp)) {
        Text(
            text = t("private_space"),
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.semantics { heading() },
        )
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 54.dp)
                    .sableFocusRing()
                    .clickable(onClick = onToggle)
                    .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (locked) "🔒" else "🔓",
                modifier = Modifier.width(38.dp),
                fontSize = 20.sp,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (locked) t("unlock_private_space") else t("lock_private_space"),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    text =
                        if (locked) {
                            t("its_apps_stay_hidden_and")
                        } else {
                            t("apps_locking_stops_them_and", apps.size)
                        },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (!locked) {
            apps.forEach { app ->
                AppRow(
                    app = app,
                    onClick = { onLaunchApp(app) },
                    onContext = { onOpenPeek(app) },
                )
            }
        }
    }
}

/*
 * Command / Search (sable-command-titan2). One field; a Best match row on top;
 * then grouped results (apps, permission matches, people, settings, Hub,
 * actions). Up/Down move through one result list, Left/Right on a result (or
 * at either end of the query) move between the group chips, Enter opens,
 * Shift+Enter opens an app's Dual copy, Menu or Alt+Enter shows the result's
 * actions, Back closes. `/private`, `/dual` and `/work` list one profile's
 * apps; a locked Private Space shows the locked state with Unlock.
 */
