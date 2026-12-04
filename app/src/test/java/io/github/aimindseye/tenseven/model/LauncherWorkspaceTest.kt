package io.github.aimindseye.tenseven.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LauncherWorkspaceTest {
    private val initial = LauncherWorkspace(listOf(listOf("calendar", "notes", "tasks")))
    private val id = "folder:organize"

    @Test
    fun groupsInTargetSlotAndExcludesDuplicatesWhileAppending() {
        val grouped = initial.group(0, "notes", "calendar", id)
        // The dragged shortcut's cell stays empty, so Tasks keeps its place.
        assertEquals(listOf(id, LauncherWorkspace.GAP, "tasks"), grouped.pages.single())
        assertEquals(listOf("calendar", "notes"), grouped.folders.getValue(id).members)

        val added = grouped.group(0, "tasks", id, "folder:unused")
        assertEquals(listOf(id), added.pages.single())
        val selected = added.addToFolder(id, listOf("calendar", "camera", "camera", "folder:avoid"))
        assertEquals(listOf("calendar", "notes", "tasks", "camera"), selected.folders.getValue(id).members)
    }

    @Test
    fun renamesReordersAndRemovesWithoutChangingTheStableId() {
        val grouped = initial.group(0, "notes", "calendar", id).addToFolder(id, listOf("camera"))
        val renamed = grouped.rename(id, "  Organize  ")
        val reversed = renamed.moveInFolder(id, "notes", -1)
        val removed = reversed.removeFromFolder(id, "calendar")
        assertEquals(listOf(id, "calendar", "tasks"), removed.pages.single())
        assertEquals(HomeFolder("Organize", listOf("notes", "camera")), removed.folders.getValue(id))
        assertEquals(removed, removed.rename(id, "  "))
        assertEquals(removed, removed.moveInFolder(id, "camera", 1))
        assertEquals(removed, removed.moveInFolder(id, "missing", 1))
        assertEquals(removed, removed.removeFromFolder("missing", "notes"))
        assertEquals(removed, removed.removeFromFolder(id, "calendar"))
        assertEquals(LauncherWorkspace(listOf(listOf(LauncherWorkspace.GAP, "calendar", "tasks"))), removed.remove(0, id))
    }

    @Test
    fun aFolderLeftWithOneAppTurnsBackIntoThatApp() {
        val grouped = initial.group(0, "notes", "calendar", id)
        // Taking Notes out leaves only Calendar: the folder's cell becomes Calendar again.
        val out = grouped.takeOutOfFolder(id, "notes", 0, 3)
        assertEquals(listOf("calendar", LauncherWorkspace.GAP, "tasks", "notes"), out.pages.single())
        assertTrue(out.folders.isEmpty())
        // Deleting from a folder (dropped on Remove) dissolves it the same way.
        val deleted = grouped.deleteFromFolder(id, "calendar")
        assertEquals(listOf("notes", LauncherWorkspace.GAP, "tasks"), deleted.pages.single())
        assertTrue(deleted.folders.isEmpty())
        // Inside a folder an app moves to any position.
        val three = grouped.addToFolder(id, listOf("camera"))
        assertEquals(
            listOf("camera", "calendar", "notes"),
            three
                .moveInFolderTo(id, "camera", 0)
                .folders
                .getValue(id)
                .members,
        )
        assertEquals(three, three.takeOutOfFolder(id, "missing", 0, 1))
    }

    @Test
    fun shortcutsShiftPastWidgetCellsAndNeverSitUnderThem() {
        val gap = LauncherWorkspace.GAP
        // A widget covers cells 0 and 1 of a four-column page.
        val blocked = setOf(0, 1)
        val page = LauncherWorkspace(listOf(listOf(gap, gap, "a", "b")))
        assertEquals(listOf(gap, gap, "a", "b", "c"), page.add(0, listOf("c"), blocked).pages[0])
        assertEquals(4, page.firstFreeCell(0, blocked))
        // A drop on a covered cell does nothing; on an occupied one the others shift along, skipping covered cells.
        assertEquals(page, page.place(0, "c", 1, blocked))
        assertEquals(listOf(gap, gap, "c", "a", "b"), page.place(0, "c", 2, blocked).pages[0])
        // Shortcuts a new widget covers move to the first free cells.
        val covered = LauncherWorkspace(listOf(listOf("a", "b", "c")))
        assertEquals(listOf(gap, gap, "c", "a", "b"), covered.relocate(0, blocked).pages[0])
        assertEquals(listOf(gap, gap, gap, gap, "a"), LauncherWorkspace(listOf(listOf("a"))).insertRows(0, 1, 4).pages[0])
        // From All Apps or an app's shortcut list onto an occupied cell: the rest shift to the next gap.
        val holed = LauncherWorkspace(listOf(listOf("a", "b", gap, "c")))
        assertEquals(listOf("a", "x", "b", "c"), holed.place(0, "x", 1).pages[0])
        assertEquals(holed, LauncherWorkspace.decode(LauncherWorkspace.encode(holed)))
    }

    @Test
    fun pagesDoNotAcceptInvalidOrDuplicateShortcuts() {
        val workspace = initial.createPage()
        assertEquals(initial.pages.single(), workspace.pages.first())
        assertTrue(workspace.pages.last().isEmpty())
        val added = workspace.add(1, listOf("camera", "", "camera", "folder:invalid", "x".repeat(513)))
        assertEquals(listOf("camera"), added.pages.last())
        assertEquals(added, added.add(3, listOf("phone")))
        assertEquals(added, added.remove(1, "missing"))
        val full = (1..LauncherWorkspace.MAX_PAGES).fold(added) { result, _ -> result.createPage() }
        assertEquals(LauncherWorkspace.MAX_PAGES, full.pages.size)
        assertEquals(full, full.createPage())
    }

    @Test
    fun ignoresSelfDropsAndInvalidTargets() {
        assertEquals(initial, initial.group(0, "notes", "notes", id))
        assertEquals(initial, initial.group(-1, "notes", "calendar", id))
        assertEquals(initial, initial.group(0, "notes", "missing", id))
        assertEquals(initial, initial.group(0, "notes", "calendar", "invalid"))
        val first = initial.group(0, "notes", "calendar", id)
        assertEquals(first, first.group(0, id, "tasks", "folder:other"))
    }

    @Test
    fun importsPlacedAndUnplacedLegacyFolderMembership() {
        val legacy =
            LauncherWorkspace.fromLegacy(
                desktop = listOf("clock", "folder:Organize"),
                favorites = listOf("clock", "tasks"),
                folderNames = listOf("Travel", "Organize"),
            ) { name ->
                if (name == "Organize") listOf("calendar", "unavailable", "calendar", "folder:nested") else listOf("map")
            }
        assertEquals(listOf("clock", "folder:Organize", "tasks", "folder:Travel"), legacy.pages.single())
        assertEquals(listOf("calendar", "unavailable"), legacy.folders.getValue("folder:Organize").members)
        assertEquals(listOf("map"), legacy.folders.getValue("folder:Travel").members)
    }

    @Test
    fun backupAndRestoreCarryPagePlacementNameAndUnavailableMembersTogether() {
        val name = "Música \"Work\" \\ 日本語"
        val original =
            initial
                .createPage()
                .add(1, listOf("camera", "unavailable"))
                .group(1, "camera", "unavailable", id)
                .rename(id, name)
        val encoded = LauncherWorkspace.encode(original)
        val exported = LauncherBackup.select(mapOf(LauncherWorkspace.KEY to encoded, "home_page_4" to 1))
        assertFalse(exported.containsKey("home_page_4"))
        val decoded = LauncherBackup.decode(LauncherBackup.encode(exported)).getOrThrow()
        val restored = (decoded.getValue(LauncherWorkspace.KEY) as BackupValue.Text).value
        assertEquals(original, LauncherWorkspace.decode(restored))
    }

    @Test
    fun rejectsMalformedAndInconsistentBackups() {
        listOf(
            "",
            "null",
            """{"pages":[],"folders":{}}""",
            """{"pages":[["a","a"]],"folders":{}}""",
            """{"pages":[["folder:missing"]],"folders":{}}""",
            """{"pages":[[]],"folders":{"folder:unused":["Name",[]]}}""",
            """{"pages":[["folder:bad"]],"folders":{"folder:bad":["   ",[]]}}""",
            """{"pages":[["folder:bad"]],"folders":{"folder:bad":["Name",["folder:bad"]]}}""",
        ).forEach { invalid ->
            assertNull(LauncherWorkspace.decode(invalid))
            val backup = LauncherBackup.encode(mapOf(LauncherWorkspace.KEY to BackupValue.Text(invalid)))
            assertNotNull(LauncherBackup.decode(backup).exceptionOrNull())
        }
    }

    @Test
    fun recognisesHomeLeftAsTheOldDefaultsOnly() {
        val seeded = LauncherWorkspace(listOf(listOf("phone", "mail"), emptyList()))
        assertTrue(LauncherWorkspace.unchangedSeed(LauncherWorkspace(listOf(listOf("mail"), listOf("phone"))), seeded))
        assertFalse(LauncherWorkspace.unchangedSeed(LauncherWorkspace(listOf(listOf("phone", "mail", "maps"))), seeded))
        assertFalse(LauncherWorkspace.unchangedSeed(LauncherWorkspace(listOf(listOf("phone"))), seeded))
        val empty = LauncherWorkspace(listOf(emptyList()))
        assertFalse(LauncherWorkspace.unchangedSeed(empty, empty))
    }

    @Test
    fun addingToAFolderTakesTheAppsOffEveryHomePage() {
        val two = LauncherWorkspace(listOf(listOf("calendar", "notes", "tasks"), listOf("camera")))
        val grouped = two.group(0, "notes", "calendar", id)
        val filled = grouped.addToFolder(id, listOf("tasks", "camera"))
        assertEquals(listOf(listOf(id), emptyList<String>()), filled.pages)
        assertEquals(listOf("calendar", "notes", "tasks", "camera"), filled.folders.getValue(id).members)
    }

    @Test
    fun movesKeepCellsAndShiftOnlyToMakeRoom() {
        val gap = LauncherWorkspace.GAP
        val page = LauncherWorkspace(listOf(listOf("a", "b", "c"), listOf("x")))
        // Into an empty cell past the end: the old cell stays empty.
        assertEquals(listOf("a", gap, "c", gap, gap, "b"), page.move(0, "b", 0, 5).pages[0])
        // Onto an occupied cell on the same page: a reorder.
        assertEquals(listOf("c", "a", "b"), page.move(0, "c", 0, 0).pages[0])
        // The last shortcut moved away leaves no trailing gaps.
        assertEquals(listOf("a", "b"), page.move(0, "c", 1, 0).pages[0])
        assertEquals(listOf("c", "x"), page.move(0, "c", 1, 0).pages[1])
        // Gaps are filled first when adding.
        val holed = page.remove(0, "b")
        assertEquals(1, holed.firstFreeCell(0))
        assertEquals(listOf("a", "d", "c"), holed.add(0, listOf("d")).pages[0])
        // Nothing changes for an unknown key, page or cell.
        assertEquals(page, page.move(0, "zz", 0, 1))
        assertEquals(page, page.move(0, "a", 5, 1))
        assertEquals(page, page.move(0, "a", 0, -1))
        assertEquals(holed, LauncherWorkspace.decode(LauncherWorkspace.encode(holed)))
    }

    @Test
    fun peekAddsAnAppToHomeAndRemovesItFromPagesAndFolders() {
        val empty = LauncherWorkspace(listOf(emptyList(), emptyList()))
        val added = empty.toggleOnHome("app-a", 0)
        assertTrue(added.hasApp("app-a"))
        assertFalse(added.toggleOnHome("app-a", 0).hasApp("app-a"))

        val inFolder = LauncherWorkspace(listOf(listOf("app-a")), emptyMap()).group(0, "app-b", "app-a", "folder:f")
        assertTrue(inFolder.hasApp("app-b"))
        assertFalse(inFolder.toggleOnHome("app-b", 0).hasApp("app-b"))
    }
}
