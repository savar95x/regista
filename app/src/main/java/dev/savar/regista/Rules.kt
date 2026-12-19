package dev.savar.regista

/** Why a match is in Up next. The first reason is the one shown. */
sealed interface Reason {
    val label: String

    data class Following(val team: Team) : Reason {
        override val label get() = "Following ${team.short}"
    }

    /** The match is in a league followed as a whole. */
    data class League(val slug: String, val name: String) : Reason {
        override val label get() = "Following $name"
    }

    data class BigGame(val team: Team) : Reason {
        override val label get() = "Big game for ${team.short}"
    }

    data class Derby(val name: String) : Reason {
        override val label get() = name
    }

    data class Knockout(val text: String) : Reason {
        override val label get() = text
    }

    data object BigMatch : Reason {
        override val label get() = "Big match"
    }

    /** Two clubs close together in the fight for the top 4 of their league ([Rules.sixPointer]). */
    data class SixPointer(val homeRank: Int, val awayRank: Int) : Reason {
        override val label get() = "Six-pointer · ${ordinal(homeRank)} v ${ordinal(awayRank)}"
    }

    /** A club well above last season's finish, against a big, in-form or top-4-chasing club ([Rules.inForm]). */
    data class InForm(val team: Team, val rank: Int) : Reason {
        override val label get() = "${team.short} in form · ${ordinal(rank)}"
    }
}

/** Everything the rules need, gathered from [Store] (kept plain so it can be unit-tested). */
data class RuleConfig(
    val follows: List<Follow> = emptyList(),
    val leagues: Set<String> = emptySet(),
    val bigTeams: List<Team> = Rules.defaultBigTeams,
    val bigMatchesOn: Boolean = true,
    val derbiesOn: Boolean = true,
    val knockoutsOn: Boolean = true,
    val eloTopN: Int = 20,
    val eloRanks: Map<String, Int> = emptyMap(),
    val nationTopN: Int = 0,
    val nationRanks: Map<String, Int> = emptyMap(),
    val muted: Set<String> = emptySet(),
    /** Six-pointers, and the top 4 of each big league counting as big. */
    val tableOn: Boolean = true,
    /** Matches of clubs well above last season's finish. */
    val inFormOn: Boolean = true,
    val tables: Map<String, LeagueTable> = emptyMap(),
) {
    internal val spots: Tables.Index by lazy { Tables.Index(tables) }
    internal val bigKeys: Set<String> by lazy { bigTeams.mapTo(HashSet()) { it.key } }
    internal val bigIds: Set<String> by lazy { bigTeams.mapNotNullTo(HashSet()) { it.id.ifEmpty { null } } }
    internal val followById: Map<String, Follow> by lazy { follows.filter { it.team.id.isNotEmpty() }.associateBy { it.team.id } }
    internal val followByKey: Map<String, Follow> by lazy { follows.associateBy { it.team.key } }
}

object Rules {

    /** The built-in "always big" list. Editable in the app; matched by name so it works with any source. */
    val defaultBigTeams: List<Team> = listOf(
        "Real Madrid", "Barcelona", "Atlético Madrid", "Manchester United", "Manchester City", "Liverpool",
        "Arsenal", "Chelsea", "Tottenham Hotspur", "Bayern Munich", "Borussia Dortmund", "Paris Saint-Germain",
        "Juventus", "Internazionale", "AC Milan", "Napoli", "Benfica", "FC Porto", "Ajax",
    ).map { Team(id = "", name = it, short = shortOf(it)) } + listOf(
        "Spain", "France", "England", "Argentina", "Brazil", "Portugal", "Germany", "Netherlands", "Italy",
        "Belgium", "Croatia", "Uruguay",
    ).map { Team(id = "", name = it, nation = true) }

    private fun shortOf(name: String) = when (name) {
        "Atlético Madrid" -> "Atlético"
        "Manchester United" -> "Man United"
        "Manchester City" -> "Man City"
        "Tottenham Hotspur" -> "Spurs"
        "Bayern Munich" -> "Bayern"
        "Borussia Dortmund" -> "Dortmund"
        "Paris Saint-Germain" -> "PSG"
        "Internazionale" -> "Inter"
        "AC Milan" -> "Milan"
        "FC Porto" -> "Porto"
        else -> name
    }

    /** Rivalries that are always worth a reminder, by canonical names. */
    private val DERBIES: List<Triple<String, String, String>> = listOf(
        Triple("Real Madrid", "Barcelona", "El Clásico"),
        Triple("Real Madrid", "Atlético Madrid", "Madrid derby"),
        Triple("Manchester United", "Manchester City", "Manchester derby"),
        Triple("Manchester United", "Liverpool", "North West derby"),
        Triple("Liverpool", "Everton", "Merseyside derby"),
        Triple("Arsenal", "Tottenham Hotspur", "North London derby"),
        Triple("Internazionale", "AC Milan", "Derby della Madonnina"),
        Triple("Juventus", "Internazionale", "Derby d'Italia"),
        Triple("Roma", "Lazio", "Derby della Capitale"),
        Triple("Borussia Dortmund", "Bayern Munich", "Der Klassiker"),
        Triple("Paris Saint-Germain", "Marseille", "Le Classique"),
        Triple("Benfica", "FC Porto", "O Clássico"),
        Triple("Benfica", "Sporting CP", "Lisbon derby"),
        Triple("Ajax", "Feyenoord", "De Klassieker"),
        Triple("Sevilla", "Real Betis", "Seville derby"),
        Triple("Celtic", "Rangers", "Old Firm"),
        Triple("Argentina", "Brazil", "Superclásico de las Américas"),
        Triple("Spain", "Portugal", "Iberian derby"),
        Triple("England", "Germany", "England v Germany"),
        Triple("Germany", "Netherlands", "Germany v Netherlands"),
    ).map { (a, b, n) -> Triple(Names.canonical(a), Names.canonical(b), n) }

    fun derbyName(m: Match): String? {
        val h = m.home.key
        val a = m.away.key
        return DERBIES.firstOrNull { (x, y, _) -> (h == x && a == y) || (h == y && a == x) }?.third
    }

    /** How deep a knockout must be before it's big on its own, per competition. Absent = never on its own. */
    private val KNOCKOUT_MIN = mapOf(
        Comps.UCL to 2, Comps.UEL to 3, Comps.UECL to 4, Comps.SUPER_CUP to 0,
        Comps.WORLD_CUP to 1, Comps.EURO to 2, Comps.COPA_AMERICA to 3, Comps.NATIONS to 3,
        Comps.CLUB_WC to 2,
        Comps.FA_CUP to 4, Comps.LEAGUE_CUP to 4, Comps.COPA_DEL_REY to 4, Comps.COPPA_ITALIA to 4,
        Comps.DFB_POKAL to 4, Comps.COUPE_DE_FRANCE to 4,
    )

    fun knockoutLabel(m: Match): String? {
        val min = KNOCKOUT_MIN[m.comp] ?: return null
        if (m.comp == Comps.SUPER_CUP) return m.compName
        if (m.stageRank < maxOf(min, 1)) return null
        val stage = when (m.stageRank) {
            4 -> "final"
            3 -> "semi-final"
            2 -> "quarter-final"
            else -> "last 16"
        }
        return "${Comps.shortName(m.comp, m.compName)} $stage"
    }

    fun isBig(t: Team, cfg: RuleConfig): Boolean {
        if (t.id in cfg.bigIds || t.key in cfg.bigKeys) return true
        // In the Champions League places of a big league right now (Roma 4th in Serie A).
        if (cfg.tableOn && cfg.spots.of(t)?.topFour == true) return true
        val (n, ranks) = if (t.nation) cfg.nationTopN to cfg.nationRanks else cfg.eloTopN to cfg.eloRanks
        if (n > 0) {
            val rank = Elo.rankOf(t, ranks)
            if (rank != null && rank <= n) return true
        }
        return false
    }

    /**
     * A league match between two clubs in the fight for the top 4 (in it, or within [Tables.RACE_GAP] points of
     * 4th) that are within [Tables.CLOSE_GAP] points of each other. Goes by points, so it adjusts as the table
     * spreads out. Null when it isn't one.
     */
    fun sixPointer(m: Match, cfg: RuleConfig): Reason.SixPointer? {
        if (!cfg.tableOn || m.comp !in Tables.leagues) return null
        val h = cfg.spots.of(m.home) ?: return null
        val a = cfg.spots.of(m.away) ?: return null
        if (h.league != m.comp || a.league != m.comp) return null
        if (!h.inRace || !a.inRace || kotlin.math.abs(h.points - a.points) > Tables.CLOSE_GAP) return null
        return Reason.SixPointer(h.rank, a.rank)
    }

    /**
     * A club in form (at least [Tables.FORM_CLIMB] places above last season's finish, and in the top
     * [Tables.FORM_MAX_RANK]) playing another in-form club, a big club, or a club in the top-4 race. Any
     * competition. Null when it isn't one.
     */
    fun inForm(m: Match, cfg: RuleConfig): Reason.InForm? {
        if (!cfg.inFormOn) return null
        val h = cfg.spots.of(m.home)
        val a = cfg.spots.of(m.away)
        fun worthy(t: Team, s: Spot?) = s?.inForm == true || s?.inRace == true || isBig(t, cfg)
        val pick = when {
            h?.inForm == true && worthy(m.away, a) -> m.home to h
            a?.inForm == true && worthy(m.home, h) -> m.away to a
            else -> return null
        }
        return Reason.InForm(pick.first, pick.second.rank)
    }

    /**
     * Reasons this match is in Up next, most specific first. Empty = not relevant. Muting is handled by callers.
     * Finished matches only count with [finished] (Results), so they leave Up next once they're over.
     */
    fun reasons(m: Match, cfg: RuleConfig, finished: Boolean = false): List<Reason> {
        if (m.status == Status.CANCELLED || (m.status == Status.FINISHED && !finished)) return emptyList()
        val out = ArrayList<Reason>(3)
        val derby = if (cfg.derbiesOn) derbyName(m) else null
        val knockout = if (cfg.knockoutsOn) knockoutLabel(m) else null
        val bothBig = isBig(m.home, cfg) && isBig(m.away, cfg)
        val six = sixPointer(m, cfg)
        val form = inForm(m, cfg)

        for (side in listOf(m.home, m.away)) {
            val f = cfg.followById[side.id] ?: cfg.followByKey[side.key] ?: continue
            val opponent = if (side === m.home) m.away else m.home
            when (f.mode) {
                FollowMode.ALL -> out += Reason.Following(f.team)
                FollowMode.BIG -> if (isBig(opponent, cfg) || derby != null || knockout != null || six != null || form != null) out += Reason.BigGame(f.team)
            }
        }
        if (m.comp in cfg.leagues && out.none { it is Reason.Following }) {
            out.add(0, Reason.League(m.comp, Comps.shortName(m.comp, m.compName)))
        }
        if (cfg.bigMatchesOn || out.isNotEmpty()) {
            if (derby != null) out += Reason.Derby(derby)
            if (knockout != null) out += Reason.Knockout(knockout)
        }
        // Most specific first: a six-pointer or an in-form club says more than "Big match".
        if (six != null) out += six
        if (form != null) out += form
        if (cfg.bigMatchesOn && bothBig && derby == null && knockout == null) out += Reason.BigMatch
        // A derby or knockout alone only counts when big matches are on; with them off it's just a label.
        if (!cfg.bigMatchesOn && out.none { it is Reason.Following || it is Reason.League || it is Reason.BigGame || it is Reason.SixPointer || it is Reason.InForm }) return emptyList()
        return out
    }

    fun relevant(matches: List<Match>, cfg: RuleConfig, finished: Boolean = false): List<Pair<Match, List<Reason>>> =
        matches.mapNotNull { m -> reasons(m, cfg, finished).takeIf { it.isNotEmpty() }?.let { m to it } }
            .sortedWith(compareBy(Match.ORDER) { it.first })
}
