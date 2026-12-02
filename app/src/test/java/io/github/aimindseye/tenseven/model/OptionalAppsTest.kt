package io.github.aimindseye.tenseven.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OptionalAppsTest {
    @Test
    fun deliverableThreeCompanionsAreListedInOrder() {
        assertEquals(
            listOf("tenseven_notes", "tenseven_tasks", "tenseven_media", "tenseven_compass"),
            OptionalApps.MORE.map { it.id },
        )
        assertTrue(OptionalApps.MORE.all { it.title.startsWith("TenSeven ") && it.missing.startsWith("Not installed.") })
    }
}
