package dev.savar.regista

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

/** Big-match rules, name matching and source parsing. Robolectric only for org.json. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RulesTest {
    private fun t(id: String, name: String, nation: Boolean = false) = Team(id, name, nation = nation)
    private fun m(home: Team, away: Team, comp: String = Comps.EPL, rank: Int = 0, id: String = home.id + away.id) =
        Match(id, comp, Comps.name(comp), System.currentTimeMillis() + 86_400_000L * 2, home, away, stageRank = rank)

    private val liverpool = t("364", "Liverpool")
    private val atletico = t("1068", "Atlético Madrid")
    private val como = t("2572", "Como")
    private val genoa = t("3263", "Genoa")
    private val inter = t("110", "Internazionale")
    private val manUtd = t("360", "Manchester United")
    private val spurs = t("367", "Tottenham Hotspur")
    private val portugal = t("482", "Portugal", true)
    private val spain = t("164", "Spain", true)
    private val bodo = t("5", "Bodø/Glimt")
    private val brann = t("6", "Brann")

    private val cfg = RuleConfig(eloTopN = 0)

    @Test fun names() {
        assertEquals("man united", Names.canonical("Manchester United"))
        assertEquals("man united", Names.canonical("Man United"))
        assertEquals("atletico", Names.canonical("Atlético de Madrid"))
        assertEquals("inter", Names.canonical("Internazionale"))
        assertEquals("milan", Names.canonical("AC Milan"))
        assertEquals("paris sg", Names.canonical("Paris Saint-Germain"))
        assertEquals("bilbao", Names.canonical("Athletic Club"))
        assertEquals("union berlin", Names.canonical("1. FC Union Berlin"))
        assertEquals("inter", Names.canonical("FC Internazionale Milano"))
        assertEquals("benfica", Names.canonical("Sport Lisboa e Benfica"))
        assertEquals("real madrid", Names.canonical("Real Madrid CF"))
    }

    @Test fun bigVsBigIsBig_evenIfNotFollowed() {
        assertEquals(listOf(Reason.BigMatch), Rules.reasons(m(liverpool, atletico, Comps.UCL), cfg))
        assertEquals(listOf(Reason.BigMatch), Rules.reasons(m(manUtd, spurs, Comps.UECL), cfg))
        assertEquals(listOf(Reason.BigMatch), Rules.reasons(m(portugal, spain, Comps.FRIENDLY), cfg.copy(derbiesOn = false)))
    }

    @Test fun derbyNamed() {
        assertEquals(listOf(Reason.Derby("Iberian derby")), Rules.reasons(m(portugal, spain, Comps.FRIENDLY), cfg))
    }

    @Test fun smallGamesIgnored() {
        assertTrue(Rules.reasons(m(como, genoa, Comps.SERIE_A), cfg).isEmpty())
        assertTrue(Rules.reasons(m(bodo, brann, Comps.UECL), cfg).isEmpty())
    }

    @Test fun bigGamesOnlyFollow() {
        val c = cfg.copy(follows = listOf(Follow(como, FollowMode.BIG)), bigMatchesOn = false)
        assertTrue(Rules.reasons(m(como, genoa, Comps.SERIE_A), c).isEmpty())
        assertEquals(listOf(Reason.BigGame(como)), Rules.reasons(m(como, inter, Comps.SERIE_A), c))
    }

    @Test fun everyMatchFollow() {
        val c = cfg.copy(follows = listOf(Follow(como, FollowMode.ALL)))
        assertEquals(listOf(Reason.Following(como)), Rules.reasons(m(como, genoa, Comps.SERIE_A), c))
    }

    @Test fun wholeLeagueFollow() {
        val c = cfg.copy(leagues = setOf(Comps.SERIE_A), bigMatchesOn = false)
        assertEquals(listOf(Reason.League(Comps.SERIE_A, "Serie A")), Rules.reasons(m(como, genoa, Comps.SERIE_A), c))
        assertTrue(Rules.reasons(m(bodo, brann, Comps.UECL), c).isEmpty())
        // A team followed for every match says so; the league doesn't repeat it.
        val both = c.copy(follows = listOf(Follow(como, FollowMode.ALL)))
        assertEquals(listOf(Reason.Following(como)), Rules.reasons(m(como, genoa, Comps.SERIE_A), both))
    }

    @Test fun followMatchesByNameAcrossSources() {
        val c = cfg.copy(follows = listOf(Follow(como, FollowMode.ALL)))
        assertEquals(1, Rules.reasons(m(t("fd:7397", "Como 1907"), genoa, Comps.SERIE_A), c).size)
    }

    @Test fun knockouts() {
        val ucQf = m(bodo, brann, Comps.UCL, rank = 2)
        assertEquals("Champions League quarter-final", (Rules.reasons(ucQf, cfg).single() as Reason.Knockout).text)
        assertTrue(Rules.reasons(m(bodo, brann, Comps.UECL, rank = 3), cfg).isEmpty())
        assertNotNull(Rules.reasons(m(bodo, brann, Comps.UECL, rank = 4), cfg).singleOrNull())
        assertTrue(Rules.reasons(m(bodo, brann, Comps.UCL, rank = 2), cfg.copy(knockoutsOn = false)).isEmpty())
    }

    @Test fun eloTopN() {
        val ranks = mapOf("como" to 15, "genoa" to 60)
        val c = cfg.copy(eloTopN = 20, eloRanks = ranks)
        assertTrue(Rules.isBig(como, c))
        assertTrue(!Rules.isBig(genoa, c))
        assertEquals(listOf(Reason.BigMatch), Rules.reasons(m(como, inter), c))
    }

    @Test fun nationElo() {
        val norway = t("464", "Norway", true)
        val c = cfg.copy(nationTopN = 15, nationRanks = Elo.NATIONS_FALLBACK, bigTeams = emptyList())
        assertTrue(Rules.isBig(norway, c))
        assertTrue(!Rules.isBig(norway, c.copy(nationTopN = 10)))
        assertTrue(!Rules.isBig(t("1", "San Marino", true), c))
        assertEquals("ireland", Names.canonical("Republic of Ireland"))
        assertEquals("ivory coast", Names.canonical("Côte d'Ivoire"))
    }

    @Test fun stageRank() {
        assertEquals(4, Comps.stageRank("Final"))
        assertEquals(3, Comps.stageRank("Semifinals - 1st Leg"))
        assertEquals(2, Comps.stageRank("QUARTER_FINALS"))
        assertEquals(1, Comps.stageRank("Round of 16"))
        assertEquals(0, Comps.stageRank("League Phase"))
        assertEquals(0, Comps.stageRank("Knockout Round Playoffs"))
    }

    @Test fun parseEspn() {
        val json = """
            {"leagues":[{"name":"UEFA Champions League"}],
             "events":[{"id":"401","date":"2026-11-25T20:00Z","season":{"slug":"league-phase"},
               "competitions":[{"venue":{"fullName":"Anfield"},
                 "status":{"type":{"name":"STATUS_SCHEDULED","state":"pre","completed":false}},
                 "notes":[],
                 "competitors":[
                   {"homeAway":"home","team":{"id":"364","displayName":"Liverpool","shortDisplayName":"Liverpool","abbreviation":"LIV","logo":"https://x/364.png"}},
                   {"homeAway":"away","team":{"id":"1068","displayName":"Atlético Madrid","shortDisplayName":"Atlético","abbreviation":"ATM","logo":"https://x/1068.png"}}]}]}]}
        """.trimIndent()
        val list = Espn.parseScoreboard(Comps.UCL, json)
        assertEquals(1, list.size)
        val x = list.single()
        assertEquals("Liverpool", x.home.name)
        assertEquals("Atlético", x.away.short)
        assertEquals("Champions League", x.compName)
        assertEquals(Status.SCHEDULED, x.status)
        assertEquals(0, x.stageRank)
        assertEquals(Espn.parseTime("2026-11-25T20:00:00Z"), x.kickoff)
    }

    @Test fun parseEspnScore() {
        fun ev(id: String, date: String, state: String, hs: String, aws: String, extra: String = "") = """
            {"id":"$id","date":"$date","competitions":[{"status":{"type":{"name":"STATUS_X","state":"$state","completed":${state == "post"}}},
              "competitors":[
                {"homeAway":"home","score":"$hs"$extra,"team":{"id":"364","displayName":"Liverpool"}},
                {"homeAway":"away","score":"$aws","team":{"id":"110","displayName":"Internazionale"}}]}]}
        """
        val json = """{"events":[${ev("1", "2026-12-10T20:00Z", "post", "2", "1")},${ev("2", "2026-12-20T20:00Z", "pre", "0", "0")},${ev("3", "2026-12-11T20:00Z", "post", "1", "1", ",\"shootoutScore\":4")}]}"""
        val list = Espn.parseScoreboard(Comps.UCL, json).associateBy { it.id }
        assertEquals(2, list["1"]!!.homeScore)
        assertEquals(1, list["1"]!!.awayScore)
        assertTrue(list["1"]!!.hasScore)
        assertNull(list["2"]!!.homeScore) // not played: ESPN's 0-0 isn't a score
        assertEquals(4, list["3"]!!.homePens)
        // Over: off Up next, on Results.
        val real = t("86", "Real Madrid")
        val done = m(real, atletico).copy(status = Status.FINISHED, homeScore = 1, awayScore = 0)
        val c = RuleConfig(follows = listOf(Follow(real, FollowMode.ALL)), eloTopN = 0)
        assertTrue(Rules.reasons(done, c).isEmpty())
        assertTrue(Rules.reasons(done, c, finished = true).isNotEmpty())
        // Survives the cache.
        assertEquals(list["3"], Match.fromJson(list["3"]!!.toJson()))
    }

    @Test fun parseEspnGoalsAndCards() {
        val json = """{"events":[{"id":"9","date":"2026-12-13T15:00Z","competitions":[{
            "status":{"type":{"name":"STATUS_FULL_TIME","state":"post","completed":true}},
            "competitors":[
              {"homeAway":"home","score":"2","team":{"id":"359","displayName":"Arsenal"}},
              {"homeAway":"away","score":"1","team":{"id":"349","displayName":"AFC Bournemouth"}}],
            "details":[
              {"type":{"id":"98","text":"Penalty - Scored"},"clock":{"displayValue":"9'"},"team":{"id":"359"},"scoringPlay":true,"penaltyKick":true,
               "athletesInvolved":[{"displayName":"Kai Havertz","shortName":"K. Havertz"}]},
              {"type":{"id":"94","text":"Yellow Card"},"clock":{"displayValue":"20'"},"team":{"id":"349"},"yellowCard":true,
               "athletesInvolved":[{"displayName":"James Hill"}]},
              {"type":{"id":"137","text":"Goal - Header"},"clock":{"displayValue":"32'"},"team":{"id":"349"},"scoringPlay":true,
               "athletesInvolved":[{"displayName":"James Hill","shortName":"J. Hill"}]},
              {"type":{"id":"93","text":"Red Card"},"clock":{"displayValue":"70'"},"team":{"id":"349"},"redCard":true,
               "athletesInvolved":[{"displayName":"Tyler Adams"}]},
              {"type":{"id":"70","text":"Goal"},"clock":{"displayValue":"90'+3'"},"team":{"id":"359"},"scoringPlay":true,"ownGoal":true,
               "athletesInvolved":[{"displayName":"Marcos Senesi"}]}]}]}]}"""
        val m = Espn.parseScoreboard(Comps.EPL, json).single()
        assertEquals(4, m.events.size) // the yellow card is left out
        assertEquals(MatchEvent("9'", true, EventKind.PENALTY, "K. Havertz"), m.events[0])
        assertEquals(MatchEvent("32'", false, EventKind.GOAL, "J. Hill"), m.events[1])
        assertEquals(EventKind.RED_CARD, m.events[2].kind)
        assertEquals(MatchEvent("90'+3'", true, EventKind.OWN_GOAL, "Marcos Senesi"), m.events[3])
        assertEquals(m, Match.fromJson(m.toJson())) // survives the cache
    }

    @Test fun parseAssists() {
        // Assists only count by someone on a team sheet, so the assisters are on them.
        val named = mapOf("Home 8" to "Martin Ødegaard", "Away 7" to "Christos Tzolis")
        fun roster(side: String, assister: Int = 0) = (1..11).joinToString(",", "[", "]") { n ->
            """{"starter":true,"jersey":"$n","athlete":{"displayName":"${named["$side $n"] ?: "$side $n"}"},"position":{"abbreviation":"CM"},""" +
                """"stats":[{"name":"totalGoals","value":0.0},{"name":"goalAssists","abbreviation":"A","value":${if (n == assister) "2.0" else "0.0"}}]}"""
        }
        val json = """{
          "rosters":[{"homeAway":"home","roster":${roster("Home", 8)}},{"homeAway":"away","roster":${roster("Away")}}],
          "keyEvents":[
            {"type":{"text":"Goal"},"scoringPlay":true,"clock":{"displayValue":"12'"},
             "text":"Goal! Arsenal 1, Bournemouth 0. Bukayo Saka (Arsenal) left footed shot from the centre of the box. Assisted by Martin Ødegaard with a through ball.",
             "participants":[{"athlete":{"displayName":"Bukayo Saka"}},{"athlete":{"displayName":"Martin Ødegaard"}}]},
            {"type":{"text":"Goal - Header"},"scoringPlay":true,"clock":{"displayValue":"32'"},
             "text":"Goal! Arsenal 1, Bournemouth 1. James Hill (Bournemouth) header from very close range. Assisted by Christos Tzolis.",
             "participants":[{"athlete":{"displayName":"James Hill"}},{"athlete":{"displayName":"Christos Tzolis"}}]},
            {"type":{"text":"Penalty - Scored"},"scoringPlay":true,"clock":{"displayValue":"52'"},
             "text":"Goal! Arsenal 2, Bournemouth 1. Martin Ødegaard (Arsenal) converts the penalty.",
             "participants":[{"athlete":{"displayName":"Martin Ødegaard"}},{"athlete":{"displayName":"Ben White"}}]},
            {"type":{"text":"Own Goal"},"scoringPlay":true,"clock":{"displayValue":"80'"},
             "text":"Own Goal by Marcos Senesi, Bournemouth. Assisted by Declan Rice.",
             "participants":[{"athlete":{"displayName":"Marcos Senesi"}}]},
            {"type":{"text":"Yellow Card"},"clock":{"displayValue":"60'"},"text":"Declan Rice (Arsenal) is shown the yellow card.",
             "participants":[{"athlete":{"displayName":"Declan Rice"}}]}]}"""
        val l = TeamSheets.parse(json)!!
        assertEquals(2, l.home.starters.first { it.number == "8" }.assists)
        assertEquals(0, l.away.starters.first().assists)
        assertEquals(listOf(Assist("12'", "Bukayo Saka", "Martin Ødegaard"), Assist("32'", "James Hill", "Christos Tzolis")), l.assists)

        val events = listOf(
            MatchEvent("12'", true, EventKind.GOAL, "B. Saka"),
            MatchEvent("32'", false, EventKind.GOAL, "J. Hill"),
            MatchEvent("52'", true, EventKind.PENALTY, "M. Ødegaard"),
        )
        assertEquals("Martin Ødegaard", assistFor(events[0], events, l.assists)?.by)
        assertEquals("Christos Tzolis", assistFor(events[1], events, l.assists)?.by)
        assertNull(assistFor(events[2], events, l.assists))
        // A minute that doesn't line up still finds the scorer's one assisted goal.
        val other = listOf(MatchEvent("11'", true, EventKind.GOAL, "B. Saka"))
        assertEquals("Martin Ødegaard", assistFor(other[0], other, l.assists)?.by)
        // No key events: no assists, line-ups still parse.
        assertEquals(emptyList<Assist>(), TeamSheets.assists(org.json.JSONObject("{}")))
    }

    @Test fun findsEspnTwinOfFootballDataMatch() {
        val fd = m(t("fd:354", "Crystal Palace FC"), t("fd:66", "Manchester United FC"), id = "fd:1").copy(kickoff = 1_000_000_000L)
        val espn = m(t("384", "Crystal Palace"), t("360", "Manchester United"), id = "740001").copy(kickoff = 1_000_000_000L)
        val other = m(t("359", "Arsenal"), t("363", "Chelsea"), id = "740002").copy(kickoff = 1_000_000_000L)
        val later = m(t("384", "Crystal Palace"), t("360", "Manchester United"), id = "740003").copy(kickoff = 1_000_000_000L + 30 * 86_400_000L)
        assertEquals("740001", TeamSheets.pick(fd, listOf(other, later, espn))?.id)
        assertNull(TeamSheets.pick(fd, listOf(other, later)))
        assertEquals("740002", TeamSheets.pick(other, listOf(espn, other))?.id)
    }

    @Test fun pitchRows() {
        fun p(n: String, pos: String) = Player(n, n, TeamSheets.line(pos), starter = true, pos = pos)
        val xi = listOf(p("9", "CF"), p("1", "G"), p("2", "RB"), p("5", "CD-L"), p("3", "LB"), p("4", "CD-R"),
            p("6", "DM"), p("8", "DM"), p("11", "AM-L"), p("10", "AM"), p("7", "AM-R"))
        val rows = TeamSheets.rows(xi).map { r -> r.map { it.name } }
        assertEquals(listOf(listOf("1"), listOf("3", "5", "4", "2"), listOf("6", "8"), listOf("11", "10", "7"), listOf("9")), rows)
        assertEquals("van Dijk", Player("Virgil van Dijk", "4", "DF", true).surname)
        assertEquals("Tzolakis", Player("Konstantinos Tzolakis", "19", "GK", true, short = "K. Tzolakis").surname)
        assertEquals("Koke", Player("Koke", "6", "MF", true).surname)
    }

    @Test fun teamSheets() {
        fun p(name: String, n: String, pos: String, starter: Boolean, place: Int = 0, on: Boolean = false, off: Boolean = false) =
            """{"starter":$starter,"jersey":"$n","subbedIn":$on,"subbedOut":$off,"formationPlace":"$place",
               "athlete":{"displayName":"$name"},"position":{"abbreviation":"$pos"}}"""
        val eleven = { pre: String -> listOf(
            p("$pre Striker", "9", "F", true, 9), p("$pre Keeper", "1", "G", true, 1, off = false),
            p("$pre Left Back", "3", "LB", true, 3), p("$pre Centre Back", "5", "CD-L", true, 5),
            p("$pre Other Back", "6", "CD-R", true, 6), p("$pre Right Back", "2", "RB", true, 2),
            p("$pre Holder", "4", "DM", true, 4), p("$pre Ten", "10", "AM", true, 10, off = true),
            p("$pre Eight", "8", "CM-R", true, 8), p("$pre Winger", "7", "RW", true, 7), p("$pre Left Mid", "11", "LM", true, 11),
            p("$pre Unused", "13", "G", false), p("$pre Super Sub", "20", "F", false, on = true),
        ).joinToString(",") }
        val json = """{"rosters":[{"homeAway":"home","roster":[${eleven("Home")}]},{"homeAway":"away","roster":[${eleven("Away")}]}]}"""
        val l = assertNotNullAnd(TeamSheets.parse(json))
        assertEquals(11, l.home.starters.size)
        assertEquals(listOf("GK", "DF", "DF", "DF", "DF", "MF", "MF", "MF", "MF", "FW", "FW"), l.home.starters.map { it.line })
        assertEquals("Home Keeper", l.home.starters.first().name)
        assertEquals("Home Super Sub", l.home.bench.first().name) // came on, so first on the bench
        assertTrue(l.away.starters.first { it.name == "Away Ten" }.wentOff)
        // Kit colours come from the box score's teams, by side.
        val withBox = json.dropLast(1) + ""","boxscore":{"teams":[{"homeAway":"away","team":{"color":"da020e","alternateColor":"4169E1"}},
            {"homeAway":"home","team":{"color":"0202fb","alternateColor":"000000"}}]}}"""
        val k = assertNotNullAnd(TeamSheets.parse(withBox))
        assertEquals("0202fb", k.home.color)
        assertEquals("4169E1", k.away.alt)
        assertNull(TeamSheets.parse("""{"rosters":[]}"""))
        assertTrue(sameName("K. Havertz", "Kai Havertz"))
        assertTrue(!sameName("K. Havertz", "Kai Rice"))
    }

    private fun <T> assertNotNullAnd(x: T?): T { assertNotNull(x); return x!! }

    @Test fun sameKickoffKeepsItsOrder() {
        val k = System.currentTimeMillis()
        val a = Match("9", Comps.EPL, "Premier League", k, liverpool, atletico)
        val b = Match("1", Comps.EPL, "Premier League", k, manUtd, spurs)
        val c = Match("5", Comps.LALIGA, "LaLiga", k, como, genoa)
        val d = Match("2", Comps.EPL, "Premier League", k - 1, inter, como)
        val want = listOf(d, a, b, c)
        assertEquals(want, listOf(c, b, a, d).sortedWith(Match.ORDER))
        assertEquals(want, listOf(a, d, c, b).sortedWith(Match.ORDER))
    }

    @Test fun parseFootballData() {
        val json = """
            {"matches":[{"id":1,"utcDate":"2026-11-29T16:30:00Z","status":"TIMED","stage":"REGULAR_SEASON",
              "competition":{"code":"PL","name":"Premier League"},
              "homeTeam":{"id":66,"name":"Manchester United FC","shortName":"Man United","tla":"MUN","crest":"c"},
              "awayTeam":{"id":73,"name":"Tottenham Hotspur FC","shortName":"Tottenham","tla":"TOT","crest":"c"}}]}
        """.trimIndent()
        val x = FootballData.parse(json).single()
        assertEquals(Comps.EPL, x.comp)
        assertEquals("man united", x.home.key)
        assertEquals(listOf(Reason.BigMatch), Rules.reasons(x, cfg))
    }

    @Test fun elo() {
        val csv = "Rank,Club,Country,Level,Elo,From,To\n1,Liverpool,ENG,1,2010.5,x,y\n2,Man City,ENG,1,1990,x,y\nNone,Atletico,ESP,1,1900,x,y\n"
        val r = Elo.parse(csv)
        assertEquals(1, Elo.rankOf(liverpool, r))
        assertEquals(3, Elo.rankOf(atletico, r))
        assertNull(Elo.rankOf(como, r))
    }

    @Test fun versions() {
        assertTrue(dev.savar.kit.Updates.newer("0.1.10", "0.1.9"))
        assertTrue(dev.savar.kit.Updates.newer("v1.0.0", "0.9.99"))
        assertTrue(!dev.savar.kit.Updates.newer("0.1.1", "0.1.1"))
        assertTrue(!dev.savar.kit.Updates.newer("0.1.0", "0.1.1"))
    }

    @Test fun search() {
        val pool = listOf(liverpool, atletico, inter, manUtd, spurs, portugal, spain)
        assertEquals("Manchester United", searchTeams(pool, "man u").first().name)
        assertEquals("Atlético Madrid", searchTeams(pool, "atletico").first().name)
        assertEquals("Tottenham Hotspur", searchTeams(pool, "spurs").first().name)
    }

    @Test fun monthsAndDays() {
        val from = LocalDate.of(2026, 12, 11)
        val to = LocalDate.of(2027, 1, 1)
        assertEquals(listOf("202612", "202701"), Espn.months(from, to))
        assertEquals((11..31).map { "202612$it" }, Espn.days("202612", from, to))
        assertEquals(listOf("20270101"), Espn.days("202701", from, to))
    }

    // ---- league tables (Serie A on Dec 18, 2026, and how 2025-26 ended)

    private fun row(id: String, name: String, rank: Int, pts: Int, played: Int = 15) = TableRow(id, Names.canonical(name), name, rank, pts, played)
    private val serieA = LeagueTable(
        Comps.SERIE_A, 2026,
        listOf(
            row("112", "Lazio", 1, 39), row("110", "Internazionale", 2, 34), row("103", "AC Milan", 3, 34),
            row("104", "AS Roma", 4, 33), row("2572", "Como", 5, 32), row("4057", "Frosinone", 6, 27),
            row("111", "Juventus", 7, 24), row("107", "Bologna", 8, 22), row("3263", "Genoa", 15, 14),
        ),
        2025,
        listOf(
            row("110", "Internazionale", 1, 87, 38), row("114", "Napoli", 2, 76, 38), row("104", "AS Roma", 3, 73, 38),
            row("2572", "Como", 4, 71, 38), row("103", "AC Milan", 5, 70, 38), row("111", "Juventus", 6, 69, 38),
            row("107", "Bologna", 8, 56, 38), row("112", "Lazio", 9, 54, 38), row("3263", "Genoa", 16, 41, 38),
        ) + (10..20).filter { it != 16 }.map { row("x$it", "Club $it", it, 50 - it, 38) }, // the rest of a 20-club table
    )
    private val lazio = t("112", "Lazio")
    private val roma = t("104", "AS Roma")
    private val juve = t("111", "Juventus")
    private val milan = t("103", "AC Milan")
    private val frosinone = t("4057", "Frosinone")
    private val bologna = t("107", "Bologna")
    private val tables = cfg.copy(tables = mapOf(Comps.SERIE_A to serieA))

    @Test fun juveRomaIsBig_romaInTopFour() {
        assertEquals(listOf(Reason.BigMatch), Rules.reasons(m(juve, roma, Comps.SERIE_A), tables))
        // Without the table rule Roma isn't big, as before.
        assertTrue(Rules.reasons(m(juve, roma, Comps.SERIE_A), tables.copy(tableOn = false, inFormOn = false)).isEmpty())
    }

    @Test fun sixPointerByPoints() {
        // Roma 4th on 33 v Como 5th on 32.
        assertEquals(Reason.SixPointer(4, 5), Rules.reasons(m(roma, como, Comps.SERIE_A), tables).first())
        // Lazio 1st on 39 v Como on 32: both in the race but 7 points apart, and Como isn't big or in form.
        assertTrue(Rules.reasons(m(lazio, como, Comps.SERIE_A), tables.copy(inFormOn = false)).isEmpty())
        // A six-pointer is a league match: the same clubs in a cup don't count as one.
        assertNull(Rules.sixPointer(m(roma, como, Comps.COPPA_ITALIA), tables))
        assertTrue(Rules.reasons(m(roma, como, Comps.SERIE_A), tables.copy(tableOn = false, inFormOn = false)).isEmpty())
    }

    @Test fun premierLeagueRace() {
        val names = listOf("Arsenal", "Manchester City", "C", "D", "E", "F", "G", "H", "I", "J", "K", "L")
        val pts = listOf(34, 28, 27, 26, 25, 25, 25, 25, 24, 23, 19, 15)
        val pl = LeagueTable(Comps.EPL, 2026, names.mapIndexed { i, n -> row("pl$i", n, i + 1, pts[i]) })
        val c = cfg.copy(tables = mapOf(Comps.EPL to pl), inFormOn = false, bigTeams = emptyList())
        fun team(i: Int) = t("pl$i", names[i])
        // 5th v 8th, both on 25.
        assertEquals(listOf(Reason.SixPointer(5, 8)), Rules.reasons(m(team(4), team(7)), c))
        // Arsenal v 10th: 11 points apart.
        assertNull(Rules.sixPointer(m(team(0), team(9)), c))
        // 10th on 23 is still in the race (4th on 26), 11th on 19 isn't.
        assertNotNull(Rules.sixPointer(m(team(9), team(8)), c))
        assertNull(Rules.sixPointer(m(team(10), team(9)), c))
    }

    @Test fun inFormClubs() {
        // Lazio 1st, 9th last season; Frosinone 6th, came up.
        assertEquals(Reason.InForm(lazio, 1), Rules.inForm(m(lazio, frosinone, Comps.SERIE_A), tables))
        assertEquals(Reason.InForm(frosinone, 6), Rules.inForm(m(frosinone, juve, Comps.SERIE_A), tables))
        // In form v a club in the top-4 race counts too: Lazio v Como.
        assertEquals(Reason.InForm(lazio, 1), Rules.reasons(m(lazio, como, Comps.SERIE_A), tables).first())
        // Milan are 3rd but were 5th: not a surprise.
        assertNull(Rules.inForm(m(milan, bologna, Comps.SERIE_A), tables))
        // An in-form club against nobody special doesn't count.
        assertNull(Rules.inForm(m(frosinone, genoa, Comps.SERIE_A), tables))
        // Any competition: Lazio v Liverpool in the Champions League.
        assertEquals(Reason.InForm(lazio, 1), Rules.inForm(m(lazio, liverpool, Comps.UCL), tables))
        assertNull(Rules.inForm(m(lazio, frosinone, Comps.SERIE_A), tables.copy(inFormOn = false)))
    }

    @Test fun tooEarlyInTheSeason() {
        val early = serieA.copy(rows = serieA.rows.map { it.copy(played = 3) })
        val c = cfg.copy(tables = mapOf(Comps.SERIE_A to early))
        assertTrue(Rules.reasons(m(roma, como, Comps.SERIE_A), c).isEmpty())
        assertTrue(Rules.reasons(m(juve, roma, Comps.SERIE_A), c).isEmpty())
    }

    @Test fun bigGamesOnlyFollowIncludesSixPointers() {
        val c = tables.copy(follows = listOf(Follow(como, FollowMode.BIG)), bigMatchesOn = false, inFormOn = false)
        assertEquals(Reason.BigGame(como), Rules.reasons(m(roma, como, Comps.SERIE_A), c).first())
        assertTrue(Rules.reasons(m(como, genoa, Comps.SERIE_A), c).isEmpty())
    }

    @Test fun standingsParse() {
        val json = """{"children":[{"name":"2026-2027 Italian Serie A","standings":{"season":2026,"entries":[
            {"team":{"id":"104","displayName":"AS Roma"},"stats":[{"name":"gamesPlayed","value":15},{"name":"points","value":33},{"name":"rank","value":4}]},
            {"team":{"id":"112","displayName":"Lazio"},"stats":[{"name":"gamesPlayed","value":15},{"name":"points","value":39},{"name":"rank","value":1}]}
        ]}}]}"""
        val (season, rows) = Tables.parse(json)
        assertEquals(2026, season)
        assertEquals(listOf("112", "104"), rows.map { it.teamId })
        assertEquals(33, rows[1].points)
        assertEquals(Names.canonical("AS Roma"), rows[1].key)
        val back = LeagueTable.fromJson(serieA.toJson())
        assertEquals(serieA, back)
    }

    @Test fun benchHasNoLine() {
        assertEquals("", TeamSheets.line("SUB"))
        assertEquals("DF", TeamSheets.line("LB"))
        assertEquals("DF", TeamSheets.line("CD-L"))
    }
}
