package io.github.aimindseye.tenseven

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import io.github.aimindseye.tenseven.design.DesignText
import io.github.aimindseye.tenseven.design.sableFocusRing
import io.github.aimindseye.tenseven.model.CompanionState
import io.github.aimindseye.tenseven.model.OptionalApp
import io.github.aimindseye.tenseven.model.OptionalApps
import io.github.aimindseye.tenseven.model.Settings2Flow
import io.github.aimindseye.tenseven.model.SettingsSetupFlow
import io.github.aimindseye.tenseven.model.StartText
import io.github.aimindseye.tenseven.onboarding.SetupState
import io.github.aimindseye.tenseven.platform.CompanionInstaller
import io.github.aimindseye.tenseven.platform.CompanionInventory
import io.github.aimindseye.tenseven.platform.StartStateRepository
import kotlinx.coroutines.launch

/** Named presentation/protocol values; numeric values unchanged from the reviewed source. */
private const val LAUNCHER_SETTINGS_ACTIVITY_SETTINGS2_READABIL_MAX_90 = 90

internal const val EXTRA_SETTINGS_CATEGORY = "tenseven.settings.category"

/** Opens Launcher Settings as first-run setup: the Settings pages in order, with Back and Next. */
internal const val EXTRA_SETTINGS_SETUP = "tenseven.settings.setup"

/** Launcher Settings walked as setup, from the first step. */
internal fun launcherSetupIntent(context: android.content.Context): Intent =
    Intent(context, LauncherSettingsActivity::class.java).putExtra(EXTRA_SETTINGS_SETUP, true)

class LauncherSettingsActivity : ComponentActivity() {
    private val resumeGeneration = androidx.compose.runtime.mutableIntStateOf(0)
    private var setupMode by mutableStateOf(false)

    // Kept on the Activity, outside the resume-generation composition key.
    // Android permission screens may pause/resume Settings without resetting its page.
    private val settingsPage = androidx.compose.runtime.mutableStateOf("root")

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("tenseven.settings.saved_category", settingsPage.value)
        outState.putBoolean(EXTRA_SETTINGS_SETUP, setupMode)
        super.onSaveInstanceState(outState)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        // A plain return (for example from the lock preview) keeps the current page and mode.
        val category = intent.getStringExtra(EXTRA_SETTINGS_CATEGORY)
        if (intent.getBooleanExtra(EXTRA_SETTINGS_SETUP, false)) {
            setupMode = true
            settingsPage.value = SettingsSetupFlow.page(category)
        } else if (category != null) {
            setupMode = false
            settingsPage.value = Settings2Flow.category(category)
        }
    }

    override fun onResume() {
        super.onResume()
        resumeGeneration.intValue += 1
        io.github.aimindseye.tenseven.platform.NotificationConnectionRecovery
            .onLauncherResume(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setupMode = savedInstanceState?.getBoolean(EXTRA_SETTINGS_SETUP)
            ?: intent.getBooleanExtra(EXTRA_SETTINGS_SETUP, false)
        val requested =
            savedInstanceState?.getString("tenseven.settings.saved_category")
                ?: intent?.getStringExtra(EXTRA_SETTINGS_CATEGORY)
        settingsPage.value = if (setupMode) SettingsSetupFlow.page(requested) else Settings2Flow.category(requested)
        StartText.t.bindTo(this)
        DesignText.t.bindTo(this)
        val state = StartStateRepository(this)
        setContent {
            LauncherTheme(window = window) {
                androidx.compose.runtime.key(resumeGeneration.intValue) {
                    LauncherSettings(
                        state = state,
                        settingsDestination = settingsPage,
                        setupMode = setupMode,
                        actions =
                            LauncherSettingsActions(
                                onLanguage = {
                                    val intent =
                                        Intent(Settings.ACTION_APP_LOCALE_SETTINGS).setData(android.net.Uri.parse("package:$packageName"))
                                    runCatching { startActivity(intent) }
                                },
                                onBackup = { runCatching { startActivity(Intent(this, BackupActivity::class.java)) } },
                                onSetup = { runCatching { startActivity(launcherSetupIntent(this)) } },
                                onAndroidSettings = { runCatching { startActivity(Intent(Settings.ACTION_SETTINGS)) } },
                                close = ::finish,
                                finishSetup = {
                                    state.saveOnboardingDone()
                                    runCatching {
                                        startActivity(
                                            Intent(Intent.ACTION_MAIN)
                                                .addCategory(Intent.CATEGORY_HOME)
                                                .setClass(this, SableStartActivity::class.java)
                                                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                                        )
                                    }
                                    finish()
                                },
                            ),
                    )
                }
            }
        }
    }
}

private data class LauncherSettingsActions(
    val onLanguage: () -> Unit,
    val onBackup: () -> Unit,
    val onSetup: () -> Unit,
    val onAndroidSettings: () -> Unit,
    val close: () -> Unit,
    val finishSetup: () -> Unit,
)

@Composable
private fun LauncherSettings(
    state: StartStateRepository,
    actions: LauncherSettingsActions,
    settingsDestination: androidx.compose.runtime.MutableState<String>,
    setupMode: Boolean,
) {
    var destination by settingsDestination
    val context = androidx.compose.ui.platform.LocalContext.current
    val openHub: () -> Unit = {
        runCatching {
            context.startActivity(
                Intent(context, HubSettingsActivity::class.java)
                    .putExtra(HubSettingsActivity.EXTRA_FROM_LAUNCHER_SETTINGS, true),
            )
        }
    }
    val parent = if (setupMode) SettingsSetupFlow.previous(destination) else Settings2Flow.parent(destination)
    val onBack: () -> Unit = { if (parent == null) actions.close() else destination = parent }
    BackHandler(enabled = setupMode || destination != "root", onBack = onBack)
    val pageScroll = rememberScrollState()
    LaunchedEffect(destination) { pageScroll.scrollTo(0) }
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            if (setupMode) SetupStepHeader(destination)
            // Content scrolls, navigation never scrolls off the bottom (Titan 2).
            Column(
                modifier = Modifier.weight(1f).verticalScroll(pageScroll).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                when {
                    destination == "root" -> {
                        launcherRootCategories({ destination = it }, openHub)
                    }

                    setupMode && destination == "hub" -> {
                        SetupHubPage(openHub)
                    }

                    else -> {
                        // In setup only the themes sub-page needs a link back; steps use the Back button below.
                        if (!setupMode || destination == "themes") {
                            Settings2BackLink(label = Settings2Flow.backLabel(destination), onBack = onBack)
                        }
                        launcherPageBody(state, context, destination, { destination = it }, actions)
                    }
                }
            }
            if (setupMode) {
                SetupNavigation(
                    page = destination,
                    onBack = onBack,
                    onNext = { SettingsSetupFlow.next(destination)?.let { destination = it } ?: actions.finishSetup() },
                    onLater = actions.finishSetup,
                )
            }
        }
    }
}

/** "Setup · Step 2 of 5" above the page, so the person knows where they are in setup. */
@Composable
private fun SetupStepHeader(page: String) {
    val position = SettingsSetupFlow.position(page)
    val total = SettingsSetupFlow.count
    Column(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 12.dp)) {
        Text(appName() + " setup", style = MaterialTheme.typography.titleLarge)
        Text(
            "Step $position of $total",
            modifier = Modifier.semantics { contentDescription = "Step $position of $total" },
            color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

/** Back and Next stay fixed under the page. The first step offers "Set up later"; the last opens Home. */
@Composable
private fun SetupNavigation(
    page: String,
    onBack: () -> Unit,
    onNext: () -> Unit,
    onLater: () -> Unit,
) {
    val first = SettingsSetupFlow.previous(page) == null
    val last = SettingsSetupFlow.next(page) == null
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedButton(onClick = if (first) onLater else onBack, modifier = Modifier.weight(1f).sableFocusRing()) {
            Text(if (first) "Set up later" else "Back")
        }
        Button(onClick = onNext, modifier = Modifier.weight(1f).sableFocusRing()) {
            Text(if (last) "Open Home" else stringResource(R.string.setup_next))
        }
    }
}

/** Hub & Peek has its own settings screen; in setup this step opens it and returns here. */
@Composable
private fun SetupHubPage(openHub: () -> Unit) {
    Text("Hub & Peek", style = MaterialTheme.typography.titleLarge)
    Text(
        "Hub gathers conversations from the apps you choose. Peek shows them over Home without leaving what you are doing.",
        style = MaterialTheme.typography.bodyMedium,
    )
    Card("Open Hub & Peek settings", "Sources, compose, notifications and diagnostics", false) { openHub() }
    Text(
        "Notification access, on the Permissions step, is what lets Hub and Peek show conversations.",
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodySmall,
    )
}

private val launcherRootCategories: @Composable ((String) -> Unit, () -> Unit) -> Unit = { select, openHubFlow ->
    Text(appName(), style = MaterialTheme.typography.titleLarge)
    Text("Launcher Settings", style = MaterialTheme.typography.titleMedium)
    Settings2Category(
        "permissions",
        "Permissions",
        "Default Home, contacts, photos, usage and notifications",
    ) { select(it) }
    Settings2Category(
        "appearance_home",
        "Appearance & Home",
        "Weather, icons, theme and wallpaper",
    ) {
        select(it)
    }
    Settings2Category(
        "hub",
        "Hub & Peek",
        "Compose, notifications, sources and diagnostics",
    ) { openHubFlow() }
    Settings2Category(
        "lock",
        "Lock screen",
        "Notifications, Peek and privacy",
    ) { select(it) }
    Settings2Category(
        "optional_apps",
        "Optional apps",
        "Phone, Calendar and other companions",
    ) { select(it) }
    Settings2Category(
        "advanced",
        "Advanced",
        "Run setup again, backups, language and device compatibility",
    ) { select(it) }
}

private val launcherPageBody: @Composable (
    StartStateRepository,
    android.content.Context,
    String,
    (String) -> Unit,
    LauncherSettingsActions,
) -> Unit = { state, context, destination, select, actions ->
    Text(
        when (destination) {
            "permissions" -> "Permissions"
            "appearance_home" -> "Appearance & Home"
            "themes" -> "Other themes"
            "lock" -> "Lock screen"
            "optional_apps" -> "Optional apps"
            else -> "Advanced"
        },
        style = MaterialTheme.typography.titleLarge,
    )
    ProvideHomeStyle(state) {
        when (destination) {
            "permissions" -> {
                Settings2Permissions(context)
            }

            "appearance_home" -> {
                launcherAppearancePage(state, select)
            }

            "themes" -> {
                Section("Additional themes")
                ThemeSection(state)
            }

            "lock" -> {
                LockLayerSection(state)
            }

            "optional_apps" -> {
                OptionalAppsPage(context)
            }

            "advanced" -> {
                DeviceSettingsLinks(actions.onLanguage, actions.onBackup, actions.onSetup, actions.onAndroidSettings)
            }
        }
    }
}

/**
 * APP-02: the TenSeven apps install separately. This page (also Setup's last step) says which are installed, which
 * are left over from an earlier release or signed with another key, and opens each one.
 */
@Composable
private fun OptionalAppsPage(context: android.content.Context) {
    Text(
        "Your installed Android apps work with TenSeven. The TenSeven apps install separately, from the Complete " +
            "download or on their own, and follow the theme and text size you choose here.",
        style = MaterialTheme.typography.bodyMedium,
    )
    val states = rememberCompanionStates(context)
    OptionalApps.summary(states.values.toList())?.let { Text(it, style = MaterialTheme.typography.titleSmall) }
    CompanionInstallCard(context)
    states.forEach { (app, state) ->
        Section(app.title)
        Text(OptionalApps.describe(app, state), style = MaterialTheme.typography.bodySmall)
        val launch = io.github.aimindseye.tenseven.platform.CompanionLaunches.intent(context, app.id)
        if (state != CompanionState.Missing && launch != null) {
            Card("Open ${app.title}", "", false) { runCatching { context.startActivity(launch) } }
            if (app == OptionalApps.PHONE) {
                Card(
                    "Make it the default Phone app",
                    "Then green Phone answers or returns to a call, and End call declines or ends it, right from Home.",
                    false,
                ) { runCatching { context.startActivity(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)) } }
            }
            if (app == OptionalApps.CALENDAR) {
                Text(
                    "Add the month widget: touch and hold Home, choose Add, then Android widget, then Calendar month (listed first).",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

/**
 * Install or update: pick the companion APKs (from the release folder or the Complete download). Each is checked
 * for this launcher's signing key and handed to Android, which asks before installing.
 */
@Composable
private fun CompanionInstallCard(context: android.content.Context) {
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var results by remember { mutableStateOf(emptyList<String>()) }
    val pick =
        androidx.activity.compose.rememberLauncherForActivityResult(
            androidx.activity.result.contract.ActivityResultContracts.OpenMultipleDocuments(),
        ) { files ->
            if (files.isNotEmpty()) {
                results = listOf("Checking ${files.size} file(s)…")
                scope.launch {
                    results =
                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                            CompanionInstaller.install(context, files)
                        }
                }
            }
        }
    Card(
        "Install or update TenSeven apps",
        "Choose the TenSeven APK files from the release download. Only apps signed with this launcher's key are installed.",
        false,
    ) {
        if (CompanionInstaller.canInstall(context)) {
            pick.launch(arrayOf("application/vnd.android.package-archive"))
        } else {
            results = listOf("Allow TenSeven to install apps, then come back and choose Install again.")
            runCatching { context.startActivity(CompanionInstaller.allowInstallsIntent(context)) }
        }
    }
    results.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
}

/** The companions' states, read again whenever the page returns to the screen (after an install, say). */
@Composable
private fun rememberCompanionStates(context: android.content.Context): Map<OptionalApp, CompanionState> {
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    var states by remember(context) { mutableStateOf(CompanionInventory.states(context)) }
    androidx.compose.runtime.DisposableEffect(lifecycle) {
        val observer =
            androidx.lifecycle.LifecycleEventObserver { _, event ->
                if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) states = CompanionInventory.states(context)
            }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    return states
}

private val launcherAppearancePage: @Composable (
    StartStateRepository,
    (String) -> Unit,
) -> Unit = { state, select ->
    val context = androidx.compose.ui.platform.LocalContext.current
    Section("Home readability")
    Settings2ReadabilityOptions(state)
    Section("Icons & layout")
    IconGridSection(state, launcherWorkspace = true)
    IconPresentationSection(state)
    Text("Touch and hold empty space on Home, or press Menu, to add standard Android widgets.")
    Section("Keyboard & search")
    launcherKeyboardSection(state)
    Section("Background & theme")
    var wallpaper by remember { mutableStateOf(state.loadHomeWallpaper()) }
    SwitchRow("Wallpaper background", "Home and the lock screen show your Android wallpaper. Off: plain black.", wallpaper) {
        wallpaper = it
        state.saveHomeWallpaper(it)
    }
    Card("Change wallpaper", "Open Android's wallpaper picker", false) {
        runCatching {
            context.startActivity(
                Intent.createChooser(Intent(Intent.ACTION_SET_WALLPAPER), "Change wallpaper")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }
    Settings2AppearanceChoices(state) { select("themes") }
}

private val launcherKeyboardSection: @Composable (StartStateRepository) -> Unit = { state ->
    var typeToSearch by remember { mutableStateOf(state.loadTypeToSearch()) }
    SwitchRow(
        "Type to search",
        "Start app search with the physical keyboard",
        typeToSearch,
    ) {
        typeToSearch = it
        state.saveTypeToSearch(it)
    }
}

@Composable
internal fun Settings2BackLink(
    label: String = "All settings",
    onBack: () -> Unit,
) {
    androidx.compose.material3.TextButton(onClick = onBack, modifier = Modifier.sableFocusRing()) {
        Text("← $label", color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun Settings2Permissions(context: android.content.Context) {
    var permissionRefresh by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    val access =
        remember(permissionRefresh) {
            io.github.aimindseye.tenseven.onboarding.SetupStatus
                .read(context)
        }
    Text(
        "Each permission is optional. Select a row to review Android's access request and its impact.",
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium,
    )
    Settings2HomeRolePermission(context, access)
    Settings2PeoplePermissions(context, access) { permissionRefresh++ }
    Settings2SpecialPermissions(context, access)
    Text(
        "Android controls these permissions. Restrictions and profile privacy remain enforced.",
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodySmall,
    )
}

@Composable
private fun Settings2HomeRolePermission(
    context: android.content.Context,
    access: SetupState,
) {
    if (!access.homeRoleHeld) {
        Card(
            "Default Home · Not selected",
            "Choose " + appName() + " as your Home app for the full launcher experience. You can do this later.",
            false,
        ) {
            context.startActivity(Intent(android.provider.Settings.ACTION_HOME_SETTINGS))
        }
    }
}

@Composable
private fun Settings2PeoplePermissions(
    context: android.content.Context,
    access: SetupState,
    onRefresh: () -> Unit,
) {
    // Runtime permission results refresh this page rather than opening old Setup.
    val contactsRequest =
        androidx.activity.compose.rememberLauncherForActivityResult(
            androidx.activity.result.contract.ActivityResultContracts
                .RequestPermission(),
        ) { onRefresh() }
    val photosRequest =
        androidx.activity.compose.rememberLauncherForActivityResult(
            androidx.activity.result.contract.ActivityResultContracts
                .RequestPermission(),
        ) { onRefresh() }
    val openAppInfo = {
        context.startActivity(
            Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                .setData("package:${context.packageName}".toUri()),
        )
    }
    val granted = { permission: String ->
        context.checkSelfPermission(permission) == android.content.pm.PackageManager.PERMISSION_GRANTED
    }
    Card(
        "Contacts · " + if (access.contactsGranted) "Allowed" else "Not allowed",
        "Names and contact actions in Hub and Phone. Without access: generic sender details and no contact lookup.",
        false,
    ) {
        if (granted(android.Manifest.permission.READ_CONTACTS)) {
            openAppInfo()
        } else {
            contactsRequest.launch(android.Manifest.permission.READ_CONTACTS)
        }
    }
    Card(
        "Photos · " + if (access.photosGranted) "Allowed" else "Not allowed",
        stringResource(R.string.setup_photos_reason),
        false,
    ) {
        val permission =
            io.github.aimindseye.tenseven.onboarding.SetupStatus
                .photosPermission()
        if (granted(permission)) openAppInfo() else photosRequest.launch(permission)
    }
}

@Composable
private fun Settings2SpecialPermissions(
    context: android.content.Context,
    access: SetupState,
) {
    Card(
        "Usage access · " + if (access.usageAccess) "Allowed" else "Not allowed",
        "Optional. Improve Search ranking based on apps you use.",
        false,
    ) {
        context.startActivity(
            Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).setData("package:${context.packageName}".toUri()),
        )
    }
    Card(
        "Notifications · " + if (access.notificationAccess) "Allowed" else "Not allowed",
        "Needed by Hub, notification Peek, lock notification counts and media controls. Without " +
            "access: notification-driven features are unavailable.",
        false,
    ) {
        context.startActivity(
            io.github.aimindseye.tenseven.conversations.ConversationAccess
                .settingsIntent(),
        )
    }
    Card(
        "Display over other apps · " + if (access.overlayAccess) "Allowed" else "Not allowed",
        LOCK_OVERLAY_PERMISSION_DETAIL,
        false,
    ) { openLauncherOverlaySettings(context) }
}

internal const val LOCK_OVERLAY_PERMISSION_DETAIL =
    "Lets the optional TenSeven lock cover appear over the Android lock screen. Android still controls unlocking."

private fun openLauncherOverlaySettings(context: android.content.Context) {
    runCatching {
        context.startActivity(
            Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, "package:${context.packageName}".toUri()),
        )
    }
}

@Composable
private fun Settings2ReadabilityOptions(state: StartStateRepository) {
    var size by remember { mutableStateOf(state.loadLauncherTextSize()) }
    Text("Launcher text size", style = MaterialTheme.typography.titleMedium)
    androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        io.github.aimindseye.tenseven.model.LauncherTextSize.entries.forEach { choice ->
            StyleCard(choice.name, "", choice == size, Modifier.weight(1f)) {
                size = choice
                state.saveLauncherTextSize(choice)
            }
        }
    }
    Text(
        "Default is a little larger than Android's text. Small, Default and Large change launcher text only, not the system font size.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Settings2WeatherOptions(state)
}

@Composable
internal fun Settings2WeatherOptions(state: StartStateRepository) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val permission = android.Manifest.permission.ACCESS_COARSE_LOCATION
    var weather by remember { mutableStateOf(state.loadHomeWeatherEnabled()) }
    var useDevice by remember { mutableStateOf(state.loadHomeWeatherUseDeviceLocation()) }
    var cityOpen by remember { mutableStateOf(false) }
    var locationDenied by remember { mutableStateOf(false) }

    fun useLocation(allowed: Boolean) {
        useDevice = allowed
        locationDenied = !allowed
        state.saveHomeWeatherUseDeviceLocation(allowed)
        if (allowed) {
            weather = true
            state.saveHomeWeatherEnabled(true)
        } else {
            cityOpen = true
        }
    }
    val requestLocation =
        androidx.activity.compose.rememberLauncherForActivityResult(
            androidx.activity.result.contract.ActivityResultContracts
                .RequestPermission(),
            ::useLocation,
        )
    Section("Weather on Home")
    val city = state.loadHomeWeatherCity()
    Text(
        when {
            weather && useDevice -> "Approximate location selected"
            weather && city.isNotBlank() -> city
            else -> "Weather is off"
        },
        style = MaterialTheme.typography.bodyMedium,
    )
    io.github.aimindseye.tenseven.ui
        .HomeChoice("Choose a city") { cityOpen = true }
    Text(
        "If you use device location, TenSeven sends approximate coordinates to Open-Meteo for current conditions.",
        style = MaterialTheme.typography.bodySmall,
    )
    io.github.aimindseye.tenseven.ui.HomeChoice("Use my approximate location") {
        if (context.checkSelfPermission(permission) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
            useLocation(true)
        } else {
            requestLocation.launch(permission)
        }
    }
    if (locationDenied) Text("Location access is unavailable. Choose a city to show weather.")
    io.github.aimindseye.tenseven.ui.HomeChoice("Turn weather off") {
        weather = false
        useDevice = false
        locationDenied = false
        state.saveHomeWeatherEnabled(false)
        state.saveHomeWeatherUseDeviceLocation(false)
    }
    if (cityOpen) {
        Settings2WeatherCityEditor(city, onDismiss = { cityOpen = false }) { selected ->
            state.saveHomeWeatherCity(selected)
            state.saveHomeWeatherUseDeviceLocation(false)
            state.saveHomeWeatherEnabled(true)
            useDevice = false
            weather = true
            locationDenied = false
            cityOpen = false
        }
    }
}

@Composable
private fun Settings2WeatherCityEditor(
    initial: String,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val client =
        remember(context) {
            io.github.aimindseye.tenseven.platform
                .HomeWeatherClient(context)
        }
    var city by androidx.compose.runtime.saveable
        .rememberSaveable { mutableStateOf(initial) }
    var cities by remember { mutableStateOf<List<String>?>(null) }
    var searching by remember { mutableStateOf(false) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Choose a city") },
        text = {
            Column {
                androidx.compose.material3.OutlinedTextField(
                    value = city,
                    onValueChange = {
                        city = it.take(LAUNCHER_SETTINGS_ACTIVITY_SETTINGS2_READABIL_MAX_90)
                        cities = null
                    },
                    enabled = !searching,
                    label = { Text("City") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                cities?.let { results ->
                    if (results.isEmpty()) Text("No cities found. Check the spelling or try again online.")
                    Column(Modifier.heightIn(max = 180.dp).verticalScroll(rememberScrollState())) {
                        results.forEach { found ->
                            io.github.aimindseye.tenseven.ui
                                .HomeChoice(found) { onSelect(found) }
                        }
                    }
                }
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton(
                enabled = !searching && city.trim().length >= 2,
                onClick = {
                    searching = true
                    scope.launch {
                        cities = client.findCities(city)
                        searching = false
                    }
                },
                modifier = Modifier.sableFocusRing(),
            ) { Text(if (searching) "Searching…" else "Search cities") }
        },
        dismissButton = {
            io.github.aimindseye.tenseven.ui
                .HomeChoice("Cancel", onDismiss)
        },
    )
}

@Composable
private fun Settings2Category(
    id: String,
    title: String,
    detail: String,
    onSelect: (String) -> Unit,
) {
    val paths = settings2CategoryIconPaths(id)
    Surface(
        onClick = { onSelect(id) },
        modifier = Modifier.fillMaxWidth().sableFocusRing(),
        color = MaterialTheme.colorScheme.background,
        shape = MaterialTheme.shapes.extraSmall,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        androidx.compose.foundation.layout.Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 13.dp),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        ) {
            io.github.aimindseye.tenseven.ui.LineIcon(
                paths = paths,
                modifier = Modifier.size(24.dp),
                tint = MaterialTheme.colorScheme.onSurface,
            )
            androidx.compose.foundation.layout
                .Spacer(Modifier.size(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(
                    detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                "›",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.titleLarge,
            )
        }
    }
}

private fun settings2CategoryIconPaths(id: String): List<String> =
    when (id) {
        "permissions" -> {
            listOf("M12 2l8 4v6c0 5-3 8-8 10-5-2-8-5-8-10v-6z", "M9 12l2 2 4-4")
        }

        "appearance_home" -> {
            listOf(
                "M12 3a9 9 0 1 0 0 18 3 3 0 0 0 3-3c0-2-2-2-2-4 0-1 2-2 2-4a3 3 0 0 0-3-3",
                "M7 9h.01M9 5h.01M6 15h.01",
            )
        }

        "hub" -> {
            listOf("M3 5h18v14h-18z", "M3 6l9 8 9-8")
        }

        "lock" -> {
            listOf("M5 11h14v10h-14z", "M8 11v-4a4 4 0 0 1 8 0v4")
        }

        "frames" -> {
            listOf("M3 5h12v10h-12z", "M9 9h12v10h-12z")
        }

        else -> {
            listOf("M12 2a10 10 0 1 0 0 20 10 10 0 1 0 0-20", "M7 12l3 3 7-7")
        }
    }

@Composable
internal fun Settings2AppearanceChoices(
    state: StartStateRepository,
    onOtherThemes: (() -> Unit)? = null,
) {
    // Capture Compose context while composing, never inside a click callback.
    val themeLaunchContext = androidx.compose.ui.platform.LocalContext.current
    var customSelected by remember {
        mutableStateOf(
            state.loadAppearanceMode() != null || state.loadAppearanceAccent() != null ||
                state.loadActiveCustomThemeId() != null,
        )
    }
    androidx.compose.runtime.DisposableEffect(state) {
        val unsubscribe =
            state.onAppearanceChanged {
                customSelected = state.loadAppearanceMode() != null ||
                    state.loadAppearanceAccent() != null || state.loadActiveCustomThemeId() != null
            }
        onDispose { unsubscribe() }
    }
    Card(
        "TenSeven default",
        "Black background, white text and blue selection.",
        !customSelected,
    ) {
        state.saveAppearance(null, null)
        customSelected = false
    }
    Card(
        "Other themes",
        "Open optional themes and Android colors",
        customSelected,
    ) {
        // The Home Settings caller supplies a subpage callback. Legacy single-step
        // Setup callers do not; route them to the same unified Theme page.
        if (onOtherThemes != null) {
            onOtherThemes()
        } else {
            themeLaunchContext.startActivity(
                android.content
                    .Intent(
                        themeLaunchContext,
                        LauncherSettingsActivity::class.java,
                    ).putExtra(EXTRA_SETTINGS_CATEGORY, "themes"),
            )
        }
    }
}

// Unit composables follow the naming required by Compose lint.
@Composable
private fun DeviceCompatibilityLink() {
    val context = androidx.compose.ui.platform.LocalContext.current
    Card("Device compatibility", "Window, keyboard profile and key-event probe", false, onClick = {
        context.startActivity(Intent(context, DeviceCompatibilityActivity::class.java))
    })
}

// Compose Unit renderers require PascalCase; this exception is limited to this renderer.
@Composable
private fun DeviceSettingsLinks(
    onLanguage: () -> Unit,
    onBackup: () -> Unit,
    onSetup: () -> Unit,
    onAndroidSettings: () -> Unit,
) {
    DeviceCompatibilityLink()
    Card(stringResource(R.string.ls_language), stringResource(R.string.ls_language_detail), false, onClick = onLanguage)
    Card(stringResource(R.string.ls_backup), stringResource(R.string.ls_backup_detail), false, onClick = onBackup)
    Card(stringResource(R.string.ls_setup), stringResource(R.string.ls_setup_detail), false, onClick = onSetup)
    Card(
        stringResource(R.string.ls_android_settings),
        stringResource(R.string.ls_android_settings_detail),
        false,
        onClick = onAndroidSettings,
    )
}
