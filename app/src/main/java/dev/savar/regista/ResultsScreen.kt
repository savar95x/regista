package dev.savar.regista

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * Scores of the last week's finished matches: the ones Regista would remind you about (same rules as Up next),
 * newest day first. Tap one for the match sheet (score, Search on Google).
 */
@Composable
fun ResultsScreen(onReload: () -> Unit, onSettings: () -> Unit) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(60_000); now = System.currentTimeMillis() } }
    val results = remember(Store.matches, Store.follows, Store.leagues, Store.bigTeams, Store.muted, Store.settings, Store.eloRanks, Store.nationRanks, now) {
        Store.results(now)
    }
    var selected by remember { mutableStateOf<String?>(null) }

    Page("Results", actions = { MoreMenu(onSettings, onReload) }) { pad ->
        LazyColumn(Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(bottom = 24.dp)) {
            if (results.isEmpty()) {
                item(key = "top") { Column { ReloadingBar(); NoResults() } }
            } else {
                if (Store.syncing && Store.sync.at > 0) item(key = "top") { ReloadingBar() } // no empty item otherwise
                results.groupBy { Fmt.dayKey(it.first.kickoff) }.forEach { (_, list) ->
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
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 1.dp).fillMaxWidth(),
                        ) {
                            MatchRow(m, reasons, now, muted = false) { selected = m.id }
                        }
                    }
                }
            }
        }
    }

    val sel = selected?.let { id -> results.firstOrNull { it.first.id == id } }
    if (sel != null) MatchSheet(sel.first, sel.second) { selected = null }
}

@Composable
private fun NoResults() {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 64.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text("No results yet", style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(
            "Scores of the matches Regista reminds you about show here for a week after they finish.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 320.dp),
        )
    }
}
