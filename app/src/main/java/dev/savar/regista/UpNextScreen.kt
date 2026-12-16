@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)

package dev.savar.regista

import dev.savar.kit.UpdateCard

import android.content.Context
import android.content.Intent
import android.provider.CalendarContract
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/** System states that can stop reminders from arriving, re-read on every resume. */
data class Health(val notifications: Boolean = true, val exact: Boolean = true, val battery: Boolean = true)

@Composable
fun UpNextScreen(
    health: Health,
    batteryDismissed: Boolean,
    onFixNotifications: () -> Unit,
    onFixExact: () -> Unit,
    onFixBattery: () -> Unit,
    onDismissBattery: () -> Unit,
    onFollow: () -> Unit,
    openMatch: String?,
    onMatchOpened: () -> Unit,
    onReload: () -> Unit,
    onSettings: () -> Unit,
) {
    // Ticks every minute so "in 12 min" and the "now" cut-off stay current.
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(30_000); now = System.currentTimeMillis() } }

    // Every choice the rules read is a key, so a follow (team or whole league) shows up at once, from the
    // fixtures already on the phone: nothing is downloaded again.
    val entries = remember(Store.matches, Store.follows, Store.leagues, Store.bigTeams, Store.muted, Store.settings, Store.eloRanks, Store.nationRanks, now) { Store.upNext(now) }
    val upcoming = entries.filter { it.first.kickoff > now - 150 * 60_000L }
    var selected by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(openMatch) { if (openMatch != null) { selected = openMatch; onMatchOpened() } }

    Page("Up next", actions = { MoreMenu(onSettings, onReload) }) { pad ->
        LazyColumn(Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(bottom = 24.dp)) {
            item(key = "top") {
                // One item: the reload bar and the update card are 0 px tall most of the time, and empty items at
                // the top of a lazy list can misplace the rows after a fling.
                Column {
                    ReloadingBar()
                    NextReminderLine(now) { selected = it }
                    UpdateCard(Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                }
            }

            if (!health.notifications) item {
                HealthCard(Icons.Rounded.NotificationsOff, "Notifications are off", "Regista can't remind you without them.", "Allow", onFixNotifications)
            } else if (!health.exact) item {
                HealthCard(Icons.Rounded.Schedule, "Reminders may be late", "Allow exact alarms so the 5-minute reminder lands on time.", "Allow", onFixExact)
            } else if (!health.battery && !batteryDismissed) item {
                HealthCard(Icons.Rounded.BatteryAlert, "Battery saver may block reminders", "Let Regista run unrestricted so OxygenOS doesn't hold alarms back.", "Fix", onFixBattery, onDismissBattery)
            }

            when {
                upcoming.isEmpty() && Store.sync.at == 0L -> item { Loading() }
                upcoming.isEmpty() -> item { Empty(onFollow) }
                else -> {
                    val days = upcoming.groupBy { Fmt.dayKey(it.first.kickoff) }
                    days.forEach { (_, list) ->
                        item(key = "h" + list.first().first.id) {
                            Text(
                                Fmt.dayHeader(list.first().first.kickoff, now),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(start = 32.dp, end = 24.dp, top = 20.dp, bottom = 8.dp),
                            )
                        }
                        items(list.size, key = { list[it].first.id }) { i ->
                            val (m, reasons) = list[i]
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                shape = groupShape(i, list.size),
                                // Fade rows in and out when the list changes, but don't slide them: the slide also ran while the big
                                // title expanded after a fling to the top, leaving cards missing and then flying in late.
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 1.dp).fillMaxWidth().animateItem(placementSpec = null),
                            ) {
                                MatchRow(m, reasons, now, muted = m.id in Store.muted) { selected = m.id }
                            }
                        }
                    }
                }
            }
            item { SyncFooter() }
        }
    }

    val sel = selected?.let { id -> entries.firstOrNull { it.first.id == id } ?: Store.matches.firstOrNull { it.id == id }?.let { it to emptyList() } }
    if (sel != null) MatchSheet(sel.first, sel.second) { selected = null }
}

@Composable
private fun NextReminderLine(now: Long, onOpen: (String) -> Unit) {
    val next = remember(Store.matches, Store.settings, Store.muted, Store.follows, Store.leagues, Store.bigTeams, now) { Reminders.plan(now).firstOrNull() }
    val text = when {
        next != null -> "Next reminder ${Fmt.until(next.third, now)} · ${next.first.home.short} vs ${next.first.away.short}"
        Store.follows.isEmpty() && !Store.settings.bigMatchesOn -> "Follow teams to get reminders"
        else -> "No reminders scheduled"
    }
    // Tapping the line opens the match it's about.
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (next != null) Modifier.clickable { onOpen(next.first.id) } else Modifier)
            .padding(start = 24.dp, end = 24.dp, top = 4.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            if (next != null) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsOff,
            contentDescription = null,
            tint = if (next != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun MatchRow(m: Match, reasons: List<Reason>, now: Long, muted: Boolean, onClick: () -> Unit) {
    val ctx = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .alpha(if (muted) 0.55f else 1f),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.width(84.dp)) {
            when {
                m.hasScore -> {
                    Text("FT", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(Fmt.time(ctx, m.kickoff), style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                }
                m.status == Status.LIVE || (m.kickoff <= now && m.status == Status.SCHEDULED) -> LivePill()
                m.status == Status.POSTPONED -> Text("Postponed", style = MaterialTheme.typography.labelLarge, color = scheme.error)
                m.timeTbd -> Text("TBD", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                else -> {
                    Text(
                        Fmt.time(ctx, m.kickoff),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        textDecoration = if (m.status == Status.POSTPONED) TextDecoration.LineThrough else null,
                    )
                    if (m.kickoff - now < 24 * 3_600_000L) {
                        Text(Fmt.untilShort(m.kickoff, now), style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                    }
                }
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            TeamLine(m.home, if (m.hasScore) m.homeScore else null, m.homePens, won = m.won(home = true))
            TeamLine(m.away, if (m.hasScore) m.awayScore else null, m.awayPens, won = m.won(home = false))
            Text(
                // A followed league already says the competition: "Following LaLiga", not "LaLiga · Following LaLiga".
                listOfNotNull(m.compName.takeUnless { reasons.firstOrNull() is Reason.League }, reasons.firstOrNull()?.label).joinToString("  ·  "),
                style = MaterialTheme.typography.labelMedium,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        // Reminders are the default, so only the exception gets an icon.
        if (muted && !m.hasScore) {
            Spacer(Modifier.width(8.dp))
            Icon(Icons.Rounded.NotificationsOff, contentDescription = "Muted", tint = scheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        }
    }
}

/** Who won, for bold: true/false for this side, null for a draw (a shoot-out decides it) or no score. */
private fun Match.won(home: Boolean): Boolean? {
    if (!hasScore) return null
    val (a, b) = if (homeScore != awayScore) homeScore!! to awayScore!! else (homePens ?: return null) to (awayPens ?: return null)
    if (a == b) return null
    return if (home) a > b else b > a
}

@Composable
private fun TeamLine(t: Team, score: Int? = null, pens: Int? = null, won: Boolean? = null) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Crest(t, 24.dp)
        Spacer(Modifier.width(10.dp))
        Text(
            t.name,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (won == true) FontWeight.SemiBold else null,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (score != null) {
            Spacer(Modifier.width(8.dp))
            if (pens != null) Text(
                "($pens)",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = 6.dp),
            )
            Text(
                score.toString(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = if (won == false) FontWeight.Normal else FontWeight.SemiBold,
                color = if (won == false) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.End,
                modifier = Modifier.widthIn(min = 20.dp),
            )
        }
    }
}

/** A thin wavy line under the title while fixtures reload (Reload in the ⋮ menu, or on opening the app). */
@Composable
internal fun ReloadingBar() {
    androidx.compose.animation.AnimatedVisibility(Store.syncing && Store.sync.at > 0) {
        LinearWavyProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 4.dp))
    }
}

@Composable
private fun LivePill() {
    Surface(color = MaterialTheme.colorScheme.errorContainer, shape = CircleShape) {
        Text(
            "Live",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
        )
    }
}

@Composable
private fun HealthCard(
    icon: ImageVector,
    title: String,
    body: String,
    action: String,
    onAction: () -> Unit,
    onDismiss: (() -> Unit)? = null,
) {
    Surface(
        color = MaterialTheme.colorScheme.tertiaryContainer,
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth(),
    ) {
        Column(Modifier.padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
                Spacer(Modifier.width(12.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onTertiaryContainer)
            }
            Text(
                body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.padding(start = 36.dp, top = 4.dp, end = 8.dp),
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                val on = MaterialTheme.colorScheme.onTertiaryContainer
                if (onDismiss != null) TextButton(onClick = onDismiss) { Text("Not now", color = on) }
                TextButton(onClick = onAction) { Text(action, color = on, fontWeight = FontWeight.SemiBold) }
            }
        }
    }
}

@Composable
private fun Loading() {
    Column(Modifier.fillMaxWidth().padding(top = 96.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        LoadingIndicator(Modifier.size(64.dp))
        Spacer(Modifier.height(16.dp))
        Text("Fetching fixtures…", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Store.sync.error?.let {
            val ctx = LocalContext.current
            Spacer(Modifier.height(8.dp))
            Text(
                it,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 32.dp),
            )
            if (!Store.syncing) {
                Spacer(Modifier.height(16.dp))
                FilledTonalButton(onClick = { Sync.syncNow(ctx) }) { Text("Try again") }
            }
        }
    }
}

@Composable
private fun Empty(onFollow: () -> Unit) {
    val nothing = Store.follows.isEmpty() && !Store.settings.bigMatchesOn
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 64.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val shape = MaterialShapes.Cookie9Sided.toShape()
        Box(
            Modifier.size(112.dp).clip(shape),
            contentAlignment = Alignment.Center,
        ) {
            Surface(color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxSize()) {}
            Icon(Icons.Rounded.SportsSoccer, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(52.dp))
        }
        Spacer(Modifier.height(24.dp))
        Text(
            if (nothing) "Nothing to remind you about" else "No matches in the next two weeks",
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            if (nothing) "Follow a team, or turn on big matches." else "Follow more teams or widen what counts as a big match.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 320.dp),
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = onFollow) {
            Icon(Icons.Rounded.Add, null, Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Follow a team")
        }
    }
}

@Composable
private fun SyncFooter() {
    val s = Store.sync
    val text = buildString {
        append(if (Store.syncing) "Updating…" else "Updated ${Fmt.ago(s.at)}")
        if (s.source.isNotBlank()) append(" · ${s.source}")
    }
    Column(Modifier.fillMaxWidth().padding(top = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (s.error != null && s.at > 0) {
            Text(
                "Last try failed: ${s.error}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 32.dp, vertical = 4.dp),
            )
        }
    }
}

/** Match details: the face-off, why it's here, when each reminder fires, and a mute switch. */
@Composable
fun MatchSheet(m: Match, reasons: List<Reason>, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val muted = m.id in Store.muted
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = state) {
        Column(Modifier.fillMaxWidth().padding(bottom = 24.dp).animateContentSize()) {
            Text(
                listOfNotNull(m.compName, m.stage.takeIf { it.isNotBlank() }).joinToString(" · "),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
            )
            Spacer(Modifier.height(20.dp))
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                FaceOffTeam(m.home, Modifier.weight(1f))
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 8.dp)) {
                    Text(
                        when {
                            m.hasScore -> "${m.homeScore} – ${m.awayScore}"
                            m.timeTbd -> "TBD"
                            else -> Fmt.time(ctx, m.kickoff)
                        },
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (m.hasScore && m.homePens != null && m.awayPens != null) Text(
                        "${m.homePens} – ${m.awayPens} on penalties",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        (if (m.hasScore) "Full time · " else "") + Fmt.dayWord(ctx, m.kickoff).replaceFirstChar { it.uppercase() },
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                FaceOffTeam(m.away, Modifier.weight(1f))
            }
            if (m.venue.isNotBlank()) {
                Text(
                    m.venue,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp, start = 24.dp, end = 24.dp),
                )
            }
            if (reasons.isNotEmpty()) {
                Row(
                    Modifier.fillMaxWidth().padding(top = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                ) {
                    reasons.take(3).forEach { r ->
                        Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = CircleShape) {
                            Text(
                                r.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }
            FlowRow(
                Modifier.fillMaxWidth().padding(top = 20.dp, start = 16.dp, end = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (!m.hasScore && !m.timeTbd && m.kickoff > System.currentTimeMillis()) {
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
            // Once it's over there's nothing left to remind you about.
            if (!m.hasScore) {
            Spacer(Modifier.height(24.dp))
            Column(Modifier.padding(horizontal = 16.dp)) {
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
                        SwitchRow(
                            "Remind me about this match",
                            checked = !muted,
                            icon = Icons.Rounded.Notifications,
                        ) { on -> Store.setMuted(ctx, m.id, !on) }
                    }
                }
            }
            }
        }
    }
}

@Composable
private fun FaceOffTeam(t: Team, modifier: Modifier) {
    val ctx = LocalContext.current
    val follow = Store.follows.firstOrNull { (it.team.id.isNotEmpty() && it.team.id == t.id) || it.team.key == t.key }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Crest(t, 64.dp)
        Spacer(Modifier.height(10.dp))
        Text(
            t.name,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(6.dp))
        // Follow straight from a match you found through big matches; tap again to unfollow.
        Chip(
            selected = follow != null,
            onClick = { if (follow != null) Store.unfollow(ctx, follow.team) else Store.follow(ctx, t) },
        ) { Text(if (follow != null) "Following" else "Follow") }
    }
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

@Composable
private fun ReminderLine(title: String, value: String, active: Boolean) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
