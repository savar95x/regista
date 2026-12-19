package dev.savar.regista

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/** One club's line in a league table. [key] is [Names.canonical] of its name, so football-data.org fixtures find it too. */
data class TableRow(val teamId: String, val key: String, val name: String, val rank: Int, val points: Int, val played: Int) {
    fun toJson(): JSONObject = JSONObject().put("id", teamId).put("key", key).put("name", name).put("rank", rank)
        .put("points", points).put("played", played)

    companion object {
        fun fromJson(o: JSONObject) = TableRow(
            o.optString("id"), o.optString("key"), o.optString("name"), o.optInt("rank"), o.optInt("points"), o.optInt("played"),
        )
    }
}

/**
 * A league's table this season ([rows], best first) and how last season ended ([last], empty if unknown). [season]
 * is ESPN's year the season starts in (2026 = 2026-27).
 */
data class LeagueTable(val slug: String, val season: Int, val rows: List<TableRow>, val lastSeason: Int = 0, val last: List<TableRow> = emptyList()) {
    fun toJson(): JSONObject = JSONObject().put("slug", slug).put("season", season).put("lastSeason", lastSeason)
        .put("rows", JSONArray().also { a -> rows.forEach { a.put(it.toJson()) } })
        .put("last", JSONArray().also { a -> last.forEach { a.put(it.toJson()) } })

    companion object {
        fun fromJson(o: JSONObject) = LeagueTable(
            o.optString("slug"), o.optInt("season"), o.optJSONArray("rows").mapObjects(TableRow::fromJson),
            o.optInt("lastSeason"), o.optJSONArray("last").mapObjects(TableRow::fromJson),
        )
    }
}

/**
 * Where a club stands this season, worked out from its league's [LeagueTable]. Used by the six-pointer, top-4 and
 * in-form rules in [Rules].
 */
data class Spot(
    val league: String,
    val rank: Int,
    val points: Int,
    val played: Int,
    /** Points of the club in 4th place. */
    val fourth: Int,
    /** Last season's finish; [size] + 1 for a club that came up; null when last season's table isn't known. */
    val lastRank: Int?,
    val size: Int,
) {
    /** Too early in the season for the table to mean much. */
    val settled get() = played >= Tables.MIN_PLAYED
    /** In the Champions League places. */
    val topFour get() = settled && rank <= 4
    /** In the fight for the top 4: in it, or within [Tables.RACE_GAP] points of 4th. */
    val inRace get() = settled && (rank <= 4 || points >= fourth - Tables.RACE_GAP)
    /** Well above where it finished last season, and in the top part of the table. */
    val inForm get() = settled && lastRank != null && rank <= Tables.FORM_MAX_RANK && lastRank - rank >= Tables.FORM_CLIMB
}

/** ESPN league tables for the big five leagues: this season's (every few hours) and last season's (once a season). */
object Tables {
    private const val BASE = "https://site.api.espn.com/apis/v2/sports/soccer"

    /** The leagues whose tables are read. */
    val leagues = listOf(Comps.EPL, Comps.LALIGA, Comps.SERIE_A, Comps.BUNDESLIGA, Comps.LIGUE_1)

    /** Games a club must have played before the table counts (the first weeks are noise). */
    const val MIN_PLAYED = 6
    /** "In the race": within this many points of 4th. */
    const val RACE_GAP = 3
    /** A six-pointer: two clubs in the race within this many points of each other. */
    const val CLOSE_GAP = 3
    /** In form: at least this many places above last season's finish… */
    const val FORM_CLIMB = 5
    /** …and no lower than this now. */
    const val FORM_MAX_RANK = 8

    /** Parses one standings response: (season, rows best first). Public for the unit tests. */
    fun parse(json: String): Pair<Int, List<TableRow>> {
        val root = JSONObject(json)
        val group = root.optJSONArray("children")?.optJSONObject(0)
        val standings = group?.optJSONObject("standings") ?: root.optJSONObject("standings")
        val season = standings?.optInt("season", 0)?.takeIf { it > 0 }
            ?: root.optJSONObject("season")?.optInt("year", 0)
            ?: 0
        val entries = standings?.optJSONArray("entries").mapObjects { e ->
            val t = e.optJSONObject("team") ?: return@mapObjects null
            val name = t.optString("displayName").ifBlank { t.optString("name") }.ifBlank { return@mapObjects null }
            val stats = HashMap<String, Double>()
            val arr = e.optJSONArray("stats")
            for (i in 0 until (arr?.length() ?: 0)) {
                val s = arr?.optJSONObject(i) ?: continue
                val n = s.optString("name").ifBlank { s.optString("type") }
                if (n.isNotBlank() && s.has("value") && !s.isNull("value")) stats[n] = s.optDouble("value")
            }
            TableRow(
                teamId = t.optString("id"),
                key = Names.canonical(name),
                name = name,
                rank = stats["rank"]?.toInt() ?: 0,
                points = stats["points"]?.toInt() ?: return@mapObjects null,
                played = stats["gamesPlayed"]?.toInt() ?: 0,
            )
        }
        // Sort by ESPN's rank where it gives one, else by points; then number 1..n.
        val sorted = entries.sortedWith(compareBy<TableRow> { if (it.rank > 0) it.rank else Int.MAX_VALUE }.thenByDescending { it.points })
        return season to sorted.mapIndexed { i, r -> if (r.rank > 0) r else r.copy(rank = i + 1) }
    }

    /**
     * Fresh tables for [leagues]. Last season's table is reused from [old] when it's for the right year, so it's
     * only fetched once a season. A league that fails keeps its old table.
     */
    suspend fun fetch(old: Map<String, LeagueTable>): Map<String, LeagueTable> = withContext(Dispatchers.IO) {
        coroutineScope {
            leagues.map { slug ->
                async {
                    runCatching {
                        val (season, rows) = parse(Http.get("$BASE/$slug/standings"))
                        if (rows.size < 10) error("short table")
                        val prev = old[slug]
                        val lastSeason = season - 1
                        val last = if (prev != null && prev.lastSeason == lastSeason && prev.last.isNotEmpty()) prev.last
                        else if (season > 0) runCatching { parse(Http.get("$BASE/$slug/standings?season=$lastSeason")).second }
                            .getOrDefault(emptyList()).takeIf { it.size >= 10 }.orEmpty()
                        else emptyList()
                        slug to LeagueTable(slug, season, rows, if (last.isEmpty()) 0 else lastSeason, last)
                    }.getOrNull() ?: old[slug]?.let { slug to it }
                }
            }.awaitAll().filterNotNull().toMap()
        }
    }

    /** Every club's [Spot], by ESPN id and by canonical name. */
    class Index(tables: Map<String, LeagueTable>) {
        private val byId = HashMap<String, Spot>()
        private val byKey = HashMap<String, Spot>()

        init {
            for (t in tables.values) {
                if (t.rows.isEmpty()) continue
                val fourth = t.rows.getOrNull(3)?.points ?: continue
                val lastById = t.last.associate { it.teamId to it.rank }
                val lastByKey = t.last.associate { it.key to it.rank }
                for (r in t.rows) {
                    val lastRank = when {
                        t.last.isEmpty() -> null
                        else -> lastById[r.teamId] ?: lastByKey[r.key] ?: (t.last.size + 1)
                    }
                    val spot = Spot(t.slug, r.rank, r.points, r.played, fourth, lastRank, t.rows.size)
                    if (r.teamId.isNotEmpty()) byId[r.teamId] = spot
                    byKey.putIfAbsent(r.key, spot)
                }
            }
        }

        fun of(t: Team): Spot? = if (t.nation) null else byId[t.id] ?: byKey[t.key]
        val isEmpty get() = byId.isEmpty() && byKey.isEmpty()
    }
}

fun ordinal(n: Int): String {
    val suffix = if (n % 100 in 11..13) "th" else when (n % 10) { 1 -> "st"; 2 -> "nd"; 3 -> "rd"; else -> "th" }
    return "$n$suffix"
}
