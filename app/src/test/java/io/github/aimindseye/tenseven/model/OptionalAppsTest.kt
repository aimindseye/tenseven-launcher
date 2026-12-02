package io.github.aimindseye.tenseven.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OptionalAppsTest {
    private fun installed(
        code: Long,
        sameKey: Boolean = true,
    ) = InstalledCompanion("1.0.$code", code, sameKey)

    @Test
    fun everyCompanionIsListedInOrder() {
        assertEquals(
            listOf("tenseven_phone", "tenseven_calendar", "tenseven_notes", "tenseven_tasks", "tenseven_media", "tenseven_compass"),
            OptionalApps.ALL.map { it.id },
        )
        assertTrue(OptionalApps.ALL.all { it.title.startsWith("TenSeven ") && it.missing.startsWith("Not installed.") })
        assertEquals("io.github.aimindseye.tenseven.media", OptionalApps.MORE[2].packageName)
    }

    @Test
    fun debugLaunchersPairWithDebugCompanions() {
        assertEquals(
            "io.github.aimindseye.tenseven.phone.debug",
            OptionalApps.packageFor(OptionalApps.PHONE, "io.github.aimindseye.tenseven.debug.l0"),
        )
        assertEquals("io.github.aimindseye.tenseven.phone", OptionalApps.packageFor(OptionalApps.PHONE, "io.github.aimindseye.tenseven"))
    }

    @Test
    fun aCompanionFromAnEarlierReleaseOrAnotherKeyIsFlagged() {
        assertEquals(CompanionState.Missing, OptionalApps.state(null, 10001, "1.0.1", true))
        assertEquals(CompanionState.Current("1.0.10001"), OptionalApps.state(installed(10001), 10001, "1.0.1", true))
        assertEquals(CompanionState.Outdated("1.0.1", "1.0.1"), OptionalApps.state(installed(1), 10001, "1.0.1", true))
        assertEquals(CompanionState.Current("1.0.1"), OptionalApps.state(installed(1), 10001, "1.0.1", compareVersions = false))
        assertEquals(CompanionState.OtherKey("1.0.10001"), OptionalApps.state(installed(10001, false), 10001, "1.0.1", true))
    }

    @Test
    fun linesAndSummarySayWhatToDo() {
        val phone = OptionalApps.PHONE
        assertEquals(phone.missing, OptionalApps.describe(phone, CompanionState.Missing))
        assertEquals("Installed, version 1.0.1.", OptionalApps.describe(phone, CompanionState.Current("1.0.1")))
        assertTrue(OptionalApps.describe(phone, CompanionState.Outdated("2.0-L0", "1.0.1")).contains("older than this launcher (1.0.1)"))
        assertTrue(OptionalApps.describe(phone, CompanionState.OtherKey("2.0")).contains("different key"))

        val current = CompanionState.Current("1.0.1")
        assertNull(OptionalApps.summary(List(6) { current }))
        assertEquals("4 of 6 TenSeven apps installed.", OptionalApps.summary(List(4) { current } + List(2) { CompanionState.Missing }))
        assertEquals(
            "2 of 6 TenSeven apps installed; 1 need updating.",
            OptionalApps.summary(listOf(current, CompanionState.Outdated("1", "2")) + List(4) { CompanionState.Missing }),
        )
    }
}
