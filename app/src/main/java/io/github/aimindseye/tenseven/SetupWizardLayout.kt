package io.github.aimindseye.tenseven

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.aimindseye.tenseven.design.sableFocusRing
import io.github.aimindseye.tenseven.model.TablerGlyphPaths
import io.github.aimindseye.tenseven.onboarding.Setup2Stage
import io.github.aimindseye.tenseven.ui.LineIcon

@Composable
internal fun SetupWizardHeader(stage: Setup2Stage) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("TenSeven Setup", style = MaterialTheme.typography.titleMedium)
        val steps = Setup2Stage.entries
        Row(
            Modifier.semantics { contentDescription = "Step ${stage.ordinal + 1} of ${steps.size}" },
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            steps.forEach { step ->
                val color = if (step == stage) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                Box(Modifier.size(width = 19.dp, height = 4.dp).background(color, RoundedCornerShape(2.dp)))
            }
        }
    }
    Text(stage.title, style = MaterialTheme.typography.headlineSmall)
}

@Composable
internal fun SetupWizardNavigation(
    stage: Setup2Stage,
    onBack: () -> Unit,
    onNext: () -> Unit,
) {
    val shape = RoundedCornerShape(6.dp)
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Box {
            if (stage != Setup2Stage.WELCOME) {
                OutlinedButton(onClick = onBack, modifier = Modifier.sableFocusRing(), shape = shape) { Text("Back") }
            }
        }
        Button(onClick = onNext, modifier = Modifier.sableFocusRing(), shape = shape) {
            Text(if (stage == Setup2Stage.REVIEW) "Open Home" else stringResource(R.string.setup_next))
        }
    }
}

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

@Composable
internal fun SetupStatusRow(
    title: String,
    status: String,
    icon: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SetupIcon(icon)
        Text(title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Text(status, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.End)
    }
}

@Composable
internal fun SetupSettingsLink(
    title: String,
    icon: String,
    onClick: () -> Unit,
) {
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .sableFocusRing()
            .clickable(onClick = onClick),
        horizontalArrangement = Arrangement.spacedBy(9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SetupIcon(icon)
        Text(title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Text("›", style = MaterialTheme.typography.titleLarge)
    }
}
