@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)

package dev.savar.regista

import androidx.compose.foundation.background
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.BorderStroke
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import android.content.Context
import android.content.Intent
import android.provider.CalendarContract
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * A match's own page (since 0.9.5; it was a bottom sheet). From the top: the face-off with the score or kick-off
 * time, who scored and when, why it's in Regista, Search on Google, the reminders and mute switch (until it's
 * played), then both line-ups. A page rather than a sheet because it's now several screens long: a sheet's
 * swipe-to-close fights a long scroll, a page scrolls freely and Back returns to the list where you were.
 */
@Composable
fun MatchPage(id: String, onBack: () -> Unit) {
    val m = Store.matches.firstOrNull { it.id == id }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(30_000); now = System.currentTimeMillis() } }
    if (m != null) LaunchedEffect(m.id) { TeamSheets.load(m) }
    // Synced scorers, or those found on opening (older results, football-data.org matches).
    val events = m?.events?.ifEmpty { TeamSheets.events[m.id].orEmpty() }.orEmpty()
    // Who set up each goal comes with the line-ups (ESPN's match summary); none until they've loaded.
    val assists = (m?.let { TeamSheets.state[it.id] } as? TeamSheets.State.Ready)?.lineups?.assists.orEmpty()
    val title = m?.let { listOfNotNull(it.compName, it.stage.takeIf { s -> s.isNotBlank() }).joinToString(" · ") } ?: "Match"

    Page(title, onBack = onBack, large = false) { pad ->
        if (m == null) {
            Text(
                "This match is no longer in Regista.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(pad).padding(32.dp),
            )
            return@Page
        }
        val reasons = remember(m, Store.follows, Store.leagues, Store.bigTeams, Store.settings) { Rules.reasons(m, Store.config(), finished = m.hasScore) }
        LazyColumn(Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(bottom = 32.dp)) {
            item(key = "hero") { Hero(m, now) }
            if (events.isNotEmpty()) item(key = "events") { Events(events, assists) }
            item(key = "about") { About(m, reasons) }
            if (!m.hasScore && m.status != Status.CANCELLED) item(key = "reminders") { RemindersGroup(m) }
            if (TeamSheets.available(m)) item(key = "lineups") { LineupsSection(m, events) }
        }
    }
}

@Composable
private fun Hero(m: Match, now: Long) {
    val ctx = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp), verticalAlignment = Alignment.Top) {
        FaceOffTeam(m.home, m.won(home = true), Modifier.weight(1f))
        Column(Modifier.width(132.dp).padding(top = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            when {
                m.hasScore -> Text("${m.homeScore} – ${m.awayScore}", style = MaterialTheme.typography.displaySmall, fontFamily = ScoreFont, fontWeight = FontWeight.Medium, maxLines = 1)
                m.status == Status.LIVE || (m.kickoff <= now && m.status == Status.SCHEDULED) -> {
                    Text(Fmt.time(ctx, m.kickoff), style = MaterialTheme.typography.headlineMedium, fontFamily = ScoreFont, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(4.dp))
                    LivePill()
                }
                m.timeTbd -> Text("TBD", style = MaterialTheme.typography.headlineMedium, fontFamily = ScoreFont, fontWeight = FontWeight.Medium)
                else -> Text(Fmt.time(ctx, m.kickoff), style = MaterialTheme.typography.headlineMedium, fontFamily = ScoreFont, fontWeight = FontWeight.Medium, maxLines = 1)
            }
            if (m.hasScore && m.homePens != null && m.awayPens != null) Text(
                "${m.homePens} – ${m.awayPens} on penalties",
                style = MaterialTheme.typography.labelLarge,
                color = scheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            val day = Fmt.dayWord(ctx, m.kickoff, now).replaceFirstChar { it.uppercase() }
            val off = m.status == Status.POSTPONED || m.status == Status.CANCELLED
            val lines = when {
                m.hasScore -> listOf("Full time", day)
                m.status == Status.POSTPONED -> listOf("Postponed")
                m.status == Status.CANCELLED -> listOf("Called off")
                m.kickoff > now && m.kickoff - now < 24 * 3_600_000L && !m.timeTbd -> listOf(day, Fmt.untilShort(m.kickoff, now))
                else -> listOf(day)
            }
            Column(Modifier.padding(top = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                lines.forEach {
                    Text(
                        it,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (off) scheme.error else scheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                    )
                }
            }
        }
        FaceOffTeam(m.away, m.won(home = false), Modifier.weight(1f))
    }
}

@Composable
private fun FaceOffTeam(t: Team, won: Boolean?, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Crest(t, 64.dp)
        Spacer(Modifier.height(10.dp))
        Text(
            t.name,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = if (won == true) FontWeight.SemiBold else null,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(6.dp))
        // Follow straight from a match you found through big matches or a league; tap again to unfollow.
        val ctx = LocalContext.current
        val follow = Store.follows.firstOrNull { (it.team.id.isNotEmpty() && it.team.id == t.id) || it.team.key == t.key }
        Chip(
            selected = follow != null,
            onClick = { if (follow != null) Store.unfollow(ctx, follow.team) else Store.follow(ctx, t) },
        ) { Text(if (follow != null) "Following" else "Follow") }
    }
}

/**
 * Who scored and when, as on a scoreboard: home goals on the left, away goals on the right, in match order,
 * with red cards in between. Penalties say (pen), own goals (og). Under a goal, who set it up, when ESPN says.
 */
@Composable
private fun Events(events: List<MatchEvent>, assists: List<Assist>) {
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        events.forEach { e ->
            val text = buildString {
                append(e.player.ifBlank { "Goal" })
                when (e.kind) {
                    EventKind.PENALTY -> append(" (pen)")
                    EventKind.OWN_GOAL -> append(" (og)")
                    else -> {}
                }
            }
            val by = assistFor(e, events, assists)?.let { "Assist: ${Player(it.by, "", "", false).surname}" }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                    if (e.home) EventText(text, by, e.minute, home = true)
                }
                Box(Modifier.width(36.dp).height(20.dp), contentAlignment = Alignment.Center) {
                    if (e.kind == EventKind.RED_CARD) {
                        Box(Modifier.size(width = 10.dp, height = 14.dp).clip(RoundedCornerShape(2.dp)).background(scheme.error))
                    } else {
                        Icon(Icons.Rounded.SportsSoccer, "Goal", tint = scheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                    }
                }
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (!e.home) EventText(text, by, e.minute, home = false)
                }
            }
        }
    }
}

@Composable
private fun EventText(text: String, assist: String?, minute: String, home: Boolean) {
    val scheme = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.Top) {
        if (!home && minute.isNotBlank()) Text(minute, style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant, modifier = Modifier.padding(end = 8.dp, top = 1.dp))
        Column(Modifier.weight(1f, fill = false), horizontalAlignment = if (home) Alignment.End else Alignment.Start) {
            Text(text, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (assist != null) Text(assist, style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (home && minute.isNotBlank()) Text(minute, style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant, modifier = Modifier.padding(start = 8.dp, top = 1.dp))
    }
}

/**
 * The assist for goal [e]: the same scorer at the same minute, or, when the minutes are written differently, the
 * scorer's only assisted goal if it's their only goal. Null for own goals, red cards and unassisted goals.
 */
internal fun assistFor(e: MatchEvent, events: List<MatchEvent>, assists: List<Assist>): Assist? {
    if (e.kind != EventKind.GOAL && e.kind != EventKind.PENALTY) return null
    fun digits(s: String) = s.filter(Char::isDigit)
    val mine = assists.filter { sameName(e.player, it.scorer) }
    mine.firstOrNull { digits(it.minute) == digits(e.minute) }?.let { return it }
    val goals = events.count { (it.kind == EventKind.GOAL || it.kind == EventKind.PENALTY) && sameName(it.player, e.player) }
    return mine.singleOrNull()?.takeIf { goals == 1 && mine.none { a -> events.any { digits(it.minute) == digits(a.minute) } } }
}

/** How many goals [p] set up: the roster's own count, or the goals ESPN credits to them, whichever is more. */
private fun assistCounter(l: Lineup, assists: List<Assist>): (Player) -> Int {
    val team = l.starters + l.bench
    val ours = assists.filter { a -> team.any { sameName(a.scorer, it.name) } }
    return { p -> maxOf(p.assists, ours.count { sameName(it.by, p.name) }) }
}

/** An assist on a player: "A", or "A2" for two. */
@Composable
private fun AssistMark(count: Int, color: Color, modifier: Modifier = Modifier) {
    Surface(color = color, shape = CircleShape, modifier = modifier) {
        Box(Modifier.heightIn(min = 16.dp).padding(horizontal = 4.dp), contentAlignment = Alignment.Center) {
            Text(
                if (count > 1) "A$count" else "A",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.semantics { contentDescription = if (count > 1) "$count assists" else "Assist" },
            )
        }
    }
}

/** Venue, why it's in Regista, and Search on Google. */
@Composable
private fun About(m: Match, reasons: List<Reason>) {
    val ctx = LocalContext.current
    Column(Modifier.fillMaxWidth().padding(top = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (m.venue.isNotBlank()) Text(
            m.venue,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 24.dp),
        )
        if (reasons.isNotEmpty()) Row(
            Modifier.fillMaxWidth().padding(top = 14.dp, start = 16.dp, end = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        ) {
            reasons.take(3).forEach { r ->
                Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = CircleShape) {
                    Text(
                        r.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }
        }
        FlowRow(
            Modifier.fillMaxWidth().padding(top = 16.dp, start = 16.dp, end = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (!m.hasScore && !m.timeTbd && m.status == Status.SCHEDULED && m.kickoff > System.currentTimeMillis()) {
                FilledTonalButton(onClick = { addToCalendar(ctx, m) }) {
                    Icon(Icons.Rounded.EventAvailable, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Add to calendar")
                }
            }
            FilledTonalButton(onClick = { searchMatch(ctx, m) }) {
                Icon(Icons.Rounded.Search, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Search on Google")
            }
        }
    }
}

@Composable
private fun RemindersGroup(m: Match) {
    val ctx = LocalContext.current
    val muted = m.id in Store.muted
    Column(Modifier.padding(horizontal = 16.dp).padding(top = 24.dp)) {
        Group("Reminders") {
            val s = Store.settings
            Lead.entries.filter { it.enabled(s) }.forEach { lead ->
                item {
                    val at = m.kickoff - lead.ms
                    val past = at <= System.currentTimeMillis()
                    ReminderLine(
                        lead.channelName.replaceFirstChar { it.uppercase() },
                        when {
                            m.timeTbd -> "When the time is set"
                            past -> "Passed"
                            else -> "${Fmt.dayWord(ctx, at).replaceFirstChar { it.uppercase() }}, ${Fmt.time(ctx, at)}"
                        },
                        active = !past && !muted,
                    )
                }
            }
            item {
                SwitchRow("Remind me about this match", checked = !muted, icon = Icons.Rounded.Notifications) { on ->
                    Store.setMuted(ctx, m.id, !on)
                }
            }
        }
    }
}

@Composable
private fun ReminderLine(title: String, value: String, active: Boolean) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Both line-ups, one team at a time (a switch at the top), starting eleven then the bench. */
@Composable
private fun LineupsSection(m: Match, all: List<MatchEvent>) {
    val scope = rememberCoroutineScope()
    val state = TeamSheets.state[m.id] ?: TeamSheets.State.Loading
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 24.dp)) {
        Text(
            "Line-ups",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 16.dp, bottom = 8.dp),
        )
        when (state) {
            TeamSheets.State.Loading -> Box(Modifier.fillMaxWidth().padding(vertical = 24.dp), contentAlignment = Alignment.Center) {
                LoadingIndicator(Modifier.size(40.dp))
            }
            TeamSheets.State.None -> Note(
                if (m.hasScore) "ESPN has no line-ups for this match."
                else "Line-ups show here once they're announced, usually about an hour before kick-off.",
            )
            TeamSheets.State.Failed -> Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Note("Couldn't load the line-ups.")
                TextButton(onClick = { scope.launch { TeamSheets.load(m, force = true) } }) { Text("Try again") }
            }
            is TeamSheets.State.Ready -> {
                val homeEvents = all.filter { it.home }
                val awayEvents = all.filter { !it.home }
                val l = state.lineups
                val homeAssists = remember(l) { assistCounter(l.home, l.assists) }
                val awayAssists = remember(l) { assistCounter(l.away, l.assists) }
                Pitch(m, l, homeEvents, awayEvents, homeAssists, awayAssists)
                Bench(m.home, l.home.bench, homeEvents, homeAssists)
                Bench(m.away, l.away.bench, awayEvents, awayAssists)
            }
        }
    }
}

@Composable
private fun Bench(team: Team, bench: List<Player>, events: List<MatchEvent>, assists: (Player) -> Int) {
    if (bench.isEmpty()) return
    Row(Modifier.padding(start = 16.dp, top = 20.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Crest(team, 18.dp)
        Spacer(Modifier.width(8.dp))
        Text(
            "${team.short.ifBlank { team.name }} substitutes",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    PlayerList(bench, events, assists)
}

/** How tall one half of the pitch is for this many rows of players: a disc and two lines of name a row. */
private fun halfHeight(rows: Int) = (rows.coerceAtLeast(4) * 76 + 36).dp

/**
 * Both starting elevens on one pitch: the away side in the top half attacking down, the home side in the bottom
 * half attacking up, each goalkeeper by their own goal and each team in rows as ESPN's positions place them.
 * Every player is a numbered disc in their team's colour with the surname under it, a ball for each goal, an
 * "A" for each assist, a red card, and an arrow if they went off. The markings keep a real pitch's proportions to its width and are drawn in
 * the theme's own outline colour over faint mowing stripes, so it sits in light and dark like the rest of the app.
 */
@Composable
private fun Pitch(m: Match, lineups: Lineups, homeEvents: List<MatchEvent>, awayEvents: List<MatchEvent>, homeAssists: (Player) -> Int, awayAssists: (Player) -> Int) {
    val scheme = MaterialTheme.colorScheme
    // Rows come defence-first from the goalkeeper; the away half reads goal-down, the home half halfway-down.
    val away = remember(lineups.away.starters) { TeamSheets.rows(lineups.away.starters) }
    val home = remember(lineups.home.starters) { TeamSheets.rows(lineups.home.starters).reversed() }
    val half = halfHeight(maxOf(away.size, home.size))
    val line = scheme.outlineVariant.copy(alpha = 0.6f)
    // A touch of grass green under the theme's own surface, with mowing stripes in the same green.
    val grass = Color(0xFF43A047)
    val turf = lerp(scheme.surfaceContainer, grass, 0.13f)
    val stripe = grass.copy(alpha = 0.06f)
    val (homeKit, awayKit) = remember(lineups) { kits(lineups) }
    // Each disc pops in, a row at a time from each goalkeeper towards the halfway line, when the page first shows.
    val shown = remember(lineups) { Animatable(0f) }
    LaunchedEffect(lineups) { shown.animateTo(1f, tween(520)) }
    Surface(color = turf, shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth()) {
            Canvas(Modifier.matchParentSize()) {
                val w = size.width
                val h = size.height
                val stroke = Stroke(width = 1.5.dp.toPx())
                val bands = 12
                for (i in 0 until bands step 2) drawRect(stripe, Offset(0f, h * i / bands), Size(w, h / bands))
                val mid = h / 2
                val pad = 12.dp.toPx()
                drawLine(line, Offset(pad, mid), Offset(w - pad, mid), stroke.width)
                val r = w * 0.135f
                drawCircle(line, r, Offset(w / 2, mid), style = stroke)
                drawCircle(line, 2.dp.toPx(), Offset(w / 2, mid))
                // The box, six-yard box, spot and arc at each end, sized against the width as on a real pitch.
                val boxW = w * 0.59f
                val boxH = w * 0.2f
                val sixW = w * 0.27f
                val sixH = w * 0.07f
                val arc = w * 0.11f
                for (top in listOf(true, false)) {
                    val goal = if (top) pad else h - pad
                    val dir = if (top) 1f else -1f
                    drawRect(line, Offset((w - boxW) / 2, if (top) goal else goal - boxH), Size(boxW, boxH), style = stroke)
                    drawRect(line, Offset((w - sixW) / 2, if (top) goal else goal - sixH), Size(sixW, sixH), style = stroke)
                    val spot = Offset(w / 2, goal + dir * boxH * 0.7f)
                    drawCircle(line, 2.dp.toPx(), spot)
                    drawArc(line, if (top) 38f else 218f, 104f, false, Offset(spot.x - arc, spot.y - arc), Size(arc * 2, arc * 2), style = stroke)
                }
            }
            Column(Modifier.fillMaxWidth()) {
                Half(away, awayEvents, awayAssists, m, awayKit, half, home = false, shown.value, Modifier.padding(top = 22.dp, bottom = 10.dp))
                Half(home, homeEvents, homeAssists, m, homeKit, half, home = true, shown.value, Modifier.padding(top = 10.dp, bottom = 24.dp))
            }
            TeamTag(m.away, Modifier.align(Alignment.TopStart).padding(start = 14.dp, top = 12.dp))
            TeamTag(m.home, Modifier.align(Alignment.BottomStart).padding(start = 14.dp, bottom = 12.dp))
        }
    }
}

/** Both teams' kit colours, or null for a side ESPN gives none. When the two would look alike, the away side
 * takes its second colour, or the theme's colour if that's alike too. */
private fun kits(l: Lineups): Pair<Color?, Color?> {
    fun hex(s: String) = s.removePrefix("#").takeIf { it.length == 6 }?.toLongOrNull(16)?.let { Color(0xFF000000 or it) }
    fun far(a: Color, b: Color) = kotlin.math.sqrt((a.red - b.red).let { it * it } + (a.green - b.green).let { it * it } + (a.blue - b.blue).let { it * it }) > 0.3f
    val home = hex(l.home.color)
    var away = hex(l.away.color)
    if (home != null && away != null && !far(home, away)) away = hex(l.away.alt)?.takeIf { far(home, it) }
    return home to away
}

@Composable
private fun TeamTag(team: Team, modifier: Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Crest(team, 16.dp)
        Spacer(Modifier.width(6.dp))
        Text(
            team.short.ifBlank { team.name },
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** One team's half: rows listed top to bottom, the goalkeeper's row coming in first. */
@Composable
private fun Half(rows: List<List<Player>>, events: List<MatchEvent>, assists: (Player) -> Int, m: Match, kit: Color?, height: androidx.compose.ui.unit.Dp, home: Boolean, shown: Float, modifier: Modifier) {
    Column(modifier.fillMaxWidth().height(height), verticalArrangement = Arrangement.SpaceEvenly) {
        rows.forEachIndexed { i, row ->
            val order = if (home) rows.size - 1 - i else i
            val start = order.toFloat() / (rows.size + 2)
            val t = ((shown - start) / (1f - start)).coerceIn(0f, 1f)
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 4.dp).graphicsLayer {
                    alpha = t
                    scaleX = 0.85f + 0.15f * t
                    scaleY = 0.85f + 0.15f * t
                    translationY = (1f - t) * (if (home) 12 else -12).dp.toPx()
                },
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                // The away side faces the other way, so its left flank is on the viewer's right.
                (if (home) row else row.reversed()).forEach { p ->
                    PitchPlayer(p, events.filter { sameName(it.player, p.name) }, assists(p), home, kit, m, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun PitchPlayer(p: Player, mine: List<MatchEvent>, assists: Int, home: Boolean, kit: Color?, m: Match, modifier: Modifier) {
    val ctx = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val goals = mine.count { it.kind == EventKind.GOAL || it.kind == EventKind.PENALTY }
    val red = mine.any { it.kind == EventKind.RED_CARD }
    val gk = TeamSheets.row(p) == 0
    // Outfield players wear their team's kit colour (the theme's own colours when ESPN gives none); keepers
    // stand apart in the tertiary colour, as their kits do. A faint ring keeps a white or black kit visible.
    val fill = when { gk -> scheme.tertiaryContainer; kit != null -> kit; home -> scheme.primaryContainer; else -> scheme.secondaryContainer }
    val ink = when { gk -> scheme.onTertiaryContainer; kit != null -> if (kit.luminance() > 0.45f) Color(0xFF1A1A1A) else Color.White; home -> scheme.onPrimaryContainer; else -> scheme.onSecondaryContainer }
    Column(modifier.padding(vertical = 2.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(44.dp)) {
            // Only the disc is tappable: it opens Google's line-ups for this match, a tap from the player's card.
            Surface(
                onClick = { searchPlayer(ctx, m) },
                color = fill,
                contentColor = ink,
                shape = CircleShape,
                border = BorderStroke(1.dp, scheme.onSurface.copy(alpha = 0.16f)),
                modifier = Modifier.size(38.dp).align(Alignment.Center),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(p.number, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                }
            }
            if (goals > 0) Surface(
                color = scheme.surface, shape = CircleShape,
                modifier = Modifier.align(Alignment.TopEnd),
            ) {
                Row(Modifier.padding(horizontal = if (goals > 1) 4.dp else 1.dp, vertical = 1.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.SportsSoccer, "Scored", tint = scheme.onSurface, modifier = Modifier.size(14.dp))
                    if (goals > 1) Text("$goals", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(start = 1.dp))
                }
            }
            if (assists > 0) AssistMark(assists, scheme.surface, Modifier.align(Alignment.BottomStart))
            if (red) Box(
                Modifier.align(Alignment.TopStart).padding(start = 3.dp, top = 2.dp)
                    .size(width = 9.dp, height = 12.dp).clip(RoundedCornerShape(2.dp)).background(scheme.error),
            )
            if (p.wentOff) Surface(
                color = scheme.surface, shape = CircleShape,
                modifier = Modifier.align(Alignment.BottomEnd),
            ) {
                Icon(Icons.Rounded.ArrowDownward, "Went off", tint = scheme.onSurfaceVariant, modifier = Modifier.padding(1.dp).size(13.dp))
            }
        }
        Text(
            p.surname.let { if (it.length > 11 && '-' in it) it.replaceFirst("-", "-\n") else it },
            style = MaterialTheme.typography.labelMedium,
            color = scheme.onSurface,
            // A long double-barrelled name ("Alexander-Arnold") breaks at its hyphen rather than losing its end.
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 2.dp),
        )
    }
}

@Composable
private fun Note(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
    )
}

/** One card of players: number, name, goals and cards from the match, came on / went off, and GK/DF/MF/FW. */
@Composable
private fun PlayerList(players: List<Player>, events: List<MatchEvent>, assists: (Player) -> Int) {
    val scheme = MaterialTheme.colorScheme
    Surface(color = scheme.surfaceContainer, shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(vertical = 6.dp)) {
            players.forEachIndexed { i, p ->
                if (i > 0 && p.line != players[i - 1].line && p.starter) {
                    HorizontalDivider(Modifier.padding(horizontal = 20.dp), color = scheme.outlineVariant.copy(alpha = 0.5f))
                }
                val mine = events.filter { sameName(it.player, p.name) }
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 44.dp).padding(horizontal = 20.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(p.number, style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.width(24.dp))
                    Spacer(Modifier.width(16.dp))
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            p.name,
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (!p.starter && !p.cameOn) scheme.onSurfaceVariant else scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        mine.filter { it.kind == EventKind.GOAL || it.kind == EventKind.PENALTY }.forEach {
                            Spacer(Modifier.width(6.dp))
                            Icon(Icons.Rounded.SportsSoccer, "Scored", tint = scheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
                        }
                        assists(p).takeIf { it > 0 }?.let { n ->
                            Spacer(Modifier.width(6.dp))
                            AssistMark(n, scheme.surfaceContainerHighest)
                        }
                        if (mine.any { it.kind == EventKind.RED_CARD }) {
                            Spacer(Modifier.width(6.dp))
                            Box(Modifier.size(width = 9.dp, height = 12.dp).clip(RoundedCornerShape(2.dp)).background(scheme.error))
                        }
                        if (p.cameOn) {
                            Spacer(Modifier.width(6.dp))
                            Icon(Icons.Rounded.ArrowUpward, "Came on", tint = scheme.primary, modifier = Modifier.size(14.dp))
                        }
                        if (p.wentOff) {
                            Spacer(Modifier.width(6.dp))
                            Icon(Icons.Rounded.ArrowDownward, "Went off", tint = scheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(p.line, style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
                }
            }
        }
    }
}

/** The scoreboard writes "K. Havertz", the team sheet "Kai Havertz": match on the surname. */
internal fun sameName(event: String, player: String): Boolean {
    fun last(s: String) = Names.norm(s.trim().substringAfterLast(' ').substringAfterLast('.'))
    return event.isNotBlank() && player.isNotBlank() && (Names.norm(event) == Names.norm(player) || last(event) == last(player))
}

/** Opens the calendar app's new-event screen, pre-filled; nothing is written without the user saving it. */
private fun addToCalendar(ctx: Context, m: Match) {
    val intent = Intent(Intent.ACTION_INSERT)
        .setData(CalendarContract.Events.CONTENT_URI)
        .putExtra(CalendarContract.Events.TITLE, "${m.home.name} vs ${m.away.name}")
        .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, m.kickoff)
        .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, m.kickoff + 2 * 3_600_000L)
        .putExtra(CalendarContract.Events.EVENT_LOCATION, m.venue)
        .putExtra(CalendarContract.Events.DESCRIPTION, listOfNotNull(m.compName, m.stage.takeIf { it.isNotBlank() }).joinToString(" · "))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { ctx.startActivity(intent) }
}
