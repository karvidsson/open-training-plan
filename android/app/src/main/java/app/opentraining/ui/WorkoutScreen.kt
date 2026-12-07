package app.opentraining.ui

import android.os.SystemClock
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import app.opentraining.OpenTrainingApp
import app.opentraining.otp.Item
import app.opentraining.otp.Video
import app.opentraining.otp.YouTube
import app.opentraining.otp.formatWeight
import app.opentraining.training.Countdown
import app.opentraining.training.FinishSummary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
private fun ticker(): Long {
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(Unit) { while (true) { delay(250); now = SystemClock.elapsedRealtime() } }
    return now
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WorkoutScreen(app: OpenTrainingApp, nav: NavController) {
    val scope = rememberCoroutineScope()
    val draft by app.workout.draft.collectAsState()
    val active by app.repo.activePlan.collectAsState(initial = null)
    val rest by app.workout.rest.collectAsState()
    val itemTimer by app.workout.itemTimer.collectAsState()
    var summary by remember { mutableStateOf<FinishSummary?>(null) }
    var editSet by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var editWeight by remember { mutableStateOf<Int?>(null) }
    var askWeights by remember { mutableStateOf(true) }
    var confirmDiscard by remember { mutableStateOf(false) }
    val now = ticker()
    // Leave only once, however many paths (finish, discard, undo) ask for it.
    val leave = { if (nav.currentDestination?.route == "workout") nav.popBackStack() }

    summary?.let { s ->
        SummaryDialog(s, onUndo = { scope.launch { app.repo.undoProgression(s.workoutId); summary = null; leave() } }) {
            summary = null
            leave()
        }
    }
    val d = draft ?: run {
        if (summary == null) LaunchedEffect(Unit) { leave() }
        return
    }
    val a = active ?: return
    val session = a.plan.session(d.sessionKey) ?: return
    val units = d.units

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { leave() }) { Icon(Icons.Filled.KeyboardArrowDown, "Minimise", tint = C.muted) }
                Text("Session ${d.sessionKey} · ${d.sessionName}", style = H2.copy(fontSize = 17.sp), modifier = Modifier.weight(1f),
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                val el = ((System.currentTimeMillis() - d.startedAt) / 1000).toInt() + (now and 0).toInt()
                Text(YouTube.clock(el), style = Small, modifier = Modifier.padding(end = 8.dp))
            }

            if (session.warmup.isNotEmpty()) {
                ChecklistCard("Warm-up", session.warmup, d.warmupDone, itemTimer, now, "w",
                    onToggle = { app.workout.toggleWarmup(it) },
                    onTimer = { i, item ->
                        if (itemTimer?.id == "w$i") app.workout.stopItemTimer()
                        else app.workout.startItemTimer("w$i", item.name, item.durationS!!) { if (!app.workout.draft.value!!.warmupDone[i]) app.workout.toggleWarmup(i) }
                    })
                Spacer(Modifier.height(8.dp))
            }

            d.exercises.forEachIndexed { ei, de ->
                val e = session.exercises.getOrNull(de.index) ?: return@forEachIndexed
                Column(Modifier.padding(top = 16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(e.name, style = H2.copy(fontSize = 18.sp), modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                        VideoButton(e.name, e.video)
                        val target = buildString {
                            append(e.sets).append('×')
                            if (e.durationS != null) append(e.durationS).append('s') else append(de.targetReps)
                            if (e.perSide) append(" each side")
                            when {
                                de.weight != null -> append(' ').append(formatWeight(de.weight)).append(' ').append(units)
                                de.weightUnknown -> append(" · weight?")
                            }
                        }
                        Tag(target, onClick = { editWeight = ei })
                    }
                    e.notes?.let { Text(it, style = Small, modifier = Modifier.padding(top = 2.dp)) }
                    Spacer(Modifier.height(10.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        de.sets.forEachIndexed { si, s ->
                            SetCircle(s.reps, de.targetReps, onTap = { app.workout.tapSet(session, ei, si) }, onLong = { editSet = ei to si })
                        }
                    }
                }
            }

            if (session.cooldown.isNotEmpty()) {
                Spacer(Modifier.height(20.dp))
                ChecklistCard("Cool-down", session.cooldown, d.cooldownDone, itemTimer, now, "c",
                    onToggle = { app.workout.toggleCooldown(it) },
                    onTimer = { i, item ->
                        if (itemTimer?.id == "c$i") app.workout.stopItemTimer()
                        else app.workout.startItemTimer("c$i", item.name, item.durationS!!) { if (!app.workout.draft.value!!.cooldownDone[i]) app.workout.toggleCooldown(i) }
                    })
            }

            Text("Tap a set when done. Tap again to count reps down. Hold to change reps or weight. Tap the target to change today's weight.",
                style = Small, modifier = Modifier.padding(top = 16.dp, bottom = 16.dp))
            PrimaryButton("Finish session", Icons.Filled.Check) {
                scope.launch { summary = app.workout.finish(a) }
            }
            TextButton(onClick = { confirmDiscard = true }, modifier = Modifier.fillMaxWidth()) { Text("Discard this session", color = C.muted) }
            Spacer(Modifier.height(if (rest != null) 110.dp else 24.dp))
        }

        rest?.let { r -> RestBar(r, now, Modifier.align(Alignment.BottomCenter)) { app.workout.stopRest() } }
    }

    val unknown = d.exercises.withIndex().filter { it.value.weightUnknown }
    if (askWeights && unknown.isNotEmpty()) {
        val values = remember { mutableStateMapOf<Int, String>() }
        AlertDialog(
            onDismissRequest = {},
            title = { Text("Starting weights") },
            text = {
                Column(verticalArrangement = gap) {
                    Text("The plan leaves these open. Enter what you will use today ($units), or leave empty for bodyweight.", style = Small)
                    unknown.forEach { (i, de) -> Field(de.name, values[i] ?: "", number = true) { values[i] = it } }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    unknown.forEach { (i, _) -> app.workout.setWeight(i, values[i]?.replace(',', '.')?.toDoubleOrNull()) }
                    askWeights = false
                }) { Text("Start", color = C.accent) }
            },
            dismissButton = { TextButton(onClick = { askWeights = false }) { Text("Later", color = C.muted) } },
        )
    }

    editWeight?.let { ei ->
        val de = d.exercises[ei]
        var v by remember { mutableStateOf(de.weight?.let { formatWeight(it) } ?: "") }
        AlertDialog(
            onDismissRequest = { editWeight = null },
            title = { Text(de.name) },
            text = { Field("Weight today ($units), empty for bodyweight", v, number = true) { v = it } },
            confirmButton = { TextButton(onClick = { app.workout.setWeight(ei, v.replace(',', '.').toDoubleOrNull()); editWeight = null }) { Text("Set", color = C.accent) } },
            dismissButton = { TextButton(onClick = { editWeight = null }) { Text("Cancel", color = C.muted) } },
        )
    }

    editSet?.let { (ei, si) ->
        val de = d.exercises[ei]
        val s = de.sets[si]
        var reps by remember { mutableStateOf((s.reps ?: de.targetReps).toString()) }
        var w by remember { mutableStateOf((s.weight ?: de.weight)?.let { formatWeight(it) } ?: "") }
        AlertDialog(
            onDismissRequest = { editSet = null },
            title = { Text("${de.name}, set ${si + 1}") },
            text = {
                Row(horizontalArrangement = gap) {
                    Field("Reps", reps, Modifier.weight(1f), number = true) { reps = it }
                    Field("Weight ($units)", w, Modifier.weight(1f), number = true) { w = it }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    app.workout.editSet(ei, si, reps.toIntOrNull(), w.replace(',', '.').toDoubleOrNull()); editSet = null
                }) { Text("Save", color = C.accent) }
            },
            dismissButton = { TextButton(onClick = { app.workout.editSet(ei, si, null, null); editSet = null }) { Text("Clear set", color = C.muted) } },
        )
    }

    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            title = { Text("Discard this session?") },
            text = { Text("Nothing is saved and no targets change.") },
            confirmButton = { TextButton(onClick = { confirmDiscard = false; app.workout.discard() }) { Text("Discard", color = C.accent) } },
            dismissButton = { TextButton(onClick = { confirmDiscard = false }) { Text("Keep going", color = C.muted) } },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SetCircle(reps: Int?, target: Int, onTap: () -> Unit, onLong: () -> Unit) {
    val done = reps != null
    val full = done && reps!! >= target
    Box(
        Modifier.size(56.dp)
            .background(if (full) C.accent else if (done) C.accentSoft else C.surface2, CircleShape)
            .then(if (done && !full) Modifier.border(2.dp, C.accent, CircleShape) else Modifier)
            .combinedClickable(onClick = onTap, onLongClick = onLong),
        contentAlignment = Alignment.Center,
    ) {
        Text("${reps ?: target}", fontSize = 18.sp, fontWeight = FontWeight.Bold,
            color = if (full) Color.White else if (done) C.text else C.muted)
    }
}

@Composable
private fun ChecklistCard(
    title: String, items: List<Item>, done: List<Boolean>, timer: Countdown?, now: Long, prefix: String,
    onToggle: (Int) -> Unit, onTimer: (Int, Item) -> Unit,
) {
    Card {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = Body.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.weight(1f))
            Text("${done.count { it }} of ${items.size} done", style = Small.copy(color = C.ok))
        }
        Spacer(Modifier.height(6.dp))
        items.forEachIndexed { i, it ->
            val isDone = done.getOrElse(i) { false }
            Row(Modifier.fillMaxWidth().clickable { onToggle(i) }.padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(22.dp)
                        .background(if (isDone) C.ok else Color.Transparent, RoundedCornerShape(6.dp))
                        .border(1.5.dp, if (isDone) C.ok else C.line, RoundedCornerShape(6.dp)),
                    contentAlignment = Alignment.Center,
                ) { if (isDone) Icon(Icons.Filled.Check, null, tint = C.bg, modifier = Modifier.size(16.dp)) }
                Spacer(Modifier.width(12.dp))
                Text(it.name, style = Body.copy(color = if (isDone) C.muted else C.text), modifier = Modifier.weight(1f))
                if (it.durationS != null) {
                    val running = timer?.id == "$prefix$i"
                    Row(
                        Modifier.background(if (running) C.accentSoft else Color.Transparent, RoundedCornerShape(8.dp))
                            .clickable { onTimer(i, it) }.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Filled.Timer, "Start timer", tint = C.accent, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(YouTube.clock(if (running) timer!!.remainingS(now) else it.durationS),
                            color = if (running) C.accent else C.muted, fontSize = 14.sp)
                    }
                } else Text(itemText(it), style = Small)
            }
        }
    }
}

@Composable
private fun RestBar(r: Countdown, now: Long, modifier: Modifier, onClose: () -> Unit) {
    val left = r.remainingS(now)
    Column(
        modifier.fillMaxWidth().padding(12.dp)
            .background(C.surface2, RoundedCornerShape(18.dp))
            .border(1.dp, C.line, RoundedCornerShape(18.dp))
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(YouTube.clock(left), fontSize = 26.sp, fontWeight = FontWeight.Bold, color = C.text)
            Spacer(Modifier.width(12.dp))
            Text("Rest ${YouTube.clock(r.totalS)} · ${r.label}", style = Small, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            IconButton(onClick = onClose) { Icon(Icons.Filled.Close, "Stop rest timer", tint = C.muted) }
        }
        LinearProgressIndicator(
            progress = { 1f - left.toFloat() / r.totalS.coerceAtLeast(1) },
            modifier = Modifier.fillMaxWidth().height(4.dp),
            color = C.accent, trackColor = C.line, drawStopIndicator = {},
        )
    }
}

@Composable
private fun SummaryDialog(s: FinishSummary, onUndo: () -> Unit, onDone: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDone,
        title = { Text("Session saved") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (s.lines.isEmpty()) Text("No targets changed for next time.", style = Body)
                else {
                    Text("Next time:", style = Small)
                    s.lines.forEach { Text(it, style = Body) }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDone) { Text("Done", color = C.accent) } },
        dismissButton = if (s.lines.isNotEmpty()) ({ TextButton(onClick = onUndo) { Text("Undo changes", color = C.muted) } }) else null,
    )
}

/** Play opens the video at its start; hold lists the moments. No video: search YouTube. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun VideoButton(exerciseName: String, video: Video?) {
    val ctx = LocalContext.current
    var moments by remember { mutableStateOf(false) }
    Box(
        Modifier.size(40.dp).combinedClickable(
            onClick = {
                if (video != null) ctx.openUrl(YouTube.watchUrl(video.url, video.startS ?: YouTube.startSeconds(video.url)))
                else ctx.openUrl(YouTube.searchUrl(exerciseName))
            },
            onLongClick = { if (video != null) moments = true else ctx.openUrl(YouTube.searchUrl(exerciseName)) },
        ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(if (video != null) Icons.Filled.PlayCircleOutline else Icons.Filled.Search,
            if (video != null) "Play video" else "Find a video", tint = if (video != null) C.muted else C.muted.copy(alpha = 0.6f), modifier = Modifier.size(22.dp))
    }
    if (moments && video != null) {
        AlertDialog(
            onDismissRequest = { moments = false },
            title = { Text(exerciseName) },
            text = {
                Column {
                    val start = video.startS ?: YouTube.startSeconds(video.url) ?: 0
                    val all = listOf(app.opentraining.otp.Moment("Start", start)) + video.moments.filter { it.atS != start || it.label != "Start" }
                    all.forEach { m ->
                        Row(Modifier.fillMaxWidth().clickable { ctx.openUrl(YouTube.watchUrl(video.url, m.atS)); moments = false }.padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Tag(YouTube.clock(m.atS))
                            Spacer(Modifier.width(12.dp))
                            Text(m.label, style = Body, modifier = Modifier.weight(1f))
                            Icon(Icons.Filled.PlayCircleOutline, null, tint = C.muted)
                        }
                    }
                    Text("Opens in YouTube.", style = Small, modifier = Modifier.padding(top = 8.dp))
                }
            },
            confirmButton = { TextButton(onClick = { moments = false }) { Text("Close", color = C.muted) } },
        )
    }
}
