package io.github.aimindseye.tenseven.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.aimindseye.tenseven.design.sableFocusRing
import io.github.aimindseye.tenseven.model.AppEntry
import io.github.aimindseye.tenseven.model.HomeFolder
import io.github.aimindseye.tenseven.model.LauncherWorkspace
import io.github.aimindseye.tenseven.model.stableKey

internal fun Modifier.homeMenuKey(onMenu: () -> Unit): Modifier =
    onPreviewKeyEvent { event ->
        val key = event.nativeKeyEvent
        val menu =
            key.keyCode == android.view.KeyEvent.KEYCODE_MENU ||
                (key.keyCode == android.view.KeyEvent.KEYCODE_F10 && key.isShiftPressed)
        if (menu && event.type == KeyEventType.KeyUp && !key.isCanceled) onMenu()
        menu
    }

@Composable
internal fun HomeChoices(
    title: String,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            LazyColumn(Modifier.heightIn(max = 280.dp)) {
                item { Column { content() } }
            }
        },
        confirmButton = { HomeChoice("Cancel", onDismiss) },
    )
}

@Composable
internal fun HomeChoice(
    label: String,
    action: () -> Unit,
) {
    TextButton(onClick = action, modifier = Modifier.sableFocusRing()) { Text(label) }
}

@Suppress("LongParameterList")
@Composable
internal fun HomeFolderDialog(
    folder: HomeFolder,
    apps: List<AppEntry>,
    onDismiss: () -> Unit,
    onRename: (String) -> Unit,
    onAdd: (List<String>) -> Unit,
    onRemove: (String) -> Unit,
    onMove: (String, Int) -> Unit,
    onLaunch: (AppEntry) -> Unit,
) {
    val appsByKey = remember(apps) { apps.associateBy { it.stableKey() } }
    var add by rememberSaveable { mutableStateOf(false) }
    var edit by rememberSaveable { mutableStateOf(false) }
    var rename by rememberSaveable { mutableStateOf(false) }
    var draft by rememberSaveable(folder.name) { mutableStateOf(folder.name) }
    var appAction by remember { mutableStateOf<String?>(null) }

    when {
        add -> {
            HomeAppPicker(apps, folder.members, onDismiss = { add = false }) {
                onAdd(it)
                add = false
            }
        }

        rename -> {
            AlertDialog(
                onDismissRequest = { rename = false },
                title = { Text("Rename folder") },
                text = {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it.take(LauncherWorkspace.MAX_TITLE) },
                        label = { Text("Folder name") },
                        singleLine = true,
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            onRename(draft)
                            rename = false
                        },
                        enabled = draft.isNotBlank(),
                        modifier = Modifier.sableFocusRing(),
                    ) { Text("Save") }
                },
                dismissButton = {
                    HomeChoice("Cancel") {
                        draft = folder.name
                        rename = false
                    }
                },
            )
        }

        appAction != null -> {
            val key = requireNotNull(appAction)
            val position = folder.members.indexOf(key)
            HomeChoices(appsByKey[key]?.label ?: "Shortcut", onDismiss = { appAction = null }) {
                if (position > 0) {
                    HomeChoice("Move earlier") {
                        onMove(key, -1)
                        appAction = null
                    }
                }
                if (position >= 0 && position < folder.members.lastIndex) {
                    HomeChoice("Move later") {
                        onMove(key, 1)
                        appAction = null
                    }
                }
                HomeChoice("Remove from folder") {
                    onRemove(key)
                    appAction = null
                }
            }
        }

        else -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                title = { Text(folder.name) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (folder.members.isEmpty()) Text("Use Add apps to fill this folder.")
                        LazyColumn(Modifier.heightIn(max = 208.dp)) {
                            items(folder.members, key = { it }) { key ->
                                val app = appsByKey[key]
                                if (app != null || edit) {
                                    FolderAppRow(
                                        app = app,
                                        label = app?.label ?: "Unavailable shortcut",
                                        onClick = {
                                            if (edit) {
                                                appAction = key
                                            } else if (app != null) {
                                                onDismiss()
                                                onLaunch(app)
                                            }
                                        },
                                        onMenu = { appAction = key },
                                    )
                                }
                            }
                        }
                        if (edit) {
                            HomeChoice("Rename folder") {
                                draft = folder.name
                                rename = true
                            }
                        }
                    }
                },
                confirmButton = { HomeChoice("Add apps") { add = true } },
                dismissButton = { HomeChoice(if (edit) "Done" else "Edit") { edit = !edit } },
            )
        }
    }
}

@Composable
private fun FolderAppRow(
    app: AppEntry?,
    label: String,
    onClick: () -> Unit,
    onMenu: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .homeMenuKey(onMenu)
            .sableFocusRing()
            .clickable(onClick = onClick, role = Role.Button)
            .padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (app != null) AppMark(app, 25)
        Text(label, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
internal fun HomeAppPicker(
    apps: List<AppEntry>,
    existing: Collection<String>,
    onDismiss: () -> Unit,
    onAdd: (List<String>) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var selection by rememberSaveable { mutableStateOf<List<String>>(emptyList()) }
    val excluded = remember(existing) { existing.toHashSet() }
    val available =
        remember(apps, excluded) {
            apps.filterNot { it.stableKey() in excluded }.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.label })
        }
    val shown = remember(available, query) { available.filter { it.label.contains(query.trim(), ignoreCase = true) } }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add apps") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Search apps") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (shown.isEmpty()) Text("No apps to add")
                LazyColumn(Modifier.heightIn(max = 210.dp)) {
                    items(shown, key = { it.stableKey() }) { app ->
                        val key = app.stableKey()
                        val checked = key in selection
                        val toggle: (Boolean) -> Unit = { next ->
                            selection = if (next) selection + key else selection - key
                        }
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .onPreviewKeyEvent { event ->
                                    if (event.nativeKeyEvent.keyCode != android.view.KeyEvent.KEYCODE_SPACE) {
                                        false
                                    } else {
                                        if (event.type == KeyEventType.KeyUp && !event.nativeKeyEvent.isCanceled) toggle(!checked)
                                        true
                                    }
                                }.sableFocusRing()
                                .toggleable(value = checked, role = Role.Checkbox, onValueChange = toggle)
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(checked = checked, onCheckedChange = null)
                            AppMark(app, 24)
                            Text(app.label)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onAdd(selection.filter { key -> available.any { it.stableKey() == key } }) },
                enabled = selection.isNotEmpty(),
                modifier = Modifier.sableFocusRing(),
            ) { Text("Add (${selection.size})") }
        },
        dismissButton = { HomeChoice("Cancel", onDismiss) },
    )
}
