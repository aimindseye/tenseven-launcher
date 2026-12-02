package io.github.aimindseye.tenseven.design

import android.content.Context
import android.view.Window
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

/**
 * A TenSeven companion screen: drawn with Launcher Settings' theme and text size, and redrawn when they change while
 * the screen was away.
 */
open class CompanionActivity : ComponentActivity() {
    private var shownStyle = CompanionStyle.DEFAULT

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(CompanionAppearance.wrap(newBase))
        shownStyle = CompanionAppearance.current
    }

    override fun onResume() {
        super.onResume()
        if (CompanionAppearance.load(this) != shownStyle) recreate()
    }
}

/** [SableTheme] with Launcher Settings' theme, for companion apps; the text size comes from [CompanionActivity]. */
@Composable
fun CompanionTheme(
    window: Window? = null,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val appearance = CompanionAppearance.current.themeAppearance()
    SideEffect {
        window?.let { applySableSystemBars(it, resolveSableDarkAppearance(context, appearance)) }
    }
    SableTheme(appearance = appearance, content = content)
}

/** The Compose appearance for a style; an imported theme's accent is drawn with readable text on it. */
fun CompanionStyle.themeAppearance(): SableAppearance =
    customAccent?.let { argb ->
        val accent = Color(argb)
        appearance.copy(custom = SableCustomColors(accent = accent, onAccent = SableAccentText.on(accent)))
    } ?: appearance

/** Black or white text, whichever reads on an accent colour. */
object SableAccentText {
    private const val LIGHT_ACCENT = 0.5f

    fun on(accent: Color): Color {
        val luminance = 0.2126f * accent.red + 0.7152f * accent.green + 0.0722f * accent.blue
        return if (luminance > LIGHT_ACCENT) Color.Black else Color.White
    }
}
