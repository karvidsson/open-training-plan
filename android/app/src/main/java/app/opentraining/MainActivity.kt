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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.remember
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import app.opentraining.ui.BuildPromptScreen
import app.opentraining.ui.C
import app.opentraining.ui.FollowUpScreen
import app.opentraining.ui.ImportScreen
import app.opentraining.ui.Inbox
import app.opentraining.ui.OnboardingScreen
import app.opentraining.ui.OpenTrainingTheme
import app.opentraining.ui.PlanScreen
import app.opentraining.ui.ProfileScreen
import app.opentraining.ui.ProgressScreen
import app.opentraining.ui.TodayScreen
import app.opentraining.ui.WorkoutScreen
import android.graphics.Color as AColor

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(SystemBarStyle.dark(AColor.TRANSPARENT), SystemBarStyle.dark(AColor.TRANSPARENT))
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) receive(intent)
        val app = application as OpenTrainingApp
        setContent {
            OpenTrainingTheme {
                Box(Modifier.fillMaxSize().background(C.bg).safeDrawingPadding()) { AppNav(app) }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        receive(intent)
    }

    /** Text (or a JSON file) shared from an AI app lands on the import screen. */
    private fun receive(intent: Intent?) {
        if (intent?.action != Intent.ACTION_SEND) return
        val text = intent.getStringExtra(Intent.EXTRA_TEXT)
            ?: streamUri(intent)?.let { uri -> runCatching { contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } }.getOrNull() }
        if (text != null) Inbox.text.value = text
    }

    @Suppress("DEPRECATION")
    private fun streamUri(intent: Intent): Uri? =
        if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        else intent.getParcelableExtra(Intent.EXTRA_STREAM)
}

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab("today", "Today", Icons.Filled.FitnessCenter),
    Tab("plan", "Workouts", Icons.Filled.ViewList),
    Tab("progress", "Progress", Icons.AutoMirrored.Filled.ShowChart),
    Tab("profile", "Profile", Icons.Filled.Person),
)

@Composable
private fun AppNav(app: OpenTrainingApp) {
    val nav = rememberNavController()
    val profile by app.repo.profile.collectAsState()
    val inbox by Inbox.text.collectAsState()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val start = remember { if (profile == null) "onboarding" else "today" }

    LaunchedEffect(inbox) {
        if (inbox != null && route != "import") nav.navigate("import")
    }

    Column(Modifier.fillMaxSize()) {
        NavHost(nav, startDestination = start, modifier = Modifier.weight(1f)) {
            composable("onboarding") { OnboardingScreen(app.repo) { nav.navigate("today") { popUpTo(0) } } }
            composable("today") { TodayScreen(app, nav) }
            composable("plan") { PlanScreen(app, nav) }
            composable("progress") { ProgressScreen(app.repo) }
            composable("profile") {
                ProfileScreen(app.repo) {
                    app.workout.discard()
                    nav.navigate("onboarding") { popUpTo(0) }
                }
            }
            composable("build") { BuildPromptScreen(app.repo, nav) }
            composable("followup") { FollowUpScreen(app.repo, nav) }
            composable("import") { ImportScreen(app.repo, nav) }
            composable("workout") { WorkoutScreen(app, nav) }
        }
        if (route in tabs.map { it.route }) BottomBar(nav, route)
    }
}

@Composable
private fun BottomBar(nav: NavHostController, route: String?) {
    NavigationBar(containerColor = C.surface, tonalElevation = 0.dp, windowInsets = WindowInsets(0)) {
        tabs.forEach { t ->
            NavigationBarItem(
                selected = route == t.route,
                onClick = {
                    nav.navigate(t.route) {
                        popUpTo("today") { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                icon = { Icon(t.icon, null) },
                label = { Text(t.label) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = C.accent, selectedTextColor = C.accent, indicatorColor = C.accentSoft,
                    unselectedIconColor = C.muted, unselectedTextColor = C.muted,
                ),
            )
        }
    }
}
