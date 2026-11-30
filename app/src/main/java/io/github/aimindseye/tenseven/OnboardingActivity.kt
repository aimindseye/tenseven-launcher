package io.github.aimindseye.tenseven

import android.Manifest
import android.app.role.RoleManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import io.github.aimindseye.tenseven.conversations.ConversationAccess
import io.github.aimindseye.tenseven.design.DesignText
import io.github.aimindseye.tenseven.design.sableFocusRing
import io.github.aimindseye.tenseven.model.StartText
import io.github.aimindseye.tenseven.onboarding.OnboardingPlan
import io.github.aimindseye.tenseven.onboarding.Setup2Plan
import io.github.aimindseye.tenseven.onboarding.Setup2Stage
import io.github.aimindseye.tenseven.onboarding.SetupState
import io.github.aimindseye.tenseven.onboarding.SetupStatus
import io.github.aimindseye.tenseven.onboarding.SetupStep
import io.github.aimindseye.tenseven.onboarding.SpecialAccessAttemptStore
import io.github.aimindseye.tenseven.platform.StartStateRepository
import io.github.aimindseye.tenseven.platform.WidgetHostController
import io.github.aimindseye.tenseven.platform.WidgetTarget
import io.github.aimindseye.tenseven.ui.DateHeader
import io.github.aimindseye.tenseven.ui.HomeChoice
import io.github.aimindseye.tenseven.ui.LauncherHomeActions
import io.github.aimindseye.tenseven.ui.LauncherHomeDock
import io.github.aimindseye.tenseven.ui.WidgetPicker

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
    private val widgets by lazy { WidgetHostController(this, startState) { _, _ -> } }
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
            settings = startState,
            access = access,
            widgets = widgets,
            review =
                SetupReviewActions(
                    hub = { openSettings(Intent(this, HubSettingsActivity::class.java)) },
                    lock = {
                        openSettings(
                            Intent(this, LauncherSettingsActivity::class.java)
                                .putExtra("tenseven.settings.category", "lock"),
                        )
                    },
                    optionalApps = {
                        openSettings(
                            Intent(this, LauncherSettingsActivity::class.java)
                                .putExtra("tenseven.settings.category", "optional_apps"),
                        )
                    },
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

    private fun refresh() {
        val state = SetupStatus.read(this)
        setup.value = state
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
                openSettings(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).setData(Uri.parse("package:$packageName")))
            }

            else -> {
                Unit
            }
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
private fun StepCard(step: SetupStep) {
    val (title, reason) =
        when (step) {
            SetupStep.HOME -> {
                stringResource(R.string.setup_home_title, appName()) to
                    stringResource(R.string.setup_home_reason, appName())
            }

            SetupStep.CONTACTS -> {
                stringResource(R.string.setup_contacts_title) to stringResource(R.string.setup_contacts_reason)
            }

            SetupStep.PHOTOS -> {
                stringResource(R.string.setup_photos_title) to stringResource(R.string.setup_photos_reason)
            }

            SetupStep.NOTIFICATIONS -> {
                stringResource(R.string.setup_notifications_title) to
                    stringResource(R.string.setup_notifications_reason, appName())
            }

            SetupStep.USAGE -> {
                "Usage access" to "Optional. Improve Search ranking based on apps you use."
            }

            else -> {
                error("Unsupported setup step")
            }
        }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(reason, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                if (step.required) stringResource(R.string.setup_required) else stringResource(R.string.setup_optional),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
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
private fun stepAction(step: SetupStep): String =
    stringResource(
        when (step) {
            SetupStep.HOME -> R.string.setup_home_action
            SetupStep.CONTACTS -> R.string.setup_contacts_action
            SetupStep.PHOTOS -> R.string.setup_photos_action
            SetupStep.NOTIFICATIONS -> R.string.setup_notifications_action
            SetupStep.USAGE -> R.string.setup_usage_action
            SetupStep.EXTRAS -> R.string.setup_extras_action
            else -> R.string.setup_next
        },
    )

@Composable
private fun SetupStageWelcome(
    state: SetupState,
    access: SetupWizardAccess,
) {
    Text("Choose " + appName() + " as your Home app.")
    Text("Type to search. Press Enter to open the highlighted result.")
    StepCard(SetupStep.HOME)
    OutlinedButton(
        onClick = { if (state.homeRoleHeld) access.onManage(SetupStep.HOME) else access.onAction(SetupStep.HOME) },
        modifier = Modifier.fillMaxWidth().sableFocusRing(),
    ) { Text(if (state.homeRoleHeld) "Change default Home app" else "Set " + appName() + " as Home") }
}

@Composable
private fun SetupStageHome(
    settings: StartStateRepository,
    widgets: WidgetHostController,
) {
    var picker by remember { mutableStateOf<List<android.appwidget.AppWidgetProviderInfo>?>(null) }
    Text("Home preview", style = MaterialTheme.typography.titleMedium)
    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceVariant) {
        Column {
            DateHeader(0, compact = true)
            LauncherHomeDock(
                0,
                1,
                LauncherHomeActions({}, {}, {}, {}, {}, {}, {}, {}, {}),
                preview = true,
            )
        }
    }
    Settings2WeatherOptions(settings, setup = true)
    OutlinedButton(
        onClick = { picker = widgets.providers() },
        modifier = Modifier.fillMaxWidth().sableFocusRing(),
    ) { Text("Add widget") }
    picker?.let { providers ->
        WidgetPicker(providers, onPick = {
            picker = null
            widgets.begin(it, WidgetTarget.HOME)
        }, onDismiss = { picker = null })
    }
}

@Composable
private fun SetupStagePermissions(
    state: SetupState,
    access: SetupWizardAccess,
) {
    Text(
        "Android asks you to grant each optional permission. " +
            appName() + " cannot grant restricted access automatically.",
    )
    for (step in Setup2Plan.permissions) SetupPermission(step, state, access)
}

@Composable
private fun SetupPermission(
    step: SetupStep,
    state: SetupState,
    access: SetupWizardAccess,
) {
    if (!state.notificationListenerAvailable && step == SetupStep.NOTIFICATIONS) return
    StepCard(step)
    val done = state.isDone(step)
    OutlinedButton(
        onClick = { if (done) access.onManage(step) else access.onAction(step) },
        modifier = Modifier.fillMaxWidth().sableFocusRing(),
    ) { Text(if (done) "Granted · manage" else stepAction(step)) }
    if (!done && access.showRestrictedHelp(step)) {
        if (step in access.attemptedSpecialAccess) {
            RestrictedSettingsCard(onOpenAppInfo = access.onOpenAppInfo)
        } else {
            Text(
                stringResource(R.string.setup_restricted_first_request, appName()),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SetupStageReview(
    state: SetupState,
    review: SetupReviewActions,
) {
    Text("Default Home · " + if (state.homeRoleHeld) appName() else "Not selected")
    if (state.notificationListenerAvailable) {
        Text("Notification access · " + permissionStatus(state.notificationAccess))
    }
    Text("Contacts · " + permissionStatus(state.contactsGranted))
    Text("Photos · " + permissionStatus(state.photosGranted))
    Text("Usage access · " + permissionStatus(state.usageAccess))
    HomeChoice("Hub & Peek", review.hub)
    HomeChoice("Lock screen", review.lock)
    HomeChoice("Optional apps", review.optionalApps)
    Text("Open the TenSeven app icon to return to Launcher Settings.")
}

private fun permissionStatus(granted: Boolean): String = if (granted) "Allowed" else "Not allowed"

private class SetupWizardAccess(
    val showRestrictedHelp: (SetupStep) -> Boolean,
    val attemptedSpecialAccess: Set<SetupStep>,
    val onAction: (SetupStep) -> Unit,
    val onManage: (SetupStep) -> Unit,
    val onOpenAppInfo: () -> Unit,
)

private class SetupReviewActions(
    val hub: () -> Unit,
    val lock: () -> Unit,
    val optionalApps: () -> Unit,
    val openHome: () -> Unit,
)

@Composable
private fun SetupWizard2(
    state: SetupState,
    settings: StartStateRepository,
    access: SetupWizardAccess,
    widgets: WidgetHostController,
    review: SetupReviewActions,
) {
    var index by rememberSaveable { mutableIntStateOf(0) }
    val stages = Setup2Stage.entries
    val stage = stages[index.coerceIn(stages.indices)]
    val scroll = rememberScrollState()

    BackHandler(enabled = index > 0) { index -= 1 }
    LaunchedEffect(index) { scroll.scrollTo(0) }
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(12.dp)) {
            Column(
                Modifier.weight(1f).verticalScroll(scroll),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SetupWizardHeader(index, stages.size, stage.title)
                when (stage) {
                    Setup2Stage.WELCOME -> SetupStageWelcome(state, access)
                    Setup2Stage.HOME -> SetupStageHome(settings, widgets)
                    Setup2Stage.PERMISSIONS -> SetupStagePermissions(state, access)
                    Setup2Stage.REVIEW -> SetupStageReview(state, review)
                }
            }
            SetupWizardNavigation(
                index = index,
                last = stages.lastIndex,
                onBack = { index -= 1 },
                onNext = { index += 1 },
                onFinish = review.openHome,
            )
        }
    }
}

@Composable
private fun SetupWizardHeader(
    index: Int,
    total: Int,
    title: String,
) {
    Text(appName() + " Setup", style = MaterialTheme.typography.titleLarge)
    Text(
        "Step ${index + 1} of $total · $title",
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun SetupWizardNavigation(
    index: Int,
    last: Int,
    onBack: () -> Unit,
    onNext: () -> Unit,
    onFinish: () -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        if (index > 0) {
            OutlinedButton(onClick = onBack, modifier = Modifier.weight(1f).sableFocusRing()) {
                Text("Back")
            }
        }
        OutlinedButton(
            onClick = { if (index == last) onFinish() else onNext() },
            modifier = Modifier.weight(1f).sableFocusRing(),
        ) {
            Text(if (index == last) "Open Home" else "Next")
        }
    }
}
