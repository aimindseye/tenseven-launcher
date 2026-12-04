package io.github.aimindseye.tenseven.conversations

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HubProfilePolicyTest {
    private fun eligible(
        profile: HubProfile,
        ownApp: Boolean = false,
        sourceEnabled: Boolean = true,
        includeWork: Boolean = true,
    ) = HubProfilePolicy.eligible(profile, ownApp, sourceEnabled, includeWork)

    @Test
    fun workNotificationsReachHubUnlessTheWorkSwitchIsOff() {
        assertTrue(eligible(HubProfile.Work))
        assertFalse(eligible(HubProfile.Work, includeWork = false))
    }

    @Test
    fun workNotificationsStillFollowTheSourceFilter() {
        assertFalse(eligible(HubProfile.Work, sourceEnabled = false))
    }

    @Test
    fun personalNotificationsBehaveAsBefore() {
        assertTrue(eligible(HubProfile.Personal, includeWork = false))
        assertFalse(eligible(HubProfile.Personal, ownApp = true))
        assertFalse(eligible(HubProfile.Personal, sourceEnabled = false))
    }

    @Test
    fun privateSpaceAndCloneProfilesNeverReachHub() {
        assertFalse(eligible(HubProfile.Other))
        assertFalse(HubProfilePolicy.profileAllowed(HubProfile.Other, includeWork = true))
    }

    @Test
    fun workConversationsNeverMergeWithPersonalOnes() {
        val personal = HubProfilePolicy.conversationId("contact:anna", HubProfile.Personal)
        val work = HubProfilePolicy.conversationId("contact:anna", HubProfile.Work)
        assertEquals("contact:anna", personal)
        assertNotEquals(personal, work)
    }

    @Test
    fun workAppsAreLabelledWork() {
        assertEquals("Gmail · Work", HubProfilePolicy.appName("Gmail", HubProfile.Work))
        assertEquals("Gmail", HubProfilePolicy.appName("Gmail", HubProfile.Personal))
    }
}
