package io.github.aimindseye.tenseven.features.phone

import android.telecom.Call

/**
 * What TenSeven Launcher may read and do with the current call: its state, and Answer, Decline or End. The
 * provider that serves it is guarded by a signature permission, so only apps signed like Phone can use it.
 */
object PhoneCallLink {
    const val STATE_COLUMN = "state"
    const val IDLE = "idle"
    const val RINGING = "ringing"
    const val ACTIVE = "active"
    const val ANSWER = "answer"
    const val DECLINE = "decline"
    const val END = "end"
    const val RESULT_DONE = "done"

    fun authority(packageName: String): String = "$packageName.callstate"

    fun permission(packageName: String): String = "$packageName.permission.CALL_CONTROL"

    /** The three states the launcher's bottom bar shows, from a Telecom call state (null: no call). */
    @Suppress("DEPRECATION") // STATE_PULLING_CALL is deprecated but still reported by older connection services.
    fun status(state: Int?): String =
        when (state) {
            null, Call.STATE_NEW, Call.STATE_DISCONNECTED -> IDLE
            Call.STATE_RINGING, Call.STATE_SIMULATED_RINGING -> RINGING
            else -> ACTIVE
        }

    /** The parts of a Telecom call the launcher may act on. */
    interface Controls {
        val state: Int

        fun answer()

        fun reject()

        fun disconnect()
    }

    /** Answer and Decline act only on a ringing call and End only on an active one, so a stale tap does nothing. */
    fun perform(
        method: String?,
        call: Controls?,
    ): Boolean {
        val status = status(call?.state)
        return when {
            call == null -> false
            method == ANSWER && status == RINGING -> {
                call.answer()
                true
            }

            method == DECLINE && status == RINGING -> {
                call.reject()
                true
            }

            method == END && status == ACTIVE -> {
                call.disconnect()
                true
            }

            else -> {
                false
            }
        }
    }
}
