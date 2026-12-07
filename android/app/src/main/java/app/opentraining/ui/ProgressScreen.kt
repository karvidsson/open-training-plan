package app.opentraining.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.opentraining.data.Repository
import app.opentraining.data.convertWeight
import app.opentraining.data.weightIn
import app.opentraining.data.SetWithDate
import app.opentraining.data.WorkoutRow
import app.opentraining.otp.formatWeight
import app.opentraining.training.Progression
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val dayFmt = SimpleDateFormat("EEE d MMM", Locale.getDefault())

/** One run of an exercise: its sets, the heaviest weight, the best set by estimated 1RM. */
private data class Run(val workoutId: Long, val at: Long, val session: String, val units: String, val sets: List<SetWithDate>) {
    val done = sets.filter { it.reps != null && it.reps > 0 }
    val top: Double? = done.mapNotNull { it.weight }.maxOrNull()
    val best: SetWithDate? = done.filter { it.weight != null }.maxByOrNull { Progression.e1rm(it.weight!!, it.reps!!) }
}

@Composable
fun ProgressScreen(repo: Repository) {
    val exercises by repo.trainedExercises.collectAsState(initial = emptyList())
    val states by repo.states.collectAsState(initial = emptyMap())
    val workouts by repo.workouts.collectAsState(initial = emptyList())
    val allSets by repo.allSets.collectAsState(initial = emptyList())
    var selected by remember { mutableStateOf<String?>(null) }
    val key = selected ?: exercises.firstOrNull()?.exerciseKey
    val sets by remember(key) { key?.let { repo.setsFor(it) } ?: flowOf(emptyList()) }.collectAsState(initial = emptyList())
    val runs = remember(sets) { sets.groupBy { it.workoutId }.map { (id, s) -> Run(id, s.first().finishedAt, s.first().sessionName, s.first().units, s) } }
    var menu by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        Text("Progress", style = Title, modifier = Modifier.padding(bottom = 16.dp))
        if (exercises.isEmpty()) {
            Text("Finish a session to see progress here.", style = Small)
            return@Column
        }
        Box {
            Row(
                Modifier.fillMaxWidth().background(C.surface, RoundedCornerShape(14.dp)).clickable { menu = true }.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(exercises.firstOrNull { it.exerciseKey == key }?.exerciseName ?: "", style = Body.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.weight(1f))
                Icon(Icons.Filled.KeyboardArrowDown, null, tint = C.muted)
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                exercises.forEach { e -> DropdownMenuItem(text = { Text(e.exerciseName) }, onClick = { selected = e.exerciseKey; menu = false }) }
            }
        }
        Spacer(Modifier.height(12.dp))
        val units = runs.lastOrNull()?.units ?: "kg"
        val st = key?.let { states[it] }
        val working = st?.weightIn(units)
        val weights = runs.mapNotNull { r -> r.top?.let { convertWeight(it, r.units, units) } }
        val best = runs.mapNotNull { it.best }.mapNotNull { set ->
            convertWeight(set.weight!!, set.units, units)?.let { set to it }
        }.maxByOrNull { (set, weight) -> Progression.e1rm(weight, set.reps!!) }
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = gap) {
            val first = weights.firstOrNull()
            Stat("Working weight", working?.let { "${formatWeight(it)} $units" } ?: "–",
                if (first != null && working != null && working != first) "%+.1f since start".format(working - first) else null, Modifier.weight(1f))
            Stat("Best set", best?.let { (set, weight) -> "${formatWeight(weight)} $units × ${set.reps}" } ?: "–",
                best?.let { dayFmt.format(Date(it.first.finishedAt)) }, Modifier.weight(1f))
            Stat("Est. 1RM", best?.let { (set, weight) -> "${formatWeight(Progression.round(Progression.e1rm(weight, set.reps!!), units))} $units" } ?: "–",
                null, Modifier.weight(1f))
        }
        Spacer(Modifier.height(12.dp))
        Card {
            Text("Heaviest set per session", style = Small)
            Spacer(Modifier.height(8.dp))
            if (weights.size < 2) Text(if (weights.isEmpty()) "No weights logged for this exercise." else "One session so far; the line starts with the next.", style = Small, modifier = Modifier.padding(vertical = 24.dp))
            else LineChart(weights)
        }

        SectionLabel("Recent sessions")
        runs.reversed().take(8).forEach { r ->
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(dayFmt.format(Date(r.at)), style = Body)
                    Text(r.session, style = Small)
                }
                Text(setsText(r.sets), style = Body)
            }
        }

        SectionLabel("History")
        History(repo, workouts, allSets.groupBy { it.workoutId })
        Spacer(Modifier.height(24.dp))
    }
}

private fun setsText(sets: List<SetWithDate>): String {
    val w = sets.firstNotNullOfOrNull { it.weight }
    val reps = sets.joinToString(", ") { it.reps?.toString() ?: "–" }
    return if (w != null) "${formatWeight(w)} ${sets.first().units} × $reps" else reps
}

@Composable
private fun History(repo: Repository, workouts: List<WorkoutRow>, sets: Map<Long, List<app.opentraining.data.SetRow>>) {
    val scope = rememberCoroutineScope()
    var open by remember { mutableStateOf<Long?>(null) }
    var confirmDelete by remember { mutableStateOf<Long?>(null) }
    workouts.forEachIndexed { i, w ->
        Column(Modifier.fillMaxWidth().clickable { open = if (open == w.id) null else w.id }.padding(vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("${dayFmt.format(Date(w.finishedAt))} · ${w.sessionName}", style = Body)
                    val mins = ((w.finishedAt - w.startedAt) / 60000).coerceAtLeast(1)
                    Text("$mins min${if (w.warmupTotal > 0) " · warm-up/cool-down ${w.warmupDone}/${w.warmupTotal}" else ""} · plan v${w.planVersion}", style = Small)
                }
            }
            if (open == w.id) {
                sets[w.id].orEmpty().groupBy { it.exerciseOrder }.values.forEach { s ->
                    Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                        Text(s.first().exerciseName, style = Small.copy(color = C.text), modifier = Modifier.weight(1f))
                        val wt = s.firstNotNullOfOrNull { it.weight }
                        Text((wt?.let { "${formatWeight(it)} ${w.units} × " } ?: "") + s.joinToString(", ") { it.reps?.toString() ?: "–" }, style = Small)
                    }
                }
                if (w.changes.isNotBlank()) Text(w.changes, style = Small.copy(color = C.accent), modifier = Modifier.padding(top = 6.dp))
                Row {
                    if (i == 0 && w.undo != null && w.changes.isNotBlank())
                        TextButton(onClick = { scope.launch { repo.undoProgression(w.id) } }) { Text("Undo target changes", color = C.accent) }
                    TextButton(onClick = { confirmDelete = w.id }) { Text("Delete", color = C.muted) }
                }
            }
        }
    }
    confirmDelete?.let { id ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text("Delete this session?") },
            text = { Text("It leaves history and the charts. Next targets stay as they are.") },
            confirmButton = { TextButton(onClick = { scope.launch { repo.deleteWorkout(id) }; confirmDelete = null }) { Text("Delete", color = C.accent) } },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text("Cancel", color = C.muted) } },
        )
    }
}

@Composable
private fun Stat(label: String, value: String, sub: String?, modifier: Modifier) {
    Column(modifier.fillMaxHeight().background(C.surface, RoundedCornerShape(14.dp)).padding(12.dp)) {
        Text(label, style = Small.copy(fontSize = 12.sp))
        Text(value, style = H2.copy(fontSize = 18.sp), maxLines = 1)
        if (sub != null) Text(sub, style = Small.copy(fontSize = 12.sp, color = C.ok))
    }
}

@Composable
private fun LineChart(values: List<Double>) {
    // A flat line sits in the middle with some room above and below.
    val min = values.min().let { if (values.max() > it) it else it - 2.5 }
    val max = values.max().let { if (it > values.min()) it else it + 2.5 }
    Row {
        Column(Modifier.height(160.dp).padding(end = 8.dp)) {
            Text(formatWeight(max), style = Small.copy(fontSize = 11.sp))
            Spacer(Modifier.weight(1f))
            Text(formatWeight(min), style = Small.copy(fontSize = 11.sp))
        }
        Canvas(Modifier.fillMaxWidth().height(160.dp)) {
            val span = (max - min).takeIf { it > 0 } ?: 1.0
            val pad = 8.dp.toPx()
            val pts = values.mapIndexed { i, v ->
                Offset(pad + (size.width - 2 * pad) * i / (values.size - 1).coerceAtLeast(1),
                    pad + (size.height - 2 * pad) * (1 - ((v - min) / span)).toFloat())
            }
            for (g in 0..3) {
                val y = pad + (size.height - 2 * pad) * g / 3
                drawLine(C.line, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
            }
            for (i in 1 until pts.size) drawLine(C.accent, pts[i - 1], pts[i], strokeWidth = 3.dp.toPx())
            pts.forEach {
                drawCircle(C.accent, 5.dp.toPx(), it)
                drawCircle(C.bg, 2.dp.toPx(), it, style = Stroke(2f))
            }
        }
    }
}
