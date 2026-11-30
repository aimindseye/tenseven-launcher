package io.github.aimindseye.tenseven.platform

import android.app.Activity
import io.github.aimindseye.tenseven.model.HomeFolder
import io.github.aimindseye.tenseven.model.LauncherBackup
import io.github.aimindseye.tenseven.model.LauncherWorkspace
import io.github.aimindseye.tenseven.model.WidgetBinding
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LauncherWorkspacePersistenceTest {
    private val context get() = RuntimeEnvironment.getApplication()

    @Test
    fun settingsExportAndRestoreTheWholeLayoutAndNotifyHome() {
        val state = StartStateRepository(context)
        val id = "folder:travel"
        val workspace = LauncherWorkspace(listOf(emptyList(), listOf(id)), mapOf(id to HomeFolder("Travel", listOf("maps"))))
        var changes = 0
        val stop = state.onWorkspaceChanged { changes++ }
        assertNull(state.loadWorkspace())
        state.saveWorkspace(workspace)
        val encoded = LauncherBackup.encode(state.exportSettings())
        assertEquals(workspace, StartStateRepository(context).loadWorkspace())
        state.restoreSettings(emptyMap())
        assertNull(state.loadWorkspace())
        state.restoreSettings(LauncherBackup.decode(encoded).getOrThrow())
        assertEquals(workspace, state.loadWorkspace())
        assertEquals(3, changes)
        stop()
        state.restoreSettings(emptyMap())
        assertEquals(3, changes)
    }

    @Test
    fun appWidgetPageSurvivesRecreationAndRemovingWidgetClearsDeviceLocalPlacement() {
        val original = WidgetHostStore(context)
        val binding = WidgetBinding(41, "widget/Provider", 0, WidgetTarget.HOME.name, WidgetBinding.Stage.Bind, 1)
        assertTrue(original.save(binding))
        val restored = WidgetHostStore(context)
        assertNotNull(restored.pending())
        assertEquals(binding, restored.pending())
        assertTrue(restored.save(null))
        assertNull(original.pending())

        original.savePage(41, 1)
        assertEquals(1, restored.page(41))
        restored.forget(41)
        assertEquals(0, original.page(41))
    }

    @Test
    fun oldWidgetPageCanMoveToHomeWithoutChangingTheId() {
        val state = StartStateRepository(context)
        state.saveWidgetIds(listOf(41, 42))
        state.saveHomeWidgetIds(listOf(43))
        Robolectric.buildActivity(Activity::class.java).create().use { activity ->
            val callbacks = mutableListOf<Pair<WidgetTarget, List<Int>>>()
            val controller = WidgetHostController(activity.get(), state) { target, ids -> callbacks += target to ids }
            controller.moveToHomePage(99, 0, 2)
            controller.moveToHomePage(41, 2, 2)
            assertTrue(callbacks.isEmpty())
            controller.moveToHomePage(41, 1, 2)
            assertEquals(listOf(43, 41), state.loadHomeWidgetIds())
            assertEquals(listOf(42), state.loadWidgetIds())
            assertEquals(1, WidgetHostStore(context).page(41))
            assertEquals(listOf(WidgetTarget.HOME to listOf(43, 41), WidgetTarget.PAGE to listOf(42)), callbacks)
        }
    }
}
