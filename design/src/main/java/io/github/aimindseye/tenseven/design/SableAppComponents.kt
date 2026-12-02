package io.github.aimindseye.tenseven.design

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.KeyEvent
import android.view.KeyEvent as AndroidKeyEvent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import io.github.aimindseye.tenseven.design.DesignText.t

// Components the TenSeven companion apps share with Sable's apps (Notes, Tasks, Media, Compass).

@Composable
fun SableScreen(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .sableScreenPadding(),
            verticalArrangement = Arrangement.spacedBy(sableScreenGap()),
            content = content,
        )
    }
}

@Composable
fun SableActionButton(
    text: String,
    modifier: Modifier = Modifier,
    primary: Boolean = true,
    onClick: () -> Unit,
) {
    if (primary) {
        // The label takes whichever of black or white reads better on the accent, so a light accent never gets pale text.
        val container = MaterialTheme.colorScheme.primary
        val label = if (container.luminance() > READABLE_ON_LIGHT_LUMINANCE) Color.Black else Color.White
        Button(
            onClick = onClick,
            modifier = modifier.heightIn(min = SableSize.TouchTarget),
            shape = MaterialTheme.shapes.medium,
            colors = ButtonDefaults.buttonColors(containerColor = container, contentColor = label),
        ) {
            Text(text)
        }
    } else {
        OutlinedButton(
            onClick = onClick,
            modifier = modifier.heightIn(min = SableSize.TouchTarget),
            shape = MaterialTheme.shapes.medium,
        ) {
            Text(text)
        }
    }
}

@Composable
fun SableHeroHeader(
    title: String,
    modifier: Modifier = Modifier,
    eyebrow: String? = null,
    subtitle: String? = null,
) {
    if (isSableShortWindow()) {
        SableShortHeader(title = title, eyebrow = eyebrow, modifier = modifier)
        return
    }
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(SableSpacing.Sm),
    ) {
        if (eyebrow != null) {
            Text(
                text = eyebrow,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.displayLarge,
            color = MaterialTheme.colorScheme.onBackground,
            fontWeight = FontWeight.Light,
        )
        if (subtitle != null) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Box(
            modifier =
                Modifier
                    .padding(top = SableSpacing.Sm)
                    .width(SableSpacing.Xxxl)
                    .height(SableSize.AccentBarWidth)
                    .background(MaterialTheme.colorScheme.primary),
        )
    }
}

@Composable
fun SableValuePanel(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    supportingText: String? = null,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier.padding(sablePanelPadding()),
            verticalArrangement = Arrangement.spacedBy(if (isSableShortWindow()) SableSpacing.Xs else SableSpacing.Sm),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (supportingText != null) {
                Text(
                    text = supportingText,
                    modifier = Modifier.wrapContentWidth(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
fun SableTile(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    active: Boolean = false,
    onClick: () -> Unit,
) {
    val container =
        if (active) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        }
    val content =
        if (active) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSurface
        }

    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = SableSize.TouchTarget),
        shape = MaterialTheme.shapes.medium,
        color = container,
        contentColor = content,
        border =
            BorderStroke(
                1.dp,
                if (active) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                },
            ),
        tonalElevation = 0.dp,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(sablePanelPadding()),
            verticalArrangement = Arrangement.spacedBy(SableSpacing.Sm),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = content.copy(alpha = 0.82f),
                )
            }
        }
    }
}

/**
 * Top-level destinations without clipping: at most three slots on compact or
 * square windows (two plus "more" when four or more exist), labels on one line,
 * and secondary destinations in a keyboard-reachable "more" menu.
 */
@Composable
fun SableAdaptiveTopNav(
    destinations: List<SableDestination>,
    selectedId: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = MaterialTheme.colorScheme.primary,
) {
    val metrics = rememberSableLayoutMetrics()
    val style = MaterialTheme.typography.titleMedium
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val availableDp = with(density) { constraints.maxWidth.toDp().value }
        val layout =
            remember(destinations, selectedId, metrics, availableDp, style) {
                SableNavigationPolicy.layout(
                    destinations = destinations,
                    selectedId = selectedId,
                    metrics = metrics,
                    availableWidthDp = availableDp,
                ) { label ->
                    with(density) { measurer.measure(label, style, maxLines = 1).size.width.toDp().value }
                }
            }
        var moreOpen by remember { mutableStateOf(false) }
        val overflowSelected = layout.overflow.any { it.id == selectedId }

        Row(modifier = Modifier.fillMaxWidth()) {
            layout.visible.forEach { destination ->
                SableNavTab(
                    label = destination.label,
                    selected = destination.id == selectedId,
                    accent = accent,
                    onClick = { onSelect(destination.id) },
                    modifier = Modifier.weight(1f),
                )
            }
            if (layout.hasOverflow) {
                Box(modifier = Modifier.weight(1f)) {
                    SableNavTab(
                        label = SableNavigationPolicy.MORE_LABEL,
                        selected = overflowSelected,
                        accent = accent,
                        description =
                            t("sable_more_destinations", layout.overflow.joinToString(", ") { it.label }),
                        onClick = { moreOpen = true },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    DropdownMenu(expanded = moreOpen, onDismissRequest = { moreOpen = false }) {
                        layout.overflow.forEach { destination ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = destination.label,
                                        color = if (destination.id == selectedId) accent else Color.Unspecified,
                                    )
                                },
                                onClick = {
                                    moreOpen = false
                                    onSelect(destination.id)
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Mini-player that always communicates state: primary text, a state label, a
 * labelled play/pause button and progress only when meaningful. Renders
 * nothing when [model] is null (no solid accent bar without meaning).
 */
@Composable
fun SableMiniPlayer(
    model: SableMiniPlayerModel?,
    onToggle: () -> Unit,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    menuActions: List<SableRowAction> = emptyList(),
    onMenuAction: (SableRowAction) -> Unit = {},
) {
    if (model == null) return
    var menuOpen by remember { mutableStateOf(false) }
    Surface(
        onClick = onOpen,
        modifier =
            modifier
                .fillMaxWidth()
                .sableFocusRing()
                .semantics { contentDescription = model.contentDescription },
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column {
            Row(
                modifier = Modifier.padding(horizontal = SableSpacing.Md, vertical = SableSpacing.Sm),
                horizontalArrangement = Arrangement.spacedBy(SableSpacing.Sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = model.primary,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = listOfNotNull(model.stateLabel, model.secondary).joinToString(" · "),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                SableSquareAction(
                    text = if (model.toggle == SableMiniPlayerToggle.Pause) "❚❚" else "▶",
                    description = model.toggleLabel,
                    active = true,
                    onClick = onToggle,
                )
                if (menuActions.isNotEmpty()) {
                    Box {
                        SableSquareAction(text = "⋯", description = t("sable_more_actions"), onClick = { menuOpen = true })
                        SableActionMenu(menuOpen, menuActions, { menuOpen = false }, onMenuAction)
                    }
                }
            }
            val progress = model.progress
            if (progress != null) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth().height(3.dp),
                )
            }
        }
    }
}

/**
 * Dense list row: 1–2 line title, 1 line subtitle, at most one primary
 * trailing action on compact layouts and everything else in a "⋯" menu that is
 * also reachable with the Menu key. Minimum 48 dp, visible focus.
 */
@Composable
fun SableDenseRow(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    actions: List<SableRowAction> = emptyList(),
    onAction: (SableRowAction) -> Unit = {},
    leading: (@Composable () -> Unit)? = null,
) {
    val metrics = rememberSableLayoutMetrics()
    val split = remember(actions, metrics) { SableDenseRowPolicy.split(actions, metrics) }
    var menuOpen by remember { mutableStateOf(false) }

    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = SableSize.TouchTarget)
                .onPreviewKeyEvent { event ->
                    val native = event.nativeKeyEvent
                    if (native.keyCode == AndroidKeyEvent.KEYCODE_MENU && split.overflow.isNotEmpty()) {
                        if (event.type == KeyEventType.KeyUp) menuOpen = true
                        true
                    } else {
                        false
                    }
                },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(SableSpacing.Sm),
    ) {
        Row(
            modifier =
                Modifier
                    .weight(1f)
                    .heightIn(min = SableSize.TouchTarget)
                    .sableFocusRing()
                    .clickable(onClick = onClick)
                    .padding(vertical = SableSpacing.Xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(SableSpacing.Md),
        ) {
            leading?.invoke()
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = SableResponsive.PRIMARY_TEXT_MAX_LINES,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = SableResponsive.SECONDARY_TEXT_MAX_LINES,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        split.trailing.forEach { action ->
            SableSquareAction(
                text = actionGlyph(action),
                description = action.label,
                active = action.primary,
                onClick = { onAction(action) },
            )
        }
        if (split.overflow.isNotEmpty()) {
            Box {
                SableSquareAction(text = "⋯", description = t("sable_more_actions_for", title), onClick = { menuOpen = true })
                SableActionMenu(menuOpen, split.overflow, { menuOpen = false }, onAction)
            }
        }
    }
}

/** Where T, B, Space and Shift+Space take a plain scrolling screen. Pure, so it is JVM-tested. */
object SableScrollKeys {
    /** The scroll offset [move] goes to, or null when it is not a scroll move or nothing would change. */
    fun destination(
        move: SableListMove,
        value: Int,
        max: Int,
        viewport: Int,
    ): Int? {
        val page = viewport * PAGE_NUMERATOR / PAGE_DENOMINATOR
        val to =
            when (move) {
                SableListMove.Top -> 0
                SableListMove.Bottom -> max
                SableListMove.PageDown -> value + page
                SableListMove.PageUp -> value - page
                SableListMove.Next, SableListMove.Previous -> return null
            }
        return to.coerceIn(0, max.coerceAtLeast(0)).takeIf { it != value }
    }

    // A page keeps a tenth of the screen in view, so the eye keeps its place.
    private const val PAGE_NUMERATOR = 9
    private const val PAGE_DENOMINATOR = 10
}

/**
 * A vertically scrolling screen with the BlackBerry keys: T top, B bottom, Space page down and Shift+Space page up.
 * It acts only on a key nothing inside took (a text field keeps its letters, a button its Space), so screens that
 * have their own list keys keep them. Use in place of `verticalScroll(rememberScrollState())`.
 */
@Composable
fun Modifier.sableVerticalScroll(): Modifier {
    val state = rememberScrollState()
    return sableScrollKeys(state).verticalScroll(state)
}

/** "Back to latest" action shown while the newest content is scrolled out of view. */
@Composable
fun SableReturnToCurrent(
    visible: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    label: String = "latest",
) {
    if (!visible) return
    Surface(
        onClick = onClick,
        modifier =
            modifier
                .heightIn(min = SableSize.TouchTarget)
                .sableFocusRing()
                .semantics { contentDescription = t("sable_return_to", label) },
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
    ) {
        Box(
            modifier = Modifier.heightIn(min = SableSize.TouchTarget).padding(horizontal = SableSpacing.Lg),
            contentAlignment = Alignment.Center,
        ) {
            Text(text = "↓ $label", style = MaterialTheme.typography.labelLarge)
        }
    }
}
private const val READABLE_ON_LIGHT_LUMINANCE = 0.3f

/**
 * The page and hero header in a short window: one line, eyebrow then title, and the subtitle (when
 * there is one) as one muted line, so the screen's content starts right under it.
 */
@Composable
private fun SableShortHeader(
    title: String,
    modifier: Modifier = Modifier,
    eyebrow: String? = null,
    subtitle: String? = null,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(SableSpacing.Sm)) {
            if (eyebrow != null) {
                Text(
                    text = eyebrow,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(bottom = 2.dp),
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (subtitle != null) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SableNavTab(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier,
    description: String? = null,
) {
    val content =
        @Composable {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = SableSize.TouchTarget)
                        .padding(horizontal = SableSpacing.Sm, vertical = SableSpacing.Xs),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                    color = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
                Box(
                    modifier =
                        Modifier
                            .padding(top = SableSpacing.Xs)
                            .fillMaxWidth(if (selected) 0.6f else 0.2f)
                            .height(if (selected) 3.dp else 1.dp)
                            .background(if (selected) accent else MaterialTheme.colorScheme.outlineVariant),
                )
            }
        }
    val tabModifier =
        modifier
            .sableFocusRing()
            .semantics {
                role = Role.Tab
                this.selected = selected
                this.contentDescription = description ?: label
            }
    Surface(
        onClick = onClick,
        modifier = tabModifier,
        color = Color.Transparent,
    ) {
        content()
    }
}

/** Short glyph for well-known row actions; the label is always the accessible name. */
private fun actionGlyph(action: SableRowAction): String =
    when (action.id) {
        "play" -> "▶"
        "pause" -> "❚❚"
        else -> action.label
    }

@Composable
private fun SableActionMenu(
    expanded: Boolean,
    actions: List<SableRowAction>,
    onDismiss: () -> Unit,
    onAction: (SableRowAction) -> Unit,
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        actions.forEach { action ->
            DropdownMenuItem(
                text = {
                    Text(
                        text = action.label,
                        color = if (action.destructive) MaterialTheme.colorScheme.error else Color.Unspecified,
                    )
                },
                onClick = {
                    onDismiss()
                    onAction(action)
                },
            )
        }
    }
}

@Composable
private fun Modifier.sableScrollKeys(state: ScrollState): Modifier {
    val scope = rememberCoroutineScope()
    var viewport by remember { mutableIntStateOf(0) }
    return onSizeChanged { viewport = it.height }.onKeyEvent { event ->
        val native = event.nativeKeyEvent
        val chord = native.isAltPressed || native.isCtrlPressed || native.isMetaPressed
        val move =
            SableListKeys.command(
                native.keyCode,
                native.isShiftPressed,
                chord,
                owned = setOf(SableListMove.Next, SableListMove.Previous),
            )
        val to = move?.let { SableScrollKeys.destination(it, state.value, state.maxValue, viewport) }
        if (to == null) {
            false
        } else {
            if (event.type == KeyEventType.KeyDown) scope.launch { state.animateScrollTo(to) }
            true
        }
    }
}
