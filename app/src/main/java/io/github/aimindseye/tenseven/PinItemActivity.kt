package io.github.aimindseye.tenseven

import android.content.pm.LauncherApps
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import io.github.aimindseye.tenseven.model.HomeEntry
import io.github.aimindseye.tenseven.model.LauncherWorkspace
import io.github.aimindseye.tenseven.model.ShortcutKeys
import io.github.aimindseye.tenseven.platform.StartStateRepository
import io.github.aimindseye.tenseven.platform.WidgetHostController
import io.github.aimindseye.tenseven.ui.ShortcutMark

/**
 * Another app's "Add to Home screen" button (a contact, a chat, a web page, or one of its widgets). Android sends the
 * request to the default Home app only and checks it is real; this asks once, then puts the item on the first Home
 * page, at its first free place, as Android's own launcher does.
 */
class PinItemActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val launcherApps = getSystemService(LauncherApps::class.java)
        val request = runCatching { launcherApps?.getPinItemRequest(intent) }.getOrNull()
        if (request == null || !request.isValid) {
            finish()
            return
        }
        val shortcut = request.shortcutInfo.takeIf { request.requestType == LauncherApps.PinItemRequest.REQUEST_TYPE_SHORTCUT }
        val widget =
            request.getAppWidgetProviderInfo(this).takeIf {
                request.requestType ==
                    LauncherApps.PinItemRequest.REQUEST_TYPE_APPWIDGET
            }
        val label =
            when {
                shortcut != null -> HomeEntry.Shortcut(shortcut).label
                widget != null -> runCatching { widget.loadLabel(packageManager) }.getOrDefault("Widget")
                else -> null
            }
        if (label == null) {
            finish()
            return
        }
        setContent {
            LauncherTheme(window = window) {
                AlertDialog(
                    onDismissRequest = ::finish,
                    title = { Text("Add to Home") },
                    text = {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (shortcut != null) ShortcutMark(shortcut, label, ICON)
                            Text(label)
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            if (shortcut != null) addShortcut(request) else addWidget(request)
                            finish()
                        }) { Text("Add") }
                    },
                    dismissButton = { TextButton(onClick = ::finish) { Text("Cancel") } },
                )
            }
        }
    }

    private fun addShortcut(request: LauncherApps.PinItemRequest) {
        val info = request.shortcutInfo ?: return
        if (!runCatching { request.accept() }.getOrDefault(false)) return
        val repository = StartStateRepository(this)
        val workspace = repository.loadWorkspace() ?: LauncherWorkspace(listOf(emptyList()))
        val key = ShortcutKeys.key(info.userHandle.hashCode(), info.`package`, info.id)
        // Placed in the first free cell; Home moves it out from under a widget if one covers that cell.
        val placed = workspace.place(0, key, workspace.firstFreeCell(0))
        if (placed != workspace) repository.saveWorkspace(placed)
    }

    private fun addWidget(request: LauncherApps.PinItemRequest) {
        WidgetHostController(this, StartStateRepository(this)) { _, _ -> }.acceptPin(request, 0)
    }

    private companion object {
        const val ICON = 40
    }
}
