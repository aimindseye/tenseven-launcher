package io.github.aimindseye.tenseven.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.aimindseye.tenseven.R
import io.github.aimindseye.tenseven.design.sableFocusRing
import io.github.aimindseye.tenseven.model.AppEntry
import io.github.aimindseye.tenseven.model.HomeProfile
import kotlin.math.abs

/** Tabler "briefcase", the work profile's mark on the switch and in All Apps. */
internal val WORK_BRIEFCASE_PATHS =
    listOf(
        "M3 9a2 2 0 0 1 2 -2h14a2 2 0 0 1 2 2v9a2 2 0 0 1 -2 2h-14a2 2 0 0 1 -2 -2z",
        "M8 7v-2a2 2 0 0 1 2 -2h4a2 2 0 0 1 2 2v2",
        "M12 12l0 .01",
        "M3 13a20 20 0 0 0 18 0",
    )

/** Tabler "square-rounded-plus": the Add apps tile. */
private val WORK_ADD_PATHS =
    listOf(
        "M12 3c7.2 0 9 1.8 9 9s-1.8 9 -9 9s-9 -1.8 -9 -9s1.8 -9 9 -9z",
        "M15 12h-6",
        "M12 9v6",
    )

private val WORK_CHIP_SHAPE = RoundedCornerShape(16.dp)
private val WORK_CHIP_ICON = 16.dp
private val WORK_CHIP_GAP = 8.dp
private val WORK_CHIP_PADDING_H = 14.dp
private val WORK_CHIP_PADDING_V = 6.dp
private val WORK_ROW_PADDING_H = 12.dp
private val WORK_ROW_PADDING_V = 6.dp
private val WORK_CARD_SHAPE = RoundedCornerShape(12.dp)
private val WORK_CARD_MARGIN = 12.dp
private val WORK_CARD_PADDING = 14.dp
private val WORK_GRID_PADDING = 8.dp
private val WORK_CELL_PADDING = 4.dp
private const val WORK_CHIP_SURFACE_ALPHA = 0.85f
private const val WORK_PAUSED_ALPHA = 0.38f

/**
 * Personal | Work under the date on Home. It is shown only while the work profile has apps; Work swaps Home
 * for the work apps and, while they run, offers Pause.
 */
@Composable
internal fun HomeProfileChips(
    shown: HomeProfile,
    onSelect: (HomeProfile) -> Unit,
    onPause: (() -> Unit)? = null,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .testTag("home-profile-switch")
            .padding(horizontal = WORK_ROW_PADDING_H, vertical = WORK_ROW_PADDING_V),
        horizontalArrangement = Arrangement.spacedBy(WORK_CHIP_GAP),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ProfileChip(stringResource(R.string.home_profile_personal), shown == HomeProfile.Personal, icon = false) {
            onSelect(HomeProfile.Personal)
        }
        ProfileChip(stringResource(R.string.home_profile_work), shown == HomeProfile.Work, icon = true) {
            onSelect(HomeProfile.Work)
        }
        if (onPause != null) {
            Spacer(Modifier.weight(1f))
            ProfileChip(stringResource(R.string.work_pause_short), on = false, icon = false, onClick = onPause)
        }
    }
}

@Composable
private fun ProfileChip(
    text: String,
    on: Boolean,
    icon: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val content = if (on) colors.onPrimary else colors.onSurface
    Row(
        Modifier
            .clip(WORK_CHIP_SHAPE)
            .background(if (on) colors.primary else colors.surface.copy(alpha = WORK_CHIP_SURFACE_ALPHA))
            .border(1.dp, if (on) colors.primary else colors.outlineVariant, WORK_CHIP_SHAPE)
            .sableFocusRing()
            .clickable(onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = text
                selected = on
            }.padding(horizontal = WORK_CHIP_PADDING_H, vertical = WORK_CHIP_PADDING_V),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(WORK_CHIP_GAP / 2),
    ) {
        if (icon) LineIcon(WORK_BRIEFCASE_PATHS, Modifier.size(WORK_CHIP_ICON), content)
        Text(text, style = MaterialTheme.typography.labelLarge, color = content, fontWeight = FontWeight.SemiBold)
    }
}

/**
 * Home while Work is chosen: the date, the switch, the work apps above the bottom bar (sorted by name, as in
 * All Apps) and the same bottom bar. Work apps are not placed by hand here: the person's own Home pages keep
 * their layout. A right swipe opens Hub Peek, as on the first Home page.
 */
@Suppress("LongParameterList")
@Composable
internal fun WorkHomePage(
    apps: List<AppEntry>,
    /** TenSeven Spaces' copy in the work profile, opened by the Add apps tile; null hides the tile. */
    addApps: AppEntry?,
    columns: Int,
    iconSize: Int,
    labels: Boolean,
    refreshGeneration: Int,
    paused: Boolean?,
    onTogglePause: () -> Unit,
    actions: LauncherHomeActions,
    chips: @Composable () -> Unit,
) {
    val peek by rememberUpdatedState(actions.peek)
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background.overBackground(LocalHomeBackground.current))
            .testTag("work-home")
            .pointerInput(Unit) {
                var distance = 0f
                detectHorizontalDragGestures(
                    onDragStart = { distance = 0f },
                    onDragEnd = { if (distance >= viewConfiguration.touchSlop * 2) peek() },
                ) { _, dx -> distance += dx }
            },
    ) {
        DateHeader(refreshGeneration, compact = true)
        chips()
        if (paused == true) PausedCard(onTogglePause)
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = maxHeight)
                    .padding(horizontal = WORK_GRID_PADDING),
                // As on Home, the shortcuts sit just above the bottom bar, within thumb reach.
                verticalArrangement = Arrangement.Bottom,
            ) {
                val cells: List<AppEntry?> = if (addApps != null) apps + null else apps
                cells.chunked(columns.coerceAtLeast(1)).forEach { row ->
                    Row(Modifier.fillMaxWidth()) {
                        row.forEach { app ->
                            Box(Modifier.weight(1f)) {
                                if (app != null) {
                                    WorkAppCell(app, iconSize, labels, dimmed = paused == true) { actions.launch(app) }
                                } else if (addApps != null) {
                                    AddAppsCell(iconSize, labels) { actions.launch(addApps) }
                                }
                            }
                        }
                        repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
        LauncherHomeDock(page = 0, pages = 1, actions = actions)
    }
}

@Composable
private fun WorkAppCell(
    app: AppEntry,
    iconSize: Int,
    labels: Boolean,
    dimmed: Boolean,
    onClick: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .heightIn(min = homeCellHeight(iconSize, labels))
            .sableFocusRing()
            .clickable(onClick = onClick)
            .semantics { contentDescription = app.label }
            .alpha(if (dimmed) WORK_PAUSED_ALPHA else 1f)
            .padding(WORK_CELL_PADDING),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        AppMark(app, iconSize)
        if (labels) {
            Text(
                app.label,
                style = MaterialTheme.typography.labelMedium,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** The last cell of the Work view: opens TenSeven Spaces in the work profile, where work apps are added. */
@Composable
private fun AddAppsCell(
    iconSize: Int,
    labels: Boolean,
    onClick: () -> Unit,
) {
    val label = stringResource(R.string.work_add_apps)
    Column(
        Modifier
            .fillMaxWidth()
            .heightIn(min = homeCellHeight(iconSize, labels))
            .testTag("work-add-apps")
            .sableFocusRing()
            .clickable(onClick = onClick)
            .semantics { contentDescription = label }
            .padding(WORK_CELL_PADDING),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        LineIcon(WORK_ADD_PATHS, Modifier.size(iconSize.dp), MaterialTheme.colorScheme.onSurface)
        if (labels) {
            Text(label, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center, maxLines = 1)
        }
    }
}

@Composable
private fun PausedCard(onResume: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxWidth()
            .padding(WORK_CARD_MARGIN)
            .clip(WORK_CARD_SHAPE)
            .background(colors.surface.copy(alpha = WORK_CHIP_SURFACE_ALPHA))
            .border(1.dp, colors.outlineVariant, WORK_CARD_SHAPE)
            .padding(WORK_CARD_PADDING),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(WORK_CHIP_GAP),
    ) {
        Text(
            stringResource(R.string.work_paused_title),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            stringResource(R.string.work_paused_body),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        ProfileChip(stringResource(R.string.work_resume), on = true, icon = false, onClick = onResume)
    }
}
