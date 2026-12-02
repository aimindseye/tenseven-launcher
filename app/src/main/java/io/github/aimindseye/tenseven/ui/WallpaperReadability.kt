package io.github.aimindseye.tenseven.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight

/** True inside content drawn straight over the wallpaper, where text must stand out from any photo. */
internal val LocalOverWallpaper = compositionLocalOf { false }

/**
 * Text and line icons drawn over the wallpaper: white or near-white with a soft dark shadow and no thin weights, the
 * way the phone's own home screen keeps labels readable over a bright or busy photo. Menus and dialogs opened from
 * here get a dark surface so their white text still reads. Solid backgrounds keep the theme as it is.
 */
@Composable
internal fun ReadableOverWallpaper(
    enabled: Boolean,
    content: @Composable () -> Unit,
) {
    if (!enabled) {
        content()
        return
    }
    val palette = wallpaperPalette(LocalStartPalette.current)
    val colors =
        MaterialTheme.colorScheme.copy(
            background = palette.background,
            onBackground = palette.text,
            surface = palette.card,
            onSurface = palette.text,
            surfaceVariant = palette.tile,
            onSurfaceVariant = palette.muted,
            outline = WallpaperOutline,
            outlineVariant = palette.line,
        )
    CompositionLocalProvider(
        LocalStartPalette provides palette,
        LocalOverWallpaper provides true,
    ) {
        MaterialTheme(
            colorScheme = colors,
            typography = wallpaperTypography(MaterialTheme.typography),
            shapes = MaterialTheme.shapes,
        ) {
            CompositionLocalProvider(LocalContentColor provides palette.text, content = content)
        }
    }
}

/** The palette over the wallpaper: light text, dark surfaces for anything that does paint a background. */
internal fun wallpaperPalette(base: StartPalette): StartPalette =
    base.copy(
        background = Color.Black,
        card = WallpaperCard,
        tile = WallpaperTile,
        line = WallpaperLine,
        text = Color.White,
        muted = WallpaperMuted,
        dim = WallpaperDim,
    )

/** Every style with a legibility shadow and at least a medium weight. */
internal fun wallpaperTypography(base: Typography): Typography {
    fun TextStyle.readable() =
        copy(
            shadow = WallpaperShadow,
            fontWeight = if ((fontWeight ?: FontWeight.Normal) < FontWeight.Medium) FontWeight.Medium else fontWeight,
        )
    return base.copy(
        displayLarge = base.displayLarge.readable(),
        displayMedium = base.displayMedium.readable(),
        displaySmall = base.displaySmall.readable(),
        headlineLarge = base.headlineLarge.readable(),
        headlineMedium = base.headlineMedium.readable(),
        headlineSmall = base.headlineSmall.readable(),
        titleLarge = base.titleLarge.readable(),
        titleMedium = base.titleMedium.readable(),
        titleSmall = base.titleSmall.readable(),
        bodyLarge = base.bodyLarge.readable(),
        bodyMedium = base.bodyMedium.readable(),
        bodySmall = base.bodySmall.readable(),
        labelLarge = base.labelLarge.readable(),
        labelMedium = base.labelMedium.readable(),
        labelSmall = base.labelSmall.readable(),
    )
}

internal val WallpaperShadow = Shadow(Color.Black.copy(alpha = 0.85f), Offset(0f, 2f), blurRadius = 8f)
private val WallpaperCard = Color(0xFF141414)
private val WallpaperTile = Color(0xFF1C1C1C)
private val WallpaperLine = Color(0xFF3A3A3A)
private val WallpaperMuted = Color(0xFFEDEDED)
private val WallpaperDim = Color(0xFFC8C8C8)
private val WallpaperOutline = Color(0xFFD0D0D0)

/**
 * One Start page over the wallpaper. Hub keeps its theme: a solid Light or Dark page with the normal type, because a
 * busy inbox does not read over a photo. Home and Widgets show the wallpaper with [ReadableOverWallpaper] text.
 */
@Composable
internal fun StartPageBackdrop(
    hub: Boolean,
    wallpaper: Boolean,
    content: @Composable () -> Unit,
) {
    if (hub) {
        CompositionLocalProvider(LocalHomeBackground provides HomeBackground.Solid) {
            androidx.compose.foundation.layout.Box(
                androidx.compose.ui.Modifier
                    .fillMaxSize()
                    .background(Bb10Background),
            ) { content() }
        }
    } else {
        ReadableOverWallpaper(wallpaper, content)
    }
}
