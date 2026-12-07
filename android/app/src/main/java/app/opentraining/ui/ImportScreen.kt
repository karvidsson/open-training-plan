package app.opentraining.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import app.opentraining.OpenTrainingApp
import app.opentraining.data.SaveUndo
import app.opentraining.otp.ImportResult
import app.opentraining.otp.OtpParser
import app.opentraining.otp.Plan
import app.opentraining.otp.PlainErrors
import app.opentraining.otp.RevisionDiff
import app.opentraining.otp.SessionChanges
import app.opentraining.training.Schedule
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

/** Text shared into the app, waiting for the import screen. */
object Inbox {
    val text = MutableStateFlow<String?>(null)
}

/** A message with an optional action, shown over the bottom of the tabs (e.g. "Saved as version 3 · Undo"). */
data class SnackMsg(val text: String, val action: String? = null, val onAction: (suspend () -> Unit)? = null)

object Snack {
    val msg = MutableStateFlow<SnackMsg?>(null)
}

@Composable
fun ImportScreen(app: OpenTrainingApp, nav: NavController) {
    val repo = app.repo
    val ctx = LocalContext.current
    val inbox by Inbox.text.collectAsState()
    var text by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<ImportResult?>(null) }
    val active by repo.activePlan.collectAsState(initial = null)

    LaunchedEffect(inbox) {
        inbox?.let { text = it; result = OtpParser.parse(it); Inbox.text.value = null }
    }
    val back = { nav.popBackStack(); Unit }

    when (val r = result) {
        null -> Column(Modifier.fillMaxSize().imePadding()) {
            BackBar("Paste the reply", "The whole reply is fine; the app finds the plan in it", onBack = back)
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
                Field(null, text, minLines = 8, placeholder = "Paste your AI's reply here") { text = it }
            }
            Dock {
                Btn("Paste from clipboard", Kind.Primary, Icons.Filled.ContentPaste) {
                    val clip = ctx.clipboardText()
                    if (clip.isNullOrBlank()) android.widget.Toast.makeText(ctx, "The clipboard is empty", android.widget.Toast.LENGTH_SHORT).show()
                    else { text = clip; result = OtpParser.parse(clip) }
                }
                if (text.isNotBlank()) Btn("Check plan", Kind.Secondary, Icons.Filled.Check) { result = OtpParser.parse(text) }
            }
        }
        is ImportResult.Invalid -> Column(Modifier.fillMaxSize()) {
            BackBar("Check plan", onBack = back)
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
                Text("ALMOST THERE", style = Label.copy(color = C.warn, fontSize = 14.sp))
                val n = r.errors.size
                Text(when (n) { 1 -> "One thing to fix first"; 2 -> "Two things to fix first"; 3 -> "Three things to fix first"; else -> "$n things to fix first" },
                    style = Headline, modifier = Modifier.padding(top = 4.dp))
                Text("Nothing is wrong with you or your AI. Send the fix prompt to the same chat and it will answer with a corrected plan.",
                    style = Support.copy(fontSize = 16.sp), modifier = Modifier.padding(top = 6.dp, bottom = 16.dp))
                Card(padding = 8.dp) {
                    r.errors.take(8).forEachIndexed { i, e ->
                        if (i > 0) RowDivider()
                        val pe = PlainErrors.of(e)
                        Row(Modifier.padding(12.dp)) {
                            Icon(Icons.Filled.ErrorOutline, null, tint = C.warn, modifier = Modifier.size(20.dp).padding(top = 2.dp))
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(pe.where, style = Body.copy(fontSize = 17.sp, fontWeight = FontWeight.SemiBold))
                                Text(pe.what, style = Support.copy(fontSize = 15.sp))
                            }
                        }
                    }
                    if (r.errors.size > 8) Text("… and ${r.errors.size - 8} more, all in the fix prompt", style = Support, modifier = Modifier.padding(12.dp))
                }
                SectionLabel("Fix prompt")
                Card(color = C.surface) {
                    Text(r.fixPrompt.take(600), fontFamily = FontFamily.Monospace, fontSize = 12.sp, lineHeight = 17.sp, color = C.muted, maxLines = 8)
                }
                Spacer(Modifier.height(16.dp))
            }
            Dock {
                Btn("Copy fix prompt", Kind.Primary, Icons.Filled.ContentCopy) { ctx.copy("Fix prompt", r.fixPrompt) }
                Row(horizontalArrangement = gap) {
                    Btn("Share", Kind.Secondary, Icons.Filled.Share, Modifier.weight(1f)) { ctx.shareText(r.fixPrompt) }
                    Btn("Paste new reply", Kind.Secondary, Icons.Filled.ContentPaste, Modifier.weight(1f)) {
                        val clip = ctx.clipboardText()
                        if (!clip.isNullOrBlank() && clip != r.fixPrompt) { text = clip; result = OtpParser.parse(clip) } else { result = null; text = "" }
                    }
                }
            }
        }
        is ImportResult.Ok -> {
            val cur = active?.takeIf { it.plan.id == r.plan.id }
            if (cur != null) ReviewChanges(app, nav, r, cur.plan, cur.row.version) { result = null; text = "" }
            else ReviewPlan(app, nav, r)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReviewPlan(app: OpenTrainingApp, nav: NavController, r: ImportResult.Ok) {
    val scope = rememberCoroutineScope()
    val plan = r.plan
    val states by app.repo.states.collectAsState(initial = emptyMap())
    val needsDays = plan.schedule.isEmpty()
    var days by remember(plan) { mutableStateOf(Schedule.defaultDays(plan.sessions.size).toSet()) }
    var sel by remember(plan) { mutableStateOf(plan.sessions.first().key) }
    Column(Modifier.fillMaxSize()) {
        BackBar("Review plan", "Nothing is saved until you tap Save", close = true, onBack = { nav.popBackStack() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            Text(plan.name, style = Headline)
            val perWeek = if (needsDays) days.size else plan.schedule.count { it != "rest" }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 8.dp, bottom = 16.dp)) {
                listOfNotNull(plan.weeks?.let { "$it WEEKS" }, "$perWeek DAYS / WEEK", plan.createdBy?.let { "FROM ${it.uppercase()}" })
                    .forEach { Tag(it, C.muted, C.surface2) }
            }
            if (needsDays) {
                Card(color = C.warnSoft) {
                    Row {
                        Icon(Icons.Filled.CalendarMonth, null, tint = C.warn, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(12.dp))
                        Text("No weekly schedule in this plan. Which days do you train?", style = Body.copy(fontWeight = FontWeight.Medium))
                    }
                    Spacer(Modifier.height(12.dp))
                    DayPicker(days, days.sorted().withIndex().associate { (i, d) -> d to (i % plan.sessions.size) + 1 }) { days = it }
                }
                Spacer(Modifier.height(16.dp))
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                plan.sessions.forEachIndexed { i, s -> Pill("Day ${i + 1}", s.key == sel) { sel = s.key } }
            }
            Spacer(Modifier.height(12.dp))
            val s = plan.session(sel)!!
            Card {
                Text(displayName(s.name), style = H2)
                Text(listOfNotNull(if (s.warmup.isNotEmpty()) "Warm-up ${warmupMinutes(s)} min" else null, "${s.exercises.size} exercises", "≈ ${estMinutes(s)} min")
                    .joinToString(" · "), style = Support, modifier = Modifier.padding(bottom = 4.dp))
                SessionList(s, { states[app.repo.exerciseKey(it)] }, plan.units, limit = 4, warmup = false)
            }
            r.warnings.filterNot { it.contains("schedule has", true) }.forEach { Text(it, style = Support, modifier = Modifier.padding(top = 10.dp)) }
            plan.disclaimer?.let { Text(it, style = Support, modifier = Modifier.padding(top = 12.dp)) }
            Spacer(Modifier.height(16.dp))
        }
        Dock {
            Btn("Save plan", Kind.Primary, Icons.Filled.Check, enabled = !needsDays || days.isNotEmpty()) {
                scope.launch {
                    app.repo.savePlan(r, if (needsDays) days.sorted() else null)
                    nav.navigate("saved") { popUpTo("today") }
                }
            }
        }
    }
}

/** A revision of the plan in use: one list grouped by session, then Save version N. */
@Composable
private fun ReviewChanges(app: OpenTrainingApp, nav: NavController, r: ImportResult.Ok, old: Plan, oldVersion: Int, onDiscard: () -> Unit) {
    val scope = rememberCoroutineScope()
    val groups = remember(r) { RevisionDiff.grouped(old, r.plan) }
    Column(Modifier.fillMaxSize()) {
        BackBar("Review changes", "Version $oldVersion → ${r.plan.version} · nothing saved yet", close = true, onBack = { nav.popBackStack() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            ChangeList(groups, r.plan)
            Spacer(Modifier.height(16.dp))
        }
        Dock {
            Row(horizontalArrangement = gap) {
                Btn("Discard", Kind.Secondary, modifier = Modifier.weight(0.42f)) { onDiscard(); nav.popBackStack() }
                Btn("Save version ${r.plan.version}", Kind.Primary, Icons.Filled.Check, Modifier.weight(0.58f)) {
                    scope.launch {
                        val undo: SaveUndo = app.repo.savePlan(r)
                        Snack.msg.value = SnackMsg("Saved as version ${r.plan.version}", "Undo") { app.repo.undoSave(undo) }
                        nav.navigate("plan") { popUpTo("today") }
                    }
                }
            }
        }
    }
}

/** The grouped revision diff: REMOVED / ADDED / CHANGED with before → after and the AI's reason. */
@Composable
fun ChangeList(groups: List<SessionChanges>, plan: Plan) {
    val total = groups.sumOf { it.changes.size }
    Text(if (total == 1) "1 change" else "$total changes", style = Headline, modifier = Modifier.padding(bottom = 6.dp))
    plan.changes.firstOrNull()?.let { Text("“${it.reason}”", style = Support.copy(fontSize = 15.sp), modifier = Modifier.padding(bottom = 12.dp)) }
    groups.forEach { g ->
        val n = plan.sessions.indexOfFirst { it.key == g.key } + 1
        val label = (if (n > 0) "DAY $n · " else "") + displayName(g.name).uppercase()
        if (g.changes.isEmpty()) {
            Row(Modifier.fillMaxWidth().padding(bottom = 12.dp).background(C.surface, RoundedCornerShape(16.dp)).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Check, null, tint = C.muted, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(12.dp))
                Text("${if (n > 0) "Day $n · " else ""}${displayName(g.name)}: no changes", style = Support.copy(fontSize = 15.sp))
            }
            return@forEach
        }
        Card(Modifier.padding(bottom = 12.dp)) {
            Text(label, style = Label)
            g.changes.forEachIndexed { i, c ->
                if (i > 0) Box(Modifier.fillMaxWidth().padding(vertical = 4.dp).height(1.dp).background(C.line))
                Column(Modifier.padding(vertical = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val (fg, bg) = when (c.type) { "added" -> C.ok to C.okSoft; "removed" -> C.danger to C.dangerSoft; else -> C.warn to C.warnSoft }
                        Tag(c.type.uppercase(), fg, bg)
                        Spacer(Modifier.width(10.dp))
                        Text(c.name, style = Body.copy(fontSize = 17.sp, fontWeight = FontWeight.SemiBold))
                    }
                    when (c.type) {
                        "changed" -> Text("${c.before} → ${c.after}", style = Body, modifier = Modifier.padding(top = 6.dp))
                        "added" -> c.after?.let { Text(it, style = Body, modifier = Modifier.padding(top = 6.dp)) }
                    }
                    c.reason?.let { Text("“$it”", style = Support.copy(fontSize = 15.sp), modifier = Modifier.padding(top = 4.dp)) }
                }
            }
        }
    }
}

/** After saving a new plan: what the week looks like, and start now. */
@Composable
fun PlanSavedScreen(app: OpenTrainingApp, nav: NavController) {
    val active by app.repo.activePlan.collectAsState(initial = null)
    val states by app.repo.states.collectAsState(initial = emptyMap())
    val workouts by app.repo.workouts.collectAsState(initial = emptyList())
    val a = active ?: return
    val w = weekState(a, workouts)
    val s = a.plan.session(w.pick.key) ?: a.plan.sessions.first()
    val n = dayNumber(a.plan, s.key)
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            Spacer(Modifier.height(48.dp))
            Box(Modifier.size(96.dp).background(C.okSoft, CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Check, null, tint = C.ok, modifier = Modifier.size(44.dp))
            }
            Text("Plan saved", style = Title.copy(fontSize = 36.sp), modifier = Modifier.padding(top = 28.dp))
            Text(listOfNotNull(a.plan.name, a.plan.weeks?.let { "$it weeks" }).joinToString(" · "), style = Support.copy(fontSize = 16.sp),
                modifier = Modifier.padding(top = 6.dp, bottom = 24.dp))
            Card {
                Text("YOUR WEEK", style = Label, modifier = Modifier.padding(bottom = 12.dp))
                WeekStrip(w.keys, a.plan, w.today, emptySet())
                Row(Modifier.padding(top = 14.dp)) {
                    Icon(Icons.Filled.CalendarMonth, null, tint = C.accentText, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(12.dp))
                    val whenText = if (!w.hasDays || w.aheadDays == 0) "Today" else if (w.aheadDays == 1) "Tomorrow" else "Next"
                    Text("$whenText: Day $n · ${displayName(s.name)}", style = Body)
                }
            }
        }
        Dock(divider = false) {
            Btn("Start Day $n now", Kind.Primary, Icons.Filled.PlayArrow) {
                app.workout.start(a, s, states)
                nav.navigate("today") { popUpTo("today") { inclusive = true } }
                nav.navigate("workout")
            }
            Btn("Go to Today", Kind.Secondary) { nav.navigate("today") { popUpTo("today") { inclusive = true } } }
        }
    }
}

@Suppress("unused")
private val unusedColor = Color.Unspecified
