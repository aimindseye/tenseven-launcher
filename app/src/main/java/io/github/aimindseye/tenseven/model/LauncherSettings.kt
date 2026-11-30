package io.github.aimindseye.tenseven.model

/** How big the BlackBerry 7 tray's icons are; the cell width sets how many fit in a row. */
enum class Bb7IconSize(
    val stable: Int,
    val cellDp: Int,
    val iconDp: Int,
    val title: String,
) {
    Small(0, 56, 34, "Small"),
    Medium(1, 64, 40, "Medium"),
    Large(2, 76, 48, "Large"),
    Larger(3, 88, 56, "Larger"),
    Largest(4, 100, 64, "Largest"),
    ;

    companion object {
        val DEFAULT = Larger

        fun fromStable(value: Int?): Bb7IconSize = entries.firstOrNull { it.stable == value } ?: DEFAULT
    }
}

/** How many icons fit across the BlackBerry 7 home and tray: as many as fit (0), or a fixed number. */
object GridColumns {
    const val AUTO = 0
    val OPTIONS: List<Int> = listOf(AUTO, 3, 4, 5, 6)

    fun normalize(value: Int): Int = if (value in OPTIONS) value else AUTO

    /** The columns to draw in [widthDp]: the chosen number when it fits at least [minCellDp] each, else as many as fit. */
    fun resolve(
        chosen: Int,
        widthDp: Int,
        autoColumns: Int,
        minCellDp: Int = 44,
    ): Int {
        if (chosen == AUTO) return autoColumns
        val fits = (widthDp / minCellDp).coerceAtLeast(1)
        return minOf(chosen, fits)
    }
}

/**
 * The built-in widgets Launcher Settings can switch on or off. They all show on the BlackBerry 10 Widgets page; the
 * BlackBerry 7 home shows three of them in the strip under its banner.
 */
object SettingsWidgets {
    val TOGGLEABLE: List<String> = listOf(GlanceWidgets.CALENDAR, GlanceWidgets.ALARM, GlanceWidgets.BATTERY, GlanceWidgets.MEDIA)

    private val STRIP: List<String> = listOf(GlanceWidgets.CALENDAR, GlanceWidgets.ALARM, GlanceWidgets.MEDIA)

    /** The BlackBerry 7 home's widget strip: Calendar, Alarm and Now Playing when on, in a fixed order. */
    fun strip(shown: List<String>): List<String> = STRIP.filter { it in shown }
}
