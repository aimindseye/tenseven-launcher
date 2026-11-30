package io.github.aimindseye.tenseven

import android.Manifest
import android.app.role.RoleManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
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
import io.github.aimindseye.tenseven.onboarding.SetupState
import io.github.aimindseye.tenseven.onboarding.SetupStatus
import io.github.aimindseye.tenseven.onboarding.SetupStep
import io.github.aimindseye.tenseven.onboarding.SpecialAccessAttemptStore
import io.github.aimindseye.tenseven.ui.HomeChoice

/**
 * Opened with [EXTRA_STEP] it shows only that one permission, with the reason for it (for example from the Hub's
 * "Allow notification access"). Nothing is asked silently: each button opens the system dialog or the Settings page
 * for exactly that one thing. Opened without it, it hands over to setup, which is Launcher Settings walked in order
 * with Back and Next ([launcherSetupIntent]).
 */
class OnboardingActivity : ComponentActivity() {
    private val setup = mutableStateOf<SetupState?>(null)
    private val attemptedSpecialAccess = mutableStateOf<Set<SetupStep>>(emptySet())
    private val homeRoleResult = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { refresh() }
    private val permissionResult = registerForActivityResult(ActivityResultContracts.RequestPermission()) { refresh() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val only = Setup2Plan.permissions.firstOrNull { it.name == intent?.getStringExtra(EXTRA_STEP) }
        if (only == null) {
            // Setup and Launcher Settings are one screen, so setup never drifts from what Settings offers later.
            runCatching { startActivity(launcherSetupIntent(this)) }
            finish()
            return
        }
        StartText.t.bindTo(this)
        DesignText.t.bindTo(this)
        attemptedSpecialAccess.value = SpecialAccessAttemptStore.attempted(this)
        val state = SetupStatus.read(this)
        setup.value = state
        installSetupContent(state, only)
    }

    private fun installSetupContent(
        state: SetupState,
        only: SetupStep,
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
                SetupPermissionScreen(only, current, access, onFinish = ::finish)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refresh()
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
                stringResource(R.string.setup_photos_reason),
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

private class SetupWizardAccess(
    val showRestrictedHelp: (SetupStep) -> Boolean,
    val attemptedSpecialAccess: Set<SetupStep>,
    val onAction: (SetupStep) -> Unit,
    val onManage: (SetupStep) -> Unit,
    val onOpenAppInfo: () -> Unit,
)
