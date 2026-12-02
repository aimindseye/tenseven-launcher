package io.github.aimindseye.tenseven.ui

import android.appwidget.AppWidgetProviderInfo
import android.content.pm.ShortcutInfo
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import io.github.aimindseye.tenseven.design.sableFocusRing
import io.github.aimindseye.tenseven.model.HomeDropTarget
import io.github.aimindseye.tenseven.model.HomeEntry
import io.github.aimindseye.tenseven.model.HomeFolder
import io.github.aimindseye.tenseven.model.LauncherWorkspace
import io.github.aimindseye.tenseven.model.WidgetPickerOrder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * A panel drawn inside Home (not a separate window, as a dialog would be), so Home's drag layer reaches it: an app
 * dragged out of a folder, or a shortcut or widget dragged out of a menu, carries on straight onto the grid.
 */
@Composable
internal fun HomePanel(
    onDismiss: () -> Unit,
    onBounds: (androidx.compose.ui.geometry.Rect?) -> Unit,
    alignment: Alignment = Alignment.Center,
    content: @Composable () -> Unit,
) {
    DisposableEffect(Unit) { onDispose { onBounds(null) } }
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = SCRIM_ALPHA))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss)
            .semantics { contentDescription = "Close" },
        contentAlignment = alignment,
    ) {
        Surface(
            modifier =
                Modifier
                    .padding(12.dp)
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .onGloballyPositioned { onBounds(it.boundsInRoot()) }
                    // Taps inside the panel stay in it.
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Box(Modifier.padding(12.dp)) { content() }
        }
    }
}

private const val SCRIM_ALPHA = 0.45f
private const val FOLDER_COLUMNS = 4

/**
 * An open folder, as on Android: its apps in a grid, its name editable in place. Tap an app to open it; hold one to
 * move it inside the folder, or drag it out onto Home. A folder left with one app turns back into that app.
 */
@Suppress("LongParameterList", "LongMethod")
@Composable
internal fun HomeFolderPanel(
    folder: HomeFolder,
    items: Map<String, HomeEntry>,
    drag: HomeDragState,
    iconSize: Int,
    onDismiss: () -> Unit,
    onRename: (String) -> Unit,
    onAddApps: () -> Unit,
    onOpen: (String) -> Unit,
    onMenu: (String) -> Unit,
) {
    var draft by rememberSaveable(folder.name) { mutableStateOf(folder.name) }
    val close = {
        if (draft.isNotBlank() && draft != folder.name) onRename(draft)
        onDismiss()
    }
    DisposableEffect(Unit) { onDispose { drag.folderCells.clear() } }
    HomePanel(onDismiss = close, onBounds = { drag.folderPanel = it }) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it.take(LauncherWorkspace.MAX_TITLE) },
                label = { Text("Folder name") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (draft.isNotBlank()) onRename(draft) }),
                modifier = Modifier.fillMaxWidth(),
            )
            if (folder.members.isEmpty()) Text("Use Add apps to fill this folder.")
            val accent = MaterialTheme.colorScheme.primary
            Column(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
                folder.members.withIndex().chunked(FOLDER_COLUMNS).forEach { row ->
                    Row(Modifier.fillMaxWidth()) {
                        row.forEach { (index, key) ->
                            val entry = items[key]
                            val label = entry?.label ?: "Unavailable"
                            val lifted = drag.key == key && drag.source is HomeDragSource.Folder
                            val ring = if (drag.target == HomeDropTarget.FolderSlot(index)) accent else Color.Transparent
                            Column(
                                Modifier
                                    .weight(1f)
                                    .heightIn(min = 72.dp)
                                    .onGloballyPositioned { drag.folderCells[index] = it.boundsInRoot() }
                                    .border(2.dp, ring, RoundedCornerShape(8.dp))
                                    .homeMenuKey { onMenu(key) }
                                    .sableFocusRing()
                                    .clickable { if (entry != null) onOpen(key) else onMenu(key) }
                                    .semantics { contentDescription = label }
                                    .padding(4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                Box(Modifier.size(iconSize.dp), contentAlignment = Alignment.Center) {
                                    if (entry != null && !lifted) HomeEntryMark(entry, iconSize)
                                }
                                Text(
                                    label,
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                        repeat(FOLDER_COLUMNS - row.size) { Box(Modifier.weight(1f)) }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                HomeChoice("Add apps", onAddApps)
                HomeChoice("Done", close)
            }
        }
    }
}

/**
 * The menu held on a shortcut or folder: the app's own shortcuts first (tap to open one, hold to drag it onto
 * Home), then what can be done with the item itself.
 */
@Composable
internal fun HomeItemMenu(
    title: String,
    offered: List<Pair<String, ShortcutInfo>>,
    drag: HomeDragState,
    onDismiss: () -> Unit,
    onShortcut: (ShortcutInfo) -> Unit,
    actions: @Composable () -> Unit,
) {
    DisposableEffect(Unit) { onDispose { drag.popupRows.clear() } }
    HomePanel(onDismiss = onDismiss, onBounds = { drag.popupPanel = it }) {
        Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
            Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(bottom = 6.dp))
            offered.forEach { (key, info) ->
                val label = HomeEntry.Shortcut(info).label
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .onGloballyPositioned { drag.popupRows[key] = it.boundsInRoot() }
                        .sableFocusRing()
                        .clickable { onShortcut(info) }
                        .padding(6.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ShortcutMark(info, label, SHORTCUT_ICON)
                    Text(label, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (offered.isNotEmpty()) {
                Text(
                    "Hold a shortcut to place it on Home.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 4.dp),
                )
            }
            actions()
        }
    }
}

private const val SHORTCUT_ICON = 28

/** One widget on offer in the sheet, with the cells it takes on Home. */
internal data class HomeWidgetOffer(
    val key: String,
    val info: AppWidgetProviderInfo,
    val app: String,
    val name: String,
    val spanX: Int,
    val spanY: Int,
)

/**
 * The widget sheet, as on Android: every widget grouped by app, with its preview and size in cells. Tap one to put
 * it in the first free place on this page, or hold it and drag it to where it should go.
 */
@Composable
internal fun HomeWidgetSheet(
    offers: List<HomeWidgetOffer>,
    drag: HomeDragState,
    onDismiss: () -> Unit,
    onAdd: (HomeWidgetOffer) -> Unit,
) {
    DisposableEffect(Unit) { onDispose { drag.sheetRows.clear() } }
    HomePanel(onDismiss = onDismiss, onBounds = { drag.sheetPanel = it }, alignment = Alignment.BottomCenter) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Widgets", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                HomeChoice("Close", onDismiss)
            }
            if (offers.isEmpty()) {
                Text("No widgets are installed.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Text(
                    "Tap to add, or hold and drag onto Home.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            LazyColumn(Modifier.heightIn(max = 460.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                offers.groupBy { it.app }.forEach { (app, group) ->
                    item(key = "app:$app") {
                        Text(
                            app,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                    items(group, key = { it.key }) { offer -> WidgetOfferRow(offer, drag, onAdd) }
                }
            }
        }
    }
}

@Composable
private fun WidgetOfferRow(
    offer: HomeWidgetOffer,
    drag: HomeDragState,
    onAdd: (HomeWidgetOffer) -> Unit,
) {
    val context = LocalContext.current
    val preview by produceState<ImageBitmap?>(null, offer.key) {
        value =
            withContext(Dispatchers.IO) {
                runCatching {
                    val dpi = context.resources.displayMetrics.densityDpi
                    (offer.info.loadPreviewImage(context, dpi) ?: offer.info.loadIcon(context, dpi))
                        ?.let { drawable ->
                            val width = drawable.intrinsicWidth.coerceIn(1, PREVIEW_MAX_PX)
                            val height = drawable.intrinsicHeight.coerceIn(1, PREVIEW_MAX_PX)
                            drawable.toBitmap(width, height).asImageBitmap()
                        }
                }.getOrNull()
            }
    }
    DisposableEffect(offer.key) { onDispose { drag.sheetRows.remove(offer.key) } }
    Surface(
        onClick = { onAdd(offer) },
        modifier =
            Modifier
                .fillMaxWidth()
                .onGloballyPositioned { drag.sheetRows[offer.key] = it.boundsInRoot() }
                .sableFocusRing(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Row(Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(width = 96.dp, height = 64.dp), contentAlignment = Alignment.Center) {
                preview?.let { Image(it, contentDescription = null, modifier = Modifier.heightIn(max = 64.dp)) }
            }
            Column(Modifier.weight(1f)) {
                Text(offer.name, color = MaterialTheme.colorScheme.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    "${offer.spanX} × ${offer.spanY}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private const val PREVIEW_MAX_PX = 480

/** The widgets on offer, in the picker's order (TenSeven's own first, then by app), with their spans on this grid. */
internal fun homeWidgetOffers(
    context: android.content.Context,
    providers: List<AppWidgetProviderInfo>,
    span: (AppWidgetProviderInfo) -> Pair<Int, Int>,
): List<HomeWidgetOffer> {
    val pm = context.packageManager
    val entries =
        providers.map { info ->
            val app = runCatching { pm.getApplicationLabel(pm.getApplicationInfo(info.provider.packageName, 0)).toString() }
            val name = runCatching { info.loadLabel(pm) }.getOrDefault(info.provider.shortClassName)
            WidgetPickerOrder.Entry(info, info.provider.packageName, app.getOrDefault(info.provider.packageName), name)
        }
    return WidgetPickerOrder.arrange(entries, context.packageName).map {
        val (spanX, spanY) = span(it.item)
        HomeWidgetOffer(it.item.provider.flattenToString() + "#" + it.item.profile.hashCode(), it.item, it.app, it.name, spanX, spanY)
    }
}
