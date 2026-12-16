package dev.savar.regista

import androidx.compose.runtime.mutableStateMapOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** One player on a team sheet. [line] is GK / DF / MF / FW (from ESPN's position code), blank if unknown. */
data class Player(
    val name: String,
    val number: String,
    val line: String,
    val starter: Boolean,
    val cameOn: Boolean = false,
    val wentOff: Boolean = false,
    /** ESPN's formation slot (1 = goalkeeper … 11): the order within a line. */
    val place: Int = 99,
)

data class Lineup(val starters: List<Player>, val bench: List<Player>)

/** Both team sheets of a match. */
data class Lineups(val home: Lineup, val away: Lineup)

/**
 * Team sheets from ESPN's match summary (`…/{competition}/summary?event={id}`), fetched when a match page opens
 * and kept in memory for the session. ESPN lists them once they're announced (about an hour before kick-off) and
 * keeps them after the match. football-data.org's free tier has none, so its matches ("fd:" ids) are looked up
 * on ESPN by date and teams first.
 */
object TeamSheets {
    private const val BASE = "https://site.api.espn.com/apis/site/v2/sports/soccer"

    sealed interface State {
        data object Loading : State
        data class Ready(val lineups: Lineups) : State
        /** Not announced yet, or ESPN has none for this match. */
        data object None : State
        data object Failed : State
    }

    /** By match id. Compose state, so pages update when a fetch lands. */
    val state = mutableStateMapOf<String, State>()

    /** Screenshots: never touch the network. */
    @Volatile var offline = false

    /**
     * Goals and red cards found on opening a match whose synced copy has none: a result synced before scorers
     * were kept, or a football-data.org match (looked up on ESPN by date and teams). By match id.
     */
    val events = mutableStateMapOf<String, List<MatchEvent>>()

    /** ESPN covers the competition: every ESPN match, and football-data.org matches in a competition ESPN has. */
    fun available(m: Match) = !m.comp.startsWith("fd.")

    suspend fun load(m: Match, force: Boolean = false) {
        if (!available(m) || offline) return
        val now = state[m.id]
        // Keep what we have, unless it's an empty answer for a match that hasn't started (sheets come out later).
        if (!force && (now is State.Ready || now is State.Loading || (now == State.None && m.status == Status.FINISHED))) return
        if (now !is State.Ready) state[m.id] = State.Loading
        // Leaving the page cancels the fetch: drop the spinner then, or the next visit would wait on it forever.
        val (found, sheets) = try { withContext(Dispatchers.IO) {
            runCatching {
                val fd = m.id.startsWith("fd:")
                // A football-data.org match needs its ESPN twin for an id; a finished ESPN match with no scorers
                // stored gets them from the same scoreboard.
                val twin = when {
                    fd -> find(m)
                    m.status == Status.FINISHED && m.events.isEmpty() -> runCatching { find(m) }.getOrNull()
                    else -> null
                }
                val espnId = if (fd) twin?.id else m.id
                twin to (espnId?.let { parse(Http.get("$BASE/${m.comp}/summary?event=$it")) })
            }.getOrNull()?.let { it.first to (it.second?.let { l -> State.Ready(l) } ?: State.None) } ?: (null to State.Failed)
        } } catch (e: kotlinx.coroutines.CancellationException) {
            if (state[m.id] == State.Loading) state.remove(m.id)
            throw e
        }
        if (found != null && found.events.isNotEmpty() && m.events.isEmpty()) events[m.id] = found.events
        state[m.id] = sheets
    }

    /** ESPN's copy of [m]: its scoreboard from the day before kick-off to the day after, matched by id or teams. */
    private suspend fun find(m: Match): Match? = kotlinx.coroutines.coroutineScope {
        val day = java.time.Instant.ofEpochMilli(m.kickoff).atZone(java.time.ZoneOffset.UTC).toLocalDate()
        val f = java.time.format.DateTimeFormatter.BASIC_ISO_DATE
        // One day at a time (ESPN's days aren't UTC days); a day that fails is skipped, all three failing is a failure.
        // Fetched side by side, so a slow connection waits for one request, not three.
        val days = (-1L..1L).map { day.plusDays(it).format(f) }
            .map { d -> async { runCatching { Espn.parseScoreboard(m.comp, Http.get("$BASE/${m.comp}/scoreboard?dates=$d")) } } }
            .map { it.await() }
        if (days.all { it.isFailure }) throw days.first().exceptionOrNull()!!
        pick(m, days.flatMap { it.getOrDefault(emptyList()) })
    }

    /** Public for the unit tests. Same id, else kick-off within 6 hours and both teams (or failing that one) by name. */
    fun pick(m: Match, list: List<Match>): Match? {
        list.firstOrNull { it.id == m.id }?.let { return it }
        val near = list.filter { kotlin.math.abs(it.kickoff - m.kickoff) < 6 * 3_600_000L }
        return near.firstOrNull { it.home.key == m.home.key && it.away.key == m.away.key }
            ?: near.singleOrNull { it.home.key == m.home.key || it.away.key == m.away.key }
    }

    /** Public for the unit tests. Null when either side has no starting eleven. */
    fun parse(json: String): Lineups? {
        val rosters = JSONObject(json).optJSONArray("rosters").mapObjects { it }
        fun side(home: Boolean): Lineup? {
            val r = rosters.firstOrNull { it.optString("homeAway") == if (home) "home" else "away" }
                ?: rosters.getOrNull(if (home) 0 else 1) ?: return null
            val players = r.optJSONArray("roster").mapObjects { p ->
                val a = p.optJSONObject("athlete") ?: return@mapObjects null
                val name = a.optString("displayName").ifBlank { a.optString("fullName") }.ifBlank { return@mapObjects null }
                val pos = p.optJSONObject("position")?.optString("abbreviation").orEmpty()
                    .ifBlank { a.optJSONObject("position")?.optString("abbreviation").orEmpty() }
                Player(
                    name = name,
                    number = p.optString("jersey").ifBlank { a.optString("jersey") },
                    line = line(pos),
                    starter = p.optBoolean("starter"),
                    cameOn = p.optBoolean("subbedIn"),
                    wentOff = p.optBoolean("subbedOut"),
                    place = p.optString("formationPlace").toIntOrNull()?.takeIf { it > 0 } ?: 99,
                )
            }
            val starters = players.filter { it.starter }
            if (starters.size < 7) return null
            val order = listOf("GK", "DF", "MF", "FW", "")
            return Lineup(
                starters = starters.sortedWith(compareBy({ order.indexOf(it.line) }, { it.place })),
                // Players who came on first, then the rest of the bench.
                bench = players.filter { !it.starter }.sortedWith(compareBy({ !it.cameOn }, { order.indexOf(it.line) })),
            )
        }
        val home = side(true) ?: return null
        val away = side(false) ?: return null
        return Lineups(home, away)
    }

    /** ESPN position codes ("G", "CD-L", "LB", "DM", "AM-R", "F", "CF-L", "LW") → GK / DF / MF / FW. */
    internal fun line(code: String): String {
        val c = code.uppercase().substringBefore('-')
        return when {
            c.isBlank() -> ""
            c == "G" || c == "GK" -> "GK"
            c in setOf("F", "CF", "ST", "S", "SS", "LF", "RF", "W", "LW", "RW", "FW") -> "FW"
            c.endsWith("B") || c.startsWith("CD") || c == "D" || c == "DF" || c == "SW" -> "DF"
            c.contains("M") -> "MF"
            else -> ""
        }
    }
}
