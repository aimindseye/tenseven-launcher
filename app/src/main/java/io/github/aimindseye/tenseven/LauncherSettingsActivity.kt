package io.github.aimindseye.tenseven

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import io.github.aimindseye.tenseven.design.DesignText
import io.github.aimindseye.tenseven.design.sableFocusRing
import io.github.aimindseye.tenseven.model.StartText
import io.github.aimindseye.tenseven.onboarding.SetupState
import io.github.aimindseye.tenseven.platform.StartStateRepository
import io.github.aimindseye.tenseven.ui.FrameSettingsSection
import kotlinx.coroutines.launch

/** Named presentation/protocol values; numeric values unchanged from the reviewed source. */
private const val LAUNCHER_SETTINGS_ACTIVITY_SETTINGS2_READABIL_MAX_90 = 90

/**
 * Launcher Settings: one screen for the choices people reach for most, laid out like the settings of a
 * BlackBerry-style launcher: the home screen style as two cards (BlackBerry 7 or 10), then Home, Widgets,
 * Device and Privacy. Every change is saved at once; the home screens read it when they come forward.
 */
private fun settingsCategory(candidate: String?): String =
    candidate?.takeIf {
        it in
            setOf(
                "permissions",
                "appearance_home",
                "themes",
                "lock",
                "optional_apps",
                "review",
            )
    } ?: "root"

class LauncherSettingsActivity : ComponentActivity() {
    private val resumeGeneration = androidx.compose.runtime.mutableIntStateOf(0)

    // Kept on the Activity, outside the resume-generation composition key.
    // Android permission screens may pause/resume Settings without resetting its page.
    private val settingsPage = androidx.compose.runtime.mutableStateOf("root")

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("tenseven.settings.saved_category", settingsPage.value)
        super.onSaveInstanceState(outState)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.getStringExtra("tenseven.settings.category")?.let { category ->
            settingsPage.value = settingsCategory(category)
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
        settingsPage.value =
            settingsCategory(
                savedInstanceState?.getString("tenseven.settings.saved_category")
                    ?: intent?.getStringExtra("tenseven.settings.category"),
            )
        StartText.t.bindTo(this)
        DesignText.t.bindTo(this)
        val state = StartStateRepository(this)
        setContent {
            LauncherTheme(window = window) {
                androidx.compose.runtime.key(resumeGeneration.intValue) {
                    LauncherSettings(
                        state = state,
                        settingsDestination = settingsPage,
                        actions =
                            LauncherSettingsActions(
                                onLanguage = {
                                    val intent =
                                        Intent(Settings.ACTION_APP_LOCALE_SETTINGS).setData(android.net.Uri.parse("package:$packageName"))
                                    runCatching { startActivity(intent) }
                                },
                                onBackup = { runCatching { startActivity(Intent(this, BackupActivity::class.java)) } },
                                onSetup = { runCatching { startActivity(Intent(this, OnboardingActivity::class.java)) } },
                                onAndroidSettings = { runCatching { startActivity(Intent(Settings.ACTION_SETTINGS)) } },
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
)

@Composable
private fun LauncherSettings(
    state: StartStateRepository,
    actions: LauncherSettingsActions,
    settingsDestination: androidx.compose.runtime.MutableState<String>,
) {
    var destination by settingsDestination
    val context = androidx.compose.ui.platform.LocalContext.current
    // Mark Hub Settings as part of the seven-screen navigation flow; preserve
    // the existing LauncherSettingsActivity for Back/Next return via onNewIntent.
    val openHubFlow: () -> Unit = {
        runCatching {
            context.startActivity(
                Intent(context, HubSettingsActivity::class.java)
                    .putExtra("tenseven.settings.flow", true),
            )
        }
    }
    androidx.activity.compose.BackHandler(enabled = destination != "root") {
        when (
            val previous =
                io.github.aimindseye.tenseven.model.Settings2Flow
                    .previous(destination)
        ) {
            "hub" -> openHubFlow()
            null -> destination = "root"
            else -> destination = previous
        }
    }
    val pageScroll = rememberScrollState()
    LaunchedEffect(destination) { pageScroll.scrollTo(0) }
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            // Content scrolls, navigation never scrolls off the bottom (Titan 2/Q25).
            Column(
                modifier = Modifier.weight(1f).verticalScroll(pageScroll).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (destination == "root") {
                    launcherRootCategories({ destination = it }, openHubFlow)
                } else {
                    launcherPageBody(state, context, destination, { destination = it }, openHubFlow, actions)
                }
            } // Scrollable settings content ends; navigation stays in the outer Column.
            launcherSettingsFooter(context, destination, { destination = it }, openHubFlow)
        }
    }
}

private val launcherRootCategories: @Composable ((String) -> Unit, () -> Unit) -> Unit = { select, openHubFlow ->
    Text(appName(), style = MaterialTheme.typography.titleLarge)
    Text("Launcher Settings", style = MaterialTheme.typography.titleMedium)
    Settings2Category(
        "permissions",
        "1. Permissions",
        "Default Home, contacts, photos, usage and notifications",
    ) { select(it) }
    Settings2Category(
        "appearance_home",
        "2. Appearance & Home",
        "Weather, icons, theme and wallpaper",
    ) {
        select(it)
    }
    Settings2Category(
        "hub",
        "3. Hub Settings",
        "Compose, notifications, sources and diagnostics",
    ) { openHubFlow() }
    Settings2Category(
        "lock",
        "4. Lockscreen Settings",
        "Notifications, Peek and privacy",
    ) { select(it) }
    Settings2Category(
        "optional_apps",
        "5. Optional apps",
        "Phone, Calendar and other companions",
    ) { select(it) }
    Settings2Category(
        "review",
        "6. Review & Finish",
        "Confirm settings and return to Home",
    ) { select(it) }
}

private val launcherPageBody: @Composable (
    StartStateRepository,
    android.content.Context,
    String,
    (String) -> Unit,
    () -> Unit,
    LauncherSettingsActions,
) -> Unit = { state, context, destination, select, openHubFlow, actions ->
    if (destination == "themes") {
        androidx.compose.material3.TextButton(onClick = { select("appearance_home") }) {
            Text("← Appearance & Home")
        }
    } else {
        Settings2BackLink { select("root") }
    }
    Text(
        when (destination) {
            "permissions" -> "Permissions"
            "appearance_home" -> "Appearance & Home"
            "themes" -> "Other Themes, Wallpapers"
            "lock" -> "Lockscreen Settings"
            "optional_apps" -> "Optional apps"
            else -> "Review & Finish"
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
                Section("Wallpapers")
                WallpaperSection(state)
            }

            "lock" -> {
                LockLayerSection(state)
            }

            "optional_apps" -> {
                Text("Your installed Android apps work with TenSeven. Optional TenSeven companions install separately.")
                Text("Phone and Calendar are planned for the next deliverable.")
                Text("Notes, Tasks, Media and Compass are planned for the following deliverable.")
            }

            "review" -> {
                launcherReviewPage(context, select, openHubFlow, actions)
            }
        }
    }
}

private val launcherAppearancePage: @Composable (
    StartStateRepository,
    (String) -> Unit,
) -> Unit = { state, select ->
    Section("Home readability")
    Settings2ReadabilityOptions(state)
    Section("Icons & layout")
    IconGridSection(state, launcherWorkspace = true)
    IconPresentationSection(state)
    Text("Touch and hold empty space on Home, or press Menu, to add standard Android widgets.")
    Section("Keyboard & search")
    launcherKeyboardSection(state)
    Section("Theme & wallpapers")
    var wallpaper by remember { mutableStateOf(state.loadHomeWallpaper()) }
    SwitchRow("Show Android wallpaper", "Use the current Android Home wallpaper", wallpaper) {
        wallpaper = it
        state.saveHomeWallpaper(it)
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

private val launcherReviewPage: @Composable (
    android.content.Context,
    (String) -> Unit,
    () -> Unit,
    LauncherSettingsActions,
) -> Unit = { context, select, openHubFlow, actions ->
    val access =
        io.github.aimindseye.tenseven.onboarding.SetupStatus
            .read(context)
    val overlayAllowedForReview = android.provider.Settings.canDrawOverlays(context)
    val weatherLocationForReview =
        context.checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
    Card(
        "Permissions",
        listOf(
            access.contactsGranted,
            access.photosGranted,
            access.usageAccess,
            access.notificationAccess,
            overlayAllowedForReview,
            weatherLocationForReview,
        ).count { it }.toString() +
            " of 6 enabled",
        false,
    ) { select("permissions") }
    Card("Hub", "Compose and notification source choices", false, onClick = openHubFlow)
    Card("Lock screen", "Notification cover and privacy controls", false) { select("lock") }
    Card("Finish & Return Home", "Save choices and open " + appName() + " Home", true) {
        context.startActivity(
            Intent(context, SableStartActivity::class.java)
                .addFlags(
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent
                            .FLAG_ACTIVITY_SINGLE_TOP,
                ),
        )
        (context as? android.app.Activity)?.finish()
    }
    Section("Advanced")
    DeviceSettingsLinks(actions.onLanguage, actions.onBackup, actions.onSetup, actions.onAndroidSettings)
}

private val launcherSettingsFooter: @Composable (
    android.content.Context,
    String,
    (String) -> Unit,
    () -> Unit,
) -> Unit = { context, destination, select, openHubFlow ->
    val flow = io.github.aimindseye.tenseven.model.Settings2Flow
    Settings2FlowFooter(
        backText = "Back",
        nextText = if (destination == "review") "Finish" else "Next",
        onBack = {
            when (val previous = flow.previous(destination)) {
                null -> (context as? android.app.Activity)?.finish()
                "hub" -> openHubFlow()
                else -> select(previous)
            }
        },
        onNext = {
            when (val next = flow.next(destination)) {
                "hub" -> {
                    openHubFlow()
                }

                null -> {
                    context.startActivity(
                        Intent(context, SableStartActivity::class.java)
                            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                    )
                    (context as? android.app.Activity)?.finish()
                }

                else -> {
                    select(next)
                }
            }
        },
    )
}

/** Consistent, sticky Settings navigation, including Hub's standalone settings activity. */
@Composable
internal fun Settings2FlowFooter(
    backText: String,
    nextText: String,
    onBack: () -> Unit,
    onNext: () -> Unit,
) {
    androidx.compose.foundation.layout.Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        androidx.compose.material3.OutlinedButton(
            onClick = onBack,
            modifier = Modifier.weight(1f),
        ) { Text(backText) }
        androidx.compose.material3.Button(
            onClick = onNext,
            modifier = Modifier.weight(1f),
        ) { Text(nextText) }
    }
}

/** Same return link for the seven internal pages and the standalone Hub Settings activity. */
@Composable
internal fun Settings2BackLink(onBack: () -> Unit) {
    androidx.compose.material3.TextButton(onClick = onBack) {
        Text("← All settings", color = MaterialTheme.colorScheme.primary)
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
        "Optional access to images for wallpaper and media features. Without access: built-in " +
            "backgrounds and Home continue to work.",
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
    // Special Android access, not a runtime permission; never silently grant it.
    val overlayAllowed = android.provider.Settings.canDrawOverlays(context)
    Card(
        "Display over other apps · " + if (overlayAllowed) "Allowed" else "Not allowed",
        "Required only for the optional " + appName() + " lock screen to appear over other apps. Without it, " +
            "Home and Hub still work.",
        false,
    ) {
        runCatching {
            context.startActivity(
                Intent(
                    android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    "package:${context.packageName}".toUri(),
                ),
            )
        }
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
        "Small / Default / Large scales reading text only; dock icons and system status stay fixed.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Settings2WeatherOptions(state)
}

@Composable
internal fun Settings2WeatherOptions(
    state: StartStateRepository,
    setup: Boolean = false,
) {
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
    io.github.aimindseye.tenseven.ui.HomeChoice(if (setup) "Set up later" else "Turn weather off") {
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
        "Black background, white text and blue selection. Preserves saved wallpaper images.",
        !customSelected,
    ) {
        state.saveAppearance(null, null)
        customSelected = false
    }
    Card(
        "Other Themes, Wallpapers",
        "Open optional themes, Android colors and saved wallpapers",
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
                    ).putExtra("tenseven.settings.category", "themes"),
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
