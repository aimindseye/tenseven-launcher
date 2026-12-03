package io.github.aimindseye.tenseven.model

import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetPickerOrderTest {
    private fun entry(
        pkg: String,
        app: String,
        name: String,
    ) = WidgetPickerOrder.Entry(name, pkg, app, name)

    @Test
    fun companionsComeFirstAndTestFixturesAreHidden() {
        val launcher = "io.github.aimindseye.tenseven.debug.l0"
        val rows =
            listOf(
                entry("com.example.health", "Health", "Quick Access Widget"),
                entry("$launcher.test", "Fixtures", "P3WidgetProvider"),
                entry("com.example.notes", "Notes", "Note collection"),
                entry("io.github.aimindseye.tenseven.tasks.debug", "TenSeven Tasks", "Tasks today"),
                entry("io.github.aimindseye.tenseven.calendar.debug", "TenSeven Calendar", "Calendar month"),
            )
        assertEquals(
            listOf("Calendar month", "Tasks today", "Quick Access Widget", "Note collection"),
            WidgetPickerOrder.arrange(rows, launcher).map { it.item },
        )
    }

    @Test
    fun releaseLauncherPairsWithReleaseCalendar() {
        val rows =
            listOf(
                entry("a.b", "Alpha", "Clock"),
                entry("io.github.aimindseye.tenseven.calendar", "TenSeven Calendar", "Calendar month"),
                entry("io.github.aimindseye.tenseven.calendar.debug", "TenSeven Calendar", "Debug month"),
            )
        assertEquals(
            listOf("Calendar month", "Clock", "Debug month"),
            WidgetPickerOrder.arrange(rows, "io.github.aimindseye.tenseven").map { it.item },
        )
    }
}
