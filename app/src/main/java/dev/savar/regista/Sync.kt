package dev.savar.regista

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.LocalDate

/**
 * Fetches the next two weeks of fixtures, then reschedules every reminder. Runs every 6 hours (JobScheduler,
 * when online), when the app opens if the data is older than an hour (or a match should have finished since),
 * and from Reload in the ⋮ menu.
 */
object Sync {
    private const val JOB_ID = 1001
    /** Choices for Settings → Look ahead. */
    val LOOK_AHEAD = listOf(7 to "1 week", 14 to "2 weeks", 28 to "4 weeks", 56 to "8 weeks")
    private val lock = Mutex()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun schedulePeriodic(ctx: Context) {
        val js = ctx.getSystemService(JobScheduler::class.java) ?: return
        if (js.getPendingJob(JOB_ID) != null) return
        val job = JobInfo.Builder(JOB_ID, ComponentName(ctx, SyncJob::class.java))
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
            .setPeriodic(6 * 3_600_000L, 60 * 60_000L)
            .setPersisted(true)
            .build()
        runCatching { js.schedule(job) }
    }

    /** Fire-and-forget sync if the cache is older than [maxAgeMs]. */
    fun syncIfStale(ctx: Context, maxAgeMs: Long = 3_600_000L) {
        Store.load(ctx)
        Drive.syncIfStale(ctx)
        val now = System.currentTimeMillis()
        if (now - Store.sync.at < maxAgeMs && Store.matches.isNotEmpty() && !scoreDue(now)) {
            // Fixtures are fresh, but the league tables may not be (first open after 0.9.22, or a failed fetch):
            // they don't wait for the next fixtures update.
            if (tablesDue(now)) scope.launch { refreshTables(ctx) }
            return
        }
        scope.launch { run(ctx) }
    }

    @Volatile private var tablesTried = 0L

    /** Tables wanted (a rule that reads them is on) and missing or over 3 hours old; retried at most every 10 min. */
    private fun tablesDue(now: Long): Boolean {
        val s = Store.settings
        if (!s.tableOn && !s.inFormOn) return false
        if (now - tablesTried < 10 * 60_000L) return false
        return Store.tables.isEmpty() || now - Store.tablesAt > 3 * 3_600_000L
    }

    /** League tables only, then the reminders they change. */
    suspend fun refreshTables(ctx: Context) = lock.withLock {
        tablesTried = System.currentTimeMillis()
        val t = runCatching { Tables.fetch(Store.tables) }.getOrNull()?.takeIf { it.isNotEmpty() } ?: return@withLock
        withContext(Dispatchers.Main) { Store.saveTables(t) }
        Reminders.reschedule(ctx)
    }

    /**
     * True when a match you'd be reminded about should have finished since the last sync (kick-off + 2 h), so
     * Results gets its score on the next open instead of up to an hour later.
     */
    private fun scoreDue(now: Long): Boolean {
        val last = Store.sync.at
        if (now - last < 5 * 60_000L) return false
        val due = Store.matches.filter { m ->
            val done = m.kickoff + 2 * 3_600_000L
            done in (last + 1)..now && m.status != Status.FINISHED && m.status != Status.CANCELLED && m.status != Status.POSTPONED
        }
        return due.isNotEmpty() && Rules.relevant(due, Store.config()).isNotEmpty()
    }

    fun syncNow(ctx: Context): Job = scope.launch { run(ctx) }

    /** Returns null on success, or a short error message. Never throws. */
    suspend fun run(ctx: Context): String? = lock.withLock {
        Store.load(ctx)
        setSyncing(true)
        try {
            val s = Store.settings
            val today = LocalDate.now()
            // A week back too, for the scores on Results.
            val from = today.minusDays(Store.RESULT_DAYS.toLong())
            val to = today.plusDays(s.lookAheadDays.toLong())

            var error: String? = null
            // ESPN first: it has every competition, the domestic cups included. football-data.org's free plan
            // (top leagues and the Champions League only) stands in when ESPN doesn't answer.
            var result: Pair<List<Match>, String>? =
                runCatching { Espn.matches(from, to) to "ESPN" }.onFailure { error = it.message ?: "ESPN failed" }.getOrNull()
            if (result == null && s.fdToken.isNotBlank()) {
                result = runCatching { FootballData.matches(s.fdToken, from, to) to "football-data.org" }
                    .onFailure { e -> error = describe(e, "football-data.org") }.getOrNull()
            }

            // Team list for search and crests: weekly, always from ESPN (whatever the fixtures source), since
            // football-data.org crests are mostly SVG and it has no national-team list.
            if (Store.catalog.isEmpty() || System.currentTimeMillis() - Store.catalogAt > 7 * 86_400_000L) {
                runCatching { Espn.teamLists() }.getOrNull()?.let { lists ->
                    val teams = lists.values.flatten().distinctBy { it.id }
                    withContext(Dispatchers.Main) {
                        if (teams.size > 50) Store.saveCatalog(teams)
                        Store.saveLeagueTeams(lists.filterKeys { it in Comps.clubLeagues })
                    }
                }
            }

            if (result == null) {
                val msg = error ?: "Couldn't update fixtures"
                withContext(Dispatchers.Main) { Store.recordSync(Store.sync.copy(error = msg)) }
                return msg
            }
            val (matches, source) = result
            val espnError = error
            withContext(Dispatchers.Main) {
                Store.saveMatches(matches, source)
                // On the fallback, say why: football-data.org's free plan has no domestic cups.
                if (source != "ESPN" && espnError != null) Store.recordSync(Store.sync.copy(error = "$espnError, so no cup matches"))
            }

            val now = System.currentTimeMillis()
            // Club Elo: daily, only when the top-N rule is on.
            if (s.eloTopN > 0 && (Store.eloRanks.isEmpty() || now - Store.eloAt > 86_400_000L)) {
                runCatching { Elo.fetch() }.getOrNull()?.let { ranks -> withContext(Dispatchers.Main) { Store.saveElo(ranks) } }
            }
            // League tables: every few hours (they move after each matchday). Last season's comes once a season.
            if ((s.tableOn || s.inFormOn) && (Store.tables.isEmpty() || now - Store.tablesAt > 3 * 3_600_000L)) {
                tablesTried = now
                runCatching { Tables.fetch(Store.tables) }.getOrNull()?.takeIf { it.isNotEmpty() }
                    ?.let { t -> withContext(Dispatchers.Main) { Store.saveTables(t) } }
            }
            // National teams: weekly is plenty (they play a few times a year). Keeps the snapshot on failure.
            if (s.nationTopN > 0 && now - Store.nationAt > 7 * 86_400_000L) {
                runCatching { Elo.fetchNations() }.getOrNull()?.let { ranks -> withContext(Dispatchers.Main) { Store.saveNationElo(ranks) } }
            }
            Reminders.reschedule(ctx) // already on a background thread
            null
        } finally {
            setSyncing(false)
        }
    }

    private suspend fun setSyncing(on: Boolean) = withContext(Dispatchers.Main) { Store.syncing = on }

    private fun describe(e: Throwable, who: String) = when ((e as? HttpStatusException)?.code) {
        400, 401, 403 -> "$who rejected the token"
        429 -> "$who rate limit, try again in a minute"
        else -> e.message ?: "$who failed"
    }
}

class SyncJob : JobService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onStartJob(params: JobParameters): Boolean {
        scope.launch {
            val err = Sync.run(applicationContext)
            Drive.run(applicationContext)
            jobFinished(params, err != null && Store.matches.isEmpty())
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean = true
}
