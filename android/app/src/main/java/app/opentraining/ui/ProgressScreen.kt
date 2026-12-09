package app.opentraining.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueryStats
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import app.opentraining.OpenTrainingApp
import app.opentraining.data.ExerciseStateRow
import app.opentraining.data.SetRow
import app.opentraining.data.WorkoutRow
import app.opentraining.data.isBandKey
import app.opentraining.data.stateKey
import app.opentraining.otp.formatWeight
import app.opentraining.training.Bands
import app.opentraining.training.UserBand
import app.opentraining.training.Progression
import app.opentraining.training.Stats
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val dayFmt = SimpleDateFormat("EEE d MMM", Locale.getDefault())
private val shortFmt = SimpleDateFormat("d MMM", Locale.getDefault())
private const val WEEK = 7L * 24 * 3600 * 1000

private fun weightReps(sets: List<SetRow>, units: String?): String {
    if (sets.any { it.band != null }) return bandReps(sets)
    val w = sets.firstNotNullOfOrNull { it.weight }
    sets.firstNotNullOfOrNull { it.durationS }?.let { d ->
        return (w?.let { "${formatWeight(it)}${units?.let { u -> " $u" } ?: ""} · " } ?: "") + "${sets.count { (it.reps ?: 0) > 0 }} × $d s"
    }
    val reps = sets.joinToString(", ") { it.reps?.toString() ?: "–" }
    return (w?.let { "${formatWeight(it)}${units?.let { u -> " $u" } ?: ""} × " } ?: "") + reps
}

/** "× 12, 12, 10" after the band chip; holds read "3 of 3 × 30 s". */
private fun bandReps(sets: List<SetRow>): String {
    sets.firstNotNullOfOrNull { it.durationS }?.let { d -> return "band · ${sets.count { (it.reps ?: 0) > 0 }} × $d s" }
    return "band × " + sets.joinToString(", ") { it.reps?.toString() ?: "–" }
}

/** One exercise's logged sets: "20 kg × 8, 8" or a band chip and the reps. */
@Composable
private fun LoggedSets(sets: List<SetRow>, units: String?, style: androidx.compose.ui.text.TextStyle, suffix: String = "") {
    val band = Bands.fromSnapshot(sets.firstNotNullOfOrNull { it.band })
    if (band != null) BandChip(band, bandReps(sets) + suffix, style)
    else Text(weightReps(sets, units) + suffix, style = style)
}

/** What changed for next time, per exercise: the snapshot before the workout against the targets now.
 *  A first-time weight has no target before, so the weight used in this workout stands in for it.
 *  Band targets change band ([fromBand] → [toBand]), never weight. */
private data class TargetChange(val key: String, val name: String, val text: String, val firstWeight: Double? = null,
                                val fromBand: UserBand? = null, val toBand: UserBand? = null)

private fun targetChanges(before: Map<String, ExerciseStateRow>, now: Map<String, ExerciseStateRow>, sets: List<SetRow>, units: String,
                          bands: List<UserBand> = emptyList(), stepOf: (String) -> Double? = { null }): List<TargetChange> =
    before.values.mapNotNull { b ->
        val n = now[b.key] ?: return@mapNotNull null
        if (isBandKey(b.key)) return@mapNotNull when {
            n.band != b.band && n.band != null -> {
                val from = Bands.byId(bands, b.band); val to = Bands.byId(bands, n.band)
                TargetChange(b.key, b.name, "${from?.name ?: "band"} → ${to?.name ?: "band"} band" + (if (n.reps != b.reps && n.reps != null) ", ${n.reps} reps" else ""),
                    fromBand = from, toBand = to)
            }
            n.reps != b.reps && b.reps != null && n.reps != null -> TargetChange(b.key, b.name, "${b.reps} → ${n.reps} reps")
            else -> null
        }
        val used = if (b.weight == null) sets.filter { it.exerciseKey == b.key && (it.reps ?: 0) > 0 }.mapNotNull { it.weight }.maxOrNull() else null
        val was = b.weight ?: used
        when {
            n.weight != was && was != null && n.weight != null -> TargetChange(b.key, b.name, "${formatWeight(was)} → ${formatWeight(n.weight)} $units" +
                (stepOf(b.key)?.let { " · stack steps of ${formatWeight(it)} $units" } ?: ""), used)
            n.reps != b.reps && b.reps != null && n.reps != null -> TargetChange(b.key, b.name, "${b.reps} → ${n.reps} reps")
            else -> null
        }
    }

private val feels = listOf("too-easy" to "Too easy", "about-right" to "About right", "too-hard" to "Too hard")

@Composable
fun FinishSummaryScreen(app: OpenTrainingApp, nav: NavController, id: Long) {
    val scope = rememberCoroutineScope()
    val w by remember(id) { app.repo.watchWorkout(id) }.collectAsState(initial = null)
    val sets by remember(id) { app.repo.watchSets(id) }.collectAsState(initial = emptyList())
    val workouts by app.repo.workouts.collectAsState(initial = emptyList())
    val allSets by app.repo.allSets.collectAsState(initial = emptyList())
    val states by app.repo.states.collectAsState(initial = emptyMap())
    var before by remember { mutableStateOf<Map<String, ExerciseStateRow>>(emptyMap()) }
    LaunchedEffect(id) { before = app.repo.targetsBefore(id) }
    val done = { nav.navigate("today") { popUpTo("today") { inclusive = true } } }
    val wk = w ?: return
    val bests = Stats.newBests(wk, workouts, allSets)
    val active by app.repo.activePlan.collectAsState(initial = null)
    val planExercises = remember(active) { active?.plan?.sessions.orEmpty().flatMap { it.exercises }.associateBy { app.repo.exerciseKey(it) } }
    val bands = LocalLoads.current.bands
    val changes = targetChanges(before, states, sets, wk.units, bands) { key -> app.repo.weightStep(key, planExercises[key], wk.units) }
    val stays = wk.changes.lines().filter { it.isNotBlank() && !it.contains("->") }

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            Row(Modifier.padding(top = 20.dp, bottom = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(64.dp).background(C.okSoft, CircleShape), contentAlignment = Alignment.Center) { Icon(Icons.Filled.Check, null, tint = C.ok, modifier = Modifier.size(32.dp)) }
                Spacer(Modifier.width(16.dp))
                Column {
                    Text("Workout saved", style = Title)
                    Text(displayName(wk.sessionName), style = Support.copy(fontSize = 16.sp))
                }
            }
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile("${((wk.finishedAt - wk.startedAt) / 60000).coerceAtLeast(1)} min", "time", Modifier.weight(1f).fillMaxHeight())
                StatTile("${Stats.doneSets(sets)}", "sets", Modifier.weight(1f).fillMaxHeight())
                // Bands have no kg: a band-only workout shows no volume rather than "0 kg".
                val volume = Stats.volume(sets)
                StatTile(if (volume == 0.0 && sets.any { it.band != null }) "–" else "%,d %s".format(volume.toLong(), wk.units), "volume", Modifier.weight(1.3f).fillMaxHeight())
            }
            bests.forEach { (k, v) ->
                val name = sets.firstOrNull { it.exerciseKey == k }?.exerciseName ?: k
                val ex = sets.filter { it.exerciseKey == k && it.reps != null }
                Row(Modifier.fillMaxWidth().padding(top = 12.dp).background(C.accentSoft, RoundedCornerShape(18.dp)).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.EmojiEvents, null, tint = C.accentText)
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text("New best: $name", style = Body.copy(fontWeight = FontWeight.SemiBold))
                        Text("${formatWeight(v.second)} ${wk.units} × ${ex.filter { it.weight == v.second }.joinToString(", ") { "${it.reps}" }} (was ${formatWeight(v.first)} ${wk.units})", style = Support)
                    }
                }
            }
            if (changes.isNotEmpty() || stays.isNotEmpty()) {
                Card(Modifier.padding(top = 12.dp)) {
                    Text("NEXT TIME", style = Label, modifier = Modifier.padding(bottom = 6.dp))
                    changes.forEach { c ->
                        Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(c.name, style = Body.copy(fontSize = 17.sp))
                                if (c.toBand != null) Row(verticalAlignment = Alignment.CenterVertically) {
                                    val st = Support.copy(color = C.ok, fontSize = 15.sp)
                                    BandChip(c.fromBand, null, st)
                                    Text("  →  ", style = st)
                                    BandChip(c.toBand, "band" + c.text.substringAfter(" band", ""), st)
                                } else Text(c.text, style = Support.copy(color = C.ok, fontSize = 15.sp))
                            }
                            Row(Modifier.heightIn(min = 48.dp).background(C.surface2, RoundedCornerShape(50)).clickable { scope.launch { app.repo.undoTarget(id, c.key, c.firstWeight) } }
                                .padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.AutoMirrored.Filled.Undo, null, tint = C.text, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Undo", color = C.text, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                    stays.forEach { Text(it.replace(": stays at", ": stays").replace(", missed", " · missed"), style = Support.copy(fontSize = 15.sp), modifier = Modifier.padding(vertical = 6.dp)) }
                }
            }
            Text("How did it feel?", style = Body.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.padding(top = 20.dp, bottom = 10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                feels.forEach { (k, label) -> Pill(label, wk.feel == k) { scope.launch { app.repo.setFeel(id, if (wk.feel == k) null else k) } } }
            }
            Text("Stays on this phone. Your AI sees it when you ask it to review or adjust the plan.", style = Support, modifier = Modifier.padding(top = 8.dp))
            Spacer(Modifier.height(16.dp))
        }
        Dock(divider = false) { Btn("Done", Kind.Primary) { done() } }
    }
}

@Composable
fun ProgressScreen(app: OpenTrainingApp, nav: NavController) {
    val workouts by app.repo.workouts.collectAsState(initial = null)
    val allSets by app.repo.allSets.collectAsState(initial = emptyList())
    val exercises by app.repo.trainedExercises.collectAsState(initial = emptyList())
    val states by app.repo.states.collectAsState(initial = emptyMap())
    val active by app.repo.activePlan.collectAsState(initial = null)
    val ws = workouts ?: return
    Column(Modifier.fillMaxSize()) {
        TabTitle("Progress") {
            if (ws.isNotEmpty()) IconButton(onClick = { nav.navigate("history") }) { Icon(Icons.Filled.History, "History", tint = C.text) }
        }
        if (ws.isEmpty()) {
            Column(Modifier.weight(1f).padding(horizontal = 32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Box(Modifier.size(96.dp).background(C.surface2, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.QueryStats, null, tint = C.muted, modifier = Modifier.size(40.dp))
                }
                Text("Your progress shows up here", style = H2.copy(fontSize = 24.sp), textAlign = TextAlign.Center, modifier = Modifier.padding(top = 24.dp))
                Text("After your first workout: weights over time, bests, and how many planned sessions you did each week.", style = Support.copy(fontSize = 16.sp),
                    textAlign = TextAlign.Center, modifier = Modifier.padding(top = 10.dp))
                Spacer(Modifier.height(80.dp))
            }
            val a = active
            if (a != null && app.workout.draft.collectAsState().value == null) {
                val w = weekState(a, ws)
                val s = a.plan.session(w.pick.key) ?: a.plan.sessions.first()
                Dock(divider = false) {
                    Btn("Start Day ${dayNumber(a.plan, s.key)}", Kind.Primary, Icons.Filled.PlayArrow) { app.workout.start(a, s, states); nav.navigate("workout") }
                }
            }
            return@Column
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            val a = active
            val planned = a?.let { weekState(it, ws).plannedThisWeek } ?: 3
            val weekStart = startOfWeek()
            // Only weeks since training began count: a plan imported this week is not "0 of 9".
            val since = listOfNotNull(a?.startedAt, ws.minOfOrNull { it.finishedAt }).minOrNull() ?: weekStart
            val past = (3 downTo 1).count { i -> weekStart - i * WEEK + WEEK > since }
            val counts = (past downTo 0).map { i -> val from = weekStart - i * WEEK; ws.count { it.finishedAt >= from && it.finishedAt < from + WEEK } }
            var streak = 0
            for (c in counts.dropLast(1).reversed()) if (c >= planned) streak++ else break
            Card {
                Text(if (past == 0) "${counts.last()} of $planned planned sessions" else "${counts.dropLast(1).sum()} of ${planned * past} planned sessions", style = H2)
                Text(when (past) { 0 -> "This week"; 1 -> "Last week"; else -> "Last $past weeks" } + if (streak > 0) " · $streak-week streak" else "", style = Support)
                Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = if (past == 0) Arrangement.Start else Arrangement.SpaceBetween) {
                    counts.forEachIndexed { i, c ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                repeat(maxOf(planned, c)) { j ->
                                    Box(Modifier.size(16.dp, 32.dp).background(if (j < c) C.accentText else C.surface3, RoundedCornerShape(5.dp)))
                                }
                            }
                            Text(if (i == past) "This wk" else shortFmt.format(Date(weekStart - (past - i) * WEEK)), style = Support.copy(fontSize = 13.sp), modifier = Modifier.padding(top = 6.dp))
                        }
                    }
                }
            }
            SectionLabel("Exercises")
            Card(padding = 4.dp) {
                val bands = LocalLoads.current.bands
                exercises.forEachIndexed { i, e ->
                    if (i > 0) RowDivider()
                    val groups = allSets.filter { it.exerciseKey == e.exerciseKey }.groupBy { it.workoutId }.values
                    // The way it was done last decides the row: a band row shows bands, never kg.
                    val byBand = groups.lastOrNull { l -> l.any { (it.reps ?: 0) > 0 } }?.any { it.band != null } == true
                    val runs = if (byBand) groups.mapNotNull { l -> l.filter { (it.reps ?: 0) > 0 }.mapNotNull { Bands.fromSnapshot(it.band) }.maxOfOrNull { Bands.rank(bands, it) } }
                        else groups.filter { l -> l.none { it.band != null } }.mapNotNull { l -> l.filter { (it.reps ?: 0) > 0 }.mapNotNull { it.weight }.maxOrNull() }
                    val st = states[stateKey(e.exerciseKey, byBand)]
                    val units = ws.firstOrNull()?.units ?: "kg"
                    val delta = if (runs.size >= 2) runs.last() - runs.first() else 0.0
                    Row(Modifier.fillMaxWidth().clickable { nav.navigate("exercise/${android.net.Uri.encode(e.exerciseKey)}") }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(e.exerciseName, style = Body.copy(fontSize = 17.sp, fontWeight = FontWeight.Medium))
                            if (byBand) BandChip(Bands.byId(bands, st?.band), "band" + (st?.reps?.let { " × $it" } ?: "") + " next")
                            else Text(st?.weight?.let { w -> "${formatWeight(w)} $units" + (st.reps?.let { " × $it" } ?: "") + " next" } ?: "bodyweight", style = Support)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Sparkline(runs, Modifier.size(88.dp, 32.dp))
                            val n = delta.toInt()
                            Text(if (delta == 0.0) "±0" else if (byBand) "%+d band%s".format(n, if (n == 1 || n == -1) "" else "s")
                                else "%+.1f".format(delta).trimEnd('0').trimEnd('.') + " $units", fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                                color = if (delta > 0) C.ok else C.muted)
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun Sparkline(values: List<Double>, modifier: Modifier) {
    Canvas(modifier) {
        if (values.size < 2) { drawLine(C.muted, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 2.dp.toPx()); return@Canvas }
        val min = values.min(); val span = (values.max() - min).takeIf { it > 0 } ?: 1.0
        val pts = values.mapIndexed { i, v -> Offset(size.width * i / (values.size - 1), (size.height - 2) * (1 - ((v - min) / span)).toFloat() + 1) }
        for (i in 1 until pts.size) drawLine(C.accentText, pts[i - 1], pts[i], 2.dp.toPx())
    }
}

private enum class Metric(val label: String) { Heaviest("Heaviest"), E1rm("Est. 1RM"), Volume("Volume") }

@Composable
fun ExerciseScreen(app: OpenTrainingApp, nav: NavController, key: String) {
    val sets by remember(key) { app.repo.setsFor(key) }.collectAsState(initial = emptyList())
    val states by app.repo.states.collectAsState(initial = emptyMap())
    val bands = LocalLoads.current.bands
    var metric by remember { mutableStateOf(Metric.Heaviest) }
    // Sessions where the exercise was skipped entirely have nothing to chart.
    val all = sets.groupBy { it.workoutId }.values.map { l -> l.sortedBy { it.setIndex } }.filter { l -> l.any { (it.reps ?: 0) > 0 } }
    // Band runs never count as kg: they get their own section, and the weight chart only plots weights.
    val bandRuns = all.filter { l -> l.any { it.band != null } }
    val runs = all.filter { l -> l.none { it.band != null } }
    val units = sets.lastOrNull()?.units ?: "kg"
    val name = sets.lastOrNull()?.exerciseName ?: ""
    fun done(l: List<app.opentraining.data.SetWithDate>) = l.filter { (it.reps ?: 0) > 0 }
    val values = runs.map { l ->
        val d = done(l)
        when (metric) {
            Metric.Heaviest -> d.mapNotNull { it.weight }.maxOrNull() ?: 0.0
            Metric.E1rm -> d.filter { it.weight != null }.maxOfOrNull { Progression.e1rm(it.weight!!, it.reps!!) } ?: 0.0
            Metric.Volume -> d.sumOf { (it.weight ?: 0.0) * it.reps!! }
        }
    }
    val heaviest = runs.map { l -> done(l).mapNotNull { it.weight }.maxOrNull() }
    val best = sets.filter { (it.reps ?: 0) > 0 && it.weight != null }.maxByOrNull { Progression.e1rm(it.weight!!, it.reps!!) }
    // Band sections come first when the latest run was with a band.
    val bandFirst = bandRuns.isNotEmpty() && all.lastOrNull()?.any { it.band != null } == true
    Column(Modifier.fillMaxSize()) {
        BackBar(name, onBack = { nav.popBackStack() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            if (bandFirst) BandProgress(bandRuns, bands, states[stateKey(key, true)])
            if (runs.isNotEmpty()) {
                if (bandRuns.isNotEmpty()) SectionLabel("With weight", Modifier.padding(top = if (bandFirst) 20.dp else 0.dp))
                val first = heaviest.firstOrNull { it != null }; val last = heaviest.lastOrNull { it != null }
                val spanWeeks = if (runs.size > 1) ((runs.last().first().finishedAt - runs.first().first().finishedAt) / WEEK).toInt().coerceAtLeast(1) else 0
                Text(when {
                    first == null || last == null -> "${runs.size} session${if (runs.size == 1) "" else "s"}"
                    runs.size < 2 -> "${formatWeight(last)} $units so far"
                    last > first -> "+${formatWeight(last - first)} $units in $spanWeeks week${if (spanWeeks == 1) "" else "s"}"
                    last == first -> "Steady at ${formatWeight(last)} $units"
                    else -> "${formatWeight(last - first)} $units in $spanWeeks week${if (spanWeeks == 1) "" else "s"}"
                }, style = Title, modifier = Modifier.padding(top = 4.dp))
                Text("${metric.label} per session · ${runs.size} session${if (runs.size == 1) "" else "s"}", style = Support.copy(fontSize = 16.sp), modifier = Modifier.padding(bottom = 16.dp))
                Row(Modifier.fillMaxWidth().background(C.surface2, RoundedCornerShape(50)).padding(4.dp)) {
                    Metric.entries.forEach { m ->
                        val on = m == metric
                        Box(Modifier.weight(1f).heightIn(min = 44.dp).background(if (on) C.accentSoft else C.surface2, RoundedCornerShape(50)).clickable { metric = m },
                            contentAlignment = Alignment.Center) { Text(m.label, color = if (on) C.accentText else C.muted, fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
                    }
                }
                Spacer(Modifier.height(16.dp))
                Card {
                    if (values.size < 2) Text("One session so far; the line starts with the next.", style = Support, modifier = Modifier.padding(vertical = 40.dp))
                    else LineChart(values, runs.map { it.first().finishedAt })
                }
                Row(Modifier.padding(top = 12.dp).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile(best?.let { "${formatWeight(it.weight!!)} × ${it.reps}" } ?: "–", "best set", Modifier.weight(1f).fillMaxHeight())
                    StatTile(best?.let { "${formatWeight(Progression.round(Progression.e1rm(it.weight!!, it.reps!!), units))} $units" } ?: "–", "est. 1RM", Modifier.weight(1f).fillMaxHeight())
                    // Reps only when they are what moves (double progression): "15 kg × 9"; a weight increase reads "32.5 kg".
                    StatTile(states[key]?.let { st -> st.weight?.let { "${formatWeight(it)} $units" + (st.reps?.takeIf { r -> r != best?.reps }?.let { r -> " × $r" } ?: "") } } ?: "–",
                        "next target", Modifier.weight(1f).fillMaxHeight())
                }
                Card(Modifier.padding(top = 12.dp), padding = 4.dp) {
                    var maxSoFar = 0.0
                    val prs = heaviest.map { h -> (h != null && h > maxSoFar && maxSoFar > 0).also { if (h != null && h > maxSoFar) maxSoFar = h } }
                    runs.indices.reversed().take(10).forEachIndexed { i, ri ->
                        if (i > 0) RowDivider()
                        val l = runs[ri]
                        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(dayFmt.format(Date(l.first().finishedAt)), style = Body.copy(fontSize = 17.sp, fontWeight = FontWeight.Medium))
                                Text(weightReps(l.map { SetRow(0, it.workoutId, it.exerciseKey, it.exerciseName, 0, it.setIndex, 0, it.reps, it.weight, null) }, units), style = Support)
                            }
                            if (prs[ri]) Tag("PR", C.onAccent, C.accent)
                        }
                    }
                }
            }
            if (bandRuns.isNotEmpty() && !bandFirst) BandProgress(bandRuns, bands, states[stateKey(key, true)], Modifier.padding(top = 20.dp))
            Spacer(Modifier.height(16.dp))
        }
    }
}

/**
 * Band progress: the heaviest band per session on a ladder of the user's bands (light at the
 * bottom), the best band set and the next band, and the sessions as a list. Never in kg.
 */
@Composable
private fun BandProgress(runs: List<List<app.opentraining.data.SetWithDate>>, bands: List<UserBand>, next: ExerciseStateRow?, modifier: Modifier = Modifier) {
    fun heaviest(l: List<app.opentraining.data.SetWithDate>): Pair<UserBand, Int>? = l.filter { (it.reps ?: 0) > 0 }
        .mapNotNull { s -> Bands.fromSnapshot(s.band)?.let { it to s.reps!! } }
        .maxWithOrNull(compareBy<Pair<UserBand, Int>> { Bands.rank(bands, it.first) }.thenBy { it.second })
    val tops = runs.map { heaviest(it) }
    val best = tops.filterNotNull().maxWithOrNull(compareBy<Pair<UserBand, Int>> { Bands.rank(bands, it.first) }.thenBy { it.second })
    // The ladder: the user's bands, plus any logged band no longer in the list, light to heavy.
    val ladder = (bands + tops.filterNotNull().map { it.first }.filter { b -> bands.none { it.color == b.color } }).distinctBy { it.color }
        .sortedBy { Bands.rank(bands, it) }
    Column(modifier) {
        if (best != null) Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
            Text("Heaviest: ", style = Title.copy(fontSize = 26.sp))
            BandChip(best.first, "× ${best.second}", Title.copy(fontSize = 26.sp), dot = 22.dp)
        }
        Text("Heaviest band per session · ${runs.size} session${if (runs.size == 1) "" else "s"}", style = Support.copy(fontSize = 16.sp), modifier = Modifier.padding(bottom = 16.dp))
        Card {
            if (runs.size < 2) Text("One session so far; the ladder starts with the next.", style = Support, modifier = Modifier.padding(vertical = 24.dp))
            else BandLadder(ladder, tops.map { t -> t?.let { ladder.indexOfFirst { b -> b.color == it.first.color } } }, runs.map { it.first().finishedAt })
        }
        Row(Modifier.padding(top = 12.dp).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.weight(1f).fillMaxHeight().background(C.surface, RoundedCornerShape(16.dp)).padding(horizontal = 16.dp, vertical = 14.dp)) {
                if (best != null) BandChip(best.first, "× ${best.second}", H2.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold), dot = 16.dp) else Text("–", style = H2)
                Text("best set", style = Support)
            }
            Column(Modifier.weight(1f).fillMaxHeight().background(C.surface, RoundedCornerShape(16.dp)).padding(horizontal = 16.dp, vertical = 14.dp)) {
                val nb = Bands.byId(bands, next?.band)
                if (nb != null) BandChip(nb, next?.reps?.let { "× $it" }, H2.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold), dot = 16.dp) else Text("–", style = H2)
                Text("next target", style = Support)
            }
        }
        Card(Modifier.padding(top = 12.dp), padding = 4.dp) {
            runs.indices.reversed().take(10).forEachIndexed { i, ri ->
                if (i > 0) RowDivider()
                val l = runs[ri]
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Text(dayFmt.format(Date(l.first().finishedAt)), style = Body.copy(fontSize = 17.sp, fontWeight = FontWeight.Medium))
                    LoggedSets(l.map { SetRow(0, it.workoutId, it.exerciseKey, it.exerciseName, 0, it.setIndex, 0, it.reps, null, null, it.band) }, null, Support)
                }
            }
        }
    }
}

/** Band steps on the y-axis (light at the bottom, each with its colour), sessions along x. */
@Composable
private fun BandLadder(ladder: List<UserBand>, points: List<Int?>, dates: List<Long>) {
    val rowH = 30.dp
    Row {
        Column(Modifier.padding(end = 8.dp)) {
            ladder.reversed().forEach { b -> Box(Modifier.height(rowH), contentAlignment = Alignment.CenterStart) { BandChip(b, null, Support.copy(fontSize = 12.sp), dot = 10.dp) } }
        }
        Column {
            Canvas(Modifier.fillMaxWidth().height(rowH * ladder.size)) {
                val h = rowH.toPx()
                val p = 8.dp.toPx()
                ladder.indices.forEach { i -> val y = h * i + h / 2; drawLine(C.line, Offset(0f, y), Offset(size.width, y), 1f) }
                val n = points.size
                val pts = points.mapIndexed { i, r -> r?.let { Offset(p + (size.width - 2 * p) * i / (n - 1).coerceAtLeast(1), h * (ladder.size - 1 - it) + h / 2) } }
                val present = pts.filterNotNull()
                for (i in 1 until present.size) drawLine(C.accent, present[i - 1], present[i], 3.dp.toPx())
                pts.forEachIndexed { i, pt ->
                    if (pt == null) return@forEachIndexed
                    val r = points[i]!!
                    drawCircle(bandColor(ladder[r].color), 6.dp.toPx(), pt)
                    drawCircle(C.text, 6.dp.toPx(), pt, style = Stroke(1.5.dp.toPx()))
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                val idx = listOf(0, dates.size / 2, dates.lastIndex).distinct()
                idx.forEach { Text(shortFmt.format(Date(dates[it])), style = Support.copy(fontSize = 12.sp)) }
            }
        }
    }
}

@Composable
private fun LineChart(values: List<Double>, dates: List<Long>) {
    val min0 = values.min(); val max0 = values.max()
    val pad = ((max0 - min0) * 0.15).takeIf { it > 0 } ?: 2.5
    val min = min0 - pad; val max = max0 + pad
    val labels = listOf(max, (max + min) / 2, min)
    Row {
        Column(Modifier.height(180.dp).padding(end = 8.dp), verticalArrangement = Arrangement.SpaceBetween) {
            labels.forEach { Text(formatWeight(Progression.round(it, "kg")), style = Support.copy(fontSize = 12.sp)) }
        }
        Column {
            Canvas(Modifier.fillMaxWidth().height(180.dp)) {
                val p = 8.dp.toPx()
                for (g in 0..2) { val y = p + (size.height - 2 * p) * g / 2; drawLine(C.line, Offset(0f, y), Offset(size.width, y), 1f) }
                val pts = values.mapIndexed { i, v ->
                    Offset(p + (size.width - 2 * p) * i / (values.size - 1), p + (size.height - 2 * p) * (1 - ((v - min) / (max - min))).toFloat())
                }
                for (i in 1 until pts.size) drawLine(C.accent, pts[i - 1], pts[i], 3.dp.toPx())
                pts.forEachIndexed { i, pt ->
                    drawCircle(if (i == pts.lastIndex) C.accent else C.surface, 5.dp.toPx(), pt)
                    drawCircle(C.accent, 5.dp.toPx(), pt, style = Stroke(2.dp.toPx()))
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                val idx = listOf(0, dates.size / 2, dates.lastIndex).distinct()
                idx.forEach { Text(shortFmt.format(Date(dates[it])), style = Support.copy(fontSize = 12.sp)) }
            }
        }
    }
}

@Composable
fun HistoryScreen(app: OpenTrainingApp, nav: NavController) {
    val workouts by app.repo.workouts.collectAsState(initial = emptyList())
    val allSets by app.repo.allSets.collectAsState(initial = emptyList())
    val bySet = allSets.groupBy { it.workoutId }
    val weekStart = startOfWeek()
    val dayAbbr = SimpleDateFormat("EEE", Locale.getDefault())
    val dayNum = SimpleDateFormat("d", Locale.getDefault())
    Column(Modifier.fillMaxSize()) {
        BackBar("History", "${workouts.size} workout${if (workouts.size == 1) "" else "s"}", onBack = { nav.popBackStack() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            workouts.groupBy { w -> Math.floorDiv(w.finishedAt - weekStart, WEEK) }.forEach { (wk, list) ->
                val from = weekStart + wk * WEEK
                SectionLabel(if (wk == 0L) "This week" else "${shortFmt.format(Date(from))} – ${shortFmt.format(Date(from + WEEK - 86_400_000L))}")
                Card(padding = 4.dp) {
                    list.forEachIndexed { i, w ->
                        if (i > 0) RowDivider()
                        val sets = bySet[w.id].orEmpty()
                        val skipped = sets.count { it.reps == null }
                        val bests = Stats.newBests(w, workouts, allSets).size
                        Row(Modifier.fillMaxWidth().clickable { nav.navigate("session/${w.id}") }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.width(48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(dayAbbr.format(Date(w.finishedAt)).uppercase(), style = Label)
                                Text(dayNum.format(Date(w.finishedAt)), fontSize = 22.sp, fontWeight = FontWeight.Bold, color = C.text)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(displayName(w.sessionName), style = Body.copy(fontSize = 17.sp, fontWeight = FontWeight.Medium))
                                Text(listOfNotNull("${((w.finishedAt - w.startedAt) / 60000).coerceAtLeast(1)} min", "${Stats.doneSets(sets)} sets",
                                    if (bests > 0) "$bests new best${if (bests == 1) "" else "s"}" else null, if (skipped > 0) "$skipped skipped" else null).joinToString(" · "),
                                    style = Support.copy(color = if (bests > 0) C.ok else C.muted))
                            }
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = C.muted)
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
fun SessionDetailScreen(app: OpenTrainingApp, nav: NavController, id: Long) {
    val scope = rememberCoroutineScope()
    val w by remember(id) { app.repo.watchWorkout(id) }.collectAsState(initial = null)
    val sets by remember(id) { app.repo.watchSets(id) }.collectAsState(initial = emptyList())
    val workouts by app.repo.workouts.collectAsState(initial = emptyList())
    val allSets by app.repo.allSets.collectAsState(initial = emptyList())
    val states by app.repo.states.collectAsState(initial = emptyMap())
    var before by remember { mutableStateOf<Map<String, ExerciseStateRow>>(emptyMap()) }
    LaunchedEffect(id, w?.undo) { before = app.repo.targetsBefore(id) }
    var menu by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val wk = w ?: return
    val bests = Stats.newBests(wk, workouts, allSets)
    Column(Modifier.fillMaxSize()) {
        BackBar(dayFmt.format(Date(wk.finishedAt)), "${displayName(wk.sessionName)} · plan v${wk.planVersion}", onBack = { nav.popBackStack() }) {
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "More", tint = C.text) }
                DropdownMenu(menu, { menu = false }) {
                    DropdownMenuItem(text = { Text("Delete workout", color = C.danger) }, onClick = { menu = false; confirmDelete = true })
                }
            }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile("${((wk.finishedAt - wk.startedAt) / 60000).coerceAtLeast(1)} min", "time", Modifier.weight(1f).fillMaxHeight())
                StatTile("${Stats.doneSets(sets)} / ${sets.size}", "sets", Modifier.weight(1f).fillMaxHeight())
                if (wk.warmupTotal > 0) StatTile("${wk.warmupDone} / ${wk.warmupTotal}", "warm-up", Modifier.weight(1f).fillMaxHeight())
            }
            Card(Modifier.padding(top = 12.dp), padding = 4.dp) {
                sets.groupBy { it.exerciseOrder }.values.forEachIndexed { i, l ->
                    if (i > 0) RowDivider()
                    val best = bests[l.first().exerciseKey]
                    Column(Modifier.padding(16.dp)) {
                        Text(l.first().exerciseName, style = Body.copy(fontSize = 17.sp, fontWeight = FontWeight.Medium))
                        LoggedSets(l, wk.units, Support.copy(fontSize = 15.sp, color = if (best != null) C.ok else C.muted), if (best != null) " · new best" else "")
                    }
                }
            }
            wk.feel?.let { f -> Text("Felt " + (feels.firstOrNull { it.first == f }?.second?.lowercase() ?: f), style = Support, modifier = Modifier.padding(top = 12.dp)) }
            val latest = workouts.firstOrNull()?.id == wk.id
            // The latest workout's changes can still be undone one by one on its summary: show what is still in force.
            val live = if (latest && wk.undo != null) targetChanges(before, states, sets, wk.units, LocalLoads.current.bands).map { "${it.name}: ${it.text}" } else null
            val stays = wk.changes.lines().filter { it.isNotBlank() && !it.contains("->") }
            val lines = live?.let { it + stays } ?: wk.changes.lines().filter { it.isNotBlank() }
            if (lines.isNotEmpty()) {
                Card(Modifier.padding(top = 12.dp), color = C.accentSoft) {
                    Text(if (wk.undo != null) "Targets this workout changed" else "Targets", style = Body.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.padding(bottom = 6.dp))
                    lines.forEach { Text(it.replace(" -> ", " → ").replace(" next time", ""), style = Body.copy(fontSize = 15.sp), modifier = Modifier.padding(vertical = 2.dp)) }
                    if (wk.undo != null && latest && !live.isNullOrEmpty()) Text("Undo these changes", color = C.accentText, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 10.dp).clickable { scope.launch { app.repo.undoProgression(id) } })
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
    if (confirmDelete) ConfirmDialog("Delete this workout?", "It leaves history and the charts. Next targets stay as they are.", { confirmDelete = false }) {
        Btn("Delete workout", Kind.Danger) { confirmDelete = false; scope.launch { app.repo.deleteWorkout(id); nav.popBackStack() } }
        Btn("Cancel", Kind.Ghost) { confirmDelete = false }
    }
}
