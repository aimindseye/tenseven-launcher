package io.github.aimindseye.tenseven.ui

import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetProviderInfo
import android.widget.FrameLayout
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.core.graphics.drawable.toBitmap
import io.github.aimindseye.tenseven.R
import io.github.aimindseye.tenseven.design.sableFocusRing
import io.github.aimindseye.tenseven.model.WidgetPickerOrder
import io.github.aimindseye.tenseven.model.WidgetSizing
import io.github.aimindseye.tenseven.platform.WidgetHostController
import io.github.aimindseye.tenseven.platform.WidgetHostStore

/**
 * The Widgets page, where all widgets live: first the built-in ones Launcher Settings turned on (Calendar, Alarm,
 * Battery, Now playing), then other apps' Android widgets in one scrolling column, at the width of the page and
 * the height each widget asks for. Edit mode dims each added widget and puts Up, Down and Remove in a row under it
 * (a widget is drawn by another app and takes touches itself, so the controls cannot sit on it).
 */
@Composable
internal fun WidgetsPage(
    controller: WidgetHostController?,
    ids: List<Int>,
    modifier: Modifier = Modifier,
    builtIn: (@Composable () -> Unit)? = null,
) {
    var editing by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf(false) }
    Column(
        modifier = modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                stringResource(R.string.widgets_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f),
            )
            if (controller != null && ids.isNotEmpty()) {
                PageButton(stringResource(if (editing) R.string.widgets_done else R.string.widgets_edit)) { editing = !editing }
            }
            if (controller != null) PageButton(stringResource(R.string.widgets_add)) { picking = true }
        }
        val hasAdded = controller != null && ids.isNotEmpty()
        if (!hasAdded && builtIn == null) {
            Text(
                stringResource(R.string.widgets_empty),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Column(
                modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                builtIn?.invoke()
                if (controller != null) ids.forEach { id -> WidgetItem(controller, id, editing) }
            }
        }
    }
    if (picking && controller != null) {
        WidgetPicker(
            providers = controller.providers(),
            onPick = {
                picking = false
                controller.begin(it)
            },
            onDismiss = { picking = false },
        )
    }
}

@Composable
internal fun WidgetItem(
    controller: WidgetHostController,
    id: Int,
    editing: Boolean,
    onMovePage: (() -> Unit)? = null,
) {
    val density = LocalDensity.current.density
    val context = LocalContext.current
    val sizes = remember(context) { WidgetHostStore(context) }
    val info = rememberWidgetInfo(controller, id)
    val suggested = WidgetSizing.heightDp(info?.minHeight ?: 0, density)
    val canResize = info != null && info.resizeMode and AppWidgetProviderInfo.RESIZE_VERTICAL != 0
    val bounds =
        if (info != null && canResize) {
            WidgetSizing.boundsDp(info.minResizeHeight, info.maxResizeHeight, density)
        } else {
            WidgetSizing.MIN_DP..WidgetSizing.MAX_DP
        }
    var height by remember(id, suggested, bounds) {
        mutableIntStateOf(sizes.height(id, suggested).coerceIn(bounds))
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        BoxWithConstraints(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(height.dp)
                    .alpha(if (editing) 0.4f else 1f)
                    .background(MaterialTheme.colorScheme.surface, MaterialTheme.shapes.medium),
        ) {
            val widthDp = maxWidth.value.toInt()
            androidx.compose.runtime.key(info?.provider, info?.profile) {
                if (info != null) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { context -> controller.createView(id) ?: FrameLayout(context) },
                        update = { view ->
                            // Report available space so the widget can choose its layout.
                            if (view is AppWidgetHostView) {
                                runCatching { updateHostedWidgetSize(view, widthDp, height) }
                            }
                        },
                    )
                }
            }
            if (info == null) Text("Widget unavailable · unlock its profile or remove it", Modifier.padding(8.dp))
            // While editing, touches must not reach the widget underneath.
            if (editing) {
                Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { } })
            }
        }
        if (editing) {
            WidgetEditControls(controller, id, suggested, bounds.takeIf { canResize }) { height = it }
            if (onMovePage != null) PageButton("Move to Home page", onClick = onMovePage)
        }
    }
}

@Composable
internal fun WidgetPicker(
    providers: List<AppWidgetProviderInfo>,
    onPick: (AppWidgetProviderInfo) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val density = LocalDensity.current.density
    val rows =
        remember(providers) {
            val pm = context.packageManager
            val entries =
                providers.map { info ->
                    val app = runCatching { pm.getApplicationLabel(pm.getApplicationInfo(info.provider.packageName, 0)).toString() }
                    val name = runCatching { info.loadLabel(pm) }.getOrDefault(info.provider.shortClassName)
                    WidgetPickerOrder.Entry(info, info.provider.packageName, app.getOrDefault(info.provider.packageName), name)
                }
            WidgetPickerOrder.arrange(entries, context.packageName).map { PickerRow(it.item, it.app, it.name) }
        }
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    stringResource(R.string.widgets_picker_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (rows.isEmpty()) {
                    Text(
                        stringResource(R.string.widgets_none_installed),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f, fill = false).heightIn(max = 560.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(rows, key = { it.info.provider.flattenToString() + it.info.profile }) { row ->
                            val icon =
                                remember(row.info) {
                                    runCatching {
                                        row.info
                                            .loadIcon(context, 0)
                                            .toBitmap(96, 96)
                                            .asImageBitmap()
                                    }.getOrNull()
                                }
                            Surface(
                                onClick = { onPick(row.info) },
                                modifier = Modifier.fillMaxWidth().sableFocusRing(),
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    if (icon != null) Image(icon, contentDescription = null, modifier = Modifier.size(36.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(row.name, color = MaterialTheme.colorScheme.onSurface)
                                        Text(
                                            row.app + " · " +
                                                WidgetSizing.cells(row.info.minWidth, density) + " × " +
                                                WidgetSizing.cells(row.info.minHeight, density),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                PageButton(stringResource(R.string.widgets_cancel), onClick = onDismiss)
            }
        }
    }
}

private data class PickerRow(
    val info: AppWidgetProviderInfo,
    val app: String,
    val name: String,
)

@Composable
internal fun PageButton(
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.sableFocusRing(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Text(
            label,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

/** The widgets shown as tiles on the home screen, and the host that draws them; read where the tiles are laid out. */
internal class HomeWidgets(
    val controller: WidgetHostController?,
    val ids: List<Int>,
)

/**
 * What sits behind Home and the lock screen: the Android wallpaper or plain black. Every surface that is drawn over it
 * asks [overBackground], so with the wallpaper on nothing paints a strip over it.
 */
internal enum class HomeBackground { Solid, Wallpaper }

internal val LocalHomeBackground = androidx.compose.runtime.compositionLocalOf { HomeBackground.Solid }

internal fun Color.overBackground(background: HomeBackground): Color =
    if (background == HomeBackground.Wallpaper) Color.Transparent else this

internal val LocalHomeWidgets = androidx.compose.runtime.compositionLocalOf { HomeWidgets(null, emptyList()) }

/** The theme plus the home widgets, so the tiles deep in the Start screen reach them without a long parameter chain. */
@Composable
internal fun SableThemeWithWidgets(
    appearance: io.github.aimindseye.tenseven.design.SableAppearance,
    controller: WidgetHostController?,
    ids: List<Int>,
    background: HomeBackground = HomeBackground.Solid,
    content: @Composable () -> Unit,
) {
    io.github.aimindseye.tenseven.design.SableTheme(appearance = appearance) {
        androidx.compose.runtime.CompositionLocalProvider(
            LocalHomeWidgets provides HomeWidgets(controller, ids),
            LocalHomeBackground provides background,
            content = content,
        )
    }
}

// Compose Unit renderers require PascalCase; exception is local to this renderer.
@Composable
private fun WidgetEditControls(
    controller: WidgetHostController,
    id: Int,
    suggested: Int,
    bounds: IntRange?,
    onHeight: (Int) -> Unit,
) {
    val context = LocalContext.current
    val sizes = remember(context) { WidgetHostStore(context) }

    if (bounds != null) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PageButton("Shorter", Modifier.weight(1f)) { onHeight(sizes.resize(id, suggested, -1, bounds)) }
            PageButton("Taller", Modifier.weight(1f)) { onHeight(sizes.resize(id, suggested, 1, bounds)) }
        }
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PageButton(stringResource(R.string.widgets_up), Modifier.weight(1f)) { controller.move(id, -1) }
        PageButton(stringResource(R.string.widgets_down), Modifier.weight(1f)) { controller.move(id, 1) }
        PageButton(stringResource(R.string.widgets_remove), Modifier.weight(1f)) { controller.remove(id) }
    }
}

private fun updateHostedWidgetSize(
    view: AppWidgetHostView,
    widthDp: Int,
    heightDp: Int,
) {
    view.updateAppWidgetSize(android.os.Bundle(), listOf(android.util.SizeF(widthDp.toFloat(), heightDp.toFloat())))
}
