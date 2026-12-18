package dev.savar.regista

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.Font
import android.content.Context
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.core.view.WindowCompat
import dev.savar.kit.pureBlack

enum class ThemeMode(val label: String) { SYSTEM("Auto"), LIGHT("Light"), DARK("Dark") }

/** App theme preferences (prefs `ui`), observable so the theme switches immediately. */
object ThemePrefs {
    var pureBlack by mutableStateOf(false)
        private set
    var mode by mutableStateOf(ThemeMode.SYSTEM)
        private set
    private var loaded = false

    private fun p(ctx: Context) = ctx.getSharedPreferences("ui", Context.MODE_PRIVATE)

    fun load(ctx: Context) {
        if (loaded) return
        loaded = true
        pureBlack = p(ctx).getBoolean("pure_black", false)
        mode = ThemeMode.entries.firstOrNull { it.name == p(ctx).getString("theme", null) } ?: ThemeMode.SYSTEM
    }

    fun setPureBlack(ctx: Context, on: Boolean) {
        pureBlack = on
        p(ctx).edit().putBoolean("pure_black", on).apply()
    }

    fun setMode(ctx: Context, m: ThemeMode) {
        mode = m
        p(ctx).edit().putString("theme", m.name).apply()
    }

    /** Screenshots only. */
    fun force(mode: ThemeMode, pureBlack: Boolean) {
        loaded = true
        this.mode = mode
        this.pureBlack = pureBlack
    }
}

@Composable
internal fun isAppDark(): Boolean = when (ThemePrefs.mode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun RegistaTheme(content: @Composable () -> Unit) {
    val ctx = LocalContext.current
    ThemePrefs.load(ctx)
    val dark = isAppDark()
    val base = if (dark) DarkColors else LightColors
    val scheme = if (dark && ThemePrefs.pureBlack) base.pureBlack() else base
    // Regista's one font, Barlow, on Material 3's stock type scale.
    val typography = remember { Typography().withFamily(Barlow) }
    val activity = ctx as? android.app.Activity
    val view = LocalView.current
    SideEffect {
        activity?.window?.let { w ->
            w.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(scheme.background.toArgb()))
            WindowCompat.getInsetsController(w, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }
    MaterialExpressiveTheme(
        colorScheme = scheme,
        motionScheme = MotionScheme.expressive(),
        typography = typography,
        content = content,
    )
}

/**
 * Regista's own colours (since 0.9.20, owner's ask): Material 3's tonal-spot scheme from the icon's lime #CDF13A,
 * the same recipe Android uses for wallpaper colours, but fixed. Generated with material-color-utilities
 * (SchemeTonalSpot, contrast 0); regenerate both together if the seed changes.
 */
private val LightColors = lightColorScheme(
    primary = Color(0xFF566422),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDAEB99),
    onPrimaryContainer = Color(0xFF3F4C0A),
    inversePrimary = Color(0xFFBECE7F),
    secondary = Color(0xFF5C6146),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE1E6C3),
    onSecondaryContainer = Color(0xFF444930),
    tertiary = Color(0xFF3A665D),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFBDECE0),
    onTertiaryContainer = Color(0xFF214E46),
    background = Color(0xFFFBFAED),
    onBackground = Color(0xFF1B1C15),
    surface = Color(0xFFFBFAED),
    onSurface = Color(0xFF1B1C15),
    surfaceVariant = Color(0xFFE3E4D3),
    onSurfaceVariant = Color(0xFF46483C),
    surfaceTint = Color(0xFF566422),
    inverseSurface = Color(0xFF303129),
    inverseOnSurface = Color(0xFFF2F1E5),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF93000A),
    outline = Color(0xFF77786A),
    outlineVariant = Color(0xFFC7C8B8),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFFFBFAED),
    surfaceContainer = Color(0xFFEFEEE2),
    surfaceContainerHigh = Color(0xFFEAE9DC),
    surfaceContainerHighest = Color(0xFFE4E3D7),
    surfaceContainerLow = Color(0xFFF5F4E8),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceDim = Color(0xFFDBDBCE),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFBECE7F),
    onPrimary = Color(0xFF2A3400),
    primaryContainer = Color(0xFF3F4C0A),
    onPrimaryContainer = Color(0xFFDAEB99),
    inversePrimary = Color(0xFF566422),
    secondary = Color(0xFFC4CAA8),
    onSecondary = Color(0xFF2E331B),
    secondaryContainer = Color(0xFF444930),
    onSecondaryContainer = Color(0xFFE1E6C3),
    tertiary = Color(0xFFA1D0C5),
    onTertiary = Color(0xFF043730),
    tertiaryContainer = Color(0xFF214E46),
    onTertiaryContainer = Color(0xFFBDECE0),
    background = Color(0xFF13140D),
    onBackground = Color(0xFFE4E3D7),
    surface = Color(0xFF13140D),
    onSurface = Color(0xFFE4E3D7),
    surfaceVariant = Color(0xFF46483C),
    onSurfaceVariant = Color(0xFFC7C8B8),
    surfaceTint = Color(0xFFBECE7F),
    inverseSurface = Color(0xFFE4E3D7),
    inverseOnSurface = Color(0xFF303129),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    outline = Color(0xFF919283),
    outlineVariant = Color(0xFF46483C),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFF393A31),
    surfaceContainer = Color(0xFF1F2019),
    surfaceContainerHigh = Color(0xFF292B23),
    surfaceContainerHighest = Color(0xFF34352D),
    surfaceContainerLow = Color(0xFF1B1C15),
    surfaceContainerLowest = Color(0xFF0E0F08),
    surfaceDim = Color(0xFF13140D),
)

/** Regista's font, built into the app (res/font, SIL Open Font License). */
val Barlow = FontFamily(
    Font(R.font.barlow_300, FontWeight.Light),
    Font(R.font.barlow_400, FontWeight.Normal),
    Font(R.font.barlow_500, FontWeight.Medium),
    Font(R.font.barlow_600, FontWeight.SemiBold),
    Font(R.font.barlow_700, FontWeight.Bold),
)

/** Kick-off times and scores. Narrow letters look heavier, so callers use one weight lighter than around it. */
val ScoreFont = FontFamily(
    Font(R.font.barlow_condensed_300, FontWeight.Light),
    Font(R.font.barlow_condensed_400, FontWeight.Normal),
    Font(R.font.barlow_condensed_500, FontWeight.Medium),
    Font(R.font.barlow_condensed_600, FontWeight.SemiBold),
    Font(R.font.barlow_condensed_700, FontWeight.Bold),
)

private fun Typography.withFamily(f: FontFamily): Typography {
    fun TextStyle.w() = copy(fontFamily = f)
    return Typography(
        displayLarge = displayLarge.w(), displayMedium = displayMedium.w(), displaySmall = displaySmall.w(),
        headlineLarge = headlineLarge.w(), headlineMedium = headlineMedium.w(), headlineSmall = headlineSmall.w(),
        titleLarge = titleLarge.w(), titleMedium = titleMedium.w(), titleSmall = titleSmall.w(),
        bodyLarge = bodyLarge.w(), bodyMedium = bodyMedium.w(), bodySmall = bodySmall.w(),
        labelLarge = labelLarge.w(), labelMedium = labelMedium.w(), labelSmall = labelSmall.w(),
    )
}
