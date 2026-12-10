package app.opentraining.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.navigation.NavController
import app.opentraining.OpenTrainingApp
import app.opentraining.otp.Exercise
import app.opentraining.otp.Load
import app.opentraining.training.Bands
import app.opentraining.training.UserBand
import androidx.compose.foundation.layout.FlowRow
import app.opentraining.otp.Session
import app.opentraining.otp.Stack
import app.opentraining.otp.YouTube
import app.opentraining.otp.formatWeight
import app.opentraining.training.DraftExercise
import app.opentraining.training.Progression
import app.opentraining.training.WorkoutDraft
import kotlinx.coroutines.launch

@Composable
fun WorkoutScreen(app: OpenTrainingApp, nav: NavController) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val draft by app.workout.draft.collectAsState()
    val active by app.repo.activePlan.collectAsState(initial = null)
    val rest by app.workout.rest.collectAsState()
    val itemTimer by app.workout.itemTimer.collectAsState()
    var edit by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var video by remember { mutableStateOf<Exercise?>(null) }
    var confirmFinish by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var finishing by remember { mutableStateOf(false) }
    val now = ticker()
    // Leave only once, however many paths ask for it.
    val leave = { if (nav.currentDestination?.route == "workout") nav.popBackStack() }

    // Keep the screen on during workouts (Settings), and ask once for the rest-timer notification.
    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = app.repo.settings.keepScreenOn
        onDispose { view.keepScreenOn = false }
    }
    val askNotify = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33 && app.repo.prefsString("askedNotify") == null &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            app.repo.putPrefsString("askedNotify", "1")
            askNotify.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val d = draft ?: run {
        if (!finishing) LaunchedEffect(Unit) { leave() }
        return
    }
    val a = active ?: return
    val session = a.plan.session(d.sessionKey)?.takeIf { a.plan.id == d.planId } ?: run {
        // The plan changed under a running workout; it can still be saved or discarded.
        Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = gap) {
            Text("This workout's plan is no longer in use", style = H2)
            Btn("Finish and save", Kind.Primary) { finishing = true; scope.launch { app.workout.finish(a)?.let { nav.navigate("summary/$it") { popUpTo("workout") { inclusive = true } } } } }
            Btn("Discard workout", Kind.Danger) { app.workout.discard() }
        }
        return
    }
    val finish = {
        finishing = true
        scope.launch { app.workout.finish(a)?.let { id -> nav.navigate("summary/$id") { popUpTo("workout") { inclusive = true } } } }
        Unit
    }
    val units = d.units
    // Re-read steps when the user picks one in a sheet.
    app.repo.steps.collectAsState().value
    val stepOf = { de: DraftExercise -> app.repo.weightStep(de.key, session.exercises.getOrNull(de.index), units) }
    val pickStep = { de: DraftExercise, v: Double -> app.repo.setWeightStep(de.key, session.exercises.getOrNull(de.index), units, v) }
    val bands = LocalLoads.current.bands
    val elapsed = YouTube.clock(((System.currentTimeMillis() - d.startedAt) / 1000).toInt() + (now and 0).toInt())
    val cur = d.current

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(top = 8.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { leave() }) { Icon(Icons.Filled.KeyboardArrowDown, "Minimise", tint = C.text) }
            Column(Modifier.weight(1f)) {
                Text(displayName(d.sessionName), style = H2, maxLines = 2)
                Text("Day ${dayNumber(a.plan, d.sessionKey)} · $elapsed", style = Support)
            }
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "More", tint = C.text) }
                DropdownMenu(menu, { menu = false }) {
                    DropdownMenuItem(text = { Text("Finish workout") }, onClick = { menu = false; if (d.allDone) finish() else confirmFinish = true })
                    DropdownMenuItem(text = { Text("Discard workout", color = C.danger) }, onClick = { menu = false; confirmFinish = true })
                }
            }
        }
        SetProgress(d.doneSets, d.totalSets, Modifier.padding(horizontal = 20.dp, vertical = 10.dp))

        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (!d.warmupClosed && session.warmup.isNotEmpty()) {
                WarmupCard(app, session, d, itemTimer, now)
                Text("MAIN SETS", style = Label, modifier = Modifier.padding(top = 8.dp))
                d.exercises.take(2).forEachIndexed { i, de -> Collapsed(i + 1, de, session.exercises.getOrNull(de.index), units, bands, false) { } }
                if (d.exercises.size > 2) Text("+ ${d.exercises.size - 2} more exercises", style = Support.copy(fontSize = 16.sp), modifier = Modifier.padding(4.dp))
            } else {
                if (session.warmup.isNotEmpty()) DoneRow("Warm-up", d.warmupDone.count { it }.let { n -> if (n == 0) "Skipped" else "$n of ${d.warmupDone.size}" })
                d.exercises.forEachIndexed { ei, de ->
                    val e = session.exercises.getOrNull(de.index) ?: return@forEachIndexed
                    val done = de.sets.all { it.reps != null }
                    when {
                        ei == cur -> CurrentExercise(ei, d, de, e.using(de.load), units, stepOf(de), bands, onVideo = { video = e }, onEdit = { si -> edit = ei to si },
                            onLog = { si -> app.workout.logSet(session, ei, si) }, onSwitch = { l -> app.workout.switchLoad(session, ei, l) })
                        done -> DoneRow(de.name, doneSummary(de, units, bands), onClick = { app.workout.focus(ei); edit = ei to 0 })
                        else -> Collapsed(ei + 1, de, e, units, bands, true) { app.workout.focus(ei) }
                    }
                }
                if (session.cooldown.isNotEmpty() && d.allDone) {
                    Card {
                        Text("COOL-DOWN", style = Label)
                        session.cooldown.forEachIndexed { i, it -> CheckItem(it.name, itemText(it), d.cooldownDone.getOrElse(i) { false }) { app.workout.toggleCooldown(i) } }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }

        val r = rest
        when {
            !d.warmupClosed && session.warmup.isNotEmpty() -> Dock {
                Row(horizontalArrangement = gap) {
                    Btn("Skip warm-up", Kind.Secondary, modifier = Modifier.weight(0.45f)) { app.workout.closeWarmup() }
                    Btn("Start main sets", Kind.Primary, Icons.AutoMirrored.Filled.ArrowForward, Modifier.weight(0.55f)) { app.workout.closeWarmup() }
                }
            }
            r != null -> RestPanel(d, r, now, bands, onMinus = { app.workout.adjustRest(-15) }, onPlus = { app.workout.adjustRest(15) }) { app.workout.stopRest() }
            d.allDone -> Dock {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.CheckCircleOutline, null, tint = C.ok, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("All ${d.totalSets} sets logged · $elapsed", style = Body)
                }
                Btn("Finish workout", Kind.Primary, Icons.Filled.Flag, height = 64.dp) { finish() }
            }
            cur != null -> Dock {
                val de = d.exercises[cur]
                val si = de.sets.indexOfFirst { it.reps == null }
                val e = session.exercises.getOrNull(de.index)
                val reps = if (e?.durationS != null) "${e.durationS} s" else "${de.targetReps}"
                val load = if (de.isBand) " · ${Bands.byId(bands, de.band)?.name ?: "no"} band" else de.weight?.let { " × ${formatWeight(it)} $units" } ?: ""
                Btn("Log set ${si + 1} · $reps$load", Kind.Primary, Icons.Filled.Check, height = 64.dp) {
                    app.workout.logSet(session, cur, si)
                }
            }
        }
    }

    // First time an exercise comes up without a known weight: ask now, not at the start.
    val unknownEi = cur?.takeIf { d.warmupClosed && d.exercises[it].weightUnknown && d.exercises[it].sets.none { s -> s.reps != null } && rest == null }
    if (unknownEi != null && edit == null) {
        val de = d.exercises[unknownEi]
        StartingWeightSheet(de, session.exercises.getOrNull(de.index), units, WeightSteps(units, stepOf(de)) { v -> pickStep(de, v) }, onDismiss = { app.workout.setWeight(unknownEi, null) }) { w -> app.workout.setWeight(unknownEi, w) }
    }

    edit?.let { (ei, si) ->
        val de = d.exercises[ei]
        EditSetSheet(de, si, units, WeightSteps(units, stepOf(de)) { v -> pickStep(de, v) }, bands, onDismiss = { edit = null },
            onClear = { app.workout.clearSet(ei, si); edit = null }) { reps, w, band, carry ->
            app.workout.saveSet(session, ei, si, reps, w, carry, band); edit = null
        }
    }

    video?.let { e -> VideoSheet(e) { video = null } }

    if (confirmFinish && d.doneSets == 0) {
        // Nothing to save: an empty workout would count as a session done and move the schedule along.
        ConfirmDialog("No sets logged yet", "Log at least one set to save this workout, or discard it.", onDismiss = { confirmFinish = false }) {
            Btn("Keep going", Kind.Primary) { confirmFinish = false }
            Btn("Discard workout", Kind.Danger) { confirmFinish = false; app.workout.discard() }
        }
    } else if (confirmFinish) {
        val left = d.totalSets - d.doneSets
        ConfirmDialog(
            if (left > 0) "Finish with $left set${if (left == 1) "" else "s"} left?" else "Finish workout?",
            "${d.doneSets} set${if (d.doneSets == 1) " is" else "s are"} saved. Skipped sets don't count as missed, so your targets won't drop because of them.",
            onDismiss = { confirmFinish = false },
        ) {
            Btn("Finish and save", Kind.Primary) { confirmFinish = false; finish() }
            Btn("Keep going", Kind.Ghost) { confirmFinish = false }
            Btn("Discard workout", Kind.Danger) { confirmFinish = false; app.workout.discard() }
        }
    }
}

private fun doneSummary(de: DraftExercise, units: String, bands: List<UserBand>): String {
    if (de.isBand) {
        val b = Bands.byId(bands, de.sets.firstNotNullOfOrNull { it.band } ?: de.band)
        val reps = de.sets.joinToString(", ") { it.reps?.toString() ?: "–" }
        return "${b?.name ?: "No"} band × " + (if (de.durationS != null) "${de.sets.count { (it.reps ?: 0) > 0 }} of ${de.sets.size} × ${de.durationS} s" else reps)
    }
    val w = de.sets.firstNotNullOfOrNull { it.weight }
    if (de.durationS != null) {
        val held = de.sets.count { (it.reps ?: 0) > 0 }
        return (w?.let { "${formatWeight(it)} $units · " } ?: "") + "$held of ${de.sets.size} × ${de.durationS} s"
    }
    val reps = de.sets.joinToString(", ") { it.reps?.toString() ?: "–" }
    val all = de.sets.all { (it.reps ?: 0) >= de.targetReps }
    return (w?.let { "${formatWeight(it)} $units × " } ?: "") + reps + if (all) " · all reps hit" else ""
}

@Composable
private fun DoneRow(title: String, sub: String, onClick: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().background(C.surface, RoundedCornerShape(18.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(36.dp).background(C.okSoft, CircleShape), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Check, "done", tint = C.ok, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = Body.copy(fontSize = 17.sp, color = C.muted), maxLines = 2)
            Text(sub, style = Support)
        }
    }
}

@Composable
private fun Collapsed(n: Int, de: DraftExercise, e: Exercise?, units: String, bands: List<UserBand>, enabled: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(C.surface, RoundedCornerShape(18.dp)).clickable(enabled = enabled, onClick = onClick).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NumberDot("$n")
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(de.name, style = Body.copy(fontSize = 17.sp, fontWeight = FontWeight.Medium), maxLines = 2)
            val reps = if (e?.durationS != null) "${e.durationS} s" else "${de.targetReps}"
            val head = "${de.sets.size} × $reps${if (e?.perSide == true) " each side" else ""}"
            val doneText = de.sets.count { it.reps != null }.takeIf { it > 0 }?.let { " · $it done" } ?: ""
            if (de.isBand) Row(verticalAlignment = Alignment.CenterVertically) {
                Text("$head · ", style = Support)
                BandChip(Bands.byId(bands, de.band), "band$doneText")
            } else Text("$head${de.weight?.let { " · ${formatWeight(it)} $units" } ?: ""}$doneText", style = Support)
        }
    }
}

@Composable
private fun CurrentExercise(ei: Int, d: WorkoutDraft, de: DraftExercise, e: Exercise, units: String, step: Double?, bands: List<UserBand>,
                            onVideo: () -> Unit, onEdit: (Int) -> Unit, onLog: (Int) -> Unit, onSwitch: (Load) -> Unit) {
    val next = de.sets.indexOfFirst { it.reps == null }
    Card(border = C.line, padding = 16.dp) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text("EXERCISE ${ei + 1} OF ${d.exercises.size}", style = Label.copy(color = C.accentText))
                Text(e.name, style = Headline.copy(fontSize = 25.sp, lineHeight = 30.sp), modifier = Modifier.padding(top = 4.dp))
            }
            IconButton(onClick = onVideo, modifier = Modifier.size(52.dp).background(C.surface2, CircleShape)) {
                Icon(if (e.video != null) Icons.Filled.PlayArrow else Icons.Filled.Search, if (e.video != null) "Video" else "Find a video", tint = C.text)
            }
        }
        // The library's drawing; tap it for the cues, muscles and video.
        ExerciseIllustration(e.exerciseId, e.name, Modifier.padding(top = 10.dp), onClick = onVideo)
        val bits = listOfNotNull(
            "${de.sets.size} × ${if (e.durationS != null) "${e.durationS} s" else de.targetReps}${if (e.perSide) " each side" else ""}",
            "rest ${YouTube.clock(e.restS ?: 120)}".takeIf { e.restS != 0 },
            e.progression?.takeIf { it.type == "linear" && it.add != null }?.let { if (de.isBand) "next band when all reps hit" else "+${formatWeight(it.add!!)} $units when all reps hit" },
            step?.takeIf { !de.isBand && (de.weight != null || de.weightUnknown) }?.let { "${formatWeight(it)} $units steps" },
            if (de.weight == null && de.weightUnknown) "no weight in your plan yet" else null,
        )
        Text(bits.joinToString(" · "), style = Support.copy(fontSize = 15.sp), modifier = Modifier.padding(top = 4.dp))
        e.notes?.let { Text(it, style = Support, modifier = Modifier.padding(top = 4.dp)) }
        val options = de.options.mapNotNull { Load.of(it) }
        if (options.size > 1) {
            val locked = de.sets.any { it.reps != null }
            Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                LoadSwitch(options, Load.of(de.load) ?: e.effectiveLoad, e, enabled = !locked, onPick = onSwitch)
                if (locked) Text("  Logged this way today", style = Support)
            }
        }
        val wCol = if (de.isBand) 96.dp else 76.dp
        Row(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 4.dp).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("SET", style = Label, modifier = Modifier.width(44.dp))
            Text("LAST TIME", style = Label, modifier = Modifier.weight(1f))
            Text(if (de.isBand) "BAND" else units.uppercase(), style = Label, modifier = Modifier.width(wCol), textAlign = TextAlign.Center)
            Spacer(Modifier.width(6.dp))
            Text(if (e.durationS != null) "SEC" else "REPS", style = Label, modifier = Modifier.width(64.dp), textAlign = TextAlign.Center)
            Spacer(Modifier.width(72.dp))
        }
        de.sets.forEachIndexed { si, s ->
            val done = s.reps != null
            val isNext = si == next
            Row(
                Modifier.fillMaxWidth().padding(vertical = 4.dp)
                    .then(if (isNext) Modifier.border(2.dp, C.accent, RoundedCornerShape(16.dp)) else Modifier)
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(32.dp).background(if (done) C.okSoft else C.surface2, RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) {
                    Text("${si + 1}", color = if (done) C.ok else C.muted, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.width(12.dp))
                Text(de.lastTime.getOrNull(si) ?: "–", style = Support.copy(fontSize = 15.sp), modifier = Modifier.weight(1f), maxLines = 1)
                val w = if (done) s.weight else de.weight
                Box(Modifier.width(wCol).heightIn(min = 52.dp).background(if (isNext) C.surface2 else Color.Transparent, RoundedCornerShape(12.dp)).clickable { onEdit(si) },
                    contentAlignment = Alignment.Center) {
                    if (de.isBand) BandChip(Bands.byId(bands, if (done) s.band ?: de.band else de.band), style = Body.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold), dot = 14.dp)
                    else Text(w?.let { formatWeight(it) } ?: "–", fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = C.text)
                }
                Spacer(Modifier.width(6.dp))
                Box(Modifier.width(64.dp).heightIn(min = 52.dp).background(if (isNext) C.surface2 else Color.Transparent, RoundedCornerShape(12.dp)).clickable { onEdit(si) },
                    contentAlignment = Alignment.Center) {
                    Text(if (de.durationS != null) (if (done && s.reps == 0) "0" else "${de.durationS}") else "${s.reps ?: de.targetReps}", fontSize = 22.sp, fontWeight = FontWeight.SemiBold,
                        color = if (done && s.reps!! < de.targetReps) C.warn else C.text)
                }
                Spacer(Modifier.width(10.dp))
                Box(
                    Modifier.size(56.dp)
                        .background(if (done) C.ok else Color.Transparent, CircleShape)
                        .border(2.dp, if (done) C.ok else if (isNext) C.accent else C.line, CircleShape)
                        .clickable { if (done) onEdit(si) else onLog(si) },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Filled.Check, if (done) "Set ${si + 1} done, edit" else "Log set ${si + 1}", tint = if (done) C.bg else if (isNext) C.accent else C.muted) }
            }
        }
    }
}

@Composable
private fun WarmupCard(app: OpenTrainingApp, session: Session, d: WorkoutDraft, timer: app.opentraining.training.Countdown?, now: Long) {
    val items = session.warmup
    val doneCount = d.warmupDone.count { it }
    val curI = d.warmupDone.indexOfFirst { !it }.takeIf { it >= 0 }
    val markDone = { i: Int -> if (app.workout.draft.value?.warmupDone?.getOrNull(i) == false) app.workout.toggleWarmup(i) }
    Card(border = C.line) {
        Text("WARM-UP · $doneCount OF ${items.size} DONE", style = Label.copy(color = C.accentText))
        curI?.let { i ->
            val it = items[i]
            Text(it.name, style = H2, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 14.dp))
            if (it.durationS != null) {
                val running = timer?.id == "w$i"
                val left = if (running) timer!!.remainingS(now) else it.durationS
                Text(YouTube.clock(left), fontSize = 72.sp, fontWeight = FontWeight.Bold, color = C.text, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                LinearProgressIndicator(progress = { 1f - left.toFloat() / it.durationS.coerceAtLeast(1) },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 40.dp).height(6.dp), color = C.accent, trackColor = C.line, drawStopIndicator = {})
                Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)) {
                    SmallBtn(if (!running) "Start" else if (timer!!.pausedLeft != null) "Resume" else "Pause", if (running && timer!!.pausedLeft == null) Icons.Filled.Pause else Icons.Filled.PlayArrow) {
                        if (running) app.workout.pauseItemTimer { markDone(i) } else app.workout.startItemTimer("w$i", it.name, it.durationS) { markDone(i) }
                    }
                    SmallBtn("Done", Icons.Filled.Check) { app.workout.stopItemTimer(); markDone(i) }
                }
            } else {
                Text(itemText(it), style = H2.copy(fontSize = 28.sp), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) { SmallBtn("Done", Icons.Filled.Check) { markDone(i) } }
            }
        }
        Spacer(Modifier.height(10.dp))
        items.forEachIndexed { i, it -> CheckItem(it.name, if (it.durationS != null) "${YouTube.clock(it.durationS)} timer" else itemText(it), d.warmupDone.getOrElse(i) { false }) { app.workout.toggleWarmup(i) } }
    }
}

@Composable
private fun SmallBtn(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Row(Modifier.heightIn(min = 48.dp).background(C.surface2, RoundedCornerShape(50)).clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = C.text, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, color = C.text, fontSize = 16.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun CheckItem(name: String, detail: String, done: Boolean, onToggle: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable(onClick = onToggle).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(30.dp).background(if (done) C.ok else Color.Transparent, RoundedCornerShape(8.dp)).border(2.dp, if (done) C.ok else C.line, RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center) { if (done) Icon(Icons.Filled.Check, null, tint = C.bg, modifier = Modifier.size(20.dp)) }
        Spacer(Modifier.width(14.dp))
        Text(name, style = Body.copy(fontSize = 17.sp, color = if (done) C.muted else C.text), modifier = Modifier.weight(1f))
        Text(detail, style = Support)
    }
}

/** Replaces the Log button while resting: big countdown, −15 s, +15 s, Skip, and what comes next. */
@Composable
private fun RestPanel(d: WorkoutDraft, r: app.opentraining.training.Countdown, now: Long, bands: List<UserBand>, onMinus: () -> Unit, onPlus: () -> Unit, onSkip: () -> Unit) {
    val left = r.remainingS(now)
    Column(Modifier.fillMaxWidth().background(C.surface).padding(horizontal = 20.dp, vertical = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("REST", style = Label.copy(color = C.accentText, fontSize = 14.sp), modifier = Modifier.weight(1f))
            r.next?.let { n -> d.exercises.getOrNull(n.exercise)?.let { e ->
                val load = if (e.isBand) " · ${Bands.byId(bands, e.band)?.name ?: "no"} band" else e.weight?.let { " × ${formatWeight(it)} ${d.units}" } ?: ""
                Text("Next: set ${n.set + 1} of ${e.sets.size} · ${e.target}$load",
                    style = Support.copy(fontSize = 15.sp), maxLines = 1)
            } }
        }
        r.next?.let { n -> if (d.exercises[n.exercise].sets.none { it.reps != null }) Text("Next exercise: ${d.exercises[n.exercise].name}", style = Support, maxLines = 1) }
        Text(YouTube.clock(left), fontSize = 72.sp, fontWeight = FontWeight.Bold, color = C.text, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        LinearProgressIndicator(progress = { 1f - left.toFloat() / r.totalS.coerceAtLeast(1) }, modifier = Modifier.fillMaxWidth().height(6.dp),
            color = C.accent, trackColor = C.line, drawStopIndicator = {})
        Row(Modifier.padding(top = 14.dp), horizontalArrangement = gap) {
            Btn("−15 s", Kind.Secondary, modifier = Modifier.weight(1f), onClick = onMinus)
            Btn("+15 s", Kind.Secondary, modifier = Modifier.weight(1f), onClick = onPlus)
            Btn("Skip", Kind.Primary, Icons.Filled.SkipNext, Modifier.weight(1f), onClick = onSkip)
        }
    }
}

@Composable
private fun Stepper(value: String, unit: String, onMinus: () -> Unit, onPlus: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onMinus, modifier = Modifier.size(72.dp).background(C.surface2, CircleShape)) { Icon(Icons.Filled.Remove, "Less", tint = C.text) }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, fontSize = 48.sp, fontWeight = FontWeight.Bold, color = C.text)
            Text(unit, style = Support.copy(fontSize = 15.sp))
        }
        IconButton(onClick = onPlus, modifier = Modifier.size(72.dp).background(C.surface2, CircleShape)) { Icon(Icons.Filled.Add, "More", tint = C.text) }
    }
}

/**
 * How the weight stepper moves for one exercise. [fixed] is the exercise's step (a cable or
 * machine stack, or one the user picked): the stepper then moves from stack value to stack value.
 * Without one it moves by 2.5 kg / 5 lb as before.
 */
private class WeightSteps(val units: String, val fixed: Double?, val onPick: (Double) -> Unit) {
    val shown: Double get() = fixed ?: if (units == "lb") 5.0 else 2.5
    fun plus(w: Double): Double = fixed?.let { Progression.stackDown(w, it) + it } ?: (w + shown)
    fun minus(w: Double): Double = (fixed?.let { Progression.stackCeil(w, it) - it } ?: (w - shown)).coerceAtLeast(0.0)
    fun snap(w: Double): Double = fixed?.let { Progression.stackNearest(w, it).coerceAtLeast(it) } ?: w
}

/** "Weight" with the exercise's step beside it; tap the step to change it. */
@Composable
private fun WeightLabel(steps: WeightSteps) {
    var open by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Weight", style = Support, modifier = Modifier.weight(1f))
        Box {
            Row(Modifier.heightIn(min = 44.dp).background(C.surface2, RoundedCornerShape(50)).clickable { open = true }.padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text("Steps: ${formatWeight(steps.shown)} ${steps.units}", color = C.text, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                Icon(Icons.Filled.ArrowDropDown, null, tint = C.muted, modifier = Modifier.size(20.dp))
            }
            DropdownMenu(open, { open = false }) {
                Stack.choices(steps.units).forEach { v ->
                    DropdownMenuItem(text = { Text("${formatWeight(v)} ${steps.units}${if (v == steps.fixed) "  ✓" else ""}") }, onClick = { open = false; steps.onPick(v) })
                }
            }
        }
    }
}

@Composable
private fun StartingWeightSheet(de: DraftExercise, e: Exercise?, units: String, steps: WeightSteps, onDismiss: () -> Unit, onUse: (Double) -> Unit) {
    val picks = (if (units == "lb") listOf(45.0, 65.0, 95.0, 135.0, 185.0) else listOf(10.0, 20.0, 30.0, 40.0, 60.0)).map { steps.snap(it) }.distinct()
    var w by remember(de.key) { mutableDoubleStateOf(steps.snap(if (units == "lb") 45.0 else 20.0)) }
    Sheet(onDismiss) {
        Text("Starting weight", style = H2.copy(fontSize = 24.sp))
        Text("${de.name} has no weight in your plan. Pick one you could lift for ${e?.reps ?: de.targetReps} reps; the app remembers it.",
            style = Support.copy(fontSize = 16.sp), modifier = Modifier.padding(top = 8.dp, bottom = 16.dp))
        WeightLabel(steps)
        Stepper(formatWeight(w), "$units · ±${formatWeight(steps.shown)}", { w = steps.minus(w) }, { w = steps.plus(w) })
        Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            picks.forEach { p ->
                val on = p == w
                Box(Modifier.weight(1f).heightIn(min = 52.dp).background(if (on) C.accentSoft else C.surface2, RoundedCornerShape(12.dp))
                    .then(if (on) Modifier.border(1.5.dp, C.accent, RoundedCornerShape(12.dp)) else Modifier).clickable { w = p },
                    contentAlignment = Alignment.Center) { Text(formatWeight(p), color = if (on) C.accentText else C.text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold) }
            }
        }
        Spacer(Modifier.height(20.dp))
        Btn("Use ${formatWeight(w)} $units", Kind.Primary) { onUse(w) }
        Btn("No weight (bodyweight)", Kind.Ghost, onClick = onDismiss)
    }
}

@Composable
private fun EditSetSheet(de: DraftExercise, si: Int, units: String, steps: WeightSteps, bands: List<UserBand>, onDismiss: () -> Unit, onClear: () -> Unit,
                         onSave: (Int, Double?, String?, Boolean) -> Unit) {
    val s = de.sets[si]
    var w by remember(de.key, si) { mutableStateOf(s.weight ?: de.weight) }
    var band by remember(de.key, si) { mutableStateOf(s.band ?: de.band) }
    var reps by remember(de.key, si) { mutableIntStateOf(s.reps ?: de.targetReps) }
    var carry by remember(de.key, si) { mutableStateOf(true) }
    val later = de.sets.withIndex().filter { it.index > si && it.value.reps == null }.map { it.index + 1 }
    Sheet(onDismiss) {
        Text("Set ${si + 1}", style = H2.copy(fontSize = 24.sp))
        Text(de.name, style = Support.copy(fontSize = 16.sp), modifier = Modifier.padding(bottom = 16.dp))
        if (de.isBand) BandPicker(bands, band) { band = it }
        else {
            WeightLabel(steps)
            Stepper(w?.let { formatWeight(it) } ?: "–", if (w == null) "bodyweight" else "$units · ±${formatWeight(steps.shown)}",
                { w = w?.let { steps.minus(it) } }, { w = steps.plus(w ?: 0.0) })
        }
        Text(if (de.durationS != null) "Holds of ${de.durationS} s done" else "Reps done", style = Support, modifier = Modifier.padding(top = 16.dp, bottom = 8.dp))
        Stepper("$reps", "planned ${de.targetReps}", { reps = (reps - 1).coerceAtLeast(0) }, { reps += 1 })
        if (later.isNotEmpty()) Row(Modifier.fillMaxWidth().padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(if (de.isBand) "Use this band for the remaining sets" else "Use this weight for the remaining sets", style = Body)
                val what = if (de.isBand) "${Bands.byId(bands, band)?.name ?: "no"} band" else w?.let { "${formatWeight(it)} $units" } ?: "bodyweight"
                Text("Set${if (later.size > 1) "s" else ""} ${later.joinToString(", ")} become${if (later.size > 1) "" else "s"} $what too", style = Support)
            }
            Toggle(carry) { carry = it }
        }
        Row(Modifier.padding(top = 20.dp), horizontalArrangement = gap) {
            Btn("Clear set", Kind.Ghost, modifier = Modifier.weight(0.4f), onClick = onClear)
            Btn("Save set ${si + 1}", Kind.Primary, modifier = Modifier.weight(0.6f)) { onSave(reps, if (de.isBand) null else w, if (de.isBand) band else null, carry && later.isNotEmpty()) }
        }
    }
}

/** The user's bands as tappable chips, lightest first; for band exercises instead of a weight stepper. */
@Composable
private fun BandPicker(bands: List<UserBand>, selected: String?, onPick: (String) -> Unit) {
    Text("Band", style = Support, modifier = Modifier.padding(bottom = 8.dp))
    if (bands.isEmpty()) { Text("No bands yet. Add yours in Settings › My bands.", style = Support.copy(color = C.warn)); return }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        bands.forEach { b ->
            val on = b.id == selected
            Row(Modifier.heightIn(min = 52.dp).background(if (on) C.accentSoft else C.surface2, RoundedCornerShape(50))
                .then(if (on) Modifier.border(1.5.dp, C.accent, RoundedCornerShape(50)) else Modifier)
                .clickable { onPick(b.id) }.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                BandDot(b.color, 18.dp)
                Spacer(Modifier.width(8.dp))
                Text(b.name, color = if (on) C.accentText else C.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
    Text("Lightest first, as in Settings › My bands", style = Support, modifier = Modifier.padding(top = 8.dp))
}

/** The exercise's video and its moments; everything opens in YouTube. */
@Composable
fun VideoSheet(e: Exercise, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val v = e.video
    Sheet(onDismiss) { Column(Modifier.verticalScroll(rememberScrollState())) {
        Text(e.name, style = H2.copy(fontSize = 22.sp), modifier = Modifier.padding(bottom = 14.dp))
        ExerciseIllustration(e.exerciseId, e.name)
        ExerciseCues(e.exerciseId, Modifier.padding(top = 14.dp, bottom = 20.dp))
        if (v != null) {
            val start = v.startS ?: YouTube.startSeconds(v.url) ?: 0
            Column(Modifier.fillMaxWidth().heightIn(min = 180.dp).background(C.surface2, RoundedCornerShape(18.dp)).clickable { ctx.openUrl(YouTube.watchUrl(v.url, start)) },
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Box(Modifier.size(72.dp).background(C.accent, CircleShape), contentAlignment = Alignment.Center) { Icon(Icons.Filled.PlayArrow, "Play", tint = C.onAccent, modifier = Modifier.size(36.dp)) }
                Text("Opens in YouTube${if (start > 0) " at ${YouTube.clock(start)}" else ""}", style = Support, modifier = Modifier.padding(top = 12.dp))
            }
            Spacer(Modifier.height(8.dp))
            v.moments.forEachIndexed { i, m ->
                if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(C.line))
                Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable { ctx.openUrl(YouTube.watchUrl(v.url, m.atS)) }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Tag(YouTube.clock(m.atS), C.text, C.surface3)
                    Spacer(Modifier.width(14.dp))
                    Text(m.label, style = Body.copy(fontSize = 17.sp), modifier = Modifier.weight(1f))
                    Icon(Icons.Filled.PlayCircleOutline, null, tint = C.muted)
                }
            }
        } else Text("Your plan has no video for this exercise.", style = Support.copy(fontSize = 16.sp))
        Spacer(Modifier.height(16.dp))
        Btn("Search YouTube", Kind.Secondary, Icons.Filled.Search) { ctx.openUrl(YouTube.searchUrl(e.name)) }
    } }
}
