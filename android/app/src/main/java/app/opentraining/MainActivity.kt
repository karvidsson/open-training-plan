package app.opentraining

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.QueryStats
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import app.opentraining.otp.YouTube
import app.opentraining.training.RestService
import app.opentraining.training.Schedule
import app.opentraining.ui.AdjustScreen
import app.opentraining.ui.AskStepsScreen
import app.opentraining.ui.BackupScreen
import app.opentraining.ui.C
import app.opentraining.ui.ConfirmDialog
import app.opentraining.ui.CompareScreen
import app.opentraining.ui.ExerciseScreen
import app.opentraining.ui.FinishSummaryScreen
import app.opentraining.ui.GetPlanScreen
import app.opentraining.ui.HistoryScreen
import app.opentraining.ui.ImportScreen
import app.opentraining.ui.Inbox
import app.opentraining.ui.Kind
import app.opentraining.ui.Btn
import app.opentraining.ui.OnboardingScreen
import app.opentraining.ui.OpenTrainingTheme
import app.opentraining.ui.Loads
import app.opentraining.ui.LocalLoads
import app.opentraining.ui.BandsScreen
import androidx.compose.runtime.CompositionLocalProvider
import app.opentraining.ui.PlanSavedScreen
import app.opentraining.ui.PlanScreen
import app.opentraining.ui.ProfileEditScreen
import app.opentraining.ui.ProgressScreen
import app.opentraining.ui.SessionDetailScreen
import app.opentraining.ui.SettingsScreen
import app.opentraining.ui.TodayScreen
import app.opentraining.ui.VersionsScreen
import app.opentraining.ui.WorkoutScreen
import app.opentraining.ui.ticker
import app.opentraining.update.UpdatesScreen
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import android.graphics.Color as AColor

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(SystemBarStyle.dark(AColor.TRANSPARENT), SystemBarStyle.dark(AColor.TRANSPARENT))
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) receive(intent)
        val app = application as OpenTrainingApp
        setContent {
            OpenTrainingTheme {
                val bands by app.repo.bands.collectAsState()
                val choices by app.repo.loadChoices.collectAsState()
                val loads = remember(bands, choices) { Loads(bands, choices, app.repo::exerciseKey, app.repo::setLoadChoice) }
                CompositionLocalProvider(LocalLoads provides loads) {
                    Box(Modifier.fillMaxSize().background(C.bg).safeDrawingPadding()) { AppNav(app) }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        receive(intent)
    }

    /** Text (or a JSON file) shared from an AI app lands on the import screen; the rest notification opens the workout. */
    private fun receive(intent: Intent?) {
        if (intent?.action == ACTION_OPEN_WORKOUT) { openWorkout.value = System.nanoTime(); return }
        if (intent?.action != Intent.ACTION_SEND) return
        val text = intent.getStringExtra(Intent.EXTRA_TEXT)
            ?: streamUri(intent)?.let { uri -> runCatching { contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } }.getOrNull() }
        if (text != null) Inbox.text.value = text
    }

    @Suppress("DEPRECATION")
    private fun streamUri(intent: Intent): Uri? =
        if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        else intent.getParcelableExtra(Intent.EXTRA_STREAM)

    companion object {
        const val ACTION_OPEN_WORKOUT = "app.opentraining.OPEN_WORKOUT"
        val openWorkout = MutableStateFlow(0L)
    }
}

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab("today", "Today", Icons.Filled.FitnessCenter),
    Tab("plan", "Plan", Icons.Filled.CalendarMonth),
    Tab("progress", "Progress", Icons.Filled.QueryStats),
)

@Composable
private fun AppNav(app: OpenTrainingApp) {
    val nav = rememberNavController()
    val scope = rememberCoroutineScope()
    val profile by app.repo.profile.collectAsState()
    val inbox by Inbox.text.collectAsState()
    val openWorkout by MainActivity.openWorkout.collectAsState()
    val draft by app.workout.draft.collectAsState()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val start = remember { if (profile == null) "onboarding" else "today" }
    // Asked once per app start: a workout left running for hours is finished or discarded.
    var staleAsked by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(inbox) {
        if (inbox != null && route != "import") nav.navigate("import")
    }
    LaunchedEffect(openWorkout) {
        if (openWorkout != 0L && app.workout.draft.value != null && route != "workout") nav.navigate("workout")
    }

    Column(Modifier.fillMaxSize()) {
        NavHost(nav, startDestination = start, modifier = Modifier.weight(1f)) {
            composable("onboarding") { OnboardingScreen(app.repo, nav) }
            composable("today") { TodayScreen(app, nav) }
            composable("plan") { PlanScreen(app, nav) }
            composable("progress") { ProgressScreen(app, nav) }
            composable("getplan") { GetPlanScreen(app.repo, nav) }
            composable("ask/{kind}/{step}", listOf(navArgument("kind") { type = NavType.StringType }, navArgument("step") { type = NavType.IntType })) {
                AskStepsScreen(nav, it.arguments!!.getString("kind")!!, it.arguments!!.getInt("step"))
            }
            composable("adjust") { AdjustScreen(app.repo, nav) }
            composable("import") { ImportScreen(app, nav) }
            composable("saved") { PlanSavedScreen(app, nav) }
            composable("workout") { WorkoutScreen(app, nav) }
            composable("summary/{id}", listOf(navArgument("id") { type = NavType.LongType })) { FinishSummaryScreen(app, nav, it.arguments!!.getLong("id")) }
            composable("settings") { SettingsScreen(app, nav) }
            composable("bands") { BandsScreen(app, nav) }
            composable("profile") { ProfileEditScreen(app.repo, nav) }
            composable("backup") { BackupScreen(app, nav) }
            composable("updates") { UpdatesScreen { nav.popBackStack() } }
            composable("versions") { VersionsScreen(app, nav) }
            composable("compare/{rowId}", listOf(navArgument("rowId") { type = NavType.LongType })) { CompareScreen(app, nav, it.arguments!!.getLong("rowId")) }
            composable("exercise/{key}", listOf(navArgument("key") { type = NavType.StringType })) { ExerciseScreen(app, nav, it.arguments!!.getString("key")!!) }
            composable("history") { HistoryScreen(app, nav) }
            composable("session/{id}", listOf(navArgument("id") { type = NavType.LongType })) { SessionDetailScreen(app, nav, it.arguments!!.getLong("id")) }
        }
        val onTab = route in tabs.map { it.route } || route == "exercise/{key}" || route == "history" || route == "session/{id}" || route == "versions"
        SnackHost()
        if (onTab && draft != null) MiniBar(app) { nav.navigate("workout") }
        if (onTab) BottomBar(nav, route)
    }

    val d = draft
    if (d != null && !staleAsked && route != "workout" && Schedule.isStale(d.startedAt, System.currentTimeMillis())) {
        val started = java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(java.util.Date(d.startedAt))
        val day = java.text.SimpleDateFormat("EEE d MMM", java.util.Locale.getDefault()).format(java.util.Date(d.startedAt))
        ConfirmDialog(
            "Still training?",
            "${d.sessionName} started $day at $started and is still open, with ${d.doneSets} of ${d.totalSets} sets logged. Finish now to save those sets, or discard it.",
            onDismiss = { staleAsked = true },
        ) {
            Btn("Finish & save", Kind.Primary) {
                staleAsked = true
                scope.launch {
                    val a = app.repo.activePlanNow() ?: return@launch
                    app.workout.finish(a)?.let { id -> nav.navigate("summary/$id") }
                }
            }
            Btn("Discard workout", Kind.Danger) { staleAsked = true; app.workout.discard() }
            Btn("Keep it open", Kind.Ghost) { staleAsked = true }
        }
    }
}

/** Shown above the nav bar on every tab while a workout runs (P12). */
@Composable
private fun MiniBar(app: OpenTrainingApp, onOpen: () -> Unit) {
    val d = app.workout.draft.collectAsState().value ?: return
    val rest by app.workout.rest.collectAsState()
    val now = ticker()
    val cur = d.current
    val r = rest
    val line1 = when {
        r != null -> {
            val n = r.next?.let { d.exercises.getOrNull(it.exercise)?.let { e -> " · next set ${r.next.set + 1} of ${e.sets.size}" } } ?: ""
            "Rest ${YouTube.clock(r.remainingS(now))}$n"
        }
        cur == null -> "All ${d.totalSets} sets logged"
        else -> {
            val e = d.exercises[cur]
            "Set ${e.sets.indexOfFirst { it.reps == null } + 1} of ${e.sets.size} next"
        }
    }
    val name = (r?.next?.exercise ?: cur)?.let { d.exercises.getOrNull(it)?.name } ?: d.sessionName
    val elapsed = YouTube.clock(((System.currentTimeMillis() - d.startedAt) / 1000).toInt() + (now and 0).toInt())
    Row(
        Modifier.fillMaxWidth().background(C.accentSoft).clickable(onClick = onOpen).padding(start = 20.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(line1, color = C.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("$name · $elapsed", color = C.accentText, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Box(Modifier.size(48.dp).background(C.accent, CircleShape), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.OpenInFull, "Open workout", tint = C.onAccent, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun BottomBar(nav: NavHostController, route: String?) {
    val section = when (route) {
        "exercise/{key}", "history", "session/{id}" -> "progress"
        "versions" -> "plan"
        else -> route
    }
    NavigationBar(containerColor = C.surface, tonalElevation = 0.dp, windowInsets = WindowInsets(0)) {
        tabs.forEach { t ->
            NavigationBarItem(
                selected = section == t.route,
                onClick = {
                    nav.navigate(t.route) {
                        popUpTo("today") { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                icon = { Icon(t.icon, null) },
                label = { Text(t.label, fontWeight = if (section == t.route) FontWeight.SemiBold else FontWeight.Normal) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = C.accentText, selectedTextColor = C.text, indicatorColor = C.accentSoft,
                    unselectedIconColor = C.muted, unselectedTextColor = C.muted,
                ),
            )
        }
    }
}

/** Snackbar with an optional action, e.g. "Saved as version 3 · Undo". Disappears after a few seconds. */
@Composable
private fun SnackHost() {
    val m by app.opentraining.ui.Snack.msg.collectAsState()
    val scope = rememberCoroutineScope()
    val msg = m ?: return
    LaunchedEffect(msg) { kotlinx.coroutines.delay(6000); if (app.opentraining.ui.Snack.msg.value === msg) app.opentraining.ui.Snack.msg.value = null }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
            .background(C.text, androidx.compose.foundation.shape.RoundedCornerShape(14.dp)).padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.CheckCircleOutline, null, tint = androidx.compose.ui.graphics.Color(0xFF15803D), modifier = Modifier.size(20.dp))
        Text(msg.text, color = C.bg, fontSize = 16.sp, modifier = Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 12.dp))
        if (msg.action != null) Text(msg.action, color = androidx.compose.ui.graphics.Color(0xFFC2410C), fontSize = 16.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.clickable { app.opentraining.ui.Snack.msg.value = null; scope.launch { msg.onAction?.invoke() } }.padding(12.dp))
    }
}
