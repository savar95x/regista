package dev.savar.regista

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.io.File


data class Settings(
    val leadDay: Boolean = true,
    val leadHour: Boolean = true,
    val leadFive: Boolean = true,
    val bigMatchesOn: Boolean = true,
    val derbiesOn: Boolean = true,
    val knockoutsOn: Boolean = true,
    /** Six-pointers near the top of a big league, and its top 4 counting as big. */
    val tableOn: Boolean = true,
    /** Matches of clubs well above last season's finish. */
    val inFormOn: Boolean = true,
    val eloTopN: Int = 20,
    val nationTopN: Int = 15,
    val lookAheadDays: Int = 14,
    val fdToken: String = "",
) {
    fun toJson(): JSONObject = JSONObject()
        .put("leadDay", leadDay).put("leadHour", leadHour).put("leadFive", leadFive)
        .put("bigMatchesOn", bigMatchesOn).put("derbiesOn", derbiesOn).put("knockoutsOn", knockoutsOn)
        .put("tableOn", tableOn).put("inFormOn", inFormOn)
        .put("eloTopN", eloTopN).put("nationTopN", nationTopN).put("lookAheadDays", lookAheadDays).put("fdToken", fdToken)

    companion object {
        fun fromJson(o: JSONObject?): Settings {
            if (o == null) return Settings()
            val d = Settings()
            return Settings(
                leadDay = o.optBoolean("leadDay", d.leadDay),
                leadHour = o.optBoolean("leadHour", d.leadHour),
                leadFive = o.optBoolean("leadFive", d.leadFive),
                bigMatchesOn = o.optBoolean("bigMatchesOn", d.bigMatchesOn),
                derbiesOn = o.optBoolean("derbiesOn", d.derbiesOn),
                knockoutsOn = o.optBoolean("knockoutsOn", d.knockoutsOn),
                tableOn = o.optBoolean("tableOn", d.tableOn),
                inFormOn = o.optBoolean("inFormOn", d.inFormOn),
                eloTopN = o.optInt("eloTopN", d.eloTopN),
                nationTopN = o.optInt("nationTopN", d.nationTopN),
                lookAheadDays = o.optInt("lookAheadDays", d.lookAheadDays).coerceIn(7, 56),
                fdToken = o.optString("fdToken"),
            )
        }
    }
}

/** Result of the last sync, shown in Settings and Up next. */
data class SyncState(val at: Long = 0, val source: String = "", val error: String? = null, val count: Int = 0)

/**
 * All app state: small things in SharedPreferences, fixture/team caches as JSON files. Every field is Compose
 * state, so screens update the moment a sync or a setting lands. Safe to [load] from receivers and jobs.
 */
object Store {
    var matches by mutableStateOf<List<Match>>(emptyList()); private set
    var follows by mutableStateOf<List<Follow>>(emptyList()); private set
    /** Whole leagues followed (competition slugs, see [Comps]): every match in them gets reminders. */
    var leagues by mutableStateOf<Set<String>>(emptySet()); private set
    /** Each league's teams (club league slug → teams), for the league page. Refreshed with the weekly team list. */
    var leagueTeams by mutableStateOf<Map<String, List<Team>>>(emptyMap()); private set
    var bigTeams by mutableStateOf(Rules.defaultBigTeams); private set
    var muted by mutableStateOf<Set<String>>(emptySet()); private set
    var settings by mutableStateOf(Settings()); private set
    var catalog by mutableStateOf<List<Team>>(emptyList()); private set
    var eloRanks by mutableStateOf<Map<String, Int>>(emptyMap()); private set
    /** National-team ranks (eloratings.net), or the built-in snapshot until the first fetch succeeds. */
    var nationRanks by mutableStateOf(Elo.NATIONS_FALLBACK); private set
    var nationAt = 0L; private set
    /** Big-five league tables (this season and last), for the six-pointer, top-4 and in-form rules. */
    var tables by mutableStateOf<Map<String, LeagueTable>>(emptyMap()); private set
    var tablesAt = 0L; private set
    var sync by mutableStateOf(SyncState()); private set
    var syncing by mutableStateOf(false)
    var catalogAt = 0L; private set
    var eloAt = 0L; private set

    @Volatile private var loaded = false
    private lateinit var app: Context

    private fun prefs() = app.getSharedPreferences("store", Context.MODE_PRIVATE)
    private fun file(name: String) = File(app.filesDir, name)

    @Synchronized
    fun load(ctx: Context) {
        if (loaded) return
        app = ctx.applicationContext
        val p = prefs()
        settings = Settings.fromJson(p.getString("settings", null)?.let { runCatching { JSONObject(it) }.getOrNull() })
        follows = arr(p.getString("follows", null)).mapObjects(Follow::fromJson)
        leagues = p.getStringSet("leagues", emptySet())!!.toSet()
        p.getString("big", null)?.let { s -> bigTeams = arr(s).mapObjects(Team::fromJson) }
        muted = p.getStringSet("muted", emptySet())!!.toSet()
        sync = SyncState(p.getLong("syncAt", 0), p.getString("syncSource", "")!!, p.getString("syncError", null), p.getInt("syncCount", 0))
        catalogAt = p.getLong("catalogAt", 0)
        eloAt = p.getLong("eloAt", 0)
        nationAt = p.getLong("nationAt", 0)
        tablesAt = p.getLong("tablesAt", 0)
        Drive.load(app)
        runCatching {
            val o = JSONObject(file("elo_nations.json").readText())
            o.keys().asSequence().associateWith { o.getInt(it) }
        }.getOrNull()?.takeIf { it.size >= 30 }?.let { nationRanks = it }
        matches = readArr("matches.json").mapObjects(Match::fromJson)
        catalog = readArr("teams.json").mapObjects(Team::fromJson)
        leagueTeams = runCatching {
            val o = JSONObject(file("league_teams.json").readText())
            o.keys().asSequence().associateWith { o.optJSONArray(it).mapObjects(Team::fromJson) }
        }.getOrDefault(emptyMap())
        tables = readArr("tables.json").mapObjects(LeagueTable::fromJson).associateBy { it.slug }
        eloRanks = runCatching {
            val o = JSONObject(file("elo.json").readText())
            o.keys().asSequence().associateWith { o.getInt(it) }
        }.getOrDefault(emptyMap())
        loaded = true
    }

    private fun arr(s: String?): JSONArray = s?.let { runCatching { JSONArray(it) }.getOrNull() } ?: JSONArray()
    private fun readArr(name: String): JSONArray = runCatching { JSONArray(file(name).readText()) }.getOrDefault(JSONArray())
    private fun writeAtomic(name: String, text: String) {
        val tmp = file("$name.tmp")
        tmp.writeText(text)
        if (!tmp.renameTo(file(name))) { file(name).writeText(text); tmp.delete() }
    }

    // Memoised: the rules run over every fixture, and screens ask for them on each recomposition.
    @Volatile private var cfgCache: Pair<List<Any?>, RuleConfig>? = null
    @Volatile private var upNextCache: Triple<List<Any?>, Long, List<Pair<Match, List<Reason>>>>? = null

    fun config(): RuleConfig {
        val inputs = listOf(follows, leagues, bigTeams, settings, eloRanks, nationRanks, muted, tables)
        cfgCache?.let { (k, v) -> if (k.size == inputs.size && k.indices.all { k[it] === inputs[it] }) return v }
        return RuleConfig(
            follows = follows,
            leagues = leagues,
            bigTeams = bigTeams,
            bigMatchesOn = settings.bigMatchesOn,
            derbiesOn = settings.derbiesOn,
            knockoutsOn = settings.knockoutsOn,
            eloTopN = settings.eloTopN,
            eloRanks = eloRanks,
            nationTopN = settings.nationTopN,
            nationRanks = nationRanks,
            muted = muted,
            tableOn = settings.tableOn,
            inFormOn = settings.inFormOn,
            tables = tables,
        ).also { cfgCache = inputs to it }
    }

    /** Upcoming relevant matches with reasons (also what reminders are scheduled from). Cached per minute. */
    fun upNext(now: Long = System.currentTimeMillis()): List<Pair<Match, List<Reason>>> {
        val cfg = config()
        val inputs = listOf(matches, cfg)
        val minute = now / 60_000
        upNextCache?.let { (k, m, v) -> if (m == minute && k[0] === inputs[0] && k[1] === inputs[1]) return v }
        return Rules.relevant(matches.filter { it.kickoff > now - 2 * 3_600_000L }, cfg)
            .also { upNextCache = Triple(inputs, minute, it) }
    }

    @Volatile private var resultsCache: Triple<List<Any?>, Long, List<Pair<Match, List<Reason>>>>? = null

    /**
     * Finished matches from the last [RESULT_DAYS] days that you'd have been reminded about (the same rules as
     * Up next), with their scores. Days newest first; within a day, in kick-off order.
     */
    fun results(now: Long = System.currentTimeMillis()): List<Pair<Match, List<Reason>>> {
        val cfg = config()
        val inputs = listOf(matches, cfg)
        val minute = now / 60_000
        resultsCache?.let { (k, m, v) -> if (m == minute && k[0] === inputs[0] && k[1] === inputs[1]) return v }
        val since = now - RESULT_DAYS * 86_400_000L
        return Rules.relevant(matches.filter { it.hasScore && it.kickoff in since..now }, cfg, finished = true)
            .sortedWith(compareByDescending<Pair<Match, List<Reason>>> { Fmt.dayKey(it.first.kickoff) }.thenComparator { a, b -> Match.ORDER.compare(a.first, b.first) })
            .also { resultsCache = Triple(inputs, minute, it) }
    }

    const val RESULT_DAYS = 7

    // ---------------------------------------------------------------- mutations (persist + reschedule)

    // Alarm work happens off the main thread so switches and buttons respond instantly.
    private fun changed(ctx: Context) = Reminders.rescheduleAsync(ctx)

    /** A choice changed here: stamp its section so sync knows this side is newer, and push it soon. */
    private fun edited(ctx: Context, section: String) {
        prefs().edit().putLong("at_$section", System.currentTimeMillis()).apply()
        changed(ctx)
        Drive.soon(ctx)
    }

    fun updateSettings(ctx: Context, f: (Settings) -> Settings) {
        settings = f(settings)
        prefs().edit().putString("settings", settings.toJson().toString()).apply()
        edited(ctx, "settings")
    }

    fun follow(ctx: Context, team: Team, mode: FollowMode = FollowMode.ALL) {
        follows = follows.filterNot { it.team.id == team.id || it.team.key == team.key } + Follow(team, mode)
        saveFollows(); edited(ctx, "follows")
    }

    fun setMode(ctx: Context, team: Team, mode: FollowMode) {
        follows = follows.map { if (it.team.id == team.id) it.copy(mode = mode) else it }
        saveFollows(); edited(ctx, "follows")
    }

    fun unfollow(ctx: Context, team: Team) {
        follows = follows.filterNot { it.team.id == team.id }
        saveFollows(); edited(ctx, "follows")
    }

    fun isFollowing(team: Team) = follows.any { (it.team.id.isNotEmpty() && it.team.id == team.id) || it.team.key == team.key }

    fun followLeague(ctx: Context, slug: String) {
        leagues = leagues + slug
        prefs().edit().putStringSet("leagues", leagues).apply(); edited(ctx, "leagues")
    }

    fun unfollowLeague(ctx: Context, slug: String) {
        leagues = leagues - slug
        prefs().edit().putStringSet("leagues", leagues).apply(); edited(ctx, "leagues")
    }

    private fun saveFollows() = prefs().edit().putString("follows", follows.toJsonArray { it.toJson() }.toString()).apply()

    fun addBig(ctx: Context, team: Team) {
        bigTeams = bigTeams.filterNot { it.key == team.key } + team
        saveBig(); edited(ctx, "big")
    }

    fun removeBig(ctx: Context, team: Team) {
        bigTeams = bigTeams.filterNot { it.key == team.key }
        saveBig(); edited(ctx, "big")
    }

    fun resetBig(ctx: Context) {
        bigTeams = Rules.defaultBigTeams
        prefs().edit().remove("big").apply(); edited(ctx, "big")
    }

    private fun saveBig() = prefs().edit().putString("big", bigTeams.toJsonArray { it.toJson() }.toString()).apply()

    fun setMuted(ctx: Context, matchId: String, mute: Boolean) {
        muted = if (mute) muted + matchId else muted - matchId
        prefs().edit().putStringSet("muted", muted).apply()
        edited(ctx, "muted")
    }

    // ---------------------------------------------------------------- Google Drive sync (Drive.kt)

    /** Sections of regista.json, each with the time it last changed here. */
    val SECTIONS = listOf("follows", "leagues", "big", "muted", "settings")

    /** Your choices as regista.json: the same format the website writes (web/js/store.js). */
    fun snapshot(): JSONObject {
        val p = prefs()
        val at = SECTIONS.associateWith { p.getLong("at_$it", 0) }
        return JSONObject()
            .put("app", "regista").put("v", 1).put("updatedAt", at.values.max())
            .put("follows", JSONObject().put("at", at["follows"]).put("items", follows.toJsonArray { it.toJson() }))
            .put("leagues", JSONObject().put("at", at["leagues"]).put("items", JSONArray(leagues.sorted())))
            .put("big", JSONObject().put("at", at["big"]).put("items", if (p.contains("big")) bigTeams.toJsonArray { it.toJson() } else JSONObject.NULL))
            .put("muted", JSONObject().put("at", at["muted"]).put("items", JSONArray(muted.toList())))
            .put("settings", JSONObject().put("at", at["settings"]).put("value", settings.toJson()))
    }

    /** Takes each section of [remote] that changed more recently than here. Returns true if anything changed. */
    fun merge(ctx: Context, remote: JSONObject): Boolean {
        if (remote.optString("app") != "regista") return false
        val p = prefs()
        val e = p.edit()
        var any = false
        fun take(name: String, apply: (JSONObject) -> Unit) {
            val r = remote.optJSONObject(name) ?: return
            val at = r.optLong("at")
            if (at <= p.getLong("at_$name", 0)) return
            runCatching { apply(r) }.onSuccess { e.putLong("at_$name", at); any = true }
        }
        take("follows") { r ->
            follows = r.optJSONArray("items").mapObjects { o -> Follow.fromJson(o).takeIf { it.team.name.isNotBlank() } }
            e.putString("follows", follows.toJsonArray { it.toJson() }.toString())
        }
        take("leagues") { r ->
            val a = r.optJSONArray("items") ?: JSONArray()
            leagues = (0 until a.length()).mapNotNullTo(HashSet()) { a.optString(it).ifBlank { null } }
            e.putStringSet("leagues", leagues)
        }
        take("big") { r ->
            val items = r.optJSONArray("items")
            if (items == null) {
                bigTeams = Rules.defaultBigTeams
                e.remove("big")
            } else {
                bigTeams = items.mapObjects { o -> Team.fromJson(o).takeIf { it.name.isNotBlank() } }
                e.putString("big", bigTeams.toJsonArray { it.toJson() }.toString())
            }
        }
        take("muted") { r ->
            val a = r.optJSONArray("items") ?: JSONArray()
            muted = (0 until a.length()).mapNotNullTo(HashSet()) { a.optString(it).ifBlank { null } }
            e.putStringSet("muted", muted)
        }
        take("settings") { r ->
            settings = Settings.fromJson(r.optJSONObject("value"))
            e.putString("settings", settings.toJson().toString())
        }
        e.apply()
        if (any) changed(ctx)
        return any
    }

    // ---------------------------------------------------------------- sync results

    fun saveMatches(list: List<Match>, source: String) {
        matches = list.sortedWith(Match.ORDER)
        writeAtomic("matches.json", matches.toJsonArray { it.toJson() }.toString())
        // Forget mutes for matches that are gone.
        val ids = list.mapTo(HashSet()) { it.id }
        if (muted.any { it !in ids }) {
            muted = muted.filterTo(HashSet()) { it in ids }
            prefs().edit().putStringSet("muted", muted).apply()
        }
        recordSync(SyncState(System.currentTimeMillis(), source, null, list.size))
    }

    fun recordSync(s: SyncState) {
        sync = s
        prefs().edit().putLong("syncAt", s.at).putString("syncSource", s.source).putString("syncError", s.error)
            .putInt("syncCount", s.count).apply()
    }

    fun saveCatalog(list: List<Team>) {
        catalog = list
        catalogAt = System.currentTimeMillis()
        writeAtomic("teams.json", list.toJsonArray { it.toJson() }.toString())
        prefs().edit().putLong("catalogAt", catalogAt).apply()
    }

    fun saveLeagueTeams(lists: Map<String, List<Team>>) {
        leagueTeams = leagueTeams + lists.filterValues { it.isNotEmpty() }
        val o = JSONObject()
        leagueTeams.forEach { (slug, teams) -> o.put(slug, teams.toJsonArray { it.toJson() }) }
        writeAtomic("league_teams.json", o.toString())
    }

    /** A league's teams: ESPN's list, else whoever plays in it in the fixtures we have. Sorted by name. */
    fun teamsIn(slug: String): List<Team> =
        (leagueTeams[slug] ?: matches.filter { it.comp == slug }.flatMap { listOf(it.home, it.away) })
            .distinctBy { it.id.ifEmpty { it.key } }.sortedBy { Names.norm(it.name) }

    fun saveNationElo(ranks: Map<String, Int>) {
        nationRanks = ranks
        nationAt = System.currentTimeMillis()
        writeAtomic("elo_nations.json", JSONObject(ranks as Map<*, *>).toString())
        prefs().edit().putLong("nationAt", nationAt).apply()
    }

    fun saveTables(t: Map<String, LeagueTable>) {
        tables = t
        tablesAt = System.currentTimeMillis()
        writeAtomic("tables.json", t.values.toList().toJsonArray { it.toJson() }.toString())
        prefs().edit().putLong("tablesAt", tablesAt).apply()
    }

    fun saveElo(ranks: Map<String, Int>) {
        eloRanks = ranks
        eloAt = System.currentTimeMillis()
        writeAtomic("elo.json", JSONObject(ranks as Map<*, *>).toString())
        prefs().edit().putLong("eloAt", eloAt).apply()
    }

    private data class LogoIndex(val catalog: List<Team>, val matches: List<Match>, val byId: Map<String, String>, val byKey: Map<String, List<String>>, val espnIdByKey: Map<String, String>)
    @Volatile private var logoIndex: LogoIndex? = null

    private fun usable(url: String) = url.isNotBlank() && !url.endsWith(".svg", ignoreCase = true)

    private fun index(): LogoIndex {
        val cat = catalog
        val ms = matches
        logoIndex?.let { if (it.catalog === cat && it.matches === ms) return it }
        val byId = HashMap<String, String>()
        val byKey = HashMap<String, MutableList<String>>()
        val espnIdByKey = HashMap<String, String>()
        cat.forEach { if (it.id.all(Char::isDigit) && it.id.isNotEmpty()) espnIdByKey.putIfAbsent("${it.nation}|${it.key}", it.id) }
        fun add(t: Team) {
            if (!usable(t.logo)) return
            if (t.id.isNotEmpty()) byId.putIfAbsent(t.id, t.logo)
            val list = byKey.getOrPut("${t.nation}|${t.key}") { ArrayList(2) }
            if (t.logo !in list) list += t.logo
        }
        cat.forEach(::add) // ESPN's list first: most reliable
        ms.forEach { add(it.home); add(it.away) }
        return LogoIndex(cat, ms, byId, byKey, espnIdByKey).also { logoIndex = it }
    }

    /**
     * Crest URLs to try in order: the team's own, ESPN's by id, any crest seen for the same name, and ESPN's
     * standard crest path for a club id. [Crest] walks the list until one loads, then falls back to a monogram.
     */
    fun logosFor(t: Team): List<String> {
        val idx = index()
        val out = LinkedHashSet<String>()
        if (usable(t.logo)) out += t.logo
        idx.byId[t.id]?.let(out::add)
        idx.byKey["${t.nation}|${t.key}"]?.let(out::addAll)
        val espnId = t.id.takeIf { it.isNotEmpty() && it.all(Char::isDigit) }
            ?: idx.espnIdByKey["${t.nation}|${t.key}"]
        if (!t.nation && espnId != null) out += "https://a.espncdn.com/i/teamlogos/soccer/500/$espnId.png"
        return out.toList()
    }

    fun logoFor(t: Team): String = logosFor(t).firstOrNull() ?: ""

    /** For tests and screenshots. */
    fun seed(
        matches: List<Match> = emptyList(),
        follows: List<Follow> = emptyList(),
        leagues: Set<String> = emptySet(),
        leagueTeams: Map<String, List<Team>> = emptyMap(),
        catalog: List<Team> = emptyList(),
        settings: Settings = Settings(),
        sync: SyncState = SyncState(),
        tables: Map<String, LeagueTable> = emptyMap(),
    ) {
        this.tables = tables
        this.matches = matches
        this.follows = follows
        this.leagues = leagues
        this.leagueTeams = leagueTeams
        this.catalog = catalog
        this.settings = settings
        this.sync = sync
        this.bigTeams = Rules.defaultBigTeams
        this.muted = emptySet()
        loaded = true
    }

    fun attach(ctx: Context) { app = ctx.applicationContext }
}
