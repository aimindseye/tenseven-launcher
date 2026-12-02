package io.github.aimindseye.tenseven.design

import android.content.Context
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import androidx.compose.ui.graphics.toArgb
import androidx.core.net.toUri

/**
 * The look a TenSeven companion app takes from Launcher Settings: light or dark, the accent and the text size.
 * The launcher publishes it through a provider that only apps signed with its key can read.
 */
data class CompanionStyle(
    val mode: AppearanceMode,
    val accent: AccentPreset,
    /** The launcher's text size: 1.0 Small, 1.15 Default, 1.3 Large. */
    val textScale: Float,
    /** An imported theme's accent, when the launcher uses one. */
    val customAccent: Int? = null,
) {
    val appearance: SableAppearance get() = SableAppearance(mode = mode, accent = accent)

    companion object {
        /** What the launcher shows before any choice: the BlackBerry look with Sable Blue, Default text. */
        val DEFAULT = CompanionStyle(AppearanceMode.Dark, AccentPreset.Blue, CompanionAppearance.DEFAULT_TEXT_SCALE)
    }
}

object CompanionAppearance {
    const val PATH = "style"
    const val COLUMN_MODE = "mode"
    const val COLUMN_ACCENT = "accent"
    const val COLUMN_ACCENT_ARGB = "accent_argb"
    const val COLUMN_TEXT_SCALE = "text_scale"
    const val DEFAULT_TEXT_SCALE = 1.15f
    private const val MIN_TEXT_SCALE = 0.85f
    private const val MAX_TEXT_SCALE = 1.6f
    private const val LAUNCHER = "io.github.aimindseye.tenseven"
    private const val DEBUG_LAUNCHER = "$LAUNCHER.debug.l0"
    private const val DEBUG_SUFFIX = ".debug"
    private const val NOT_NIGHT_MASK = Configuration.UI_MODE_NIGHT_MASK.inv()

    @Volatile
    private var cached: CompanionStyle = CompanionStyle.DEFAULT

    @Volatile
    private var cachedAccent: Int = SableViewPalette.SABLE_BLUE_ARGB

    /** The style last read in this process. */
    val current: CompanionStyle get() = cached

    /** The accent last read in this process, with Phone colours already resolved. */
    val accentArgb: Int get() = cachedAccent

    /** The launcher a companion pairs with: a debug companion pairs with the debug launcher. */
    fun launcherPackage(companionPackage: String): String = if (companionPackage.endsWith(DEBUG_SUFFIX)) DEBUG_LAUNCHER else LAUNCHER

    fun authority(launcherPackage: String): String = "$launcherPackage.appearance"

    fun uri(launcherPackage: String): Uri = "content://${authority(launcherPackage)}/$PATH".toUri()

    fun permission(launcherPackage: String): String = "$launcherPackage.permission.READ_APPEARANCE"

    /** Reads one provider row; anything missing or unknown keeps the launcher default. */
    fun decode(
        mode: String?,
        accent: String?,
        textScale: Float?,
        customAccent: Int? = null,
    ): CompanionStyle =
        CompanionStyle(
            mode = mode?.let(AppearanceMode::fromStableValue) ?: CompanionStyle.DEFAULT.mode,
            accent = AccentPreset.fromStableValue(accent),
            textScale = textScale?.takeIf { it.isFinite() }?.coerceIn(MIN_TEXT_SCALE, MAX_TEXT_SCALE) ?: DEFAULT_TEXT_SCALE,
            customAccent = customAccent,
        )

    /** Night or day for this style, given whether Android is in dark mode. */
    fun night(
        style: CompanionStyle,
        systemNight: Boolean,
    ): Boolean =
        when (style.mode) {
            AppearanceMode.Dark -> true
            AppearanceMode.Light -> false
            AppearanceMode.FollowSystem -> systemNight
        }

    /** Android's own configuration changed to this style's font scale and light or dark mode. */
    fun configuration(
        base: Configuration,
        style: CompanionStyle,
    ): Configuration =
        Configuration(base).apply {
            fontScale = base.fontScale * style.textScale
            val systemNight = (base.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
            val nightBits = if (night(style, systemNight)) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
            val otherBits = base.uiMode and NOT_NIGHT_MASK
            uiMode = otherBits or nightBits
        }

    /** Reads the launcher's style, remembers it for this process and returns it; the default when unreadable. */
    fun load(context: Context): CompanionStyle {
        val launcher = launcherPackage(context.packageName)
        val style =
            runCatching {
                context.contentResolver.query(uri(launcher), null, null, null, null)?.use { row ->
                    if (!row.moveToFirst()) return@use null

                    fun text(column: String) = row.getColumnIndex(column).takeIf { it >= 0 }?.let(row::getString)

                    fun number(column: String) = row.getColumnIndex(column).takeIf { it >= 0 && !row.isNull(it) }
                    decode(
                        text(COLUMN_MODE),
                        text(COLUMN_ACCENT),
                        number(COLUMN_TEXT_SCALE)?.let(row::getFloat),
                        number(COLUMN_ACCENT_ARGB)?.let(row::getInt),
                    )
                }
            }.getOrNull() ?: CompanionStyle.DEFAULT
        cached = style
        cachedAccent = resolveAccent(context, style)
        return style
    }

    /** A context that draws with the launcher's text size and light or dark choice; use it in attachBaseContext. */
    fun wrap(base: Context): Context = base.createConfigurationContext(configuration(base.resources.configuration, load(base)))

    private fun resolveAccent(
        context: Context,
        style: CompanionStyle,
    ): Int =
        style.customAccent
            ?: if (style.accent == AccentPreset.Phone && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getColor(android.R.color.system_accent1_400)
            } else {
                style.accent.color.toArgb()
            }
}

/** Package names of the TenSeven companion apps, which share the launcher's key. */
object CompanionPackage {
    private const val ROOT = "io.github.aimindseye.tenseven"
    private const val DEBUG_SUFFIX = ".debug"

    /** Another companion of the same build: Notes debug pairs with Tasks debug. */
    fun sibling(
        ownPackage: String,
        app: String,
    ): String = "$ROOT.$app" + if (ownPackage.endsWith(DEBUG_SUFFIX)) DEBUG_SUFFIX else ""
}
