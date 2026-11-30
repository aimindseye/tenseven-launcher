package io.github.aimindseye.tenseven.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.aimindseye.tenseven.model.DockCallControls
import io.github.aimindseye.tenseven.platform.PhoneCallBridge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The bottom bar's call controls, refreshed when Phone reports a change and whenever Home resumes. */
@Composable
internal fun rememberDockCall(enabled: Boolean): Pair<DockCallControls, PhoneCallBridge> {
    val context = LocalContext.current
    val bridge = remember(context) { PhoneCallBridge(context) }
    var controls by remember { mutableStateOf(DockCallControls.IDLE) }
    var refresh by remember { mutableIntStateOf(0) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(bridge, lifecycle, enabled) {
        if (!enabled) return@DisposableEffect onDispose {}
        val stop = bridge.observe { refresh++ }
        val resume = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) refresh++ }
        lifecycle.addObserver(resume)
        onDispose {
            stop()
            lifecycle.removeObserver(resume)
        }
    }
    LaunchedEffect(refresh, enabled) {
        if (enabled) controls = withContext(Dispatchers.IO) { bridge.controls() }
    }
    return controls to bridge
}
