package io.github.aimindseye.tenseven.ui

import android.content.pm.ShortcutInfo
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import io.github.aimindseye.tenseven.model.HomeEntry
import io.github.aimindseye.tenseven.platform.AppShortcuts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** An app's icon, or a pinned shortcut's own icon (loaded off the main thread). */
@Composable
internal fun HomeEntryMark(
    entry: HomeEntry,
    size: Int,
) {
    when (entry) {
        is HomeEntry.App -> AppMark(entry.app, size)
        is HomeEntry.Shortcut -> ShortcutMark(entry.info, entry.label, size)
    }
}

@Composable
internal fun ShortcutMark(
    info: ShortcutInfo,
    label: String,
    size: Int,
) {
    val context = LocalContext.current
    val shortcuts = remember(context) { AppShortcuts(context) }
    val px = with(LocalDensity.current) { size.dp.roundToPx() }.coerceAtLeast(1)
    val icon by produceState<ImageBitmap?>(null, info.`package`, info.id, px) {
        value = withContext(Dispatchers.IO) { runCatching { shortcuts.icon(info)?.toBitmap(px, px)?.asImageBitmap() }.getOrNull() }
    }
    val loaded = icon
    if (loaded != null) {
        Image(loaded, contentDescription = null, modifier = Modifier.size(size.dp))
    } else {
        Box(
            Modifier.size(size.dp).background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                label.take(1).uppercase(),
                fontWeight = FontWeight.Bold,
                fontSize = (size * 0.45f).sp,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

/** A folder's icon: its first four apps in a square, or the folder glyph when it is empty. */
@Composable
internal fun HomeFolderMark(
    entries: List<HomeEntry>,
    size: Int,
) {
    if (entries.isEmpty()) {
        FolderGlyph(size)
        return
    }
    Box(
        Modifier.size(size.dp).background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(6.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            entries.take(4).chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    row.forEach { HomeEntryMark(it, (size - 6) / 2) }
                }
            }
        }
    }
}
