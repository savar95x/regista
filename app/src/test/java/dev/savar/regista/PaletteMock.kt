package dev.savar.regista

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import dev.savar.kit.AppFont
import dev.savar.kit.FontSettings
import dev.savar.kit.Kit
import dev.savar.kit.pureBlack
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate
import java.time.ZoneId

/** Mock-up only (branch palette-mock): two candidate fixed palettes rendered on the real screens. */
object MockPalettes {
    // A · Pitch: deep pitch green, chalk white.
    val pitchLight = lightColorScheme(
        primary = Color(0xFF1B6B3A), onPrimary = Color.White,
        primaryContainer = Color(0xFFB9EBC6), onPrimaryContainer = Color(0xFF00391B),
        secondary = Color(0xFF4D6352), onSecondary = Color.White,
        secondaryContainer = Color(0xFFD2E6D4), onSecondaryContainer = Color(0xFF0B1F12),
        tertiary = Color(0xFF5B6300), onTertiary = Color.White,
        tertiaryContainer = Color(0xFFE6EEB4), onTertiaryContainer = Color(0xFF1B1E00),
        background = Color(0xFFF6F8F1), onBackground = Color(0xFF161D17),
        surface = Color(0xFFF6F8F1), onSurface = Color(0xFF161D17),
        surfaceVariant = Color(0xFFDBE5D9), onSurfaceVariant = Color(0xFF404941),
        surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF0F3EB),
        surfaceContainer = Color(0xFFE9EEE5), surfaceContainerHigh = Color(0xFFE3E9DF),
        surfaceContainerHighest = Color(0xFFDDE3D9), surfaceDim = Color(0xFFD5DBD2), surfaceBright = Color(0xFFF6F8F1),
        outline = Color(0xFF707970), outlineVariant = Color(0xFFBFC9BE),
        inverseSurface = Color(0xFF2B322C), inverseOnSurface = Color(0xFFECF2EA), inversePrimary = Color(0xFF8DD8A0),
    )
    val pitchDark = darkColorScheme(
        primary = Color(0xFF8DD8A0), onPrimary = Color(0xFF00391B),
        primaryContainer = Color(0xFF1C5A33), onPrimaryContainer = Color(0xFFB9F5C8),
        secondary = Color(0xFFB5CCB8), onSecondary = Color(0xFF203526),
        secondaryContainer = Color(0xFF2C4533), onSecondaryContainer = Color(0xFFD2EAD5),
        tertiary = Color(0xFFCAD38E), onTertiary = Color(0xFF2F3300),
        tertiaryContainer = Color(0xFF3B4312), onTertiaryContainer = Color(0xFFE6EFAD),
        background = Color(0xFF0C150F), onBackground = Color(0xFFE6EEE4),
        surface = Color(0xFF0C150F), onSurface = Color(0xFFE6EEE4),
        surfaceVariant = Color(0xFF3E4A41), onSurfaceVariant = Color(0xFFBDC9BD),
        surfaceContainerLowest = Color(0xFF07100A), surfaceContainerLow = Color(0xFF141E17),
        surfaceContainer = Color(0xFF18231B), surfaceContainerHigh = Color(0xFF222E25),
        surfaceContainerHighest = Color(0xFF2D3930), surfaceDim = Color(0xFF0C150F), surfaceBright = Color(0xFF323C34),
        outline = Color(0xFF889388), outlineVariant = Color(0xFF3E4A41),
        inverseSurface = Color(0xFFE6EEE4), inverseOnSurface = Color(0xFF2B322C), inversePrimary = Color(0xFF1B6B3A),
    )

    // B · Floodlight: night navy, one bright signal yellow.
    val floodLight = lightColorScheme(
        primary = Color(0xFF263A86), onPrimary = Color.White,
        primaryContainer = Color(0xFFFFD84A), onPrimaryContainer = Color(0xFF241A00),
        secondary = Color(0xFF555E77), onSecondary = Color.White,
        secondaryContainer = Color(0xFFDBE1F8), onSecondaryContainer = Color(0xFF121A31),
        tertiary = Color(0xFF6B5500), onTertiary = Color.White,
        tertiaryContainer = Color(0xFFFFE07A), onTertiaryContainer = Color(0xFF221A00),
        background = Color(0xFFF6F7FC), onBackground = Color(0xFF161B2B),
        surface = Color(0xFFF6F7FC), onSurface = Color(0xFF161B2B),
        surfaceVariant = Color(0xFFDDE1EF), onSurfaceVariant = Color(0xFF434859),
        surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF0F2F9),
        surfaceContainer = Color(0xFFEAEDF6), surfaceContainerHigh = Color(0xFFE4E7F1),
        surfaceContainerHighest = Color(0xFFDEE2EC), surfaceDim = Color(0xFFD6DAE5), surfaceBright = Color(0xFFF6F7FC),
        outline = Color(0xFF737889), outlineVariant = Color(0xFFC3C7D6),
        inverseSurface = Color(0xFF2B3040), inverseOnSurface = Color(0xFFEEF0F8), inversePrimary = Color(0xFFFFD23F),
    )
    val floodDark = darkColorScheme(
        primary = Color(0xFFFFD23F), onPrimary = Color(0xFF261C00),
        primaryContainer = Color(0xFF574500), onPrimaryContainer = Color(0xFFFFE58C),
        secondary = Color(0xFFBCC5E6), onSecondary = Color(0xFF262F4A),
        secondaryContainer = Color(0xFF26314F), onSecondaryContainer = Color(0xFFDCE3FF),
        tertiary = Color(0xFFFFD23F), onTertiary = Color(0xFF261C00),
        tertiaryContainer = Color(0xFF4A3B00), onTertiaryContainer = Color(0xFFFFE58C),
        background = Color(0xFF0A0F1D), onBackground = Color(0xFFE4E7F2),
        surface = Color(0xFF0A0F1D), onSurface = Color(0xFFE4E7F2),
        surfaceVariant = Color(0xFF3D4458), onSurfaceVariant = Color(0xFFB8BFD4),
        surfaceContainerLowest = Color(0xFF060A15), surfaceContainerLow = Color(0xFF121829),
        surfaceContainer = Color(0xFF161D30), surfaceContainerHigh = Color(0xFF20283C),
        surfaceContainerHighest = Color(0xFF2B3348), surfaceDim = Color(0xFF0A0F1D), surfaceBright = Color(0xFF303851),
        outline = Color(0xFF858BA0), outlineVariant = Color(0xFF3D4458),
        inverseSurface = Color(0xFFE4E7F2), inverseOnSurface = Color(0xFF2B3040), inversePrimary = Color(0xFF263A86),
    )
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h914dp-xxhdpi")
class PaletteMock {
    @get:Rule val compose = createComposeRule()

    private val ctx: Context get() = ApplicationProvider.getApplicationContext()
    private val out = File(System.getProperty("shots.dir") ?: "build/shots").apply { mkdirs() }

    private fun t(id: String, name: String, short: String = name, abbr: String = "", nation: Boolean = false) =
        Team(id, name, short, abbr, "", nation)

    private val real = t("86", "Real Madrid", abbr = "RMA")
    private val barca = t("83", "Barcelona", abbr = "BAR")
    private val liverpool = t("364", "Liverpool", abbr = "LIV")
    private val atletico = t("1068", "Atlético Madrid", "Atlético", "ATM")
    private val como = t("2572", "Como", abbr = "COM")
    private val inter = t("110", "Internazionale", "Inter", "INT")
    private val manUtd = t("360", "Manchester United", "Man United", "MUN")
    private val spurs = t("367", "Tottenham Hotspur", "Spurs", "TOT")
    private val france = t("478", "France", abbr = "FRA", nation = true)
    private val germany = t("481", "Germany", abbr = "GER", nation = true)
    private val arsenal = t("359", "Arsenal", abbr = "ARS")
    private val chelsea = t("363", "Chelsea", abbr = "CHE")

    private fun at(daysFromToday: Long, hour: Int, minute: Int = 0): Long =
        LocalDate.now().plusDays(daysFromToday).atTime(hour, minute).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun seed() {
        Crests.offline = true
        Store.seed(
            matches = listOf(
                Match("1", Comps.SERIE_A, "Serie A", at(0, 23, 0), como, inter, venue = "Stadio Giuseppe Sinigaglia"),
                Match("2", Comps.UCL, "Champions League", at(1, 1, 30), liverpool, atletico, stage = "League phase", venue = "Anfield"),
                Match("3", Comps.LALIGA, "LaLiga", at(2, 20, 45), real, barca, venue = "Santiago Bernabéu"),
                Match("4", Comps.EPL, "Premier League", at(2, 22, 0), arsenal, chelsea),
                Match("5", Comps.UECL, "Conference League", at(4, 23, 30), manUtd, spurs),
                Match("6", Comps.FRIENDLY, "International friendly", at(6, 1, 15), france, germany),
            ),
            follows = listOf(Follow(real, FollowMode.ALL), Follow(france, FollowMode.ALL), Follow(como, FollowMode.BIG)),
            catalog = listOf(real, barca, liverpool, atletico, como, inter, manUtd, spurs, france, germany, arsenal, chelsea),
            sync = SyncState(System.currentTimeMillis() - 12 * 60_000L, "ESPN", null, 214),
        )
        Store.attach(ctx)
    }

    @OptIn(ExperimentalMaterial3ExpressiveApi::class)
    private fun shot(name: String, scheme: ColorScheme, mode: ThemeMode, black: Boolean = false, content: @Composable () -> Unit) {
        Kit.init(RegistaKit)
        AppFont.force(FontSettings())
        ThemePrefs.force(mode, black)
        compose.mainClock.autoAdvance = false
        compose.setContent {
            RegistaTheme {
                MaterialExpressiveTheme(
                    colorScheme = if (black) scheme.pureBlack() else scheme,
                    motionScheme = MotionScheme.expressive(),
                    typography = MaterialTheme.typography,
                ) { content() }
            }
        }
        compose.mainClock.advanceTimeBy(1_000)
        val bmp = compose.onRoot().captureToImage().asAndroidBitmap()
        File(out, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private val healthy = Health()
    @Composable private fun upNext() = RegistaRoot(null, {}, preview = true, previewHealth = healthy)
    @Composable private fun following() = RegistaRoot(null, {}, preview = true, startTab = Tab.FOLLOWING, previewHealth = healthy)
    @Composable private fun warning() = RegistaRoot(null, {}, preview = true, previewHealth = Health(exact = false))

    @Test fun pitchUpNextDark() { seed(); shot("mock_pitch_upnext_dark", MockPalettes.pitchDark, ThemeMode.DARK) { upNext() } }
    @Test fun pitchUpNextLight() { seed(); shot("mock_pitch_upnext_light", MockPalettes.pitchLight, ThemeMode.LIGHT) { upNext() } }
    @Test fun pitchFollowing() { seed(); shot("mock_pitch_following_dark", MockPalettes.pitchDark, ThemeMode.DARK) { following() } }
    @Test fun pitchBlack() { seed(); shot("mock_pitch_upnext_black", MockPalettes.pitchDark, ThemeMode.DARK, black = true) { warning() } }

    @Test fun floodUpNextDark() { seed(); shot("mock_flood_upnext_dark", MockPalettes.floodDark, ThemeMode.DARK) { upNext() } }
    @Test fun floodUpNextLight() { seed(); shot("mock_flood_upnext_light", MockPalettes.floodLight, ThemeMode.LIGHT) { upNext() } }
    @Test fun floodFollowing() { seed(); shot("mock_flood_following_dark", MockPalettes.floodDark, ThemeMode.DARK) { following() } }
    @Test fun floodBlack() { seed(); shot("mock_flood_upnext_black", MockPalettes.floodDark, ThemeMode.DARK, black = true) { warning() } }
}
