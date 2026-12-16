package dev.savar.regista

import dev.savar.kit.AppFont
import dev.savar.kit.FontSettings
import dev.savar.kit.Kit
import dev.savar.kit.Release
import dev.savar.kit.Updates

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import java.io.File
import java.time.LocalDate
import java.time.ZoneId

/**
 * Not real tests: renders the main screens to PNG (build/shots) so they can be reviewed in CI without a phone.
 * Run by .github/workflows/screenshots.yml; fetch with scripts/shots.sh.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h914dp-xxhdpi")
class Screenshots {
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

    private fun seed(leagues: Set<String> = emptySet(), leagueTeams: Map<String, List<Team>> = emptyMap()) {
        Crests.offline = true
        Store.seed(
            leagues = leagues,
            leagueTeams = leagueTeams,
            matches = listOf(
                Match("1", Comps.SERIE_A, "Serie A", at(0, 23, 0), como, inter, venue = "Stadio Giuseppe Sinigaglia"),
                Match("2", Comps.UCL, "Champions League", at(1, 1, 30), liverpool, atletico, stage = "League phase", venue = "Anfield"),
                Match("3", Comps.LALIGA, "LaLiga", at(2, 20, 45), real, barca, venue = "Santiago Bernabéu"),
                Match("4", Comps.EPL, "Premier League", at(2, 22, 0), arsenal, chelsea),
                Match("5", Comps.UECL, "Conference League", at(4, 23, 30), manUtd, spurs),
                Match("6", Comps.FRIENDLY, "International friendly", at(6, 1, 15), france, germany),
                // Finished, for Results.
                Match("7", Comps.LALIGA, "LaLiga", at(-1, 1, 30), real, atletico, venue = "Santiago Bernabéu", status = Status.FINISHED, homeScore = 2, awayScore = 1,
                    events = listOf(
                        MatchEvent("23'", true, EventKind.GOAL, "K. Mbappé"),
                        MatchEvent("51'", false, EventKind.GOAL, "J. Álvarez"),
                        MatchEvent("68'", false, EventKind.RED_CARD, "P. Barrios"),
                        MatchEvent("90'+2'", true, EventKind.PENALTY, "V. Júnior"),
                    )),
                Match("8", Comps.EPL, "Premier League", at(-1, 22, 0), arsenal, chelsea, status = Status.FINISHED, homeScore = 1, awayScore = 1),
                Match("9", Comps.UCL, "Champions League", at(-3, 1, 30), liverpool, inter, stage = "Round of 16", stageRank = 1,
                    status = Status.FINISHED, homeScore = 1, awayScore = 1, homePens = 3, awayPens = 4),
                Match("10", Comps.SERIE_A, "Serie A", at(-4, 23, 0), como, t("3263", "Genoa"), status = Status.FINISHED, homeScore = 3, awayScore = 0),
            ),
            follows = listOf(Follow(real, FollowMode.ALL), Follow(france, FollowMode.ALL), Follow(como, FollowMode.BIG)),
            catalog = listOf(real, barca, liverpool, atletico, como, inter, manUtd, spurs, france, germany, arsenal, chelsea),
            sync = SyncState(System.currentTimeMillis() - 12 * 60_000L, "ESPN", null, 214),
        )
        Store.attach(ctx)
        TeamSheets.offline = true
        TeamSheets.state.clear()
        TeamSheets.state["7"] = TeamSheets.State.Ready(Lineups(sheet(real), sheet(atletico)))
        TeamSheets.state["3"] = TeamSheets.State.None
    }

    private fun sheet(t: Team): Lineup {
        val names = if (t == real) listOf(
            "1" to "Thibaut Courtois" to "G", "2" to "Dani Carvajal" to "RB", "22" to "Antonio Rüdiger" to "CD-R",
            "3" to "Éder Militão" to "CD-L", "12" to "Trent Alexander-Arnold" to "LB", "14" to "Aurélien Tchouaméni" to "DM",
            "8" to "Federico Valverde" to "CM-R", "5" to "Jude Bellingham" to "CM-L", "15" to "Arda Güler" to "AM",
            "7" to "Vinícius Júnior" to "LW", "10" to "Kylian Mbappé" to "CF",
        ) else listOf(
            "13" to "Jan Oblak" to "G", "16" to "Nahuel Molina" to "RB", "2" to "José María Giménez" to "CD-R",
            "15" to "Clément Lenglet" to "CD-L", "3" to "Matteo Ruggeri" to "LB", "8" to "Pablo Barrios" to "CM-R",
            "5" to "Johnny Cardoso" to "CM-L", "20" to "Giuliano Simeone" to "RM", "6" to "Koke" to "LM",
            "19" to "Julián Álvarez" to "CF-R", "9" to "Alexander Sørloth" to "CF-L",
        )
        val starters = names.mapIndexed { i, (np, pos) ->
            Player(np.second, np.first, TeamSheets.line(pos), starter = true, wentOff = i == 8, place = i + 1, pos = pos)
        }
        val bench = if (t == real) listOf(
            Player("Rodrygo", "11", "FW", starter = false, cameOn = true),
            Player("Andriy Lunin", "13", "GK", starter = false),
            Player("Dani Ceballos", "19", "MF", starter = false),
        ) else listOf(
            Player("Antoine Griezmann", "7", "FW", starter = false, cameOn = true),
            Player("Juan Musso", "1", "GK", starter = false),
        )
        return if (t == real) Lineup(starters, bench, color = "ffffff", alt = "00529f") else Lineup(starters, bench, color = "cb3524", alt = "272e61")
    }

    private fun shot(name: String, mode: ThemeMode, black: Boolean = false, content: @Composable () -> Unit) {
        Kit.init(RegistaKit)
        AppFont.force(FontSettings())
        ThemePrefs.force(mode, black)
        compose.mainClock.autoAdvance = false
        compose.setContent { RegistaTheme { content() } }
        compose.mainClock.advanceTimeBy(1_000)
        val bmp = compose.onRoot().captureToImage().asAndroidBitmap()
        File(out, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private val healthy = Health()

    @Test fun upNextLight() { seed(); shot("upnext_light", ThemeMode.LIGHT) { RegistaRoot(null, {}, preview = true, previewHealth = healthy) } }

    @Test fun upNextDark() { seed(); shot("upnext_dark", ThemeMode.DARK) { RegistaRoot(null, {}, preview = true, previewHealth = healthy) } }

    @Test fun upNextBlackWarning() {
        seed()
        shot("upnext_black_exact", ThemeMode.DARK, black = true) {
            RegistaRoot(null, {}, preview = true, previewHealth = Health(exact = false))
        }
    }

    @Test fun update() {
        seed()
        Updates.force(Updates.State.Available(Release("0.1.2", "- Faster\n- In-app updates", "", 2_740_000)))
        shot("upnext_update", ThemeMode.DARK) { RegistaRoot(null, {}, preview = true, previewHealth = healthy) }
        Updates.force(Updates.State.Idle)
    }

    @Test fun appIcons() {
        seed()
        shot("app_icons", ThemeMode.DARK) {
            androidx.compose.foundation.layout.Column(
                androidx.compose.ui.Modifier.padding(24.dp),
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(24.dp),
            ) {
                AppIcon.entries.chunked(3).forEach { row ->
                    androidx.compose.foundation.layout.Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(24.dp)) {
                        row.forEach { IconTile(it, 96.dp) }
                    }
                }
            }
        }
    }

    @Test fun empty() {
        Crests.offline = true
        Store.seed(sync = SyncState(System.currentTimeMillis(), "ESPN", null, 0), settings = Settings(bigMatchesOn = false))
        Store.attach(ctx)
        shot("upnext_empty", ThemeMode.LIGHT) { RegistaRoot(null, {}, preview = true, previewHealth = healthy) }
    }

    @Test fun results() { seed(); shot("results_dark", ThemeMode.DARK) { RegistaRoot(null, {}, preview = true, startTab = Tab.RESULTS, previewHealth = healthy) } }

    @Test fun resultsLight() { seed(); shot("results_light", ThemeMode.LIGHT) { RegistaRoot(null, {}, preview = true, startTab = Tab.RESULTS, previewHealth = healthy) } }

    @Test fun following() { seed(); shot("following_dark", ThemeMode.DARK) { RegistaRoot(null, {}, preview = true, startTab = Tab.FOLLOWING, previewHealth = healthy) } }

    @Test fun bigScrolled() {
        seed()
        shot("big_dark", ThemeMode.DARK) {
            androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.offset(y = (-560).dp)) {
                RegistaRoot(null, {}, preview = true, startTab = Tab.FOLLOWING, startBig = true, previewHealth = healthy)
            }
        }
    }

    @Test fun big() { seed(); shot("big_light", ThemeMode.LIGHT) { RegistaRoot(null, {}, preview = true, startTab = Tab.FOLLOWING, startBig = true, previewHealth = healthy) } }

    private val laLiga = listOf(
        real, barca, atletico, t("93", "Athletic Club"), t("102", "Real Betis"), t("243", "Sevilla"),
        t("89", "Real Sociedad"), t("94", "Valencia"), t("97", "Villarreal"), t("85", "Celta Vigo"),
    )

    @Test fun followingLeagues() {
        seed(leagues = setOf(Comps.EPL, Comps.SERIE_A))
        shot("following_leagues_light", ThemeMode.LIGHT) { RegistaRoot(null, {}, preview = true, startTab = Tab.FOLLOWING, previewHealth = healthy) }
    }

    @Test fun upNextLeague() {
        seed(leagues = setOf(Comps.EPL))
        shot("upnext_league_dark", ThemeMode.DARK) { RegistaRoot(null, {}, preview = true, previewHealth = healthy) }
    }

    @Test fun leagues() {
        seed(leagues = setOf(Comps.EPL), leagueTeams = mapOf(Comps.LALIGA to laLiga))
        shot("leagues_dark", ThemeMode.DARK) { RegistaRoot(null, {}, preview = true, startTab = Tab.FOLLOWING, startSub = "leagues", previewHealth = healthy) }
    }

    @Test fun league() {
        seed(leagueTeams = mapOf(Comps.LALIGA to laLiga))
        shot("league_light", ThemeMode.LIGHT) { RegistaRoot(null, {}, preview = true, startTab = Tab.FOLLOWING, startSub = "leagues|league:esp.1", previewHealth = healthy) }
    }

    @org.robolectric.annotation.Config(qualifiers = "w411dp-h2000dp-xxhdpi")
    @Test fun settingsBlack() { seed(); shot("settings_black_full", ThemeMode.DARK, black = true) { RegistaRoot(null, {}, preview = true, startSettings = true, previewHealth = healthy) } }

    @Test fun settings() { seed(); shot("settings_light", ThemeMode.LIGHT) { RegistaRoot(null, {}, preview = true, startSettings = true, previewHealth = Health(battery = false)) } }

    @org.robolectric.annotation.Config(qualifiers = "w411dp-h2000dp-xxhdpi")
    @Test fun settingsLightFull() { seed(); shot("settings_light_full", ThemeMode.LIGHT) { RegistaRoot(null, {}, preview = true, startSettings = true, previewHealth = healthy) } }

    @Test fun whatsNew() { seed(); shot("whats_new_dark", ThemeMode.DARK) { WhatsNewPage(onBack = {}) } }

    @org.robolectric.annotation.Config(qualifiers = "w411dp-h2000dp-xxhdpi")
    @Test fun settingsDarkFull() { seed(); shot("settings_dark_full", ThemeMode.DARK) { RegistaRoot(null, {}, preview = true, startSettings = true, previewHealth = Health(battery = false)) } }

    @org.robolectric.annotation.Config(qualifiers = "w411dp-h3200dp-xxhdpi")
    @Test fun matchFinishedFull() { seed(); shot("match_finished_dark_full", ThemeMode.DARK) { RegistaRoot(null, {}, preview = true, startTab = Tab.RESULTS, startMatch = "7", previewHealth = healthy) } }

    @Test fun matchFinished() { seed(); shot("match_finished_light", ThemeMode.LIGHT) { RegistaRoot(null, {}, preview = true, startTab = Tab.RESULTS, startMatch = "7", previewHealth = healthy) } }

    @Test fun matchUpcoming() { seed(); shot("match_upcoming_dark", ThemeMode.DARK) { RegistaRoot(null, {}, preview = true, startMatch = "3", previewHealth = healthy) } }

    @Test fun matchShootout() { seed(); TeamSheets.state["9"] = TeamSheets.State.None; shot("match_shootout_light", ThemeMode.LIGHT) { RegistaRoot(null, {}, preview = true, startTab = Tab.RESULTS, startMatch = "9", previewHealth = healthy) } }
}
