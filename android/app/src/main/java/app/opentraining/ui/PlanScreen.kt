package app.opentraining.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.IosShare
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import app.opentraining.OpenTrainingApp
import app.opentraining.data.PlanRow
import app.opentraining.otp.Catalogue
import app.opentraining.otp.ImportResult
import app.opentraining.otp.OtpParser
import app.opentraining.otp.RevisionDiff
import app.opentraining.otp.YouTube
import app.opentraining.otp.formatWeight
import app.opentraining.training.Schedule
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PlanScreen(app: OpenTrainingApp, nav: NavController) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val active by app.repo.activePlan.collectAsState(initial = null)
    val states by app.repo.states.collectAsState(initial = emptyMap())
    val workouts by app.repo.workouts.collectAsState(initial = emptyList())
    val versions by remember(active?.plan?.id) { active?.plan?.id?.let { app.repo.versions(it) } ?: flowOf(emptyList()) }.collectAsState(initial = emptyList())
    var more by remember { mutableStateOf(false) }
    var editDays by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var about by remember { mutableStateOf<app.opentraining.otp.Exercise?>(null) }
    val a = active

    Column(Modifier.fillMaxSize()) {
        TabTitle("Plan") { if (a != null) IconButton(onClick = { more = true }) { Icon(Icons.Filled.MoreVert, "More", tint = C.text) } }
        if (a == null) {
            Column(Modifier.weight(1f).padding(horizontal = 20.dp)) {
                Text("No plan yet", style = Headline)
                Text("Your AI writes one; the app checks it before anything is saved.", style = Support.copy(fontSize = 16.sp), modifier = Modifier.padding(top = 6.dp))
            }
            Dock(divider = false) {
                Btn("Get a plan from my AI", Kind.Primary, Icons.Filled.AutoAwesome) { nav.navigate("getplan") }
                Btn("Paste a reply I already have", Kind.Secondary, Icons.Filled.ContentPaste) { nav.navigate("import") }
            }
            return@Column
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            Text(a.plan.name, style = Headline)
            val w = weekState(a, workouts)
            // A revision stays marked as new for a week: a badge, and "new" on exercises the previous version didn't have.
            val prev = versions.filter { it.version < a.plan.version }.maxByOrNull { it.version }
            val fresh = prev != null && System.currentTimeMillis() - a.row.importedAt < 7L * 24 * 3600 * 1000
            val prevKeys = remember(prev?.rowId, fresh) {
                if (!fresh) emptySet() else (prev?.let { OtpParser.parse(it.json) } as? ImportResult.Ok)?.plan?.sessions
                    ?.flatMap { ps -> ps.exercises.map { app.repo.exerciseKey(it) } }?.toSet() ?: emptySet()
            }
            Row(Modifier.padding(top = 4.dp, bottom = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                if (fresh) {
                    Text("VERSION ${a.plan.version} · NEW", style = Label.copy(color = C.accentText),
                        modifier = Modifier.background(C.accentSoft, RoundedCornerShape(8.dp)).padding(horizontal = 10.dp, vertical = 4.dp))
                    Spacer(Modifier.width(10.dp))
                }
                Text(listOfNotNull(if (fresh) null else "Version ${a.plan.version}", a.plan.createdBy?.let { "from $it" }, "week ${weekOf(a)}${a.plan.weeks?.let { " of $it" } ?: ""}")
                    .joinToString(" · "), style = Support.copy(fontSize = 16.sp))
            }
            val dayText = when {
                a.plan.schedule.size == 7 -> Schedule.dayNames(a.plan.schedule.withIndex().filter { it.value != "rest" }.map { it.index })
                a.plan.schedule.isNotEmpty() -> "${a.plan.schedule.size}-day cycle"
                a.days != null -> Schedule.dayNames(a.days!!)
                else -> "No training days set"
            }
            Row(Modifier.fillMaxWidth().background(C.surface, RoundedCornerShape(16.dp)).padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.EditCalendar, null, tint = C.muted, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(14.dp))
                Text(dayText, style = Body.copy(fontSize = 17.sp, fontWeight = FontWeight.Medium), modifier = Modifier.weight(1f))
                if (a.plan.schedule.isEmpty()) Text(if (a.days == null) "Set" else "Edit", color = C.accentText, fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable { editDays = true }.padding(4.dp))
            }
            Spacer(Modifier.height(16.dp))
            var sel by remember(a.row.rowId) { mutableStateOf(w.pick.key) }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                a.plan.sessions.forEachIndexed { i, s -> Pill("Day ${i + 1}", s.key == sel) { sel = s.key } }
            }
            Spacer(Modifier.height(12.dp))
            val s = a.plan.session(sel) ?: a.plan.sessions.first()
            Card {
                Text(displayName(s.name), style = H2)
                Text(listOfNotNull(if (s.warmup.isNotEmpty()) "Warm-up ${warmupMinutes(s)} min" else null, "${s.exercises.size} exercises", "≈ ${estMinutes(s)} min")
                    .joinToString(" · "), style = Support, modifier = Modifier.padding(bottom = 4.dp))
                SessionList(s, { states[app.repo.stateKey(it)] }, a.plan.units, warmup = false, switchable = true,
                    extra = { e ->
                        listOfNotNull(
                            e.progression?.takeIf { it.type == "linear" && it.add != null }?.let { p ->
                                if (e.isBand) "next band when all reps hit" else "+${formatWeight(p.add!!)} ${a.plan.units} when all reps hit" },
                            "new".takeIf { prevKeys.isNotEmpty() && app.repo.exerciseKey(e) !in prevKeys },
                        ).joinToString(" · ").ifEmpty { null }
                    },
                    // The library's drawing under each exercise; tap it for the cues, muscles and video.
                    below = { e -> ExerciseIllustration(e.exerciseId, e.name, Modifier.padding(top = 4.dp, bottom = 10.dp)) { about = e } },
                ) { e ->
                    IconButton(onClick = {
                        val v = e.video
                        // Library exercises open their drawing, cues and video; others go straight to YouTube.
                        if (Catalogue.entry(e.exerciseId)?.illustration != null) about = e
                        else ctx.openUrl(if (v != null) YouTube.watchUrl(v.url, v.startS ?: YouTube.startSeconds(v.url)) else YouTube.searchUrl(e.name))
                    }) { Icon(if (e.video != null) Icons.Filled.PlayCircleOutline else Icons.Filled.Search, if (e.video != null) "Play video" else "Find a video", tint = C.muted) }
                }
                if (s.cooldown.isNotEmpty()) Text("Cool-down: " + s.cooldown.joinToString(" · ") { it.name }, style = Support, modifier = Modifier.padding(top = 8.dp))
                s.notes?.let { Text(it, style = Support, modifier = Modifier.padding(top = 8.dp)) }
            }
            Spacer(Modifier.height(16.dp))
        }
        Dock(divider = false) { Btn("Adjust with AI", Kind.Tonal, Icons.Filled.AutoAwesome) { nav.navigate("adjust") } }
    }

    if (a != null && more) Sheet({ more = false }) {
        val close = { more = false }
        ListRow("Adjust with AI", icon = Icons.Filled.AutoAwesome, chevron = false, onClick = { close(); nav.navigate("adjust") })
        ListRow("Paste a revised plan", icon = Icons.Filled.ContentPaste, chevron = false, onClick = { close(); nav.navigate("import") })
        ListRow("Versions", "${versions.size} version${if (versions.size == 1) "" else "s"}", Icons.Filled.History, chevron = false, onClick = { close(); nav.navigate("versions") })
        if (a.plan.schedule.isEmpty()) ListRow("Edit training days", a.days?.let { Schedule.dayNames(it) } ?: "Not set", Icons.Filled.EditCalendar, chevron = false,
            onClick = { close(); editDays = true })
        ListRow("Share plan file", "OTP JSON, for any AI or app", Icons.Filled.IosShare, chevron = false, onClick = {
            close(); scope.launch { app.repo.exportPlan()?.let { ctx.shareText(it, "${a.plan.name}.json") } }
        })
        ListRow("Get a new plan from AI", icon = Icons.Filled.Add, chevron = false, onClick = { close(); nav.navigate("getplan") })
        if (a.plan.id == "example-golf-power" && versions.none { it.version >= 2 }) ListRow("Try the example injury revision", icon = Icons.Filled.Science, chevron = false,
            onClick = { close(); Inbox.text.value = app.repo.exampleText("golf-power-v2-injury") })
        ListRow("Delete plan", "History and progress stay", Icons.Filled.DeleteOutline, titleColor = C.danger, chevron = false, onClick = { close(); confirmDelete = true })
    }

    if (a != null && editDays) {
        var days by remember { mutableStateOf((a.days ?: Schedule.defaultDays(a.plan.sessions.size)).toSet()) }
        Sheet({ editDays = false }) {
            Text("Training days", style = H2.copy(fontSize = 24.sp))
            Text("Each training day takes the next session in order. Missed one? The schedule moves along from whatever you do.", style = Support.copy(fontSize = 16.sp),
                modifier = Modifier.padding(top = 8.dp, bottom = 16.dp))
            val runs = workouts.filter { it.planId == a.plan.id }.sortedByDescending { it.finishedAt }
            DayPicker(days, dayNumbers(a.plan, days, runs.firstOrNull()?.sessionKey, runs.firstOrNull()?.let { isToday(it.finishedAt) } == true)) { days = it }
            Spacer(Modifier.height(20.dp))
            Btn("Save days", Kind.Primary, enabled = days.isNotEmpty()) { scope.launch { app.repo.setDays(a.plan.id, days.sorted()) }; editDays = false }
        }
    }

    about?.let { e -> VideoSheet(e) { about = null } }
    if (a != null && confirmDelete) {
        ConfirmDialog("Delete this plan?",
            "${a.plan.name} and its ${versions.size} version${if (versions.size == 1) " is" else "s are"} removed. Your ${workouts.size} logged workout${if (workouts.size == 1) "" else "s"} and all progress stay.",
            onDismiss = { confirmDelete = false }) {
            Btn("Delete plan", Kind.Danger) {
                confirmDelete = false
                if (app.workout.draft.value != null) app.workout.discard()
                scope.launch { app.repo.deletePlan(a.plan.id) }
            }
            Btn("Cancel", Kind.Ghost) { confirmDelete = false }
        }
    }
}

private val dateFmt = SimpleDateFormat("d MMM", Locale.getDefault())

@Composable
fun VersionsScreen(app: OpenTrainingApp, nav: NavController) {
    val scope = rememberCoroutineScope()
    val active by app.repo.activePlan.collectAsState(initial = null)
    val a = active ?: return
    val versions by remember(a.plan.id) { app.repo.versions(a.plan.id) }.collectAsState(initial = emptyList())
    Column(Modifier.fillMaxSize()) {
        BackBar("Versions", a.plan.name, onBack = { nav.popBackStack() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp), verticalArrangement = gap) {
            versions.forEach { v ->
                val parsed = remember(v.rowId) { (OtpParser.parse(v.json) as? ImportResult.Ok)?.plan }
                Card(border = if (v.active) C.accent else null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Version ${v.version}", style = H2, modifier = Modifier.weight(1f))
                        if (v.active) Tag("IN USE")
                    }
                    Text(listOfNotNull(if (v.active) "Current" else null, dateFmt.format(Date(v.importedAt)), parsed?.createdBy?.let { "from $it" }).joinToString(" · "),
                        style = Support, modifier = Modifier.padding(top = 4.dp))
                    Text(parsed?.changes?.takeIf { it.isNotEmpty() }?.joinToString("; ") { it.reason.trimEnd('.') }?.plus(".") ?: if (parsed?.basedOn == null) "First plan." else "No reasons given.",
                        style = Body, modifier = Modifier.padding(top = 8.dp))
                    val older = versions.filter { it.version < v.version }.maxByOrNull { it.version }
                    if (v.active) {
                        if (older != null) Text("See what changed ›", color = C.accentText, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(top = 10.dp).clickable { nav.navigate("compare/${v.rowId}") })
                    } else Row(Modifier.padding(top = 12.dp), horizontalArrangement = gap) {
                        Btn("Use this version", Kind.Secondary, modifier = Modifier.weight(1f)) { scope.launch { app.repo.activate(v.rowId) } }
                        Btn("Compare", Kind.Ghost, modifier = Modifier.weight(0.7f)) { nav.navigate("compare/${v.rowId}") }
                    }
                }
            }
            Text("Logged workouts keep the version they were done with. Only future sessions follow the version in use.", style = Support)
            Spacer(Modifier.height(16.dp))
        }
    }
}

/** What changed between a version and the one before it (or, for an older version, the one in use). */
@Composable
fun CompareScreen(app: OpenTrainingApp, nav: NavController, rowId: Long) {
    val active by app.repo.activePlan.collectAsState(initial = null)
    val a = active ?: return
    val versions by remember(a.plan.id) { app.repo.versions(a.plan.id) }.collectAsState(initial = emptyList())
    val row = versions.firstOrNull { it.rowId == rowId } ?: return
    val other: PlanRow = (if (row.active) versions.filter { it.version < row.version }.maxByOrNull { it.version } else versions.firstOrNull { it.active }) ?: return
    val (oldRow, newRow) = if (other.version < row.version) other to row else row to other
    val old = (OtpParser.parse(oldRow.json) as? ImportResult.Ok)?.plan ?: return
    val new = (OtpParser.parse(newRow.json) as? ImportResult.Ok)?.plan ?: return
    Column(Modifier.fillMaxSize()) {
        BackBar("What changed", "Version ${oldRow.version} → ${newRow.version}", onBack = { nav.popBackStack() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            ChangeList(RevisionDiff.grouped(old, new), new)
        }
    }
}
