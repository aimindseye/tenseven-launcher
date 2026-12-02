package io.github.aimindseye.tenseven.features.phone

import android.net.Uri
import android.telecom.Call
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PhoneCallLinkTest {
    private class FakeCall(
        override val state: Int,
    ) : PhoneCallLink.Controls {
        val done = mutableListOf<String>()

        override fun answer() {
            done += "answer"
        }

        override fun reject() {
            done += "reject"
        }

        override fun disconnect() {
            done += "disconnect"
        }
    }

    @Test
    fun telecomStatesBecomeIdleRingingOrActive() {
        assertEquals(PhoneCallLink.IDLE, PhoneCallLink.status(null))
        assertEquals(PhoneCallLink.IDLE, PhoneCallLink.status(Call.STATE_NEW))
        assertEquals(PhoneCallLink.IDLE, PhoneCallLink.status(Call.STATE_DISCONNECTED))
        assertEquals(PhoneCallLink.RINGING, PhoneCallLink.status(Call.STATE_RINGING))
        assertEquals(PhoneCallLink.RINGING, PhoneCallLink.status(Call.STATE_SIMULATED_RINGING))
        listOf(Call.STATE_DIALING, Call.STATE_CONNECTING, Call.STATE_ACTIVE, Call.STATE_HOLDING).forEach {
            assertEquals(PhoneCallLink.ACTIVE, PhoneCallLink.status(it))
        }
        assertEquals("p.callstate", PhoneCallLink.authority("p"))
        assertEquals("p.permission.CALL_CONTROL", PhoneCallLink.permission("p"))
    }

    @Test
    fun actionsApplyOnlyToTheMatchingCallState() {
        val ringing = FakeCall(Call.STATE_RINGING)
        assertTrue(PhoneCallLink.perform(PhoneCallLink.ANSWER, ringing))
        assertTrue(PhoneCallLink.perform(PhoneCallLink.DECLINE, ringing))
        assertFalse(PhoneCallLink.perform(PhoneCallLink.END, ringing))
        assertEquals(listOf("answer", "reject"), ringing.done)
        val active = FakeCall(Call.STATE_ACTIVE)
        assertFalse(PhoneCallLink.perform(PhoneCallLink.ANSWER, active))
        assertFalse(PhoneCallLink.perform(PhoneCallLink.DECLINE, active))
        assertTrue(PhoneCallLink.perform(PhoneCallLink.END, active))
        assertFalse(PhoneCallLink.perform("unknown", active))
        assertEquals(listOf("disconnect"), active.done)
        assertFalse(PhoneCallLink.perform(PhoneCallLink.END, null))
    }

    @Test
    fun providerReportsStateAndRefusesCallersWithoutThePermission() {
        val provider = Robolectric.setupContentProvider(PhoneCallStateProvider::class.java)
        val call = FakeCall(Call.STATE_RINGING)
        provider.current = { call }
        provider.query(Uri.parse("content://x/call"), null, null, null, null).use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(PhoneCallLink.RINGING, cursor.getString(0))
        }
        val permission = PhoneCallLink.permission(provider.context!!.packageName)
        shadowOf(RuntimeEnvironment.getApplication()).denyPermissions(permission)
        val refused = runCatching { provider.call(PhoneCallLink.ANSWER, null, null) }
        assertTrue(refused.exceptionOrNull() is SecurityException)
        assertTrue(call.done.isEmpty())
        shadowOf(RuntimeEnvironment.getApplication()).grantPermissions(permission)
        assertTrue(provider.call(PhoneCallLink.ANSWER, null, null).getBoolean(PhoneCallLink.RESULT_DONE))
        assertEquals(listOf("answer"), call.done)
        provider.current = { null }
        provider.query(Uri.parse("content://x/call"), null, null, null, null).use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(PhoneCallLink.IDLE, cursor.getString(0))
        }
        assertEquals(null, provider.getType(Uri.EMPTY))
        assertEquals(null, provider.insert(Uri.EMPTY, null))
        assertEquals(0, provider.delete(Uri.EMPTY, null, null))
        assertEquals(0, provider.update(Uri.EMPTY, null, null, null))
    }
}
