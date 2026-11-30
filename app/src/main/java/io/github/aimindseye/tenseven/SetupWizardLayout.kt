package io.github.aimindseye.tenseven

import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.aimindseye.tenseven.model.TablerGlyphPaths
import io.github.aimindseye.tenseven.ui.LineIcon

@Composable
internal fun SetupInfo(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
internal fun SetupIcon(name: String) {
    LineIcon(
        TablerGlyphPaths.BY_NAME.getValue(name),
        Modifier.size(20.dp),
        MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
