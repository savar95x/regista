package dev.savar.regista

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.text.font.FontWeight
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
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** Mock-up only (branch palette-mock): two quiet directions, a timeline and a countdown dial. */
private object Q {
    val bg = Color(0xFF0D0D0F)
    val sheet = Color(0xFF17171A)
    val text = Color(0xFFECEBE8)
    val muted = Color(0xFF86858B)
    val faint = Color(0xFF3A3A3F)
    val line = Color(0xFF26262A)
}

/** Hours from "now" (Tue 5:54 PM) to each mock match's kickoff. */
private val hoursAway = listOf(5.1f, 7.6f, 50.85f, 52.1f, 101.6f)
private val dayWord = listOf("Today", "Wed", "Thu", "Thu", "Sat")

@Composable
private fun PillNav() {
    Box(Modifier.fillMaxWidth().padding(bottom = 20.dp), contentAlignment = Alignment.Center) {
        Row(
            Modifier.clip(CircleShape).background(Color(0xFF1B1B1F)).padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf(Icons.Rounded.CalendarMonth, Icons.Rounded.StarOutline, Icons.Rounded.Settings).forEachIndexed { i, icon ->
                Box(
                    Modifier.size(width = 56.dp, height = 40.dp).clip(CircleShape).background(if (i == 0) Color(0xFF2C2C31) else Color.Transparent),
                    contentAlignment = Alignment.Center,
                ) { Icon(icon, null, tint = if (i == 0) Q.text else Q.muted, modifier = Modifier.size(22.dp)) }
            }
        }
    }
}

@Composable
private fun Teams(m: MMatch, crest: Dp = 18.dp, style: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.bodyLarge) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        MCrest(m.home, crest)
        Spacer(Modifier.width(8.dp))
        Text(m.home.name, style = style, color = Q.text, maxLines = 1)
        Text("  v  ", style = style, color = Q.muted)
        MCrest(m.away, crest)
        Spacer(Modifier.width(8.dp))
        Text(m.away.name, style = style, color = Q.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private fun gapText(h: Float): String = when {
    h < 1 -> "${(h * 60).toInt()} min later"
    h < 24 -> "${h.toInt()} h ${((h % 1) * 60).toInt()} min later"
    else -> "${(h / 24).toInt()} days later".replace("1 days", "1 day")
}

// ───────────────────────── A · Timeline ─────────────────────────
// Distance down the line is time: a match tonight sits close to "now", Saturday sits far below.

@Composable
private fun TimelineUpNext() {
    val ms = MockData.matches
    val top = 196.dp
    val k = 52f
    val ys = ArrayList<Float>()
    hoursAway.forEach { h -> ys += maxOf((ys.lastOrNull() ?: -999f) + 92f, k * sqrt(h)) }
    val lineX = 36.dp
    Box(Modifier.fillMaxSize().background(Q.bg)) {
        Column(Modifier.padding(start = 28.dp, top = 56.dp, end = 28.dp)) {
            Text("Tuesday, 5:54 PM", style = MaterialTheme.typography.labelLarge, color = Q.muted)
            Spacer(Modifier.height(10.dp))
            Text("Next reminder", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Light, color = Q.muted)
            Text("in 4 h 6 min", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Light, color = Q.text)
        }
        // The line, fading out as it runs into the future.
        Canvas(Modifier.fillMaxSize()) {
            val x = lineX.toPx()
            val y0 = top.toPx()
            drawLine(
                Brush.verticalGradient(listOf(Q.faint, Q.faint, Q.faint.copy(alpha = 0f)), startY = y0, endY = size.height),
                Offset(x, y0), Offset(x, size.height), strokeWidth = 1.5.dp.toPx(),
            )
            drawCircle(Q.text.copy(alpha = 0.12f), radius = 11.dp.toPx(), center = Offset(x, y0))
            drawCircle(Q.text, radius = 4.dp.toPx(), center = Offset(x, y0))
            ms.indices.forEach { i ->
                val c = Offset(x, y0 + ys[i].dp.toPx())
                if (i == 0) drawCircle(Q.text, radius = 5.dp.toPx(), center = c)
                else {
                    drawCircle(Q.bg, radius = 5.dp.toPx(), center = c)
                    drawCircle(Q.muted, radius = 5.dp.toPx(), center = c, style = Stroke(1.5.dp.toPx()))
                }
            }
        }
        Text("Now", style = MaterialTheme.typography.labelMedium, color = Q.muted, modifier = Modifier.offset(x = 56.dp, y = top - 9.dp))
        ms.forEachIndexed { i, m ->
            val next = i == 0
            Column(Modifier.offset(x = 60.dp, y = top + ys[i].dp - 22.dp).padding(end = 24.dp)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(m.time, fontSize = 28.sp, fontWeight = FontWeight.Light, color = if (next) Q.text else Q.text.copy(alpha = 0.85f))
                    Spacer(Modifier.width(10.dp))
                    Text(dayWord[i], style = MaterialTheme.typography.labelLarge, color = Q.muted, modifier = Modifier.padding(bottom = 5.dp))
                }
                Spacer(Modifier.height(4.dp))
                Teams(m)
                Spacer(Modifier.height(3.dp))
                Text(m.comp + (if (next) "  ·  in 5 h 6 min" else ""), style = MaterialTheme.typography.labelMedium, color = Q.muted)
            }
            if (i > 0 && ys[i] - ys[i - 1] > 150f) {
                Text(
                    gapText(hoursAway[i] - hoursAway[i - 1]), style = MaterialTheme.typography.labelSmall, color = Q.faint,
                    modifier = Modifier.offset(x = 50.dp, y = top + ((ys[i] + ys[i - 1]) / 2).dp + 4.dp),
                )
            }
        }
        Box(Modifier.align(Alignment.BottomCenter)) { PillNav() }
    }
}

@Composable
private fun TimelineSheet() {
    val m = MockData.matches[1]
    SheetOver({ TimelineUpNext() }) {
        Column(Modifier.background(Q.sheet).padding(horizontal = 28.dp).padding(top = 12.dp, bottom = 28.dp)) {
            Box(Modifier.align(Alignment.CenterHorizontally).size(32.dp, 4.dp).clip(CircleShape).background(Q.faint))
            Spacer(Modifier.height(24.dp))
            Text("Champions League · League phase", style = MaterialTheme.typography.labelLarge, color = Q.muted)
            Spacer(Modifier.height(18.dp))
            listOf(m.home, m.away).forEach { t ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
                    MCrest(t, 34.dp)
                    Spacer(Modifier.width(16.dp))
                    Text(t.name, fontSize = 30.sp, fontWeight = FontWeight.Light, color = Q.text)
                }
            }
            Spacer(Modifier.height(14.dp))
            Text("Wednesday, 1:30 AM  ·  Anfield", style = MaterialTheme.typography.bodyMedium, color = Q.muted)
            Spacer(Modifier.height(36.dp))
            // Reminders on the same line, sideways: where each one fires before kickoff, and where you are now.
            ReminderLine()
            Spacer(Modifier.height(32.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Remind me about this match", style = MaterialTheme.typography.bodyLarge, color = Q.text, modifier = Modifier.weight(1f))
                Switch(true, {}, colors = SwitchDefaults.colors(checkedTrackColor = Q.text, checkedThumbColor = Q.bg, checkedIconColor = Q.bg))
            }
        }
    }
}

@Composable
private fun ReminderLine() {
    // positions along the line (0..1), roughly log-scaled
    val stops = listOf(Triple(0.0f, "1 day", "passed"), Triple(0.58f, "1 hour", "12:30 AM"), Triple(0.86f, "5 min", "1:25 AM"), Triple(1f, "Kickoff", "1:30 AM"))
    val now = 0.36f
    BoxWithConstraints(Modifier.fillMaxWidth().height(64.dp)) {
        val w = maxWidth
        Canvas(Modifier.fillMaxWidth().height(20.dp)) {
            val y = size.height / 2
            drawLine(Q.faint, Offset(0f, y), Offset(size.width * now, y), strokeWidth = 1.5.dp.toPx())
            drawLine(Q.text.copy(alpha = 0.7f), Offset(size.width * now, y), Offset(size.width, y), strokeWidth = 1.5.dp.toPx())
            stops.forEachIndexed { i, (p, _, _) ->
                val c = Offset(size.width * p, y)
                when {
                    i == 0 -> drawCircle(Q.faint, 4.dp.toPx(), c)
                    i == stops.lastIndex -> drawCircle(Q.text, 6.dp.toPx(), c)
                    else -> { drawCircle(Q.sheet, 5.dp.toPx(), c); drawCircle(Q.text, 5.dp.toPx(), c, style = Stroke(1.5.dp.toPx())) }
                }
            }
            drawCircle(Q.text.copy(alpha = 0.15f), 9.dp.toPx(), Offset(size.width * now, y))
            drawCircle(Q.text, 3.dp.toPx(), Offset(size.width * now, y))
        }
        Text("now", style = MaterialTheme.typography.labelSmall, color = Q.muted, modifier = Modifier.offset(x = w * now - 9.dp, y = (-14).dp))
        stops.forEachIndexed { i, (p, a, b) ->
            val x = (w * p - 24.dp).coerceIn(0.dp, w - 56.dp)
            Column(Modifier.offset(x = if (i == 0) 0.dp else x, y = 24.dp)) {
                Text(a, style = MaterialTheme.typography.labelMedium, color = if (i == 0) Q.muted else Q.text)
                Text(b, style = MaterialTheme.typography.labelSmall, color = Q.muted)
            }
        }
    }
}

// ───────────────────────── B · Countdown dial ─────────────────────────
// One match at a time. The ring is the last 24 hours before kickoff (kickoff at the top); the bright arc is
// what's left, and the two dots on it are your reminders.

@Composable
private fun Dial(hoursLeft: Float, size: Dp, inside: @Composable () -> Unit) {
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val stroke = 2.dp.toPx()
            val r = this.size.minDimension / 2 - 14.dp.toPx()
            val tl = Offset(this.size.width / 2 - r, this.size.height / 2 - r)
            drawCircle(Q.line, r, style = Stroke(stroke))
            // 60 quiet minute-ticks around the face
            for (i in 0 until 48) {
                val a = Math.toRadians(i * 7.5 - 90.0)
                val o = r + 7.dp.toPx(); val inn = r + (if (i % 4 == 0) 3 else 5).dp.toPx()
                drawLine(Q.faint, Offset(center.x + (inn * cos(a)).toFloat(), center.y + (inn * sin(a)).toFloat()),
                    Offset(center.x + (o * cos(a)).toFloat(), center.y + (o * sin(a)).toFloat()), strokeWidth = 1.dp.toPx())
            }
            val sweep = 360f * hoursLeft / 24f
            drawArc(
                Brush.sweepGradient(listOf(Q.text, Q.text.copy(alpha = 0.35f), Q.text)),
                startAngle = -90f - sweep, sweepAngle = sweep, useCenter = false,
                topLeft = tl, size = Size(r * 2, r * 2), style = Stroke(3.dp.toPx(), cap = StrokeCap.Round),
            )
            // now, at the arc's start
            val na = Math.toRadians((-90f - sweep).toDouble())
            drawCircle(Q.text, 5.dp.toPx(), Offset(center.x + (r * cos(na)).toFloat(), center.y + (r * sin(na)).toFloat()))
            // reminders: 1 hour and 5 minutes before kickoff
            listOf(1f, 5f / 60f).forEach { h ->
                val a = Math.toRadians((-90f - 360f * h / 24f).toDouble())
                val c = Offset(center.x + (r * cos(a)).toFloat(), center.y + (r * sin(a)).toFloat())
                drawCircle(Q.bg, 4.5.dp.toPx(), c)
                drawCircle(Q.text, 4.5.dp.toPx(), c, style = Stroke(1.5.dp.toPx()))
            }
        }
        inside()
    }
}

@Composable
private fun DialUpNext() {
    val ms = MockData.matches
    val m = ms[0]
    Column(Modifier.fillMaxSize().background(Q.bg)) {
        Column(Modifier.weight(1f).padding(top = 56.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Tuesday, 5:54 PM", style = MaterialTheme.typography.labelLarge, color = Q.muted)
            Spacer(Modifier.height(20.dp))
            Dial(5.1f, 288.dp) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        MCrest(m.home, 34.dp); Spacer(Modifier.width(20.dp)); MCrest(m.away, 34.dp)
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("5:06", fontSize = 64.sp, fontWeight = FontWeight.Thin, color = Q.text, lineHeight = 64.sp)
                    Text("until kickoff", style = MaterialTheme.typography.labelMedium, color = Q.muted)
                }
            }
            Spacer(Modifier.height(8.dp))
            Text("Como v Internazionale", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Light, color = Q.text)
            Spacer(Modifier.height(4.dp))
            Text("11:00 PM  ·  Serie A  ·  reminder at 10:00", style = MaterialTheme.typography.bodyMedium, color = Q.muted)
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ms.indices.forEach { i -> Box(Modifier.size(if (i == 0) 18.dp else 6.dp, 6.dp).clip(CircleShape).background(if (i == 0) Q.text else Q.faint)) }
            }
            Spacer(Modifier.height(28.dp))
            Column(Modifier.fillMaxWidth().padding(horizontal = 28.dp)) {
                Text("Later", style = MaterialTheme.typography.labelLarge, color = Q.muted)
                Spacer(Modifier.height(6.dp))
                ms.drop(1).forEachIndexed { j, x ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.width(84.dp)) {
                            Text(x.time, style = MaterialTheme.typography.bodyLarge, color = Q.text)
                            Text(dayWord[j + 1], style = MaterialTheme.typography.labelSmall, color = Q.muted)
                        }
                        Text("${x.home.name} v ${x.away.name}", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Light,
                            color = Q.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (j < 3) Box(Modifier.fillMaxWidth().height(1.dp).background(Q.line))
                }
            }
        }
        PillNav()
    }
}

@Composable
private fun DialSheet() {
    val m = MockData.matches[1]
    SheetOver({ DialUpNext() }) {
        Column(
            Modifier.background(Q.sheet).fillMaxWidth().padding(horizontal = 28.dp).padding(top = 12.dp, bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.size(32.dp, 4.dp).clip(CircleShape).background(Q.faint))
            Spacer(Modifier.height(20.dp))
            Text("Champions League · League phase", style = MaterialTheme.typography.labelLarge, color = Q.muted)
            Spacer(Modifier.height(8.dp))
            Box(contentAlignment = Alignment.Center) {
                Dial(7.6f, 236.dp) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("1:30", fontSize = 52.sp, fontWeight = FontWeight.Thin, color = Q.text, lineHeight = 52.sp)
                        Text("AM, Wednesday", style = MaterialTheme.typography.labelMedium, color = Q.muted)
                    }
                }
                Text("1 h", style = MaterialTheme.typography.labelSmall, color = Q.muted, modifier = Modifier.offset(x = (-44).dp, y = (-120).dp))
                Text("5 min", style = MaterialTheme.typography.labelSmall, color = Q.muted, modifier = Modifier.offset(x = 6.dp, y = (-126).dp))
            }
            Spacer(Modifier.height(4.dp))
            Teams(m, crest = 24.dp, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Light))
            Spacer(Modifier.height(6.dp))
            Text("Anfield  ·  Big match", style = MaterialTheme.typography.bodyMedium, color = Q.muted)
            Spacer(Modifier.height(28.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Remind me about this match", style = MaterialTheme.typography.bodyLarge, color = Q.text)
                    Text("12:30 AM and 1:25 AM · the day-before one has passed", style = MaterialTheme.typography.bodySmall, color = Q.muted)
                }
                Switch(true, {}, colors = SwitchDefaults.colors(checkedTrackColor = Q.text, checkedThumbColor = Q.bg, checkedIconColor = Q.bg))
            }
        }
    }
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h914dp-xxhdpi")
class QuietMock {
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

    @Test fun timelineUpNext() = shot("quiet_timeline_upnext") { TimelineUpNext() }
    @Test fun timelineSheet() = shot("quiet_timeline_sheet") { TimelineSheet() }
    @Test fun dialUpNext() = shot("quiet_dial_upnext") { DialUpNext() }
    @Test fun dialSheet() = shot("quiet_dial_sheet") { DialSheet() }
}
