package io.github.aimindseye.tenseven.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeProfileSwitchTest {
    private data class App(
        val label: String,
        val profile: String?,
        val key: String = label + profile,
    )

    private fun work(apps: List<App>) = HomeProfileSwitch.workApps(apps, { it.profile }, { it.label }, { it.key })

    @Test
    fun onlyWorkProfileAppsAreListedSortedByName() {
        val apps =
            listOf(
                App("slack", AppProfiles.WORK),
                App("Mail", null),
                App("Authenticator", AppProfiles.WORK),
                App("Notes", AppProfiles.PRIVATE),
                App("Chrome", AppProfiles.WORK),
                App("Chrome", AppProfiles.DUAL),
            )
        assertEquals(listOf("Authenticator", "Chrome", "slack"), work(apps).map { it.label })
    }

    @Test
    fun anAppInstanceIsListedOnce() {
        val apps = listOf(App("Teams", AppProfiles.WORK, "k"), App("Teams", AppProfiles.WORK, "k"))
        assertEquals(1, work(apps).size)
    }

    @Test
    fun spacesBecomesAddAppsNotAnIcon() {
        val spaces = App("TenSeven Spaces", AppProfiles.WORK, HomeProfileSwitch.SPACES_PACKAGE)
        val gmail = App("Gmail", AppProfiles.WORK, "com.google.android.gm")
        val (apps, manager) = HomeProfileSwitch.split(listOf(gmail, spaces)) { it.key }
        assertEquals(listOf(gmail), apps)
        assertEquals(spaces, manager)
        assertNull(HomeProfileSwitch.split(listOf(gmail)) { it.key }.second)
    }

    @Test
    fun theSwitchShowsOnlyWithWorkApps() {
        assertFalse(HomeProfileSwitch.visible(0))
        assertTrue(HomeProfileSwitch.visible(1))
    }

    @Test
    fun workIsShownOnlyWhileItHasApps() {
        assertEquals(HomeProfile.Work, HomeProfileSwitch.shown(HomeProfile.Work, workApps = 3))
        assertEquals(HomeProfile.Personal, HomeProfileSwitch.shown(HomeProfile.Work, workApps = 0))
        assertEquals(HomeProfile.Personal, HomeProfileSwitch.shown(HomeProfile.Personal, workApps = 3))
    }

    @Test
    fun allAppsFollowsTheSwitch() {
        assertEquals(true to true, HomeProfileSwitch.drawer(null))
        assertEquals(true to false, HomeProfileSwitch.drawer(HomeProfile.Personal))
        assertEquals(false to true, HomeProfileSwitch.drawer(HomeProfile.Work))
    }

    @Test
    fun backFromWorkReturnsToPersonal() {
        assertEquals(HomeProfile.Personal, HomeProfileSwitch.back(HomeProfile.Work))
        assertNull(HomeProfileSwitch.back(HomeProfile.Personal))
    }
}
