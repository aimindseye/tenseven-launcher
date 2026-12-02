package io.github.aimindseye.tenseven.model

/** The current call as TenSeven Phone reports it. Unavailable: Phone is missing, not trusted or not answering. */
internal enum class PhoneCallStatus {
    Unavailable,
    Idle,
    Ringing,
    Active,
    ;

    companion object {
        fun decode(value: String?): PhoneCallStatus =
            when (value) {
                "idle" -> Idle
                "ringing" -> Ringing
                "active" -> Active
                else -> Unavailable
            }
    }
}

/** What the green Phone control on the bottom bar does. */
internal enum class GreenPhoneAction(
    val label: String,
) {
    OpenDialer("Phone"),
    Answer("Answer call"),
    ReturnToCall("Return to call"),
}

/** What the red End call control on the bottom bar does; None leaves it dimmed and out of keyboard focus. */
internal enum class EndCallAction(
    val label: String,
    val method: String?,
) {
    None("End call", null),
    Decline("Decline call", "decline"),
    End("End call", "end"),
}

/**
 * CALL-01 to CALL-03. Answer, Decline and End call need TenSeven Phone as Android's default Phone app, because only
 * that app is given the call. Otherwise green Phone opens the default phone app and End call stays dimmed.
 */
internal data class DockCallControls(
    val green: GreenPhoneAction,
    val end: EndCallAction,
) {
    val endEnabled: Boolean get() = end != EndCallAction.None

    companion object {
        val IDLE = DockCallControls(GreenPhoneAction.OpenDialer, EndCallAction.None)

        fun of(
            status: PhoneCallStatus,
            phoneIsDefault: Boolean,
        ): DockCallControls =
            when {
                !phoneIsDefault -> IDLE
                status == PhoneCallStatus.Ringing -> DockCallControls(GreenPhoneAction.Answer, EndCallAction.Decline)
                status == PhoneCallStatus.Active -> DockCallControls(GreenPhoneAction.ReturnToCall, EndCallAction.End)
                else -> IDLE
            }
    }
}

/** Package names of the TenSeven companions that match this launcher build (debug launchers pair with debug apps). */
internal object CompanionPackages {
    private const val PHONE = "io.github.aimindseye.tenseven.phone"
    private const val CALENDAR = "io.github.aimindseye.tenseven.calendar"
    private const val DEBUG_LAUNCHER_SUFFIX = ".debug.l0"

    private fun paired(
        launcherPackage: String,
        companion: String,
    ): String = if (launcherPackage.endsWith(DEBUG_LAUNCHER_SUFFIX)) "$companion.debug" else companion

    fun phone(launcherPackage: String): String = paired(launcherPackage, PHONE)

    fun calendar(launcherPackage: String): String = paired(launcherPackage, CALENDAR)

    /** TenSeven Phone's call-state provider, readable only by apps signed with the same key. */
    fun callStateUri(phonePackage: String): String = "content://$phonePackage.callstate/call"

    const val ANSWER = "answer"
    const val RESULT_DONE = "done"
    const val STATE_COLUMN = "state"
}
