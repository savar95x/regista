package dev.savar.regista

import dev.savar.kit.Kit
import dev.savar.kit.KitApp
import dev.savar.kit.Updates

import android.Manifest
import android.annotation.SuppressLint
import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Scoreboard
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Scoreboard
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect

/** What the shared kit needs to know about Regista. */
val RegistaKit = KitApp(name = "Regista", repo = "savar95x/regista", apkName = { "Regista-$it.apk" })

class RegistaApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Kit.init(RegistaKit)
        Store.load(this)
        Reminders.createChannels(this)
        Sync.schedulePeriodic(this)
    }
}

enum class Tab(val label: String, val icon: ImageVector, val selectedIcon: ImageVector) {
    UP_NEXT("Up next", Icons.Outlined.Event, Icons.Rounded.Event),
    RESULTS("Results", Icons.Outlined.Scoreboard, Icons.Rounded.Scoreboard),
    FOLLOWING("Following", Icons.Outlined.StarOutline, Icons.Rounded.Star),
}

class MainActivity : ComponentActivity() {
    private var openMatch by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        Store.load(this)
        openMatch = intent?.getStringExtra(Reminders.EXTRA_MATCH)
        setContent {
            RegistaTheme {
                RegistaRoot(openMatch, onMatchOpened = { openMatch = null })
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.getStringExtra(Reminders.EXTRA_MATCH)?.let { openMatch = it }
    }
}

private fun readHealth(ctx: Context) = Health(
    notifications = Reminders.notificationsAllowed(ctx),
    exact = Reminders.canExact(ctx),
    battery = Reminders.ignoringBatteryOptimizations(ctx),
)

@SuppressLint("BatteryLife")
@Composable
fun RegistaRoot(
    openMatch: String?,
    onMatchOpened: () -> Unit,
    preview: Boolean = false,
    startTab: Tab = Tab.UP_NEXT,
    startBig: Boolean = false,
    startSub: String? = null,
    startSettings: Boolean = false,
    startMatch: String? = null,
    previewHealth: Health? = null,
) {
    val ctx = LocalContext.current
    var tab by rememberSaveable { mutableStateOf(startTab) }
    // Sub-pages of Following, as a back stack joined by "|": "big", "leagues", "league:eng.1".
    var stack by rememberSaveable { mutableStateOf(startSub ?: if (startBig) "big" else "") }
    val subPages = stack.split('|').filter { it.isNotEmpty() }
    fun push(page: String) { stack = (subPages + page).joinToString("|") }
    fun pop() { stack = subPages.dropLast(1).joinToString("|") }
    var search by remember { mutableStateOf<SearchPurpose?>(null) }
    // Settings opens from the ⋮ menu on any tab, over it; back (or a tab) closes it.
    var settingsOpen by rememberSaveable { mutableStateOf(startSettings) }
    val openSettings = { settingsOpen = true }
    // A match's page opens over the tab it was tapped on (Up next, Results, or a reminder); back returns there.
    var matchOpen by rememberSaveable { mutableStateOf(startMatch) }
    val openMatchPage: (String) -> Unit = { matchOpen = it }
    // Each page keeps its saved state (scroll position, collapsed title) while another is shown, so coming back
    // from a match lands where you were in the list.
    val pageStates = rememberSaveableStateHolder()
    val reload = { Sync.syncNow(ctx); Unit }
    var health by remember { mutableStateOf(previewHealth ?: readHealth(ctx)) }
    val prefs = remember { ctx.getSharedPreferences("ui", Context.MODE_PRIVATE) }
    var batteryDismissed by remember { mutableStateOf(prefs.getBoolean("battery_dismissed", false)) }
    var askedNotifications by remember { mutableIntStateOf(0) }

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        health = readHealth(ctx)
        Reminders.rescheduleAsync(ctx)
    }

    // Every return to the app: re-read permissions, rebuild alarms (exact may have been granted), refresh if stale.
    if (!preview) LifecycleResumeEffect(Unit) {
        health = readHealth(ctx)
        Reminders.rescheduleAsync(ctx)
        Sync.syncIfStale(ctx)
        Updates.onResume(ctx) // a newer release shows as a card on Up next
        // First launch: notifications are the whole point, so ask straight away (Android 13+).
        if (Build.VERSION.SDK_INT >= 33 && !health.notifications && !prefs.getBoolean("asked_notifications", false)) {
            prefs.edit().putBoolean("asked_notifications", true).apply()
            askedNotifications++
            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        onPauseOrDispose { }
    }

    fun start(i: Intent) = runCatching { ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
    val fixNotifications: () -> Unit = {
        if (Build.VERSION.SDK_INT >= 33 && !prefs.getBoolean("asked_notifications_twice", false)) {
            prefs.edit().putBoolean("asked_notifications_twice", true).apply()
            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            start(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName))
        }
    }
    val fixExact: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            start(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${ctx.packageName}"))) ||
                start(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}")))
        }
    }
    val fixBattery: () -> Unit = {
        start(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${ctx.packageName}"))) ||
            start(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
    }

    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val undo: (String, () -> Unit) -> Unit = { message, revert ->
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            if (snackbar.showSnackbar(message, "Undo", duration = SnackbarDuration.Short) == SnackbarResult.ActionPerformed) revert()
        }
    }

    val onSubPage = tab == Tab.FOLLOWING && subPages.isNotEmpty()
    BackHandler(enabled = onSubPage) { pop() }
    BackHandler(enabled = !onSubPage && tab != Tab.UP_NEXT) { tab = Tab.UP_NEXT }
    BackHandler(enabled = settingsOpen) { settingsOpen = false }
    BackHandler(enabled = matchOpen != null) { matchOpen = null } // registered last, so it goes first

    CompositionLocalProvider(LocalUndo provides undo) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        snackbarHost = { SnackbarHost(snackbar) },
        // No top inset: each page's top bar draws behind the status bar, so they share a colour.
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                Tab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = tab == t && !settingsOpen,
                        onClick = {
                            if (tab == t && t == Tab.FOLLOWING && !settingsOpen) stack = ""
                            settingsOpen = false
                            matchOpen = null
                            tab = t
                        },
                        icon = { Icon(if (tab == t) t.selectedIcon else t.icon, contentDescription = null) },
                        label = { Text(t.label) },
                    )
                }
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            val page = when {
                matchOpen != null -> "match:$matchOpen"
                settingsOpen -> "settings"
                onSubPage -> subPages.last()
                else -> tab.name
            }
            AnimatedContent(
                page,
                transitionSpec = {
                    val into = targetState.startsWith("match:")
                    val back = initialState.startsWith("match:") && !into
                    when {
                        // The match page slides in from the right over the list, and back out to the right.
                        into -> (slideInHorizontally(tween(300)) { it } + fadeIn(tween(150))) togetherWith fadeOut(tween(300))
                        back -> (fadeIn(tween(220)) togetherWith (slideOutHorizontally(tween(260)) { it } + fadeOut(tween(260))))
                            .apply { targetContentZIndex = -1f }
                        else -> fadeIn(tween(180)) togetherWith fadeOut(tween(120))
                    }
                },
                label = "tab",
            ) { p ->
                pageStates.SaveableStateProvider(p) {
                when (p) {
                    Tab.UP_NEXT.name -> UpNextScreen(
                        health = health,
                        batteryDismissed = batteryDismissed,
                        onFixNotifications = fixNotifications,
                        onFixExact = fixExact,
                        onFixBattery = fixBattery,
                        onDismissBattery = {
                            batteryDismissed = true
                            prefs.edit().putBoolean("battery_dismissed", true).apply()
                        },
                        onFollow = { tab = Tab.FOLLOWING; search = SearchPurpose.FOLLOW },
                        onOpenMatch = openMatchPage,
                        onReload = reload,
                        onSettings = openSettings,
                    )
                    Tab.RESULTS.name -> ResultsScreen(onOpenMatch = openMatchPage, onReload = reload, onSettings = openSettings)
                    Tab.FOLLOWING.name -> FollowingScreen(
                        onSearch = { search = SearchPurpose.FOLLOW },
                        onBigSettings = { push("big") },
                        onLeagues = { push("leagues") },
                        onLeague = { push("league:$it") },
                        onSettings = openSettings,
                        onOpenMatch = openMatchPage,
                    )
                    "big" -> BigSettingsPage(onBack = { pop() }, onAddBig = { search = SearchPurpose.BIG })
                    "leagues" -> LeaguesPage(onBack = { pop() }, onOpen = { push("league:$it") })
                    "settings" -> SettingsScreen(health, fixNotifications, fixExact, fixBattery, onBack = { settingsOpen = false })
                    else -> if (p.startsWith("match:")) MatchPage(p.removePrefix("match:"), onBack = { matchOpen = null })
                        else LeaguePage(p.removePrefix("league:"), onBack = { pop() })
                }
                }
            }
        }
    }

    search?.let { purpose -> TeamSearchSheet(purpose) { search = null } }
    }

    // A tap on a reminder opens that match's page, over Up next.
    androidx.compose.runtime.LaunchedEffect(openMatch) {
        if (openMatch != null) { settingsOpen = false; tab = Tab.UP_NEXT; matchOpen = openMatch; onMatchOpened() }
    }
}
