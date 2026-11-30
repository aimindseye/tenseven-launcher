package io.github.aimindseye.tenseven

import android.Manifest
import android.app.role.RoleManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import io.github.aimindseye.tenseven.conversations.ConversationAccess
import io.github.aimindseye.tenseven.design.DesignText
import io.github.aimindseye.tenseven.design.sableFocusRing
import io.github.aimindseye.tenseven.model.AppEntry
import io.github.aimindseye.tenseven.model.AppGrid
import io.github.aimindseye.tenseven.model.Bb7IconSize
import io.github.aimindseye.tenseven.model.StartText
import io.github.aimindseye.tenseven.onboarding.OnboardingPlan
import io.github.aimindseye.tenseven.onboarding.Setup2Plan
import io.github.aimindseye.tenseven.onboarding.Setup2Stage
import io.github.aimindseye.tenseven.onboarding.SetupState
import io.github.aimindseye.tenseven.onboarding.SetupStatus
import io.github.aimindseye.tenseven.onboarding.SetupStep
import io.github.aimindseye.tenseven.onboarding.SpecialAccessAttemptStore
import io.github.aimindseye.tenseven.platform.LauncherAppsRepository
import io.github.aimindseye.tenseven.platform.StartStateRepository
import io.github.aimindseye.tenseven.platform.WidgetHostController
import io.github.aimindseye.tenseven.platform.WidgetTarget
import io.github.aimindseye.tenseven.ui.AppMark
import io.github.aimindseye.tenseven.ui.DateHeader
import io.github.aimindseye.tenseven.ui.HomeChoice
import io.github.aimindseye.tenseven.ui.LauncherHomeActions
import io.github.aimindseye.tenseven.ui.LauncherHomeDock
import io.github.aimindseye.tenseven.ui.WidgetPicker
import io.github.aimindseye.tenseven.ui.defaultHomeApps
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * First-run setup, and "Setup and permissions" in the menu: the home role first, then each optional
 * permission with the reason for it, one at a time. Every optional step can be skipped. Nothing is asked
 * silently: each button opens the system dialog or the Settings page for exactly that one thing.
 * Opened with [EXTRA_STEP] it shows only that step (for example from the Hub's "Allow notification access").
 */
class OnboardingActivity : ComponentActivity() {
    private val setup = mutableStateOf<SetupState?>(null)
    private val attemptedSpecialAccess = mutableStateOf<Set<SetupStep>>(emptySet())
    private lateinit var startState: StartStateRepository
    private val widgetCount = mutableIntStateOf(0)
    private val defaultHome = mutableStateOf<String?>(null)
    private val widgets by lazy {
        WidgetHostController(this, startState) { target, ids ->
            if (target == WidgetTarget.HOME) widgetCount.intValue = ids.size
        }
    }
    private val homeRoleResult = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { refresh() }
    private val permissionResult = registerForActivityResult(ActivityResultContracts.RequestPermission()) { refresh() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        StartText.t.bindTo(this)
        DesignText.t.bindTo(this)
        startState = StartStateRepository(this)
        attemptedSpecialAccess.value = SpecialAccessAttemptStore.attempted(this)
        val state = SetupStatus.read(this)
        setup.value = state
        val only = Setup2Plan.permissions.firstOrNull { it.name == intent?.getStringExtra(EXTRA_STEP) }
        // Reopening Setup follows the same choices, retaining the existing selections.
        installSetupContent(state, only)
    }

    private fun installSetupContent(
        state: SetupState,
        only: SetupStep?,
    ) {
        val installer = SetupStatus.installer(this)
        val restrictedHelp: (SetupStep) -> Boolean = { step ->
            OnboardingPlan.needsRestrictedSettingsHelp(
                step,
                Build.VERSION.SDK_INT,
                installer,
            )
        }
        setContent {
            LauncherTheme(window = window) {
                val current = setup.value ?: state
                val access =
                    SetupWizardAccess(
                        showRestrictedHelp = restrictedHelp,
                        attemptedSpecialAccess = attemptedSpecialAccess.value,
                        onAction = ::perform,
                        onManage = ::manage,
                        onOpenAppInfo = ::openAppInfo,
                    )
                if (only == null) {
                    FullSetupContent(current, access)
                } else {
                    SetupPermissionScreen(only, current, access, onFinish = ::finish)
                }
            }
        }
    }

    @Composable
    private fun FullSetupContent(
        state: SetupState,
        access: SetupWizardAccess,
    ) {
        SetupWizard2(
            state = state,
            access = access,
            home = SetupHomeOptions(startState, widgets, widgetCount.intValue),
            review =
                SetupReviewActions(
                    homeLabel = defaultHome.value,
                    hub = {
                        openSettings(
                            Intent(this, HubSettingsActivity::class.java)
                                .putExtra(HubSettingsActivity.EXTRA_FROM_LAUNCHER_SETTINGS, true),
                        )
                    },
                    lock = { openSetupSettings("lock") },
                    optionalApps = { openSetupSettings("optional_apps") },
                    openHome = {
                        startState.saveOnboardingDone()
                        openSettings(
                            Intent(Intent.ACTION_MAIN)
                                .addCategory(Intent.CATEGORY_HOME)
                                .setClass(this, SableStartActivity::class.java)
                                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                        )
                        finish()
                    },
                ),
        )
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
    override fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: Intent?,
    ) {
        super.onActivityResult(requestCode, resultCode, data)
        widgets.onActivityResult(requestCode, resultCode, data)
    }

    private fun openSetupSettings(category: String) {
        openSettings(
            Intent(this, LauncherSettingsActivity::class.java)
                .putExtra(EXTRA_SETTINGS_CATEGORY, category)
                .putExtra(EXTRA_SETTINGS_FROM_SETUP, true),
        )
    }

    private fun refresh() {
        val state = SetupStatus.read(this)
        setup.value = state
        defaultHome.value = SetupStatus.defaultHomeLabel(this)
        widgetCount.intValue = startState.loadHomeWidgetIds().size
        // Permission granted is not the same as listener connected. Never rebind an active listener
        // merely because Setup resumed; doing so can briefly empty Hub, Peek and lock counts.
        io.github.aimindseye.tenseven.platform.NotificationConnectionRecovery
            .onLauncherResume(this)
    }

    private fun perform(step: SetupStep) {
        if (step.isSpecialAccess) {
            attemptedSpecialAccess.value = attemptedSpecialAccess.value + step
            SpecialAccessAttemptStore.markAttempted(this, step)
        }
        when (step) {
            SetupStep.HOME -> {
                requestHomeRole()
            }

            SetupStep.CONTACTS -> {
                permissionResult.launch(Manifest.permission.READ_CONTACTS)
            }

            SetupStep.PHOTOS -> {
                permissionResult.launch(SetupStatus.photosPermission())
            }

            SetupStep.NOTIFICATIONS -> {
                openSettings(ConversationAccess.settingsIntent())
            }

            SetupStep.USAGE -> {
                openSettings(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).setData("package:$packageName".toUri()))
            }

            else -> {}
        }
    }

    /** Changing a choice already made: where Android lets it be switched off or changed. */
    private fun manage(step: SetupStep) {
        when (step) {
            SetupStep.HOME -> openSettings(Intent(Settings.ACTION_HOME_SETTINGS))
            SetupStep.CONTACTS, SetupStep.PHOTOS -> openAppInfo()
            else -> perform(step)
        }
    }

    private fun requestHomeRole() {
        val roles = getSystemService(RoleManager::class.java)
        val canAsk = roles != null && roles.isRoleAvailable(RoleManager.ROLE_HOME) && !roles.isRoleHeld(RoleManager.ROLE_HOME)
        if (canAsk) {
            runCatching { homeRoleResult.launch(roles.createRequestRoleIntent(RoleManager.ROLE_HOME)) }
        } else {
            openSettings(Intent(Settings.ACTION_HOME_SETTINGS))
        }
    }

    private fun openAppInfo() {
        openSettings(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:$packageName".toUri()))
    }

    private fun openSettings(intent: Intent) {
        runCatching { startActivity(intent) }
    }

    companion object {
        /** A [SetupStep] name: show only that step. */
        const val EXTRA_STEP = "io.github.aimindseye.tenseven.extra.SETUP_STEP"
    }
}

@Composable
private fun SetupPermissionScreen(
    step: SetupStep,
    state: SetupState,
    access: SetupWizardAccess,
    onFinish: () -> Unit,
) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(appName() + " Setup", style = MaterialTheme.typography.titleLarge)
            SetupPermission(step, state, access)
            HomeChoice(stringResource(R.string.setup_done), onFinish)
        }
    }
}

@Composable
private fun RestrictedSettingsCard(onOpenAppInfo: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(R.string.setup_restricted_title), style = MaterialTheme.typography.titleSmall)
            Text(
                stringResource(R.string.setup_restricted_reason, appName()),
                style = MaterialTheme.typography.bodyMedium,
            )
            Row {
                OutlinedButton(onClick = onOpenAppInfo, modifier = Modifier.sableFocusRing()) {
                    Text(stringResource(R.string.setup_restricted_action))
                }
            }
        }
    }
}

@Composable
private fun SetupStageWelcome(
    state: SetupState,
    access: SetupWizardAccess,
) {
    Text("Make TenSeven your default launcher.", style = MaterialTheme.typography.bodyLarge)
    SetupInfo(stringResource(R.string.setup_home_reason, appName()))
    OutlinedButton(
        onClick = { if (state.homeRoleHeld) access.onManage(SetupStep.HOME) else access.onAction(SetupStep.HOME) },
        modifier = Modifier.fillMaxWidth().sableFocusRing(),
    ) { Text(if (state.homeRoleHeld) "Change default Home app" else stringResource(R.string.setup_home_action)) }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SetupIcon("keyboard")
            Text("Type to search", style = MaterialTheme.typography.bodyMedium)
        }
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SetupIcon("terminal-2")
            Text("Enter to open", style = MaterialTheme.typography.bodyMedium)
        }
    }
}

private data class SetupHomeOptions(
    val settings: StartStateRepository,
    val widgets: WidgetHostController,
    val widgetCount: Int,
)

@Composable
private fun SetupStageHome(home: SetupHomeOptions) {
    var picker by remember { mutableStateOf<List<android.appwidget.AppWidgetProviderInfo>?>(null) }
    var iconSize by remember { mutableStateOf(home.settings.loadBb7IconSize()) }
    SetupHomePreview(iconSize)
    SetupIconSizes(iconSize) {
        iconSize = it
        home.settings.saveBb7IconSize(it)
    }
    OutlinedButton(
        onClick = { picker = home.widgets.providers() },
        modifier = Modifier.fillMaxWidth().sableFocusRing(),
    ) { Text("Add widget") }
    SetupInfo("Widgets added in setup appear on the second Home page. Swipe left to reach it.")
    Settings2WeatherOptions(home.settings, setup = true)
    picker?.let { providers ->
        WidgetPicker(providers, onPick = {
            picker = null
            home.widgets.begin(it, WidgetTarget.HOME, homePage = 1)
        }, onDismiss = { picker = null })
    }
}

@Composable
private fun SetupIconSizes(
    selected: Bb7IconSize,
    onSelect: (Bb7IconSize) -> Unit,
) {
    Text("Icon size", style = MaterialTheme.typography.titleSmall)
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (size in Bb7IconSize.entries) {
            StyleCard(size.title, "", selected == size, Modifier.weight(1f)) { onSelect(size) }
        }
    }
}

@Composable
private fun SetupHomePreview(iconSize: Bb7IconSize) {
    val context = LocalContext.current
    val shortcuts by produceState(emptyList<AppEntry>(), context) {
        value =
            withContext(Dispatchers.IO) {
                defaultHomeApps(LauncherAppsRepository(context).loadApps(), context).take(PREVIEW_SHORTCUT_LIMIT)
            }
    }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            modifier = Modifier.widthIn(max = 292.dp).fillMaxWidth(),
            shape = MaterialTheme.shapes.small,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            color = MaterialTheme.colorScheme.background,
        ) {
            Column {
                DateHeader(0, compact = true, preview = true)
                Row(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 39.dp).padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    shortcuts.forEach { AppMark(it, (PREVIEW_ICON_DP * AppGrid.iconScale(iconSize)).toInt()) }
                }
                LauncherHomeDock(0, 2, LauncherHomeActions({}, {}, {}, {}, {}, {}, {}, {}, {}), preview = true)
            }
        }
    }
}

@Composable
private fun SetupStagePermissions(
    state: SetupState,
    access: SetupWizardAccess,
    onOpenLock: () -> Unit,
) {
    SetupInfo(stringResource(R.string.setup_optional))
    for (step in Setup2Plan.permissions) SetupPermission(step, state, access)
    SetupOverlayPermission(state.overlayAccess, onOpenLock)
}

@Composable
private fun SetupPermission(
    step: SetupStep,
    state: SetupState,
    access: SetupWizardAccess,
) {
    val details = permissionCopy(step)
    val done = state.isDone(step)
    val available = step != SetupStep.NOTIFICATIONS || state.notificationListenerAvailable
    SetupPermissionRow(details, done, available) {
        if (done) access.onManage(step) else access.onAction(step)
    }
    if (available && !done && access.showRestrictedHelp(step)) {
        if (step in access.attemptedSpecialAccess) {
            RestrictedSettingsCard(onOpenAppInfo = access.onOpenAppInfo)
        } else {
            SetupInfo(stringResource(R.string.setup_restricted_first_request, appName()))
        }
    }
}

@Composable
private fun SetupPermissionRow(
    details: SetupPermissionCopy,
    granted: Boolean,
    available: Boolean,
    onClick: () -> Unit,
) {
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SetupIcon(details.icon)
        Text(details.title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
        if (available) {
            OutlinedButton(onClick = onClick, modifier = Modifier.sableFocusRing()) {
                Text(if (granted) "Manage" else details.action)
            }
        } else {
            SetupInfo("Unavailable")
        }
    }
    SetupInfo(details.reason)
}

@Composable
private fun SetupOverlayPermission(
    granted: Boolean,
    onOpenLock: () -> Unit,
) {
    SetupPermissionRow(
        SetupPermissionCopy(
            "Display over other apps",
            "lock",
            "Lock settings",
            LOCK_OVERLAY_PERMISSION_DETAIL,
        ),
        granted = granted,
        available = true,
        onClick = onOpenLock,
    )
}

private data class SetupPermissionCopy(
    val title: String,
    val icon: String,
    val action: String,
    val reason: String,
)

@Composable
private fun permissionCopy(step: SetupStep): SetupPermissionCopy =
    when (step) {
        SetupStep.NOTIFICATIONS -> {
            SetupPermissionCopy(
                "Notification access",
                "mail",
                "Open settings",
                "Lets Hub and Peek show conversations, unread counts and inline replies from selected apps. " +
                    "Lock screen can show notification counts. Message text for Hub stays in memory.",
            )
        }

        SetupStep.CONTACTS -> {
            SetupPermissionCopy(
                "Contacts",
                "address-book",
                stringResource(R.string.setup_contacts_action),
                stringResource(R.string.setup_contacts_reason),
            )
        }

        SetupStep.PHOTOS -> {
            SetupPermissionCopy(
                "Photos",
                "photo",
                stringResource(R.string.setup_photos_action),
                "Lets TenSeven use local images for wallpaper and photo features. Pictures stay on your device.",
            )
        }

        SetupStep.USAGE -> {
            SetupPermissionCopy(
                "Usage access",
                "antenna-bars-5",
                "Open settings",
                "Lets Search rank frequently and recently used apps. TenSeven reads usage on the device.",
            )
        }

        else -> {
            error("Unsupported permission")
        }
    }

@Composable
private fun SetupStageReview(
    state: SetupState,
    home: SetupHomeOptions,
    review: SetupReviewActions,
) {
    val homeLabel = if (state.homeRoleHeld) appName() else review.homeLabel ?: "Choose a Home app"
    SetupStatusRow("Default Home", homeLabel, "layout-grid")
    val notificationStatus = if (state.notificationListenerAvailable) permissionStatus(state.notificationAccess) else "Unavailable"
    SetupStatusRow("Notification access", notificationStatus, "mail")
    SetupStatusRow("Contacts", permissionStatus(state.contactsGranted), "address-book")
    SetupStatusRow("Photos", permissionStatus(state.photosGranted), "photo")
    SetupStatusRow("Usage access", permissionStatus(state.usageAccess), "antenna-bars-5")
    SetupStatusRow("Display over other apps", permissionStatus(state.overlayAccess), "lock")
    SetupStatusRow("Weather", if (home.settings.loadHomeWeatherEnabled()) "On" else "Off", "cloud")
    SetupStatusRow("Home widgets", home.widgetCount.toString(), "apps")
    SetupSettingsLink("Hub & Peek", "mail", review.hub)
    SetupSettingsLink("Lock screen", "lock", review.lock)
    SetupSettingsLink("Optional apps", "apps", review.optionalApps)
    SetupInfo("Open the TenSeven app icon for Launcher Settings.")
}

private fun permissionStatus(granted: Boolean): String = if (granted) "Allowed" else "Optional · off"

private const val PREVIEW_SHORTCUT_LIMIT = 5
private const val PREVIEW_ICON_DP = 26

private class SetupWizardAccess(
    val showRestrictedHelp: (SetupStep) -> Boolean,
    val attemptedSpecialAccess: Set<SetupStep>,
    val onAction: (SetupStep) -> Unit,
    val onManage: (SetupStep) -> Unit,
    val onOpenAppInfo: () -> Unit,
)

private class SetupReviewActions(
    val homeLabel: String?,
    val hub: () -> Unit,
    val lock: () -> Unit,
    val optionalApps: () -> Unit,
    val openHome: () -> Unit,
)

@Composable
private fun SetupWizard2(
    state: SetupState,
    access: SetupWizardAccess,
    home: SetupHomeOptions,
    review: SetupReviewActions,
) {
    var index by rememberSaveable { mutableIntStateOf(0) }
    val stages = Setup2Stage.entries
    val stage = stages[index.coerceIn(stages.indices)]
    val scroll = rememberScrollState()

    BackHandler(enabled = index > 0) { index -= 1 }
    LaunchedEffect(index) { scroll.scrollTo(0) }
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        val colors = MaterialTheme.colorScheme
        Column(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(colors.background, colors.surface)))
                .safeDrawingPadding()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SetupWizardHeader(stage)
            Column(
                Modifier.weight(1f).verticalScroll(scroll),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                when (stage) {
                    Setup2Stage.WELCOME -> SetupStageWelcome(state, access)
                    Setup2Stage.HOME -> SetupStageHome(home)
                    Setup2Stage.PERMISSIONS -> SetupStagePermissions(state, access, review.lock)
                    Setup2Stage.REVIEW -> SetupStageReview(state, home, review)
                }
            }
            SetupWizardNavigation(
                stage = stage,
                onBack = { index -= 1 },
                onNext = { if (stage == Setup2Stage.REVIEW) review.openHome() else index += 1 },
            )
        }
    }
}
