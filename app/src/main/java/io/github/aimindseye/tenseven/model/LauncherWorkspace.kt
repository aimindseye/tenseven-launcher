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

    /** Adds apps to the page's first empty cells, then after the last shortcut. */
    fun add(
        page: Int,
        keys: Collection<String>,
    ): LauncherWorkspace =
        editPage(page) { entries ->
            val out = entries.toMutableList()
            keys.filter(::isApp).distinct().filterNot { it in entries }.forEach { key ->
                val gap = out.indexOf(GAP)
                if (gap >= 0) out[gap] = key else out.add(key)
            }
            out.take(MAX_ENTRIES)
        }

    /**
     * Moves a shortcut or folder from [page] to cell [cell] of [toPage]. An empty cell takes it and its old cell is
     * left empty; on the same page an occupied cell makes the others shift to make room, as on Android.
     */
    fun move(
        page: Int,
        key: String,
        toPage: Int,
        cell: Int,
    ): LauncherWorkspace {
        val from = pages.getOrNull(page) ?: return this
        val target = pages.getOrNull(toPage) ?: return this
        if (key == GAP || key !in from || cell !in 0 until MAX_ENTRIES) return this
        val occupied = target.getOrNull(cell).let { it != null && it != GAP && it != key }
        val moved =
            if (page == toPage && occupied) {
                editPage(page) { entries ->
                    entries.toMutableList().apply {
                        remove(key)
                        add(cell.coerceAtMost(size), key)
                    }
                }
            } else {
                editPage(page) { entries -> entries.map { if (it == key) GAP else it } }.editPage(toPage) { entries ->
                    val out = entries.toMutableList()
                    while (out.size <= cell) out.add(GAP)
                    if (out[cell] == GAP) {
                        out[cell] = key
                    } else {
                        out.add(cell, key)
                        val gap = out.indexOf(GAP)
                        if (gap > cell) out.removeAt(gap)
                    }
                    out
                }
            }
        return if (moved.pages.any { it.size > MAX_ENTRIES }) this else moved
    }

    /** The first empty cell on [page]: a gap, or the cell after the last shortcut. */
    fun firstFreeCell(page: Int): Int =
        pages.getOrNull(page)?.let { entries -> entries.indexOf(GAP).takeIf { it >= 0 } ?: entries.size } ?: 0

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
        if (source == target || source !in entries || target !in entries) return this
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
        return updated.copy(
            pages =
                updated.pages.map { items ->
                    val at = items.indexOf(id)
                    when {
                        at < 0 -> items
                        items.getOrNull(at + 1) == GAP -> items.toMutableList().apply { set(at + 1, key) }
                        items.size >= MAX_ENTRIES -> items
                        else -> items.toMutableList().apply { add(at + 1, key) }
                    }
                },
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
                        val members = readKeys(folder[1])
                        require(name.isNotBlank() && name.length <= MAX_TITLE && members.all(::isApp))
                        id to HomeFolder(name, members)
                    }
                val pageKeys = pages.map(::readKeys)
                require(pageKeys.flatten().filterNot { isApp(it) || it == GAP }.sorted() == folders.keys.sorted())
                LauncherWorkspace(pageKeys, folders)
            }.getOrNull()

        private fun readKeys(value: Any?): List<String> {
            val list = value as List<*>
            require(list.size <= MAX_ENTRIES)
            val keys = list.map { it as String }
            val filled = keys.filterNot { it == GAP }
            require(filled.all(::validKey) && filled.size == filled.distinct().size)
            return keys
        }

        private fun validKey(key: String): Boolean = key.isNotBlank() && key.length <= MAX_KEY

        private fun isApp(key: String): Boolean = validKey(key) && !key.startsWith(FOLDER_PREFIX)
    }
}

internal data class HomeFolder(
    val name: String,
    val members: List<String>,
)
