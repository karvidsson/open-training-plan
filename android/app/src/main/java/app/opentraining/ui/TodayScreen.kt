package app.opentraining.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SwapHoriz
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import app.opentraining.OpenTrainingApp
import app.opentraining.data.ActivePlan
import app.opentraining.data.ExerciseStateRow
import app.opentraining.data.WorkoutRow
import app.opentraining.otp.Exercise
import app.opentraining.otp.Item
import app.opentraining.otp.Session
import app.opentraining.otp.YouTube
import app.opentraining.otp.formatWeight
import app.opentraining.training.Schedule
import app.opentraining.training.Stats
import app.opentraining.update.UpdateCard
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** Monday-first index of today, 0..6. */
fun todayIndex(): Int = (Calendar.getInstance().get(Calendar.DAY_OF_WEEK) + 5) % 7

fun weekOf(a: ActivePlan): Int = ((System.currentTimeMillis() - a.startedAt) / (7L * 24 * 3600 * 1000)).toInt() + 1

fun daysSince(ms: Long): Int = ((System.currentTimeMillis() - ms) / 86_400_000L).toInt()

fun targetText(e: Exercise, st: ExerciseStateRow?, units: String): String = targetLine(e, st, units).text

fun itemText(i: Item): String = when {
    i.durationS != null -> YouTube.clock(i.durationS)
    i.reps != null -> "${i.sets ?: 1} × ${i.reps}${if (i.perSide) " each side" else ""}"
    else -> ""
}

fun warmupMinutes(s: Session): Int = ((s.warmup.sumOf { it.durationS ?: ((it.sets ?: 1) * 45) } + 59) / 60)

fun isToday(ms: Long): Boolean {
    val a = Calendar.getInstance(); val b = Calendar.getInstance().apply { timeInMillis = ms }
    return a.get(Calendar.YEAR) == b.get(Calendar.YEAR) && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
}

fun weekdayOf(ms: Long): Int = (Calendar.getInstance().apply { timeInMillis = ms }.get(Calendar.DAY_OF_WEEK) + 5) % 7

fun startOfWeek(): Long = Calendar.getInstance().apply {
    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    add(Calendar.DAY_OF_YEAR, -todayIndex())
}.timeInMillis

/** Short keys like "A" read well as "Session A"; long ones ("day-1") just repeat the name. */
fun sessionTitle(key: String, name: String): String = if (key.length <= 3) "Session $key · $name" else name

fun pillTitle(key: String, name: String): String = if (key.length <= 3) "$key · $name" else name

data class NextPick(val key: String, val label: String?)

private val dayNames = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")

/**
 * Which session Today shows, and the line above it.
 * With a weekly schedule: today's session until it is done, then the next scheduled day.
 * Without one: the session after the last one done, in plan order.
 */
fun pickNext(
    sessionKeys: List<String>,
    scheduleFor: (Int) -> String?,
    hasSchedule: Boolean,
    today: Int,
    doneToday: String?,
    lastKey: String?,
): NextPick {
    val rotation = lastKey?.let { sessionKeys.indexOf(it) }?.takeIf { it >= 0 }?.let { sessionKeys[(it + 1) % sessionKeys.size] }
        ?: sessionKeys.first()
    if (!hasSchedule) {
        return NextPick(rotation, if (doneToday != null) "Done today: $doneToday. Next time:" else null)
    }
    val todayKey = scheduleFor(today)
    if (todayKey != null && doneToday == null) return NextPick(todayKey, null)
    val ahead = (1..7).firstNotNullOfOrNull { d -> scheduleFor((today + d) % 7)?.let { d to it } }
        ?: return NextPick(rotation, null)
    val (d, k) = ahead
    val day = if (d == 1) "tomorrow" else dayNames[(today + d) % 7]
    val prefix = if (doneToday != null) "Done today: $doneToday." else "Rest day."
    return NextPick(k, "$prefix Next up, $day:")
}

/** Everything Today and the other tabs need to know about this week. */
data class WeekState(
    val keys: List<String?>,
    val hasDays: Boolean,
    val today: Int,
    val doneDays: Set<Int>,
    val doneToday: WorkoutRow?,
    val pick: NextPick,
    /** Days from today until the picked session's day (0 = today). */
    val aheadDays: Int,
    val doneThisWeek: Int,
    val plannedThisWeek: Int,
)

fun weekState(a: ActivePlan, workouts: List<WorkoutRow>): WeekState {
    val today = todayIndex()
    val planRuns = workouts.filter { it.planId == a.plan.id }.sortedByDescending { it.finishedAt }
    val doneToday = planRuns.firstOrNull { isToday(it.finishedAt) }
    val keys = Schedule.week(a.plan.sessions.map { it.key }, a.plan.schedule, a.days, today, daysSince(a.startedAt),
        planRuns.firstOrNull()?.sessionKey, doneToday != null)
    val hasDays = a.plan.schedule.isNotEmpty() || a.days != null
    val pick = pickNext(a.plan.sessions.map { it.key }, { keys[it] }, hasDays, today, doneToday?.sessionName, planRuns.firstOrNull()?.sessionKey)
    val ahead = if (!hasDays) 0 else (0..7).firstOrNull { d -> (d > 0 || doneToday == null) && keys[(today + d) % 7] == pick.key } ?: 0
    val weekStart = startOfWeek()
    val thisWeek = workouts.filter { it.finishedAt >= weekStart }
    return WeekState(keys, hasDays, today, thisWeek.map { weekdayOf(it.finishedAt) }.toSet(), doneToday, pick, ahead,
        thisWeek.size, if (hasDays) keys.count { it != null } else a.plan.sessions.size)
}

@Composable
fun TodayScreen(app: OpenTrainingApp, nav: NavController) {
    val active by app.repo.activePlan.collectAsState(initial = null)
    val states by app.repo.states.collectAsState(initial = emptyMap())
    val draft by app.workout.draft.collectAsState()
    val workouts by app.repo.workouts.collectAsState(initial = emptyList())
    val allSets by app.repo.allSets.collectAsState(initial = emptyList())
    var swap by remember { mutableStateOf(false) }
    val a = active
    val fmt = remember { SimpleDateFormat("EEE d MMM", Locale.getDefault()) }

    Column(Modifier.fillMaxSize()) {
        TabTitle("Today", a?.let { "${fmt.format(Date())} · Week ${weekOf(it)}${it.plan.weeks?.let { w -> " of $w" } ?: ""}" }) {
            IconButton(onClick = { nav.navigate("settings") }, modifier = Modifier.size(48.dp).background(C.surface3, CircleShape)) {
                Icon(Icons.Filled.Person, "Settings", tint = C.text)
            }
        }
        if (a == null) { NoPlan(app, nav); return@Column }
        val w = weekState(a, workouts)
        val session = a.plan.session(w.pick.key) ?: a.plan.sessions.first()
        val n = dayNumber(a.plan, session.key)
        val d = draft
        val restDay = w.hasDays && w.doneToday == null && w.keys[w.today] == null
        val start = { s: Session -> app.workout.start(a, s, states); nav.navigate("workout") }

        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            UpdateCard()
            WeekStrip(w.keys, a.plan, w.today, w.doneDays)
            Spacer(Modifier.height(16.dp))
            when {
                d != null -> InProgress(app, nav, d)
                w.doneToday != null -> DoneToday(app, nav, a, w, w.doneToday, workouts, allSets, session, states)
                restDay -> RestDay(a, w, session) { states[app.repo.stateKey(it)] }
                else -> Card {
                    Text("DAY $n OF ${a.plan.sessions.size} · ≈ ${estMinutes(session)} MIN", style = Label.copy(color = C.accentText))
                    Text(displayName(session.name), style = Headline, modifier = Modifier.padding(top = 4.dp, bottom = 8.dp))
                    SessionList(session, { states[app.repo.stateKey(it)] }, a.plan.units)
                }
            }
            Spacer(Modifier.height(16.dp))
        }
        when {
            d != null -> {}
            w.doneToday != null -> Dock(divider = false) {
                Btn("See today's summary", Kind.Secondary, Icons.AutoMirrored.Filled.ReceiptLong) { nav.navigate("summary/${w.doneToday.id}") }
            }
            restDay -> Dock(divider = false) { Btn("Train anyway: start Day $n", Kind.Secondary, Icons.Filled.PlayArrow) { start(session) } }
            else -> Dock(divider = false) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Btn("Start Day $n", Kind.Primary, Icons.Filled.PlayArrow, Modifier.weight(1f)) { start(session) }
                    Spacer(Modifier.width(12.dp))
                    IconButton(onClick = { swap = true }, modifier = Modifier.size(56.dp).background(C.surface2, CircleShape)) {
                        Icon(Icons.Filled.SwapHoriz, "Do a different session", tint = C.text)
                    }
                }
            }
        }
        if (swap) DifferentSession(a, w, workouts, session.key, onDismiss = { swap = false }) { s -> swap = false; start(s) }
    }
}

@Composable
private fun InProgress(app: OpenTrainingApp, nav: NavController, d: app.opentraining.training.WorkoutDraft) {
    val scope = rememberCoroutineScope()
    val now = ticker()
    val elapsed = YouTube.clock(((System.currentTimeMillis() - d.startedAt) / 1000).toInt() + (now and 0).toInt())
    Card(color = C.accentSoft, border = C.accent) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).background(C.accent, CircleShape))
            Spacer(Modifier.width(8.dp))
            Text("IN PROGRESS · $elapsed", style = Label.copy(color = C.accentText))
        }
        Text(displayName(d.sessionName), style = Headline, modifier = Modifier.padding(top = 6.dp, bottom = 8.dp))
        d.current?.let { ci ->
            val e = d.exercises[ci]
            val si = e.sets.indexOfFirst { it.reps == null }
            val load = if (e.isBand) " × ${LocalLoads.current.byId(e.band)?.name ?: "no"} band" else e.weight?.let { " × ${formatWeight(it)} ${d.units}" } ?: ""
            Text("Next: ${e.name}, set ${si + 1} of ${e.sets.size} · ${e.target}$load", style = Body)
        }
        Spacer(Modifier.height(12.dp))
        SetProgress(d.doneSets, d.totalSets)
        Text("${d.doneSets} of ${d.totalSets} sets${if (d.warmupClosed && d.warmupDone.isNotEmpty()) (if (d.warmupDone.none { it }) " · warm-up skipped" else " · warm-up done") else ""}",
            style = Support.copy(color = C.accentText), modifier = Modifier.padding(top = 8.dp, bottom = 14.dp))
        Btn("Resume workout", Kind.Primary, Icons.Filled.PlayArrow) { nav.navigate("workout") }
    }
    Spacer(Modifier.height(16.dp))
    Card {
        Text("Left it running by mistake?", style = Body.copy(fontWeight = FontWeight.SemiBold))
        Text("Finish now to save the sets you logged, or discard. Workouts older than 6 hours ask this automatically.", style = Support,
            modifier = Modifier.padding(top = 4.dp, bottom = 12.dp))
        Row(horizontalArrangement = gap) {
            Btn("Finish & save", Kind.Secondary, modifier = Modifier.weight(1f)) {
                scope.launch {
                    val a = app.repo.activePlanNow() ?: return@launch
                    app.workout.finish(a)?.let { nav.navigate("summary/$it") }
                }
            }
            Btn("Discard", Kind.Ghost, modifier = Modifier.weight(1f)) { app.workout.discard() }
        }
    }
}

/** Segmented bar: one dash per set. */
@Composable
fun SetProgress(done: Int, total: Int, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        repeat(total.coerceAtLeast(1)) { i ->
            Box(Modifier.weight(1f).height(4.dp).background(if (i < done) C.accent else C.line, RoundedCornerShape(2.dp)))
        }
    }
}

@Composable
private fun DoneToday(app: OpenTrainingApp, nav: NavController, a: ActivePlan, w: WeekState, done: WorkoutRow, workouts: List<WorkoutRow>,
                      allSets: List<app.opentraining.data.SetRow>, next: Session, states: Map<String, ExerciseStateRow>) {
    val sets = allSets.filter { it.workoutId == done.id }
    val bests = Stats.newBests(done, workouts, allSets).size
    Card(color = C.okSoft) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.CheckCircleOutline, null, tint = C.ok, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("DONE TODAY", style = Label.copy(color = C.ok))
        }
        Text(displayName(done.sessionName), style = Headline, modifier = Modifier.padding(top = 6.dp, bottom = 10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            MiniStat("${((done.finishedAt - done.startedAt) / 60000).coerceAtLeast(1)} min", "time")
            MiniStat("${Stats.doneSets(sets)}", "sets")
            MiniStat("$bests", if (bests == 1) "new best" else "new bests")
        }
        done.changes.lines().firstOrNull { it.contains("->") }?.let {
            Text("Next time: " + it.replace(" -> ", " → ").replace(" next time", "").replace(": ", " "), style = Body, modifier = Modifier.padding(top = 10.dp))
        }
    }
    Spacer(Modifier.height(16.dp))
    Card {
        val whenText = when (w.aheadDays) { 0 -> "NEXT TIME"; 1 -> "TOMORROW"; else -> dayNames[(w.today + w.aheadDays) % 7].uppercase() }
        Text("UP NEXT · $whenText", style = Label)
        Text(displayName(next.name), style = H2, modifier = Modifier.padding(top = 4.dp))
        Text("Day ${dayNumber(a.plan, next.key)} · ${next.exercises.size} exercises · ≈ ${estMinutes(next)} min", style = Support, modifier = Modifier.padding(top = 4.dp))
    }
    Spacer(Modifier.height(16.dp))
    Row(
        Modifier.fillMaxWidth().background(C.surface, RoundedCornerShape(20.dp)).clickable { nav.navigate("adjust") }.padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.AutoAwesome, null, tint = C.accentText)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text("How was it?", style = Body.copy(fontWeight = FontWeight.SemiBold))
            Text("Too easy or too hard? Ask your AI to adjust.", style = Support)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = C.muted)
    }
}

@Composable
private fun MiniStat(value: String, label: String) {
    Column {
        Text(value, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = C.text)
        Text(label, style = Support)
    }
}

@Composable
private fun RestDay(a: ActivePlan, w: WeekState, next: Session, state: (Exercise) -> ExerciseStateRow?) {
    Card(padding = 24.dp) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Filled.DarkMode, null, tint = C.muted, modifier = Modifier.size(36.dp))
            Text("Rest day", style = Title, modifier = Modifier.padding(top = 8.dp))
            Text("Recovery is part of the plan. ${w.doneThisWeek} of ${w.plannedThisWeek} sessions done this week.", style = Support.copy(fontSize = 16.sp),
                textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
        }
    }
    Spacer(Modifier.height(16.dp))
    Card {
        val whenText = when (w.aheadDays) { 0, 1 -> "TOMORROW"; else -> dayNames[(w.today + w.aheadDays) % 7].uppercase() }
        Text("$whenText · DAY ${dayNumber(a.plan, next.key)} OF ${a.plan.sessions.size}", style = Label)
        Text(displayName(next.name), style = H2.copy(fontSize = 22.sp), modifier = Modifier.padding(top = 4.dp, bottom = 4.dp))
        SessionList(next, state, a.plan.units, limit = 3, warmup = false)
    }
}

@Composable
private fun DifferentSession(a: ActivePlan, w: WeekState, workouts: List<WorkoutRow>, current: String, onDismiss: () -> Unit, onStart: (Session) -> Unit) {
    var sel by remember { mutableStateOf(current) }
    val fmt = remember { SimpleDateFormat("d MMM", Locale.getDefault()) }
    val short = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
    Sheet(onDismiss) {
        Text("Do a different session", style = H2.copy(fontSize = 24.sp))
        Text("Today's plan says Day ${dayNumber(a.plan, current)}. Your schedule moves along from whatever you do.", style = Support.copy(fontSize = 16.sp),
            modifier = Modifier.padding(top = 8.dp, bottom = 16.dp))
        a.plan.sessions.forEachIndexed { i, s ->
            val on = s.key == sel
            val planned = (0..6).map { (w.today + it) % 7 }.firstOrNull { w.keys[it] == s.key }?.let { if (it == w.today) "Planned today" else "Planned ${short[it]}" }
            val last = workouts.filter { it.planId == a.plan.id && it.sessionKey == s.key }.maxByOrNull { it.finishedAt }?.let { "last done ${fmt.format(Date(it.finishedAt))}" }
            Row(
                Modifier.fillMaxWidth().padding(bottom = 10.dp)
                    .background(if (on) C.accentSoft else C.surface2, RoundedCornerShape(18.dp))
                    .then(if (on) Modifier.border(1.5.dp, C.accent, RoundedCornerShape(18.dp)) else Modifier)
                    .clickable { sel = s.key }.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NumberDot("${i + 1}", if (on) C.accent else C.surface3, if (on) C.onAccent else C.text, 40.dp)
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(displayName(s.name), style = Body.copy(fontSize = 17.sp, fontWeight = FontWeight.Medium))
                    listOfNotNull(planned, last).takeIf { it.isNotEmpty() }?.let { Text(it.joinToString(" · "), style = Support) }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Btn("Start Day ${dayNumber(a.plan, sel)}", Kind.Primary, Icons.Filled.PlayArrow) { onStart(a.plan.session(sel)!!) }
    }
}

@Composable
private fun NoPlan(app: OpenTrainingApp, nav: NavController) {
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            UpdateCard()
            Text("Get your first plan", style = Title, modifier = Modifier.padding(top = 8.dp))
            Text("Your own AI writes it. The app checks it before anything is saved.", style = Support.copy(fontSize = 16.sp),
                modifier = Modifier.padding(top = 6.dp, bottom = 20.dp))
            Steps()
        }
        Dock(divider = false) {
            Btn("Get a plan from my AI", Kind.Primary, Icons.Filled.AutoAwesome) { nav.navigate("getplan") }
            Btn("Paste a reply I already have", Kind.Secondary, Icons.Filled.ContentPaste) { nav.navigate("import") }
            Btn("Look around with an example plan", Kind.Ghost) { Inbox.text.value = app.repo.exampleText("golf-power") }
        }
    }
}

@Composable
fun Steps() {
    Card(padding = 8.dp) {
        listOf(
            "Copy a prompt" to "It holds your profile and the plan format.",
            "Paste it into your AI" to "ChatGPT, Claude, Gemini or any other. Answer its questions.",
            "Share the reply back" to "Tap Share → Open Training, or copy and paste.",
        ).forEachIndexed { i, (t, s) ->
            if (i > 0) RowDivider()
            Row(Modifier.padding(12.dp)) {
                NumberDot("${i + 1}", C.accentSoft, C.accentText)
                Spacer(Modifier.width(14.dp))
                Column {
                    Text(t, style = Body.copy(fontSize = 17.sp, fontWeight = FontWeight.SemiBold))
                    Text(s, style = Support.copy(fontSize = 15.sp))
                }
            }
        }
    }
}
