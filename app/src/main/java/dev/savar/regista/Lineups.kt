package dev.savar.regista

import androidx.compose.runtime.mutableStateMapOf
import kotlinx.coroutines.Dispatchers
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
 * keeps them after the match. football-data.org's free tier has none, so its matches ("fd:" ids) never ask.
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

    fun available(m: Match) = !m.id.startsWith("fd:")

    suspend fun load(m: Match, force: Boolean = false) {
        if (!available(m) || offline) return
        val now = state[m.id]
        // Keep what we have, unless it's an empty answer for a match that hasn't started (sheets come out later).
        if (!force && (now is State.Ready || now is State.Loading || (now == State.None && m.status == Status.FINISHED))) return
        if (now !is State.Ready) state[m.id] = State.Loading
        state[m.id] = withContext(Dispatchers.IO) {
            runCatching { parse(Http.get("$BASE/${m.comp}/summary?event=${m.id}")) }
                .fold({ it?.let { l -> State.Ready(l) } ?: State.None }, { State.Failed })
        }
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
