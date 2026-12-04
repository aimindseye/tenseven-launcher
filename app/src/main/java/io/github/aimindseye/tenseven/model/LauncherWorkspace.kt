package io.github.aimindseye.tenseven.model

/**
 * App shortcuts and folders on Home. Each page is its grid read row by row: index = row * columns + column, and
 * [GAP] marks an empty cell, so a shortcut stays where it was put when others move or go. Trailing gaps are dropped.
 * Widget IDs are owned by this Android installation.
 */
internal data class LauncherWorkspace(
    val pages: List<List<String>>,
    val folders: Map<String, HomeFolder> = emptyMap(),
) {
    fun createPage(): LauncherWorkspace = if (pages.size == MAX_PAGES) this else copy(pages = pages + listOf(emptyList()))

    /** Reserve a real second Home page while keeping all existing page indices stable. */
    fun withWidgetPage(): LauncherWorkspace = if (pages.size == 1) createPage() else this

    /**
     * Adds apps to the page's first empty cells, then after the last shortcut. [blocked] cells (under a widget) are
     * skipped.
     */
    fun add(
        page: Int,
        keys: Collection<String>,
        blocked: Set<Int> = emptySet(),
    ): LauncherWorkspace {
        val entries = pages.getOrNull(page) ?: return this
        val wanted = keys.filter(::isApp).distinct().filterNot { it in entries }
        return editFree(page, blocked) { free ->
            wanted.forEach { key ->
                val gap = free.indexOf(GAP)
                if (gap >= 0) free[gap] = key else free.add(key)
            }
        }
    }

    /**
     * Moves a shortcut or folder from [page] to cell [cell] of [toPage]. An empty cell takes it and its old cell is
     * left empty; on the same page an occupied cell makes the others shift to make room, as on Android. Cells in
     * [blocked] (under a widget, by page) are never used, and shifting skips over them.
     */
    fun move(
        page: Int,
        key: String,
        toPage: Int,
        cell: Int,
        blocked: (Int) -> Set<Int> = { emptySet() },
    ): LauncherWorkspace {
        val from = pages.getOrNull(page) ?: return this
        if (toPage !in pages.indices) return this
        if (key == GAP || key !in from || cell !in 0 until MAX_CELLS || cell in blocked(toPage)) return this
        if (page == toPage) {
            val index = FreeCells(blocked(page)).index(cell)
            return editFree(page, blocked(page)) { free ->
                val occupied = free.getOrNull(index).let { it != null && it != GAP && it != key }
                if (occupied) {
                    free.remove(key)
                    free.add(index.coerceAtMost(free.size), key)
                } else {
                    free[free.indexOf(key)] = GAP
                    while (free.size <= index) free.add(GAP)
                    free[index] = key
                }
            }
        }
        val removed = editPage(page) { entries -> entries.map { if (it == key) GAP else it } }
        val placed = removed.place(toPage, key, cell, blocked(toPage))
        return if (placed === removed) this else placed
    }

    /**
     * Puts [key] (from All Apps, a folder or an app's shortcut list) into [cell] of [page]. An empty cell takes it;
     * an occupied one makes the others shift along to the next empty cell. A shortcut already on the page moves.
     */
    fun place(
        page: Int,
        key: String,
        cell: Int,
        blocked: Set<Int> = emptySet(),
    ): LauncherWorkspace {
        val entries = pages.getOrNull(page) ?: return this
        if (!validKey(key) || cell !in 0 until MAX_CELLS || cell in blocked) return this
        if (key in entries) return move(page, key, page, cell) { blocked }
        val index = FreeCells(blocked).index(cell)
        return editFree(page, blocked) { free ->
            while (free.size <= index) free.add(GAP)
            if (free[index] == GAP) {
                free[index] = key
            } else {
                free.add(index, key)
                val gap = free.indexOf(GAP)
                if (gap > index) free.removeAt(gap)
            }
        }
    }

    /** The first empty cell on [page]: a gap, or the cell after the last shortcut, never a [blocked] one. */
    fun firstFreeCell(
        page: Int,
        blocked: Set<Int> = emptySet(),
    ): Int {
        val entries = pages.getOrNull(page) ?: return 0
        val cells = FreeCells(blocked)
        val free = cells.read(entries)
        return cells.cell(free.indexOf(GAP).takeIf { it >= 0 } ?: free.size)
    }

    /** Shortcuts that sit under a widget ([blocked]) move to the page's first empty cells. */
    fun relocate(
        page: Int,
        blocked: Set<Int>,
    ): LauncherWorkspace {
        val entries = pages.getOrNull(page) ?: return this
        if (entries.indices.none { it in blocked && entries[it] != GAP }) return this
        return editFree(page, blocked) { }
    }

    /** Adds [rows] empty rows at the top of [page], pushing every shortcut down. */
    fun insertRows(
        page: Int,
        rows: Int,
        columns: Int,
    ): LauncherWorkspace {
        val entries = pages.getOrNull(page) ?: return this
        if (rows <= 0 || columns <= 0 || entries.isEmpty()) return this
        val shifted = List(rows * columns) { GAP } + entries
        return if (shifted.trimGaps().size > MAX_CELLS) this else editPage(page) { shifted }
    }

    fun remove(
        page: Int,
        key: String,
    ): LauncherWorkspace {
        if (key !in pages.getOrElse(page) { emptyList() }) return this
        return editPage(page) { entries -> entries.map { if (it == key) GAP else it } }.copy(folders = folders - key)
    }

    fun group(
        page: Int,
        source: String,
        target: String,
        id: String,
    ): LauncherWorkspace {
        val entries = pages.getOrElse(page) { emptyList() }
        // The source may come from elsewhere (All Apps, a folder, an app's shortcut list): only the target must be here.
        if (source == target || target !in entries) return this
        return when {
            !isApp(source) -> {
                this
            }

            target in folders -> {
                groupIntoExistingFolder(page, source, target)
            }

            !isApp(target) || id in folders || !id.startsWith(FOLDER_PREFIX) -> {
                this
            }

            else -> {
                editPage(page) { slots ->
                    slots.map {
                        when (it) {
                            source -> GAP
                            target -> id
                            else -> it
                        }
                    }
                }.copy(folders = folders + (id to HomeFolder("Folder", listOf(target, source))))
            }
        }
    }

    private fun groupIntoExistingFolder(
        page: Int,
        source: String,
        target: String,
    ): LauncherWorkspace {
        val updated = addToFolder(target, listOf(source))
        return if (source in updated.folders.getValue(target).members) {
            updated.editPage(page) { entries -> entries.map { if (it == source) GAP else it } }
        } else {
            this
        }
    }

    fun rename(
        id: String,
        name: String,
    ): LauncherWorkspace = editFolder(id) { it.copy(name = name.trim().take(MAX_TITLE).ifBlank { it.name }) }

    /** Moves apps into the folder: an app put in a folder leaves the Home pages, as on Android. */
    fun addToFolder(
        id: String,
        keys: Collection<String>,
    ): LauncherWorkspace {
        val updated = editFolder(id) { it.copy(members = (it.members + keys.filter(::isApp)).distinct().take(MAX_ENTRIES)) }
        val moved =
            updated.folders[id]
                ?.members
                .orEmpty()
                .toSet()
        return updated.copy(pages = updated.pages.map { items -> items.map { if (it in moved) GAP else it }.trimGaps() })
    }

    /** Takes an app out of the folder and puts it back on Home, right after the folder, so it is not lost. */
    fun removeFromFolder(
        id: String,
        key: String,
    ): LauncherWorkspace {
        val folder = folders[id] ?: return this
        if (key !in folder.members) return this
        val updated = editFolder(id) { it.copy(members = it.members - key) }
        if (updated.pages.any { key in it }) return updated
        return updated
            .copy(
                pages =
                    updated.pages.map { items ->
                        val at = items.indexOf(id)
                        when {
                            at < 0 -> items
                            items.getOrNull(at + 1) == GAP -> items.toMutableList().apply { set(at + 1, key) }
                            items.size >= MAX_CELLS -> items
                            else -> items.toMutableList().apply { add(at + 1, key) }
                        }
                    },
            ).dissolve(id)
    }

    /**
     * Drags [key] out of folder [id] into [cell] of [page], as on Android. A folder left with one app turns back
     * into that app.
     */
    fun takeOutOfFolder(
        id: String,
        key: String,
        page: Int,
        cell: Int,
        blocked: Set<Int> = emptySet(),
    ): LauncherWorkspace {
        val folder = folders[id] ?: return this
        if (key !in folder.members || page !in pages.indices) return this
        val out = editFolder(id) { it.copy(members = it.members - key) }.dissolve(id)
        return out.place(page, key, cell, blocked).takeIf { key in it.pages[page] } ?: this
    }

    /** Deletes [key] from folder [id] (dropped on Remove); a folder left with one app turns back into that app. */
    fun deleteFromFolder(
        id: String,
        key: String,
    ): LauncherWorkspace {
        val folder = folders[id] ?: return this
        if (key !in folder.members) return this
        return editFolder(id) { it.copy(members = it.members - key) }.dissolve(id)
    }

    /** Moves [key] inside folder [id] to position [index], for a drag inside the open folder. */
    fun moveInFolderTo(
        id: String,
        key: String,
        index: Int,
    ): LauncherWorkspace =
        editFolder(id) { folder ->
            if (key !in folder.members) {
                folder
            } else {
                val rest = folder.members - key
                folder.copy(members = rest.toMutableList().apply { add(index.coerceIn(0, rest.size), key) })
            }
        }

    /** A folder with one app left becomes that app in the folder's cell; an empty one goes. */
    private fun dissolve(id: String): LauncherWorkspace {
        val folder = folders[id] ?: return this
        if (folder.members.size > 1) return this
        val last = folder.members.singleOrNull()
        return LauncherWorkspace(
            pages =
                pages.map { items ->
                    val swap = if (last != null && last !in items) last else GAP
                    items.map { if (it == id) swap else it }.trimGaps()
                },
            folders = folders - id,
        )
    }

    fun moveInFolder(
        id: String,
        key: String,
        delta: Int,
    ): LauncherWorkspace =
        editFolder(id) { folder ->
            val index = folder.members.indexOf(key)
            val target = index + delta
            if (index < 0 || target !in folder.members.indices) {
                folder
            } else {
                folder.copy(
                    members =
                        folder.members.toMutableList().apply {
                            add(target, removeAt(index))
                        },
                )
            }
        }

    /** Edits [page] as the list of its free cells only, so shortcuts shift past widgets, never under them. */
    private fun editFree(
        page: Int,
        blocked: Set<Int>,
        update: (MutableList<String>) -> Unit,
    ): LauncherWorkspace {
        val entries = pages.getOrNull(page) ?: return this
        val cells = FreeCells(blocked)
        val free = cells.read(entries).toMutableList()
        // Anything that sat under a widget comes back in the first empty cells.
        entries.withIndex().filter { it.index in blocked && it.value != GAP }.forEach { (_, key) ->
            val gap = free.indexOf(GAP)
            if (gap >= 0) free[gap] = key else free.add(key)
        }
        update(free)
        val written = cells.write(free.trimGaps()) ?: return this
        return copy(pages = pages.mapIndexed { index, items -> if (index == page) written else items })
    }

    private fun editPage(
        page: Int,
        update: (List<String>) -> List<String>,
    ): LauncherWorkspace = copy(pages = pages.mapIndexed { index, items -> if (index == page) update(items).trimGaps() else items })

    private fun editFolder(
        id: String,
        update: (HomeFolder) -> HomeFolder,
    ): LauncherWorkspace = folders[id]?.let { copy(folders = folders + (id to update(it))) } ?: this

    companion object {
        const val KEY = "launcher_workspace_v1"
        const val MAX_PAGES = 8
        const val MAX_TITLE = 50
        private const val MAX_ENTRIES = 64

        /** Cells on one page: a page is at most this long, widget cells included. */
        const val MAX_CELLS = 120
        private const val MAX_KEY = 512
        private const val FOLDER_PREFIX = "folder:"

        /** An empty cell on a page. */
        const val GAP = ""

        private fun List<String>.trimGaps(): List<String> = dropLastWhile { it == GAP }

        /**
         * True when [stored] holds exactly the apps and folders of [seeded] (in any order or page) and [seeded] holds
         * something: Home was never changed after an earlier release filled it with the phone's default apps.
         */
        fun unchangedSeed(
            stored: LauncherWorkspace,
            seeded: LauncherWorkspace,
        ): Boolean {
            val entries = seeded.pages.flatten().toSet() - GAP
            return entries.isNotEmpty() && stored.pages.flatten().toSet() - GAP == entries && stored.folders == seeded.folders
        }

        fun fromLegacy(
            desktop: List<String>,
            favorites: List<String>,
            folderNames: List<String>,
            contents: (String) -> List<String>,
        ): LauncherWorkspace {
            val entries =
                (desktop + favorites + folderNames.map { FOLDER_PREFIX + it })
                    .distinct()
                    .filter(::validKey)
                    .take(MAX_ENTRIES * MAX_PAGES)
            val folders =
                entries.filter { it.startsWith(FOLDER_PREFIX) }.associateWith { key ->
                    val name = key.removePrefix(FOLDER_PREFIX)
                    HomeFolder(
                        name.trim().take(MAX_TITLE).ifBlank { "Folder" },
                        contents(name).filter(::isApp).distinct().take(MAX_ENTRIES),
                    )
                }
            val pages = entries.chunked(MAX_ENTRIES).ifEmpty { listOf(emptyList()) }
            return LauncherWorkspace(pages, folders)
        }

        fun encode(value: LauncherWorkspace): String {
            fun keys(items: List<String>) = items.joinToString(",", "[", "]", transform = LauncherBackup::quote)
            val pages = value.pages.joinToString(",", "[", "]", transform = ::keys)
            val folders =
                value.folders.entries.joinToString(",") { (id, folder) ->
                    "${LauncherBackup.quote(id)}:[${LauncherBackup.quote(folder.name)},${keys(folder.members)}]"
                }
            return "{\"pages\":$pages,\"folders\":{$folders}}"
        }

        fun decode(value: String): LauncherWorkspace? =
            runCatching {
                require(value.length <= LauncherBackup.MAX_CHARACTERS)
                val root = LauncherBackup.Json(value).readDocument() as Map<*, *>
                val pages = root["pages"] as List<*>
                require(pages.size in 1..MAX_PAGES)
                val records = root["folders"] as Map<*, *>
                require(records.size <= MAX_ENTRIES * MAX_PAGES)
                val folders =
                    records.entries.associate { (rawId, rawFolder) ->
                        val id = rawId as String
                        val folder = rawFolder as List<*>
                        require(validKey(id) && id.startsWith(FOLDER_PREFIX) && folder.size == 2)
                        val name = folder[0] as String
                        val members = readKeys(folder[1], MAX_ENTRIES)
                        require(name.isNotBlank() && name.length <= MAX_TITLE && members.all(::isApp))
                        id to HomeFolder(name, members)
                    }
                val pageKeys = pages.map { readKeys(it, MAX_CELLS) }
                require(pageKeys.flatten().filterNot { isApp(it) || it == GAP }.sorted() == folders.keys.sorted())
                LauncherWorkspace(pageKeys, folders)
            }.getOrNull()

        private fun readKeys(
            value: Any?,
            limit: Int,
        ): List<String> {
            val list = value as List<*>
            require(list.size <= limit)
            val keys = list.map { it as String }
            val filled = keys.filterNot { it == GAP }
            require(filled.all(::validKey) && filled.size == filled.distinct().size)
            return keys
        }

        internal fun validKey(key: String): Boolean = key.isNotBlank() && key.length <= MAX_KEY

        private fun isApp(key: String): Boolean = validKey(key) && !key.startsWith(FOLDER_PREFIX)
    }
}

internal data class HomeFolder(
    val name: String,
    val members: List<String>,
)

/** A page's cells minus the [blocked] ones (under widgets), read in order: shortcuts shift through these only. */
private class FreeCells(
    private val blocked: Set<Int>,
) {
    private val cells = (0 until LauncherWorkspace.MAX_CELLS).filterNot { it in blocked }

    fun index(cell: Int): Int = cells.indexOf(cell).takeIf { it >= 0 } ?: cells.size

    fun cell(index: Int): Int = cells.getOrElse(index) { LauncherWorkspace.MAX_CELLS }

    fun read(entries: List<String>): List<String> =
        cells.map { entries.getOrElse(it) { LauncherWorkspace.GAP } }.dropLastWhile { it == LauncherWorkspace.GAP }

    fun write(free: List<String>): List<String>? {
        if (free.size > cells.size) return null
        val out = MutableList(LauncherWorkspace.MAX_CELLS) { LauncherWorkspace.GAP }
        free.forEachIndexed { index, key -> out[cells[index]] = key }
        return out.dropLastWhile { it == LauncherWorkspace.GAP }
    }
}

/** Whether [key] is on any Home page or in a Home folder. */
internal fun LauncherWorkspace.hasApp(key: String): Boolean = pages.any { key in it } || folders.values.any { key in it.members }

/** Peek's Add to Home / Remove from Home: adds to [page]'s first free cell, or takes the app off Home and out of folders. */
internal fun LauncherWorkspace.toggleOnHome(
    key: String,
    page: Int,
): LauncherWorkspace {
    if (!hasApp(key)) return add(page, listOf(key))
    val outOfFolders =
        folders.keys.fold(this) { workspace, id ->
            if (key in workspace.folders[id]?.members.orEmpty()) workspace.removeFromFolder(id, key) else workspace
        }
    return outOfFolders.pages.indices.fold(outOfFolders) { workspace, index -> workspace.remove(index, key) }
}
