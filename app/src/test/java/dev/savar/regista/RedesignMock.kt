package dev.savar.regista

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.savar.kit.AppFont
import dev.savar.kit.FontSettings
import dev.savar.kit.Kit
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.net.URL

/**
 * Mock-up only (branch palette-mock): two redesign directions for Up next and the match sheet.
 * Standalone composables with fixed data; nothing here is used by the app.
 */
internal data class MTeam(val name: String, val abbr: String, val crest: String, val colour: Color)
internal data class MMatch(
    val day: String, val time: String, val until: String?, val comp: String, val compShort: String,
    val home: MTeam, val away: MTeam, val reason: String, val venue: String = "",
)

internal object MockData {
    private fun espn(id: String) = "https://a.espncdn.com/i/teamlogos/soccer/500/$id.png"
    val como = MTeam("Como", "COM", espn("2572"), Color(0xFF1D5FBF))
    val inter = MTeam("Internazionale", "INT", espn("110"), Color(0xFF0A2D8F))
    val liverpool = MTeam("Liverpool", "LIV", espn("364"), Color(0xFFC8102E))
    val atletico = MTeam("Atlético Madrid", "ATM", espn("1068"), Color(0xFFCB3524))
    val real = MTeam("Real Madrid", "RMA", espn("86"), Color(0xFFE8C15A))
    val barca = MTeam("Barcelona", "BAR", espn("83"), Color(0xFFA50044))
    val arsenal = MTeam("Arsenal", "ARS", espn("359"), Color(0xFFEF0107))
    val chelsea = MTeam("Chelsea", "CHE", espn("363"), Color(0xFF034694))
    val manUtd = MTeam("Manchester United", "MUN", espn("360"), Color(0xFFDA291C))
    val spurs = MTeam("Tottenham Hotspur", "TOT", espn("367"), Color(0xFF3A4C8F))

    val matches = listOf(
        MMatch("Today", "11:00 PM", "in 5h 6m", "Serie A", "SA", como, inter, "Big game for Como", "Stadio Giuseppe Sinigaglia"),
        MMatch("Tomorrow", "1:30 AM", "in 7h 36m", "Champions League", "UCL", liverpool, atletico, "Big match", "Anfield"),
        MMatch("Thursday 17 December", "8:45 PM", null, "LaLiga", "LL", real, barca, "Following Real Madrid", "Santiago Bernabéu"),
        MMatch("Thursday 17 December", "10:00 PM", null, "Premier League", "PL", arsenal, chelsea, "Big match", "Emirates Stadium"),
        MMatch("Saturday 19 December", "11:30 PM", null, "Conference League", "UECL", manUtd, spurs, "Big match", "Old Trafford"),
    )
}

/** Crests come from the network in CI (cached per run); a monogram if that fails. */
internal object MockCrests {
    private val cache = HashMap<String, Bitmap?>()
    fun get(url: String): Bitmap? = cache.getOrPut(url) {
        runCatching {
            val c = URL(url).openConnection().apply { connectTimeout = 8000; readTimeout = 8000 }
            c.getInputStream().use { BitmapFactory.decodeStream(it) }
        }.getOrNull()
    }
}

private object MockFonts {
    private fun load(url: String, name: String): FontFamily? = runCatching {
        val f = File(System.getProperty("java.io.tmpdir"), name)
        if (!f.exists() || f.length() == 0L) URL(url).openStream().use { i -> f.outputStream().use { i.copyTo(it) } }
        FontFamily(Typeface.createFromFile(f))
    }.getOrNull()

    private const val BASE = "https://raw.githubusercontent.com/google/fonts/main/ofl/barlowcondensed/"
    val condensed by lazy { load(BASE + "BarlowCondensed-SemiBold.ttf", "bc-semibold.ttf") ?: FontFamily.Default }
    val condensedBold by lazy { load(BASE + "BarlowCondensed-Bold.ttf", "bc-bold.ttf") ?: FontFamily.Default }
}

@Composable
internal fun MCrest(t: MTeam, size: Dp, ring: Color? = null) {
    val bmp = MockCrests.get(t.crest)
    Box(
        Modifier.size(size).then(if (ring != null) Modifier.clip(CircleShape).background(ring) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        if (bmp != null) {
            Image(
                bmp.asImageBitmap(), null, contentScale = ContentScale.Fit,
                modifier = Modifier.size(if (ring != null) size * 0.68f else size),
            )
        } else {
            Box(Modifier.size(size).clip(CircleShape).background(t.colour.copy(alpha = 0.35f)), contentAlignment = Alignment.Center) {
                Text(t.abbr, color = Color.White, fontSize = (size.value * 0.28f).sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun MockNav(bg: Color, indicator: Color, selected: Color, unselected: Color) {
    NavigationBar(containerColor = bg) {
        listOf(Icons.Rounded.CalendarMonth to "Up next", Icons.Rounded.StarOutline to "Following", Icons.Rounded.Settings to "Settings")
            .forEachIndexed { i, (icon, label) ->
                NavigationBarItem(
                    selected = i == 0, onClick = {},
                    icon = { Icon(icon, null) }, label = { Text(label) },
                    colors = NavigationBarItemDefaults.colors(
                        indicatorColor = indicator,
                        selectedIconColor = selected, selectedTextColor = selected,
                        unselectedIconColor = unselected, unselectedTextColor = unselected,
                    ),
                )
            }
    }
}

// ───────────────────────── A · Matchday poster ─────────────────────────

private object Poster {
    val bg = Color(0xFF0B0B0D)
    val card = Color(0xFF17171B)
    val text = Color(0xFFF4F2EE)
    val muted = Color(0xFFA19E99)
    val signal = Color(0xFFF4F2EE)
}

@Composable
private fun PosterUpNext() {
    val ms = MockData.matches
    Column(Modifier.fillMaxSize().background(Poster.bg)) {
        Column(Modifier.weight(1f).padding(top = 40.dp)) {
            Row(Modifier.padding(horizontal = 20.dp), verticalAlignment = Alignment.Bottom) {
                Text("Up next", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold, color = Poster.text)
            }
            Spacer(Modifier.height(16.dp))
            PosterHero(ms[0])
            Spacer(Modifier.height(20.dp))
            PosterDay("Tomorrow")
            PosterCard(ms[1])
            PosterDay("Thursday 17 December")
            PosterCard(ms[2])
            Spacer(Modifier.height(8.dp))
            PosterCard(ms[3])
        }
        MockNav(Poster.bg, Color(0xFF2A2A30), Poster.text, Poster.muted)
    }
}

@Composable
private fun PosterDay(s: String) {
    Text(
        s.uppercase(), color = Poster.muted, style = MaterialTheme.typography.labelLarge, letterSpacing = 1.5.sp,
        modifier = Modifier.padding(start = 24.dp, top = 12.dp, bottom = 10.dp),
    )
}

/** The next match, as a poster: both clubs' colours meet in the middle. */
@Composable
private fun PosterHero(m: MMatch) {
    Box(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(248.dp).clip(RoundedCornerShape(32.dp))
            .background(Brush.linearGradient(listOf(m.home.colour, Color(0xFF101014), m.away.colour), start = Offset(0f, 0f), end = Offset(1400f, 900f))),
    ) {
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.15f), Color.Black.copy(alpha = 0.55f)))))
        Column(Modifier.fillMaxSize().padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("TODAY · ${m.comp.uppercase()}", color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.labelLarge, letterSpacing = 1.2.sp)
                Spacer(Modifier.weight(1f))
                Icon(Icons.Rounded.NotificationsActive, null, tint = Color.White, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.weight(1f))
            Row(verticalAlignment = Alignment.CenterVertically) {
                MCrest(m.home, 72.dp, ring = Color.White.copy(alpha = 0.12f))
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(m.time.substringBefore(" "), color = Color.White, fontSize = 52.sp, fontWeight = FontWeight.Black, lineHeight = 52.sp)
                    Text(m.time.substringAfter(" "), color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.labelLarge)
                }
                MCrest(m.away, 72.dp, ring = Color.White.copy(alpha = 0.12f))
            }
            Spacer(Modifier.weight(1f))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${m.home.name.uppercase()}  v  ${m.away.name.uppercase()}", color = Color.White, style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Box(Modifier.clip(CircleShape).background(Color.White).padding(horizontal = 12.dp, vertical = 5.dp)) {
                    Text(m.until ?: "", color = Color.Black, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun PosterCard(m: MMatch) {
    Row(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Poster.card)
            .background(Brush.horizontalGradient(listOf(m.home.colour.copy(alpha = 0.22f), Color.Transparent, m.away.colour.copy(alpha = 0.22f))))
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            MCrest(m.home, 40.dp)
            Spacer(Modifier.height(6.dp))
            Text(m.home.name, color = Poster.text, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Column(Modifier.width(120.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(m.time, color = Poster.text, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
            Text(m.until ?: m.compShort.let { m.comp }, color = Poster.muted, style = MaterialTheme.typography.labelMedium, maxLines = 1)
            Spacer(Modifier.height(4.dp))
            Text(m.reason, color = Poster.text.copy(alpha = 0.8f), style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            MCrest(m.away, 40.dp)
            Spacer(Modifier.height(6.dp))
            Text(m.away.name, color = Poster.text, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun PosterSheet() {
    val m = MockData.matches[1]
    SheetOver({ PosterUpNext() }) {
        Box(
            Modifier.fillMaxWidth().height(300.dp)
                .background(Brush.horizontalGradient(listOf(m.home.colour, Color(0xFF121216), m.away.colour))),
        ) {
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Poster.bg))))
            Box(Modifier.align(Alignment.TopCenter).padding(top = 10.dp).size(36.dp, 4.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.6f)))
            Column(Modifier.fillMaxSize().padding(top = 36.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${m.comp.uppercase()} · LEAGUE PHASE", color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.labelLarge, letterSpacing = 1.2.sp)
                Spacer(Modifier.height(24.dp))
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        MCrest(m.home, 88.dp, ring = Color.White.copy(alpha = 0.12f))
                        Spacer(Modifier.height(10.dp))
                        Text(m.home.name, color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("1:30", color = Color.White, fontSize = 56.sp, fontWeight = FontWeight.Black, lineHeight = 56.sp)
                        Text("AM · TOMORROW", color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.labelLarge)
                    }
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        MCrest(m.away, 88.dp, ring = Color.White.copy(alpha = 0.12f))
                        Spacer(Modifier.height(10.dp))
                        Text("Atlético", color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        Column(Modifier.background(Poster.bg).padding(horizontal = 24.dp).padding(bottom = 24.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Text("Anfield", color = Poster.muted, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                Box(Modifier.clip(CircleShape).border(1.dp, Poster.muted.copy(alpha = 0.5f), CircleShape).padding(horizontal = 12.dp, vertical = 4.dp)) {
                    Text("Big match", color = Poster.text, style = MaterialTheme.typography.labelLarge)
                }
            }
            Spacer(Modifier.height(28.dp))
            Text("REMINDERS", color = Poster.muted, style = MaterialTheme.typography.labelLarge, letterSpacing = 1.5.sp)
            Spacer(Modifier.height(12.dp))
            listOf("A day before" to "Today, 1:30 AM" to false, "An hour before" to "Tomorrow, 12:30 AM" to true, "5 minutes before" to "Tomorrow, 1:25 AM" to true)
                .forEachIndexed { i, (p, on) ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 2.dp)) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(20.dp)) {
                            Box(Modifier.size(12.dp).clip(CircleShape).background(if (on) Poster.text else Poster.muted.copy(alpha = 0.4f)))
                            if (i < 2) Box(Modifier.width(2.dp).height(36.dp).background(Poster.muted.copy(alpha = 0.3f)))
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.offset(y = if (i < 2) (-14).dp else 0.dp)) {
                            Text(p.first, color = if (on) Poster.text else Poster.muted, style = MaterialTheme.typography.bodyLarge)
                            Text(if (on) p.second else "Passed", color = Poster.muted, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Remind me about this match", color = Poster.text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                Switch(true, {}, colors = SwitchDefaults.colors(checkedTrackColor = Poster.text, checkedThumbColor = Poster.bg))
            }
        }
    }
}

// ───────────────────────── B · Fixture board ─────────────────────────

private object Board {
    val bg = Color.Black
    val line = Color(0xFF26262A)
    val text = Color(0xFFF2F2F2)
    val muted = Color(0xFF8C8C92)
    val signal = Color(0xFFFFC21A) // one colour, only for what fires next
}

private val boardTime: TextStyle @Composable get() = TextStyle(fontFamily = MockFonts.condensedBold, fontSize = 34.sp, lineHeight = 34.sp, letterSpacing = 0.sp)
private val boardTeam: TextStyle @Composable get() = TextStyle(fontFamily = MockFonts.condensed, fontSize = 22.sp, lineHeight = 24.sp, letterSpacing = 0.3.sp)
private val boardSmall: TextStyle @Composable get() = TextStyle(fontFamily = MockFonts.condensed, fontSize = 14.sp, letterSpacing = 1.2.sp)

@Composable
private fun BoardUpNext() {
    val ms = MockData.matches
    Column(Modifier.fillMaxSize().background(Board.bg)) {
        Column(Modifier.weight(1f).padding(top = 40.dp)) {
            Text("UP NEXT", style = TextStyle(fontFamily = MockFonts.condensedBold, fontSize = 44.sp, letterSpacing = 1.sp), color = Board.text,
                modifier = Modifier.padding(horizontal = 20.dp))
            Row(Modifier.padding(horizontal = 20.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(Board.signal))
                Spacer(Modifier.width(8.dp))
                Text("NEXT REMINDER 10:00 PM · COMO v INTER", style = boardSmall, color = Board.signal)
            }
            Spacer(Modifier.height(12.dp))
            var last = ""
            ms.forEach { m ->
                if (m.day != last) { BoardDay(m.day); last = m.day }
                BoardRow(m, next = m === ms[0])
            }
        }
        MockNav(Board.bg, Color(0xFF222226), Board.text, Board.muted)
    }
}

@Composable
private fun BoardDay(s: String) {
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(s.uppercase(), style = boardSmall, color = Board.muted)
        Spacer(Modifier.width(12.dp))
        Box(Modifier.weight(1f).height(1.dp).background(Board.line))
    }
}

@Composable
private fun BoardRow(m: MMatch, next: Boolean) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.width(92.dp)) {
            Text(m.time.substringBefore(" "), style = boardTime, color = if (next) Board.signal else Board.text)
            Text(m.time.substringAfter(" ") + (m.until?.let { "  ${it.uppercase()}" } ?: ""), style = boardSmall.copy(fontSize = 12.sp), color = Board.muted, maxLines = 1)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            BoardTeam(m.home)
            BoardTeam(m.away)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(m.compShort, style = boardSmall, color = Board.text)
            Spacer(Modifier.height(4.dp))
            Text(
                when {
                    m.reason.startsWith("Following") -> "FOLLOWING"
                    m.reason.startsWith("Big game for") -> "BIG GAME"
                    else -> "BIG MATCH"
                },
                style = boardSmall.copy(fontSize = 11.sp), color = Board.muted,
            )
        }
    }
}

@Composable
private fun BoardTeam(t: MTeam) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(4.dp).height(22.dp).clip(RoundedCornerShape(2.dp)).background(t.colour))
        Spacer(Modifier.width(10.dp))
        MCrest(t, 22.dp)
        Spacer(Modifier.width(10.dp))
        Text(t.name.uppercase(), style = boardTeam, color = Board.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun BoardSheet() {
    val m = MockData.matches[1]
    SheetOver({ BoardUpNext() }) {
        Column(Modifier.background(Color(0xFF111113)).padding(horizontal = 24.dp).padding(top = 12.dp, bottom = 24.dp)) {
            Box(Modifier.align(Alignment.CenterHorizontally).size(36.dp, 4.dp).clip(CircleShape).background(Board.muted.copy(alpha = 0.6f)))
            Spacer(Modifier.height(20.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("CHAMPIONS LEAGUE · LEAGUE PHASE", style = boardSmall, color = Board.muted, modifier = Modifier.weight(1f))
                Text("BIG MATCH", style = boardSmall, color = Board.text)
            }
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text("1:30", style = TextStyle(fontFamily = MockFonts.condensedBold, fontSize = 88.sp, lineHeight = 84.sp), color = Board.text)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.padding(bottom = 12.dp)) {
                    Text("AM", style = boardTeam, color = Board.text)
                    Text("TOMORROW · WED 16 DEC", style = boardSmall, color = Board.muted)
                }
            }
            Spacer(Modifier.height(16.dp))
            BoardSheetTeam(m.home, "HOME")
            Spacer(Modifier.height(10.dp))
            BoardSheetTeam(m.away, "AWAY")
            Spacer(Modifier.height(14.dp))
            Text("ANFIELD, LIVERPOOL", style = boardSmall, color = Board.muted)
            Spacer(Modifier.height(18.dp))
            Perforation()
            Spacer(Modifier.height(18.dp))
            Text("REMINDERS", style = boardSmall, color = Board.muted)
            Spacer(Modifier.height(8.dp))
            listOf(Triple("T−1 DAY", "TODAY 1:30 AM", false), Triple("T−1 HOUR", "TOMORROW 12:30 AM", true), Triple("T−5 MIN", "TOMORROW 1:25 AM", true))
                .forEach { (k, v, on) ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(k, style = boardTeam.copy(fontSize = 20.sp), color = if (on) Board.text else Board.muted, modifier = Modifier.width(110.dp))
                        Text(if (on) v else "PASSED", style = boardTeam.copy(fontSize = 20.sp), color = if (on && k == "T−1 HOUR") Board.signal else Board.muted, modifier = Modifier.weight(1f))
                    }
                }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Remind me about this match", color = Board.text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                Switch(true, {}, colors = SwitchDefaults.colors(checkedTrackColor = Board.signal, checkedThumbColor = Color.Black))
            }
        }
    }
}

@Composable
private fun BoardSheetTeam(t: MTeam, side: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(6.dp).height(40.dp).clip(RoundedCornerShape(3.dp)).background(t.colour))
        Spacer(Modifier.width(14.dp))
        MCrest(t, 40.dp)
        Spacer(Modifier.width(14.dp))
        Text(t.name.uppercase(), style = boardTeam.copy(fontSize = 28.sp, lineHeight = 30.sp), color = Board.text, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(side, style = boardSmall, color = Board.muted)
    }
}

@Composable
private fun Perforation() {
    Canvas(Modifier.fillMaxWidth().height(2.dp)) {
        drawLine(Board.muted.copy(alpha = 0.5f), Offset(0f, 0f), Offset(size.width, 0f), strokeWidth = 3f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 12f)))
    }
}

/** A bottom sheet drawn over the screen behind it (dimmed), the way the real ModalBottomSheet looks. */
@Composable
internal fun SheetOver(behind: @Composable () -> Unit, sheet: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize()) {
        behind()
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.6f)))
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)),
            content = sheet,
        )
    }
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h914dp-xxhdpi")
class RedesignMock {
    @get:Rule val compose = createComposeRule()
    private val out = File(System.getProperty("shots.dir") ?: "build/shots").apply { mkdirs() }

    private fun shot(name: String, content: @Composable () -> Unit) {
        Kit.init(RegistaKit)
        AppFont.force(FontSettings())
        ThemePrefs.force(ThemeMode.DARK, true)
        compose.mainClock.autoAdvance = false
        compose.setContent { RegistaTheme { MaterialTheme(colorScheme = darkColorScheme(), typography = MaterialTheme.typography) { content() } } }
        compose.mainClock.advanceTimeBy(1_000)
        val bmp = compose.onRoot().captureToImage().asAndroidBitmap()
        File(out, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun posterUpNext() = shot("redesign_poster_upnext") { PosterUpNext() }
    @Test fun posterSheet() = shot("redesign_poster_sheet") { PosterSheet() }
    @Test fun boardUpNext() = shot("redesign_board_upnext") { BoardUpNext() }
    @Test fun boardSheet() = shot("redesign_board_sheet") { BoardSheet() }
}
