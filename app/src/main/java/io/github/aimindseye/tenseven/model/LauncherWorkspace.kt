package io.github.aimindseye.tenseven.model

/** App shortcuts and folders on Home. Widget IDs are owned by this Android installation. */
internal data class LauncherWorkspace(
    val pages: List<List<String>>,
    val folders: Map<String, HomeFolder> = emptyMap(),
) {
    fun createPage(): LauncherWorkspace = if (pages.size == MAX_PAGES) this else copy(pages = pages + listOf(emptyList()))

    /** Reserve a real second Home page while keeping all existing page indices stable. */
    fun withWidgetPage(): LauncherWorkspace = if (pages.size == 1) createPage() else this

    fun add(
        page: Int,
        keys: Collection<String>,
    ): LauncherWorkspace = editPage(page) { entries -> (entries + keys.filter(::isApp)).distinct().take(MAX_ENTRIES) }

    fun remove(
        page: Int,
        key: String,
    ): LauncherWorkspace {
        if (key !in pages.getOrElse(page) { emptyList() }) return this
        return editPage(page) { it - key }.copy(folders = folders - key)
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
                editPage(page) { slots -> (slots - source).map { if (it == target) id else it } }
                    .copy(folders = folders + (id to HomeFolder("Folder", listOf(target, source))))
            }
        }
    }

    private fun groupIntoExistingFolder(
        page: Int,
        source: String,
        target: String,
    ): LauncherWorkspace {
        val updated = addToFolder(target, listOf(source))
        return if (source in updated.folders.getValue(target).members) updated.editPage(page) { it - source } else this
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
        val moved = updated.folders[id]?.members.orEmpty().toSet()
        return updated.copy(pages = updated.pages.map { items -> items.filterNot { it in moved } })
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
                    if (at < 0 || items.size >= MAX_ENTRIES) items else items.toMutableList().apply { add(at + 1, key) }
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
    ): LauncherWorkspace = copy(pages = pages.mapIndexed { index, items -> if (index == page) update(items) else items })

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

        /**
         * True when [stored] holds exactly the apps and folders of [seeded] (in any order or page) and [seeded] holds
         * something: Home was never changed after an earlier release filled it with the phone's default apps.
         */
        fun unchangedSeed(
            stored: LauncherWorkspace,
            seeded: LauncherWorkspace,
        ): Boolean {
            val entries = seeded.pages.flatten().toSet()
            return entries.isNotEmpty() && stored.pages.flatten().toSet() == entries && stored.folders == seeded.folders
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
                require(pageKeys.flatten().filterNot(::isApp).sorted() == folders.keys.sorted())
                LauncherWorkspace(pageKeys, folders)
            }.getOrNull()

        private fun readKeys(value: Any?): List<String> {
            val list = value as List<*>
            require(list.size <= MAX_ENTRIES)
            val keys = list.map { it as String }
            require(keys.all(::validKey) && keys.size == keys.distinct().size)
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
