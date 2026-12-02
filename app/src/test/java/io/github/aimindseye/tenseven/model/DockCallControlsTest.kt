package io.github.aimindseye.tenseven.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DockCallControlsTest {
    @Test
    fun idleOrUnavailableOpensTheDialerAndDimsEndCall() {
        PhoneCallStatus.entries.forEach { status ->
            val controls = DockCallControls.of(status, phoneIsDefault = false)
            assertEquals(DockCallControls.IDLE, controls)
            assertFalse(controls.endEnabled)
        }
        assertEquals(DockCallControls.IDLE, DockCallControls.of(PhoneCallStatus.Idle, phoneIsDefault = true))
        assertEquals(DockCallControls.IDLE, DockCallControls.of(PhoneCallStatus.Unavailable, phoneIsDefault = true))
        assertEquals("Phone", DockCallControls.IDLE.green.label)
        assertEquals(null, DockCallControls.IDLE.end.method)
    }

    @Test
    fun ringingAnswersOrDeclinesAndActiveReturnsOrEnds() {
        val ringing = DockCallControls.of(PhoneCallStatus.Ringing, phoneIsDefault = true)
        assertEquals(GreenPhoneAction.Answer, ringing.green)
        assertEquals(EndCallAction.Decline, ringing.end)
        assertTrue(ringing.endEnabled)
        assertEquals("decline", ringing.end.method)
        val active = DockCallControls.of(PhoneCallStatus.Active, phoneIsDefault = true)
        assertEquals(GreenPhoneAction.ReturnToCall, active.green)
        assertEquals(EndCallAction.End, active.end)
        assertEquals("end", active.end.method)
        assertEquals("Return to call", active.green.label)
    }

    @Test
    fun statusDecodesOnlyKnownValues() {
        assertEquals(PhoneCallStatus.Idle, PhoneCallStatus.decode("idle"))
        assertEquals(PhoneCallStatus.Ringing, PhoneCallStatus.decode("ringing"))
        assertEquals(PhoneCallStatus.Active, PhoneCallStatus.decode("active"))
        assertEquals(PhoneCallStatus.Unavailable, PhoneCallStatus.decode(null))
        assertEquals(PhoneCallStatus.Unavailable, PhoneCallStatus.decode("other"))
    }

    @Test
    fun debugLaunchersPairWithDebugCompanions() {
        assertEquals("io.github.aimindseye.tenseven.phone", CompanionPackages.phone("io.github.aimindseye.tenseven"))
        assertEquals(
            "io.github.aimindseye.tenseven.phone.debug",
            CompanionPackages.phone("io.github.aimindseye.tenseven.debug.l0"),
        )
        assertEquals(
            "io.github.aimindseye.tenseven.calendar.debug",
            CompanionPackages.calendar("io.github.aimindseye.tenseven.debug.l0"),
        )
        assertEquals(
            "content://io.github.aimindseye.tenseven.phone.callstate/call",
            CompanionPackages.callStateUri("io.github.aimindseye.tenseven.phone"),
        )
    }
}
