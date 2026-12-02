package io.github.aimindseye.tenseven.model

/** A TenSeven companion app listed on Launcher Settings' Optional apps page. */
internal data class OptionalApp(
    val id: String,
    val title: String,
    /** What the person gets by installing it. */
    val missing: String,
)

internal object OptionalApps {
    /** The companions after Phone and Calendar, which have pages of their own. */
    val MORE =
        listOf(
            OptionalApp("tenseven_notes", "TenSeven Notes", "Not installed. Notes and checklists, typed on the keyboard."),
            OptionalApp("tenseven_tasks", "TenSeven Tasks", "Not installed. Tasks with reminders, kept on the phone."),
            OptionalApp("tenseven_media", "TenSeven Media", "Not installed. Music, podcasts and online radio, with Favourites."),
            OptionalApp("tenseven_compass", "TenSeven Compass", "Not installed. A compass that needs no permissions."),
        )
}
