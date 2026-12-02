package io.github.aimindseye.tenseven.model

/**
 * The order of the widget picker. TenSeven's own companions come first so the Calendar month widget is the first
 * thing a person sees, then every other app by name. A launcher's instrumentation package (`<launcher>.test`) only
 * carries test fixtures and is left out.
 */
internal object WidgetPickerOrder {
    data class Entry<T>(
        val item: T,
        val packageName: String,
        val app: String,
        val name: String,
    )

    fun <T> arrange(
        entries: List<Entry<T>>,
        launcherPackage: String,
    ): List<Entry<T>> {
        val own = setOf(CompanionPackages.calendar(launcherPackage), CompanionPackages.phone(launcherPackage))
        return entries
            .filterNot { it.packageName == "$launcherPackage.test" }
            .sortedWith(
                compareBy<Entry<T>>({ it.packageName !in own }, { it.app.lowercase() }, { it.name.lowercase() }),
            )
    }
}
