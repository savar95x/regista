@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package dev.savar.regista

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** Leagues you can follow: the club leagues whose team lists Regista has (see [Comps.clubLeagues]), and the cups. */
private val domestic = Comps.clubLeagues.filterNot { it.startsWith("uefa.") }
private val european = Comps.clubLeagues.filter { it.startsWith("uefa.") }

/** Sub-page: every league, each followed whole with one tap or opened to pick its teams. */
@Composable
fun LeaguesPage(onBack: () -> Unit, onOpen: (String) -> Unit) {
    Page("Leagues", onBack = onBack) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(bottom = 32.dp)) {
            Text(
                "Follow a whole league or cup for every one of its matches, or open a league to pick teams.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
            )
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
                Group("Leagues") { domestic.forEach { slug -> item { LeagueRow(slug) { onOpen(slug) } } } }
                Group("Europe") { european.forEach { slug -> item { LeagueRow(slug) { onOpen(slug) } } } }
                Group("Cups") { Comps.cups.forEach { slug -> item { LeagueRow(slug, onOpen = null) } } }
            }
        }
    }
}

/**
 * A league: tap to open it, the trailing button follows or unfollows the whole league. A cup has no page of its own
 * ([onOpen] null), so tapping the row follows or unfollows it.
 */
@Composable
internal fun LeagueRow(slug: String, onOpen: (() -> Unit)?) {
    val ctx = LocalContext.current
    val following = slug in Store.leagues
    val picked = Store.teamsIn(slug).count { Store.isFollowing(it) }
    val toggle = { if (following) Store.unfollowLeague(ctx, slug) else Store.followLeague(ctx, slug) }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp).clickable(onClick = onOpen ?: toggle)
            .padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RowIcon(Icons.Rounded.EmojiEvents)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(Comps.name(slug), style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val summary = when {
                following -> "Every match"
                picked > 0 -> "$picked team${if (picked == 1) "" else "s"} followed"
                else -> null
            }
            if (summary != null) {
                Text(summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (following) {
            FilledTonalIconButton(onClick = toggle) { Icon(Icons.Rounded.Check, "Unfollow ${Comps.name(slug)}") }
        } else {
            IconButton(onClick = toggle) { Icon(Icons.Rounded.Add, "Follow ${Comps.name(slug)}") }
        }
    }
}

/** Sub-page for one league: follow it whole, or pick from all of its teams. */
@Composable
fun LeaguePage(slug: String, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val name = Comps.name(slug)
    var loading by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var attempt by remember { mutableIntStateOf(0) }
    LaunchedEffect(slug, attempt) {
        if (Store.leagueTeams[slug].isNullOrEmpty()) {
            loading = true
            failed = false
            runCatching { Espn.leagueTeams(slug, nation = false) }
                .onSuccess { if (it.isNotEmpty()) Store.saveLeagueTeams(mapOf(slug to it)) else failed = true }
                .onFailure { failed = true }
            loading = false
        }
    }
    val teams = Store.teamsIn(slug)
    Page(name, onBack = onBack) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(bottom = 32.dp)) {
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
                Group {
                    item {
                        SwitchRow(
                            "Every match",
                            checked = slug in Store.leagues,
                            icon = Icons.Rounded.EmojiEvents,
                            summary = "Reminders for all $name matches",
                        ) { on -> if (on) Store.followLeague(ctx, slug) else Store.unfollowLeague(ctx, slug) }
                    }
                }
                Column {
                    Group("Teams") { teams.forEach { t -> item { LeagueTeamRow(t) } } }
                    when {
                        loading && teams.isEmpty() -> Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { LoadingIndicator() }
                        failed && teams.isEmpty() -> Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                            Text(
                                "Couldn't load the teams",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            TextButton(onClick = { attempt++ }) { Text("Try again") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LeagueTeamRow(t: Team) {
    val ctx = LocalContext.current
    val follow = Store.follows.firstOrNull { (t.id.isNotEmpty() && it.team.id == t.id) || it.team.key == t.key }
    val toggle = { if (follow != null) Store.unfollow(ctx, follow.team) else Store.follow(ctx, t) }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp).clickable(onClick = toggle)
            .padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Crest(t, 36.dp)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(t.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (follow != null) {
                Text(
                    if (follow.mode == FollowMode.ALL) "Every match" else "Big games only",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (follow != null) {
            FilledTonalIconButton(onClick = toggle) { Icon(Icons.Rounded.Check, "Unfollow ${t.name}") }
        } else {
            IconButton(onClick = toggle) { Icon(Icons.Rounded.Add, "Follow ${t.name}") }
        }
    }
}
