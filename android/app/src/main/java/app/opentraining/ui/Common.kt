package app.opentraining.ui

import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.opentraining.data.ExerciseStateRow
import app.opentraining.otp.Exercise
import app.opentraining.otp.Plan
import app.opentraining.otp.Session
import app.opentraining.otp.YouTube
import app.opentraining.otp.formatWeight
import app.opentraining.training.Bands
import app.opentraining.training.UserBand
import kotlinx.coroutines.delay

@Composable
fun ticker(): Long {
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(Unit) { while (true) { delay(250); now = SystemClock.elapsedRealtime() } }
    return now
}

private val dayPrefix = Regex("^(day|session|workout)\\s*[\\w]{1,3}\\s*[-–—:·.]\\s*", RegexOption.IGNORE_CASE)

/** The AI's session name without a repeated "Day 1 -" prefix; the app shows "DAY 1 OF 3" itself. */
fun displayName(name: String): String = name.replace(dayPrefix, "").ifBlank { name }

fun dayNumber(plan: Plan, key: String): Int = plan.sessions.indexOfFirst { it.key == key } + 1

/** A rough session length: warm-up, work and rest. */
fun estMinutes(s: Session): Int {
    val warm = s.warmup.sumOf { it.durationS ?: ((it.sets ?: 1) * 45) }
    val work = s.exercises.sumOf { e -> e.sets * ((e.durationS ?: (e.reps * 4)) * (if (e.perSide) 2 else 1) + (e.restS ?: 90) + 20) }
    return (((warm + work) / 60.0) / 5).let { Math.round(it).toInt().coerceAtLeast(1) * 5 }
}

/** "3 × 8 each side" or "3 × 30 s". */
fun setsReps(e: Exercise, st: ExerciseStateRow?): String = buildString {
    append(e.sets).append(" × ")
    if (e.durationS != null) append(e.durationS).append(" s")
    else {
        val reps = if (e.progression?.type == "double") (st?.reps ?: e.reps) else e.reps
        append(reps)
        if (e.repsMax != null && e.progression?.type != "double" && e.repsMax != e.reps) append('–').append(e.repsMax)
    }
    if (e.perSide) append(" each side")
}

/** The target line under an exercise name; weight null and expected shows as needing input. [band]: shown as a chip after the text. */
data class TargetLine(val text: String, val needsWeight: Boolean, val band: UserBand? = null, val isBand: Boolean = false)

/** [e] resolved to the way the user does it (Loads.resolve); band exercises show their band, never a weight. */
fun targetLine(e: Exercise, st: ExerciseStateRow?, units: String, bands: List<UserBand> = emptyList()): TargetLine {
    if (e.isBand) return TargetLine("${setsReps(e, st)} ·", false, Bands.target(bands, st?.band, e.band), isBand = true)
    val w = st?.weight ?: e.weight
    return when {
        w != null -> TargetLine("${setsReps(e, st)} · ${if (e.bodyweight == true) "bodyweight + " else ""}${formatWeight(w)} $units", false)
        e.isBodyweight -> TargetLine("${setsReps(e, st)} · bodyweight", false)
        e.isWeighted -> TargetLine("${setsReps(e, st)} · weight: set on first use", true)
        else -> TargetLine(setsReps(e, st), false)
    }
}

/** One numbered exercise in a plan list: name wraps to two lines, the target sits underneath (P17). */
@Composable
fun ExerciseLine(n: Int, e: Exercise, st: ExerciseStateRow?, units: String, extra: String? = null, switchable: Boolean = false,
                 trailing: (@Composable () -> Unit)? = null) {
    val loads = LocalLoads.current
    val t = targetLine(e, st, units, loads.bands)
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        NumberDot("$n")
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(e.name, style = Body.copy(fontSize = 17.sp), maxLines = 3)
            val style = Support.copy(fontSize = 15.sp, color = if (t.needsWeight) C.warn else C.muted)
            if (t.isBand) Row(verticalAlignment = Alignment.CenterVertically) {
                Text(t.text + " ", style = style)
                BandChip(t.band, "band" + (extra?.let { " · $it" } ?: ""), style)
            } else Text(t.text + (extra?.let { " · $it" } ?: ""), style = style)
            if (switchable && e.options.isNotEmpty())
                LoadSwitch(e.options, e.effectiveLoad, e, modifier = Modifier.padding(top = 6.dp)) { loads.choose(e, it) }
        }
        trailing?.invoke()
    }
}

/** The warm-up as one line in a session list. */
@Composable
fun WarmupLine(s: Session) {
    if (s.warmup.isEmpty()) return
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        NumberDot("W")
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text("Warm-up", style = Body.copy(fontSize = 17.sp))
            Text(s.warmup.joinToString(" · ") { i -> i.name + (i.durationS?.let { " " + YouTube.clock(it) } ?: "") },
                style = Support.copy(fontSize = 15.sp))
        }
    }
}

/**
 * A session's exercises, collapsed after [limit]. Each exercise is shown the way the user does
 * it (cable or band); [states] gets that resolved exercise, so band targets come from their own row.
 * [switchable] shows the "Cable · Band" switch on exercises that offer one.
 */
@Composable
fun SessionList(s: Session, states: (Exercise) -> ExerciseStateRow?, units: String, limit: Int = 99, warmup: Boolean = true,
                extra: (Exercise) -> String? = { null }, switchable: Boolean = false, below: (@Composable (Exercise) -> Unit)? = null,
                trailing: (@Composable (Exercise) -> Unit)? = null) {
    var open by remember(s.key) { mutableStateOf(false) }
    val loads = LocalLoads.current
    if (warmup) WarmupLine(s)
    val shown = if (open) s.exercises else s.exercises.take(limit)
    shown.forEachIndexed { i, plain ->
        val e = loads.resolve(plain)
        ExerciseLine(i + 1, e, states(e), units, extra(e), switchable, trailing?.let { { it(e) } })
        below?.invoke(e)
    }
    if (s.exercises.size > shown.size) {
        Text("+ ${s.exercises.size - shown.size} more", color = C.accentText, fontSize = 16.sp, fontWeight = FontWeight.Medium,
            modifier = Modifier.clickable { open = true }.padding(vertical = 8.dp))
    }
}

/** Monday-first week strip: session day numbers, today outlined, done days green. */
@Composable
fun WeekStrip(keys: List<String?>, plan: Plan, today: Int, done: Set<Int>, modifier: Modifier = Modifier, onTap: ((Int) -> Unit)? = null) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf("M", "T", "W", "T", "F", "S", "S").forEachIndexed { i, d ->
            val isToday = i == today
            val isDone = i in done
            val k = keys.getOrNull(i)
            Column(
                Modifier.weight(1f).heightIn(min = 64.dp)
                    .background(if (isDone) C.okSoft else if (isToday) C.accentSoft else C.surface, RoundedCornerShape(14.dp))
                    .then(if (isToday) Modifier.border(2.dp, C.accent, RoundedCornerShape(14.dp)) else Modifier)
                    .then(if (onTap != null) Modifier.clickable { onTap(i) } else Modifier)
                    .padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(d, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = if (isToday) C.accentText else if (isDone) C.ok else C.muted)
                Spacer(Modifier.height(2.dp))
                when {
                    isDone -> Icon(Icons.Filled.Check, "done", tint = C.ok, modifier = Modifier.size(20.dp))
                    k != null -> Text("${dayNumber(plan, k)}", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = C.text)
                    else -> Text("·", fontSize = 19.sp, color = C.muted)
                }
            }
        }
    }
}

/** Seven toggles for picking training days. */
/** Session day numbers for chosen training days, as Today will run them: from today onwards, continuing after [lastKey]. */
fun dayNumbers(plan: Plan, days: Set<Int>, lastKey: String? = null, doneToday: Boolean = false): Map<Int, Int> {
    val keys = app.opentraining.training.Schedule.week(plan.sessions.map { it.key }, emptyList(), days.sorted(), todayIndex(), 0, lastKey, doneToday)
    return days.mapNotNull { d -> keys[d]?.let { k -> d to plan.sessions.indexOfFirst { it.key == k } + 1 } }.toMap()
}

@Composable
fun DayPicker(days: Set<Int>, numbers: Map<Int, Int> = emptyMap(), onChange: (Set<Int>) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf("M", "T", "W", "T", "F", "S", "S").forEachIndexed { i, d ->
            val on = i in days
            Column(
                Modifier.weight(1f).aspectRatio(0.8f)
                    .background(if (on) C.accent else C.surface2, RoundedCornerShape(12.dp))
                    .clickable { onChange(if (on) days - i else days + i) },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(d, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = if (on) C.onAccent else C.muted)
                numbers[i]?.let { Text("$it", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = C.onAccent) }
            }
        }
    }
}

/** A small statistic tile: value over label. */
@Composable
fun StatTile(value: String, label: String, modifier: Modifier = Modifier, color: Color = C.surface) {
    Column(modifier.background(color, RoundedCornerShape(16.dp)).padding(horizontal = 16.dp, vertical = 14.dp)) {
        Text(value, style = H2.copy(fontSize = 22.sp, fontWeight = FontWeight.Bold), maxLines = 1)
        Text(label, style = Support)
    }
}
