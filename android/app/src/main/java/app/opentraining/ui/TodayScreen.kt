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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Science
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import app.opentraining.OpenTrainingApp
import app.opentraining.data.ActivePlan
import app.opentraining.data.ExerciseStateRow
import app.opentraining.data.weightIn
import app.opentraining.otp.Exercise
import app.opentraining.otp.Item
import app.opentraining.otp.Session
import app.opentraining.otp.formatWeight
import app.opentraining.update.UpdateCard
import java.util.Calendar

/** Monday-first index of today, 0..6. */
fun todayIndex(): Int = (Calendar.getInstance().get(Calendar.DAY_OF_WEEK) + 5) % 7

fun weekOf(a: ActivePlan): Int = ((System.currentTimeMillis() - a.startedAt) / (7L * 24 * 3600 * 1000)).toInt() + 1

/** The session for a weekday: the schedule entry, or for a non-7-day cycle, the day's place in it. */
fun scheduled(a: ActivePlan, dayIndex: Int): String? {
    val s = a.plan.schedule
    if (s.isEmpty()) return null
    val i = if (s.size == 7) dayIndex else (((System.currentTimeMillis() - a.startedAt) / 86_400_000L).toInt() + dayIndex - todayIndex()).mod(s.size)
    return s[i].takeIf { it != "rest" }
}

fun targetText(e: Exercise, st: ExerciseStateRow?, units: String): String = buildString {
    append(e.sets).append('×')
    if (e.durationS != null) append(e.durationS).append("s")
    else {
        val reps = if (e.progression?.type == "double") (st?.reps ?: e.reps) else e.reps
        append(reps)
        if (e.repsMax != null && e.progression?.type != "double") append('-').append(e.repsMax)
    }
    if (e.perSide) append(" each side")
    val w = st?.weightIn(units) ?: e.weight
    if (w != null) append("  ").append(formatWeight(w)).append(' ').append(units)
    else if (e.isWeighted) append("  weight?")
}

fun itemText(i: Item): String = when {
    i.durationS != null -> app.opentraining.otp.YouTube.clock(i.durationS)
    i.reps != null -> "${i.sets ?: 1}×${i.reps}${if (i.perSide) " each side" else ""}"
    else -> ""
}

fun warmupMinutes(s: Session): Int = ((s.warmup.sumOf { it.durationS ?: ((it.sets ?: 1) * 45) } + 59) / 60)

private fun isToday(ms: Long): Boolean {
    val a = Calendar.getInstance(); val b = Calendar.getInstance().apply { timeInMillis = ms }
    return a.get(Calendar.YEAR) == b.get(Calendar.YEAR) && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
}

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

@Composable
fun TodayScreen(app: OpenTrainingApp, nav: NavController) {
    val active by app.repo.activePlan.collectAsState(initial = null)
    val states by app.repo.states.collectAsState(initial = emptyMap())
    val draft by app.workout.draft.collectAsState()
    val workouts by app.repo.workouts.collectAsState(initial = emptyList())

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        UpdateCard()
        val a = active
        if (a == null) {
            NoPlan(app, nav)
            return@Column
        }
        Text("${a.plan.name} · Week ${weekOf(a)}${a.plan.weeks?.let { " of $it" } ?: ""}", style = Small)
        Text("Today", style = Title, modifier = Modifier.padding(bottom = 16.dp))

        draft?.let { d ->
            Card(color = C.accentSoft) {
                Text("Workout in progress", style = Small.copy(color = C.accent))
                Text(d.sessionName, style = H2)
                Spacer(Modifier.height(12.dp))
                PrimaryButton("Resume", Icons.Filled.PlayArrow) { nav.navigate("workout") }
            }
            Spacer(Modifier.height(16.dp))
        }

        val todayKey = scheduled(a, todayIndex())
        var picked by remember(a.row.rowId) { mutableStateOf<String?>(null) }
        val planRuns = workouts.filter { it.planId == a.plan.id }.sortedByDescending { it.finishedAt }
        val doneToday = planRuns.firstOrNull { isToday(it.finishedAt) }
        val pick = pickNext(
            sessionKeys = a.plan.sessions.map { it.key },
            scheduleFor = { scheduled(a, it) },
            hasSchedule = a.plan.schedule.isNotEmpty(),
            today = todayIndex(),
            doneToday = doneToday?.sessionName,
            lastKey = planRuns.firstOrNull()?.sessionKey,
        )
        val key = picked ?: pick.key
        val session = a.plan.session(key) ?: a.plan.sessions.first()

        if (picked == null && pick.label != null) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 8.dp)) {
                if (doneToday != null) Text("✓ ", color = C.ok, fontWeight = FontWeight.Bold)
                Text(pick.label, style = Small)
            }
        }
        Card {
            Text(sessionTitle(session.key, session.name), style = H2)
            val bits = listOfNotNull(
                if (session.warmup.isNotEmpty()) "Warm-up ${warmupMinutes(session)} min" else null,
                "${session.exercises.size} exercises",
            )
            Text(bits.joinToString(" · "), style = Small, modifier = Modifier.padding(top = 2.dp, bottom = 12.dp))
            session.exercises.forEach { e ->
                val st = states[app.repo.exerciseKey(e)]
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(e.name, style = Body, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val t = targetText(e, st, a.plan.units)
                    Text(t, style = Small.copy(color = if (t.endsWith("weight?")) C.accent else C.muted))
                }
            }
            Spacer(Modifier.height(14.dp))
            PrimaryButton(if (draft != null) "Start over with this session" else "Start session", Icons.Filled.PlayArrow) {
                app.workout.start(a, session, states)
                nav.navigate("workout")
            }
        }

        if (a.plan.schedule.isNotEmpty()) {
            SectionLabel("This week")
            val doneDays = remember(workouts) {
                val cal = Calendar.getInstance()
                val weekStart = Calendar.getInstance().apply {
                    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                    add(Calendar.DAY_OF_YEAR, -todayIndex())
                }.timeInMillis
                workouts.filter { it.finishedAt >= weekStart }.map { cal.timeInMillis = it.finishedAt; (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7 }.toSet()
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("M", "T", "W", "T", "F", "S", "S").forEachIndexed { i, d ->
                    val k = scheduled(a, i)
                    val isToday = i == todayIndex()
                    val selected = k != null && k == session.key && (picked != null || isToday || todayKey == null)
                    Column(
                        Modifier.weight(1f)
                            .background(if (isToday) C.accent else C.surface, RoundedCornerShape(12.dp))
                            .border(1.dp, if (selected && !isToday) C.accent else C.line.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                            .clickable(enabled = k != null) { picked = k }
                            .padding(vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(d, fontSize = 12.sp, color = if (isToday) Color.White else C.muted)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            if (i in doneDays) "✓" else k ?: "–",
                            fontSize = 16.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                            color = when { isToday -> Color.White; i in doneDays -> C.ok; else -> C.text },
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(20.dp))
        Row(
            Modifier.fillMaxWidth().background(C.accentSoft, RoundedCornerShape(18.dp)).clickable { nav.navigate("followup") }.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.AutoAwesome, null, tint = C.accent)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Adjust the plan with your AI", style = Body.copy(fontWeight = FontWeight.SemiBold))
                Text("Injury, new goal, too easy, fewer days, travel, review", style = Small)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = C.muted)
        }
        a.plan.disclaimer?.let { Text(it, style = Small, modifier = Modifier.padding(top = 16.dp)) }
    }
}

@Composable
private fun NoPlan(app: OpenTrainingApp, nav: NavController) {
    Text("Open Training", style = Small.copy(color = C.accent))
    Text("Get a programme", style = Title)
    Text("Your own AI writes it. The app checks it before anything is saved.", style = Small, modifier = Modifier.padding(top = 4.dp, bottom = 20.dp))
    Column(verticalArrangement = gap) {
        PrimaryButton("Build my programme with AI", Icons.Filled.AutoAwesome) { nav.navigate("build") }
        SecondaryButton("Paste the AI's reply", Icons.Filled.ContentPaste) { nav.navigate("import") }
        SecondaryButton("Try an example plan", Icons.Filled.Science) {
            Inbox.text.value = app.repo.exampleText("golf-power")
        }
    }
    Spacer(Modifier.height(24.dp))
    Steps()
}

@Composable
fun Steps() {
    Column(verticalArrangement = gap) {
        listOf(
            "Copy the prompt",
            "Paste it into ChatGPT, Claude, Gemini or any AI and answer its questions",
            "Share the reply back to Open Training, or copy it and tap Paste",
        ).forEachIndexed { i, s ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(26.dp).background(C.accentSoft, RoundedCornerShape(50)), contentAlignment = Alignment.Center) {
                    Text("${i + 1}", color = C.accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(12.dp))
                Text(s, style = Body)
            }
        }
    }
}
