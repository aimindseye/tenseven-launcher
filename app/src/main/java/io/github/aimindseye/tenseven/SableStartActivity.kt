package io.github.aimindseye.tenseven

import android.Manifest
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.key
import io.github.aimindseye.tenseven.design.DesignText
import io.github.aimindseye.tenseven.design.applySableSystemBars
import io.github.aimindseye.tenseven.design.resolveSableDarkAppearance
import io.github.aimindseye.tenseven.design.writeGlobalSableAppearance
import io.github.aimindseye.tenseven.model.StartText
import io.github.aimindseye.tenseven.platform.LauncherAppsRepository
import io.github.aimindseye.tenseven.platform.LetterShortcutRepository
import io.github.aimindseye.tenseven.platform.LiveSurfaceRepository
import io.github.aimindseye.tenseven.platform.LockScreenAccessibilityService
import io.github.aimindseye.tenseven.platform.SpeedDialRepository
import io.github.aimindseye.tenseven.platform.StartStateRepository
import io.github.aimindseye.tenseven.platform.WidgetHostController
import io.github.aimindseye.tenseven.platform.WidgetTarget
import io.github.aimindseye.tenseven.ui.SableStartScreen

/**
 * Standalone SableOS HOME.
 *
 * Launcher3QuickStep is not an Activity superclass and does not own this view
 * hierarchy. It remains installed only as Android's Quickstep/Recents service.
 */
class SableStartActivity : ComponentActivity() {
    private lateinit var launcherAppsRepository: LauncherAppsRepository
    private val letterShortcutRepository by lazy { LetterShortcutRepository(this) }
    private val speedDialRepository by lazy { SpeedDialRepository(this, letterShortcutRepository) }
    private lateinit var liveSurfaceRepository: LiveSurfaceRepository
    private lateinit var startStateRepository: StartStateRepository

    private val screen =
        io.github.aimindseye.tenseven.ui
            .LauncherHomeState()
    private val widgetController by lazy {
        WidgetHostController(this, startStateRepository) { target, ids ->
            if (target == WidgetTarget.HOME) screen.homeWidgetIds.value = ids else screen.widgetIds.value = ids
        }
    }
    private val permissionResults =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            screen.liveRefreshGeneration.intValue += 1
        }
    private var opaqueWindowBackground: Drawable? = null

    private val runtime by lazy {
        io.github.aimindseye.tenseven.platform.LauncherRuntime(
            this,
            launcherAppsRepository,
            onInventory = { inventory ->
                screen.appsState.value =
                    inventory.apps +
                    listOfNotNull(
                        io.github.aimindseye.tenseven.platform.MediaFavourites
                            .tile(this),
                    )
                screen.privateSpaceLockedState.value = inventory.privateSpaceLocked
                screen.workPausedState.value = inventory.workPaused
            },
            onRefresh = {
                screen.liveRefreshGeneration.intValue += 1
            },
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        StartText.t.bindTo(this)
        DesignText.t.bindTo(this)
        // The BlackBerry 7 home is see-through over the wallpaper. A window that starts opaque keeps its pixels
        // when it later turns transparent, so old BlackBerry 10 screens showed through: always ask for alpha.
        window.setFormat(PixelFormat.TRANSLUCENT)

        launcherAppsRepository = LauncherAppsRepository(this)
        liveSurfaceRepository = LiveSurfaceRepository(this)
        startStateRepository = StartStateRepository(this)
        screen.reload(startStateRepository, widgetController)
        opaqueWindowBackground = window.decorView.background

        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    if (screen.canNavigateBack) {
                        screen.backGeneration.intValue += 1
                    }
                    // HOME root deliberately consumes Back.
                }
            },
        )

        // A recreated activity keeps its own place instead of reopening the requested screen.
        if (savedInstanceState == null) {
            // Once, on first run: the setup wizard (home role, home style, look, permissions, companion apps).
            if (!startStateRepository.loadOnboardingDone()) {
                runCatching { startActivity(Intent(this, OnboardingActivity::class.java)) }
            } else {
                openSettingsFromOwnIcon(intent)
            }
            screen.startRequest.value =
                io.github.aimindseye.tenseven.runtime
                    .LauncherRequest(screenFor(intent), 0)
            if (intent?.action == ACTION_SHOW_HUB) requestHub(intent)
        }

        setContent {
            val appearance = rememberLauncherAppearance()

            SideEffect {
                applySableSystemBars(
                    window = window,
                    darkTheme =
                        resolveSableDarkAppearance(
                            context = this@SableStartActivity,
                            appearance = appearance,
                        ),
                )
            }

            SideEffect { showWallpaper(screen.homeWallpaper.value) }
            val request = screen.startRequest.value
            key(request.serial) {
                SableStartScreen(
                    apps = screen.appsState.value,
                    speedDial = speedDialRepository,
                    letterShortcuts = letterShortcutRepository,
                    privateSpaceLocked = screen.privateSpaceLockedState.value,
                    onTogglePrivateSpace = ::togglePrivateSpace,
                    workProfilePaused = screen.workPausedState.value,
                    onDoubleTapEmpty = doubleTapLockCallback(),
                    onToggleWorkProfile = ::toggleWorkProfile,
                    liveSurfaceRepository = liveSurfaceRepository,
                    appearance = appearance,
                    refreshGeneration = screen.liveRefreshGeneration.intValue,
                    homeGeneration = screen.homeGeneration.intValue,
                    backGeneration = screen.backGeneration.intValue,
                    initialScreen = request.screen,
                    launcherWorkspace = startStateRepository,
                    onCanNavigateBackChanged = { screen.canNavigateBack = it },
                    typeToSearch = screen.typeToSearch.value,
                    widgetsController = widgetController,
                    widgetIds = screen.widgetIds.value,
                    homeWidgetIds = screen.homeWidgetIds.value,
                    wallpaperBehind = screen.homeWallpaper.value,
                    showIconLabels = screen.gridLabels.value,
                    gridColumnsSetting = screen.gridColumns.intValue,
                    gridIconSize = screen.bb7IconSize.value,
                    onOpenWallpaper = {
                        runCatching {
                            startActivity(
                                Intent.createChooser(
                                    Intent(Intent.ACTION_SET_WALLPAPER),
                                    getString(R.string.bb7_wallpaper),
                                ),
                            )
                        }
                    },
                    onAppearanceChanged = { next ->
                        startStateRepository.saveAppearance(next.mode.stableValue, next.accent.stableValue)
                        writeGlobalSableAppearance(this@SableStartActivity, next)
                    },
                    onResetAppearance = {
                        startStateRepository.saveAppearance(null, null)
                        writeGlobalSableAppearance(
                            this@SableStartActivity,
                            io.github.aimindseye.tenseven.design
                                .SableAppearance(),
                        )
                    },
                    onLaunchApp = { entry ->
                        launcherAppsRepository.launch(entry)
                    },
                    onOpenSystemSettings = ::openSystemSettings,
                    onStartIntent = { intent ->
                        runCatching { startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    },
                    onOpenAppInfo = { entry ->
                        launcherAppsRepository.openAppDetails(entry)
                    },
                    onOpenNotificationSettings = { entry ->
                        launcherAppsRepository.openNotificationSettings(entry)
                    },
                    onUninstallApp = { entry ->
                        launcherAppsRepository.requestUninstall(entry)
                    },
                    onRequestLivePermissions = ::requestLivePermissions,
                    onRefreshLive = {
                        screen.liveRefreshGeneration.intValue += 1
                    },
                    hubGeneration = screen.hubGeneration.intValue,
                    hubRequestFilter = screen.hubRequestFilter.value,
                    onRequestContactsPermission = ::requestContactsPermission,
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        runtime.start()
        widgetController.startListening()
        scheduleInventoryRefresh()
    }

    override fun onResume() {
        super.onResume()
        // Android may leave a sideloaded listener disconnected after an update even if access
        // remains granted. Recover without prompting or changing the user's source choices.
        io.github.aimindseye.tenseven.platform.NotificationConnectionRecovery
            .onLauncherResume(this)
        screen.reload(startStateRepository, widgetController)
        scheduleInventoryRefresh()
        screen.liveRefreshGeneration.intValue += 1
    }

    // Widget binding and setup report back through the framework's request codes.
    @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
    override fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: Intent?,
    ) {
        super.onActivityResult(requestCode, resultCode, data)
        widgetController.onActivityResult(requestCode, resultCode, data)
    }

    /**
     * The launcher's own icon (MAIN + LAUNCHER, from an app list) opens Launcher Settings over Home.
     * The Home key sends CATEGORY_HOME and still just shows Home.
     */
    private fun openSettingsFromOwnIcon(intent: Intent?) {
        if (LauncherEntryIntent.opensSettings(intent?.action, intent?.categories, intent?.component?.className)) {
            runCatching { startActivity(Intent(this, LauncherSettingsActivity::class.java)) }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        openSettingsFromOwnIcon(intent)
        when (intent.action) {
            ACTION_EDIT_QUICK_BAR, ACTION_EDIT_HOME, ACTION_COMMAND -> {
                // The Screen is recomposed fresh for the request: its Home/Back effects act only on
                // counts above zero, so they restart from zero rather than undo the request at once.
                screen.homeGeneration.intValue = 0
                screen.backGeneration.intValue = 0
                screen.hubGeneration.intValue = 0
                screen.startRequest.value =
                    io.github.aimindseye.tenseven.runtime
                        .LauncherRequest(screenFor(intent), screen.startRequest.value.serial + 1)
            }

            Intent.ACTION_MAIN -> {
                if (!LauncherEntryIntent.opensSettings(intent.action, intent.categories, intent.component?.className)) {
                    screen.homeGeneration.intValue += 1
                }
            }

            ACTION_SHOW_HUB -> {
                requestHub(intent)
            }
        }
    }

    override fun onStop() {
        widgetController.stopListening()
        runtime.stop()
        super.onStop()
    }

    override fun onDestroy() {
        runtime.close()
        super.onDestroy()
    }

    private fun scheduleInventoryRefresh() = runtime.refresh()

    /** Lock or unlock the private space; the profile broadcasts refresh All Apps. */
    private fun togglePrivateSpace() {
        val locked = screen.privateSpaceLockedState.value ?: return
        runtime.setPrivateLocked(!locked)
    }

    /** The lock action for a double tap on empty Home space; null while the setting or the service is off. */
    private fun doubleTapLockCallback(): (() -> Unit)? =
        if (screen.doubleTapLockState.value) {
            { LockScreenAccessibilityService.lockScreen() }
        } else {
            null
        }

    /** Pause or resume work apps; the profile broadcasts refresh All Apps. */
    private fun toggleWorkProfile() {
        val paused = screen.workPausedState.value ?: return
        runtime.setWorkPaused(!paused)
    }

    /** The BlackBerry 7 home draws on the wallpaper; the BlackBerry 10 screen paints its own. */
    private fun showWallpaper(show: Boolean) {
        if (show) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
            window.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
            window.setBackgroundDrawable(opaqueWindowBackground)
        }
    }

    private fun openSystemSettings() {
        runCatching {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        }
    }

    private fun requestLivePermissions() {
        permissionResults.launch(arrayOf(Manifest.permission.READ_MEDIA_IMAGES))
    }

    private fun requestContactsPermission() {
        permissionResults.launch(arrayOf(Manifest.permission.READ_CONTACTS))
    }

    /** Calendar access is requested only from the user's explicit Hub/Calendar action. */
    fun requestCalendarPermission() {
        permissionResults.launch(arrayOf(Manifest.permission.READ_CALENDAR))
    }

    private fun requestHub(intent: Intent) {
        screen.hubRequestFilter.value = intent.getStringExtra(EXTRA_HUB_FILTER)
        screen.hubGeneration.intValue += 1
    }

    companion object {
        /** Show the Hub page; [EXTRA_HUB_FILTER] picks the tab ("all", "messages", "calls", "contacts"). */
        const val ACTION_SHOW_HUB = "org.sableos.start.action.SHOW_HUB"
        const val EXTRA_HUB_FILTER = "org.sableos.start.extra.HUB_FILTER"

        /** Settings > Sable > Quick bar: Edit Home (the quick bar is edited there with the Home apps). */
        const val ACTION_EDIT_QUICK_BAR = "org.sableos.start.action.EDIT_QUICK_BAR"

        /** Settings > Sable Start > Home layout: Edit Home. */
        const val ACTION_EDIT_HOME = "org.sableos.start.action.EDIT_HOME"

        /** The Recents key or button (sent by Launcher3QuickStep): Active Frames, the BB10 Recents. */
        const val ACTION_SHOW_ACTIVE_FRAMES = "org.sableos.start.action.SHOW_ACTIVE_FRAMES"

        /** SableOS: Command from any app (Alt+Space, frameworks/base 0319). */
        const val ACTION_COMMAND = "org.sableos.start.action.COMMAND"
        const val SCREEN_START = "start"
        const val SCREEN_EDIT_HOME = "home"
        const val SCREEN_SEARCH = "search"

        /** Requests the BlackBerry 7 home shows on the BlackBerry 10 screen. */
        val BB10_ONLY_ACTIONS =
            setOf(ACTION_EDIT_HOME, ACTION_EDIT_QUICK_BAR, ACTION_SHOW_HUB, ACTION_COMMAND)

        fun screenFor(intent: Intent?): String =
            when (intent?.action) {
                ACTION_EDIT_QUICK_BAR, ACTION_EDIT_HOME -> SCREEN_EDIT_HOME
                ACTION_COMMAND -> SCREEN_SEARCH
                else -> SCREEN_START
            }
    }
}
