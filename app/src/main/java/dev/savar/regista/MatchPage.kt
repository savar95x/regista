@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)

package dev.savar.regista

import androidx.compose.foundation.background
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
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
            if (events.isNotEmpty()) item(key = "events") { Events(events) }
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
 * with red cards in between. Penalties say (pen), own goals (og).
 */
@Composable
private fun Events(events: List<MatchEvent>) {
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
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                    if (e.home) EventText(text, e.minute, home = true)
                }
                Box(Modifier.width(36.dp), contentAlignment = Alignment.Center) {
                    if (e.kind == EventKind.RED_CARD) {
                        Box(Modifier.size(width = 10.dp, height = 14.dp).clip(RoundedCornerShape(2.dp)).background(scheme.error))
                    } else {
                        Icon(Icons.Rounded.SportsSoccer, "Goal", tint = scheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                    }
                }
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (!e.home) EventText(text, e.minute, home = false)
                }
            }
        }
    }
}

@Composable
private fun EventText(text: String, minute: String, home: Boolean) {
    val scheme = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (!home && minute.isNotBlank()) Text(minute, style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant, modifier = Modifier.padding(end = 8.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
        if (home && minute.isNotBlank()) Text(minute, style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant, modifier = Modifier.padding(start = 8.dp))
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
    var homeSide by rememberSaveable(m.id) { mutableStateOf(true) }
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
                Segmented(listOf(true, false), homeSide, { if (it) m.home.short.ifBlank { m.home.name } else m.away.short.ifBlank { m.away.name } }, Modifier.fillMaxWidth()) {
                    homeSide = it
                }
                Spacer(Modifier.height(12.dp))
                // Switching team cross-fades the whole sheet, and the new eleven settle onto the pitch.
                AnimatedContent(
                    homeSide,
                    transitionSpec = { (fadeIn(tween(220)) + scaleIn(tween(220), initialScale = 0.97f)) togetherWith fadeOut(tween(120)) },
                    label = "lineup",
                ) { home ->
                    val lineup = if (home) state.lineups.home else state.lineups.away
                    val events = all.filter { it.home == home }
                    Column {
                        Pitch(lineup.starters, events)
                        if (lineup.bench.isNotEmpty()) {
                            Text(
                                "Substitutes",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 16.dp, top = 20.dp, bottom = 8.dp),
                            )
                            PlayerList(lineup.bench, events)
                        }
                    }
                }
            }
        }
    }
}

/**
 * The starting eleven on half a pitch, attacking upwards: goalkeeper at the bottom, then defence, midfield and
 * attack in rows as ESPN's positions place them. Each player is a numbered disc with the surname under it, a ball
 * for each goal, a red card, and an arrow if they went off. The pitch markings are drawn in the theme's own
 * outline colour over faint mowing stripes, so it sits in light and dark like the rest of the app.
 */
@Composable
private fun Pitch(starters: List<Player>, events: List<MatchEvent>) {
    val scheme = MaterialTheme.colorScheme
    val rows = remember(starters) { TeamSheets.rows(starters).reversed() }
    val line = scheme.outlineVariant.copy(alpha = 0.55f)
    val stripe = scheme.onSurface.copy(alpha = 0.025f)
    // Each disc pops in, a row at a time from the goalkeeper up, when the sheet first shows.
    val shown = remember(starters) { Animatable(0f) }
    LaunchedEffect(starters) { shown.animateTo(1f, tween(420 + rows.size * 60)) }
    Surface(color = scheme.surfaceContainer, shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().aspectRatio(0.8f)) {
            Canvas(Modifier.matchParentSize()) {
                val w = size.width
                val h = size.height
                val stroke = Stroke(width = 1.5.dp.toPx())
                val bands = 8
                for (i in 0 until bands step 2) drawRect(stripe, Offset(0f, h * i / bands), Size(w, h / bands))
                // Halfway line with the centre circle at the top, then the box, six-yard box, spot and arc below.
                val pad = 12.dp.toPx()
                drawLine(line, Offset(pad, pad), Offset(w - pad, pad), stroke.width)
                val r = w * 0.16f
                drawArc(line, 0f, 180f, false, Offset(w / 2 - r, pad - r), Size(r * 2, r * 2), style = stroke)
                val boxW = w * 0.62f
                val boxH = h * 0.15f
                drawRect(line, Offset((w - boxW) / 2, h - pad - boxH), Size(boxW, boxH), style = stroke)
                val sixW = w * 0.28f
                val sixH = h * 0.05f
                drawRect(line, Offset((w - sixW) / 2, h - pad - sixH), Size(sixW, sixH), style = stroke)
                val spot = Offset(w / 2, h - pad - boxH * 0.7f)
                drawCircle(line, 2.dp.toPx(), spot)
                val arc = w * 0.1f
                drawArc(line, 218f, 104f, false, Offset(spot.x - arc, spot.y - arc), Size(arc * 2, arc * 2), style = stroke)
            }
            Column(
                Modifier.matchParentSize().padding(top = 28.dp, bottom = 30.dp),
                verticalArrangement = Arrangement.SpaceEvenly,
            ) {
                rows.forEachIndexed { i, row ->
                    // Rows are top (attack) to bottom (goalkeeper); the goalkeeper's row comes in first.
                    val order = rows.size - 1 - i
                    val start = order.toFloat() / (rows.size + 2)
                    val t = ((shown.value - start) / (1f - start)).coerceIn(0f, 1f)
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 4.dp).graphicsLayer {
                            alpha = t
                            scaleX = 0.85f + 0.15f * t
                            scaleY = 0.85f + 0.15f * t
                            translationY = (1f - t) * 12.dp.toPx()
                        },
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        row.forEach { p -> PitchPlayer(p, events.filter { sameName(it.player, p.name) }, Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun PitchPlayer(p: Player, mine: List<MatchEvent>, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    val goals = mine.count { it.kind == EventKind.GOAL || it.kind == EventKind.PENALTY }
    val red = mine.any { it.kind == EventKind.RED_CARD }
    val gk = TeamSheets.row(p) == 0
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(44.dp)) {
            Surface(
                color = if (gk) scheme.tertiaryContainer else scheme.primaryContainer,
                contentColor = if (gk) scheme.onTertiaryContainer else scheme.onPrimaryContainer,
                shape = CircleShape,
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
private fun PlayerList(players: List<Player>, events: List<MatchEvent>) {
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
