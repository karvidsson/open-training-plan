package app.opentraining.training

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.room.withTransaction
import app.opentraining.data.ActivePlan
import app.opentraining.data.ExerciseStateRow
import app.opentraining.data.Repository
import app.opentraining.data.SetRow
import app.opentraining.data.WorkoutRow
import app.opentraining.data.stateKey
import app.opentraining.otp.Exercise
import app.opentraining.otp.Load
import app.opentraining.otp.Session
import app.opentraining.otp.formatWeight
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer

@Serializable
data class DraftSet(val reps: Int? = null, val weight: Double? = null, /** Band id, for band exercises. */ val band: String? = null)

@Serializable
data class DraftExercise(
    val index: Int,
    val key: String,
    val name: String,
    val targetReps: Int,
    val weight: Double?,
    /** The plan expects a weight but nobody knows it yet: ask just before the first set. */
    val weightUnknown: Boolean,
    val failStreak: Int,
    val sets: List<DraftSet>,
    /** What was lifted last time, per set ("27.5 × 8"), for the set table. */
    val lastTime: List<String?> = emptyList(),
    /** Seconds per set for a timed exercise (a hold); its sets then log reps = 1 for "done". */
    val durationS: Int? = null,
    /** How it is done this run ("stack", "band"...), when the plan offers a choice; null: the plan's way. */
    val load: String? = null,
    /** The ways the plan offers, for the switch; empty when there is no choice. */
    val options: List<String> = emptyList(),
    /** Today's band (an id in Settings › My bands) for a band exercise; never a weight. */
    val band: String? = null,
    /** Done with a band this run. */
    val isBand: Boolean = false,
) {
    /** What one set asks for: "8" or "30 s". */
    val target: String get() = durationS?.let { "$it s" } ?: "$targetReps"

    /** Where this run's next target is stored. */
    val stateKey: String get() = stateKey(key, isBand)
}

@Serializable
data class WorkoutDraft(
    val planRowId: Long,
    val planId: String,
    val planVersion: Int,
    val sessionKey: String,
    val sessionName: String,
    val units: String,
    val startedAt: Long,
    val warmupDone: List<Boolean>,
    val cooldownDone: List<Boolean>,
    val exercises: List<DraftExercise>,
    /** The warm-up was finished or skipped; main sets are showing. */
    val warmupClosed: Boolean = false,
    /** The exercise the user opened by hand, if any; otherwise the first with sets left. */
    val focus: Int? = null,
) {
    val totalSets get() = exercises.sumOf { it.sets.size }
    val doneSets get() = exercises.sumOf { e -> e.sets.count { it.reps != null } }
    val allDone get() = exercises.all { e -> e.sets.all { it.reps != null } }
    /** The open exercise: the user's pick while it has sets left, else the first with sets left. */
    val current: Int? get() = focus?.takeIf { f -> exercises.getOrNull(f)?.sets?.any { it.reps == null } == true }
        ?: exercises.indexOfFirst { e -> e.sets.any { it.reps == null } }.takeIf { it >= 0 }
}

/** A running countdown: a rest between sets, or a timed warm-up item. Paused when [pausedLeft] is set. */
data class Countdown(val id: String, val label: String, val totalS: Int, val endsAt: Long, val pausedLeft: Int? = null, val next: SetRef? = null) {
    fun remainingS(now: Long = SystemClock.elapsedRealtime()) = pausedLeft ?: ((endsAt - now + 999) / 1000).toInt().coerceAtLeast(0)
}

/** The workout in progress. Saved on every change so a killed app resumes where it was. */
class WorkoutController(private val context: Context, private val repo: Repository, private val scope: CoroutineScope) {
    private val _draft = MutableStateFlow(load())
    val draft: StateFlow<WorkoutDraft?> = _draft

    private val _rest = MutableStateFlow<Countdown?>(null)
    val rest: StateFlow<Countdown?> = _rest
    private var restJob: Job? = null

    private val _itemTimer = MutableStateFlow<Countdown?>(null)
    val itemTimer: StateFlow<Countdown?> = _itemTimer
    private var itemJob: Job? = null

    private fun load(): WorkoutDraft? = repo.prefsString("draft")?.let {
        runCatching { repo.json.decodeFromString(WorkoutDraft.serializer(), it) }.getOrNull()
    }

    init {
        // Drafts saved before 0.2.0 have no hold durations: fill them from the plan once, so a 30 s hold doesn't read "1".
        if (_draft.value?.exercises?.any { it.durationS == null } == true) scope.launch {
            val plan = runCatching { repo.activePlan.first() }.getOrNull()?.plan ?: return@launch
            val d = _draft.value ?: return@launch
            val session = plan.session(d.sessionKey)?.takeIf { plan.id == d.planId } ?: return@launch
            val filled = d.exercises.map { e -> if (e.durationS == null) e.copy(durationS = session.exercises.getOrNull(e.index)?.durationS) else e }
            if (filled != d.exercises) update { it.copy(exercises = filled) }
        }
    }

    private fun update(f: (WorkoutDraft) -> WorkoutDraft) {
        val d = _draft.value ?: return
        val n = f(d)
        _draft.value = n
        repo.putPrefsString("draft", repo.json.encodeToString(WorkoutDraft.serializer(), n))
    }

    fun start(active: ActivePlan, session: Session, states: Map<String, ExerciseStateRow>) {
        stopRest(); stopItemTimer()
        val d = WorkoutDraft(
            planRowId = active.row.rowId, planId = active.plan.id, planVersion = active.plan.version,
            sessionKey = session.key, sessionName = session.name, units = active.plan.units,
            startedAt = System.currentTimeMillis(),
            warmupDone = session.warmup.map { false }, cooldownDone = session.cooldown.map { false },
            exercises = session.exercises.mapIndexed { i, e -> draftExercise(i, e, repo.loadChoices.value[repo.exerciseKey(e)], states) },
            warmupClosed = session.warmup.isEmpty(),
        )
        _draft.value = d
        repo.putPrefsString("draft", repo.json.encodeToString(WorkoutDraft.serializer(), d))
        // Fill in "last time" without holding up the start.
        scope.launch {
            val last = d.exercises.associate { de -> de.key to lastTime(de.key) }
            update { cur -> cur.copy(exercises = cur.exercises.map { it.copy(lastTime = last[it.key].orEmpty()) }) }
        }
    }

    /** One exercise as this run starts it, done the way [choice] says when the plan offers a choice. */
    private fun draftExercise(i: Int, plain: Exercise, choice: String?, states: Map<String, ExerciseStateRow>): DraftExercise {
        val e = plain.using(choice)
        val key = repo.exerciseKey(plain)
        val st = states[repo.stateKey(e)]
        val top = e.repsMax ?: e.reps
        val reps = if (e.progression?.type == "double") (st?.reps ?: e.reps).coerceIn(e.reps, top) else e.reps
        val load = e.effectiveLoad.id.takeIf { plain.options.isNotEmpty() }
        val options = plain.options.map { it.id }
        if (e.isBand) {
            val band = repo.bandTarget(e, st)?.id
            return DraftExercise(i, key, e.name, reps, null, false, st?.failStreak ?: 0, List(e.sets) { DraftSet() }, durationS = e.durationS,
                load = load, options = options, band = band, isBand = true)
        }
        val weight = st?.weight ?: e.weight
        return DraftExercise(i, key, e.name, reps, weight, e.isWeighted && weight == null, st?.failStreak ?: 0, List(e.sets) { DraftSet() },
            durationS = e.durationS, load = load, options = options)
    }

    /** What the latest run of an exercise logged, per set: "27.5 × 8" or "Red × 12". */
    private suspend fun lastTime(key: String): List<String?> = repo.db.workouts().lastSets(key).map { s ->
        s.reps?.let { r ->
            val band = Bands.fromSnapshot(s.band)
            (band?.let { "${it.name} × " } ?: s.weight?.let { "${formatWeight(it)} × " } ?: "") + r
        }
    }

    /**
     * Switch an exercise between the ways its plan offers (cable or band). Only before its
     * first set: each way has its own target, and a run is logged one way. Remembered per exercise.
     */
    fun switchLoad(session: Session, ei: Int, load: Load) {
        val d = _draft.value ?: return
        val de = d.exercises.getOrNull(ei) ?: return
        if (de.sets.any { it.reps != null } || load.id !in de.options) return
        val plain = session.exercises.getOrNull(de.index) ?: return
        repo.setLoadChoice(de.key, load)
        scope.launch {
            val states = repo.db.states().allNow().associateBy { it.key }
            val fresh = draftExercise(de.index, plain, load.id, states).copy(lastTime = de.lastTime)
            update { it.copy(exercises = it.exercises.replace(ei) { fresh }) }
        }
    }

    fun discard() {
        _draft.value = null
        repo.putPrefsString("draft", null)
        stopRest(); stopItemTimer()
    }

    fun closeWarmup() { stopItemTimer(); update { it.copy(warmupClosed = true) } }

    fun focus(ei: Int) = update { it.copy(focus = ei) }

    /** Log a set as planned (target reps at today's weight), then rest unless it was the last set. */
    fun logSet(session: Session, ei: Int, si: Int) {
        val d = _draft.value ?: return
        val ex = d.exercises[ei]
        update { it.copy(exercises = it.exercises.replace(ei) { e -> e.copy(sets = e.sets.replace(si) { DraftSet(ex.targetReps, ex.weight, ex.band) }) }) }
        startRest(session, ei)
    }

    /** Save a set from the stepper sheet. With [carry], sets not yet done follow the new weight. */
    fun saveSet(session: Session, ei: Int, si: Int, reps: Int, weight: Double?, carry: Boolean, band: String? = null) {
        val wasDone = _draft.value?.exercises?.get(ei)?.sets?.get(si)?.reps != null
        update {
            it.copy(exercises = it.exercises.replace(ei) { e ->
                if (e.isBand) e.copy(sets = e.sets.replace(si) { DraftSet(reps, null, band) }, band = if (carry) band else e.band)
                else e.copy(sets = e.sets.replace(si) { DraftSet(reps, weight) }, weight = if (carry) weight else e.weight, weightUnknown = if (carry) false else e.weightUnknown)
            })
        }
        if (!wasDone) startRest(session, ei)
    }

    fun clearSet(ei: Int, si: Int) = update {
        it.copy(exercises = it.exercises.replace(ei) { e -> e.copy(sets = e.sets.replace(si) { DraftSet() }) })
    }

    /** Today's weight for an exercise; sets not yet done follow it. */
    fun setWeight(ei: Int, weight: Double?) = update {
        it.copy(exercises = it.exercises.replace(ei) { e -> e.copy(weight = weight, weightUnknown = false) })
    }

    fun toggleWarmup(i: Int) = update { it.copy(warmupDone = it.warmupDone.replace(i) { v -> !v }) }
    fun toggleCooldown(i: Int) = update { it.copy(cooldownDone = it.cooldownDone.replace(i) { v -> !v }) }

    private fun startRest(session: Session, ei: Int) {
        val d = _draft.value ?: return
        val ex = session.exercises.getOrNull(d.exercises[ei].index)
        val plan = restAfter(d, ei, ex?.restS, repo.settings.defaultRestS) ?: run { stopRest(); return }
        val c = Countdown("rest", "", plan.seconds, SystemClock.elapsedRealtime() + plan.seconds * 1000L, next = plan.next)
        runRest(c)
        RestService.start(context)
    }

    private fun runRest(c: Countdown) {
        _rest.value = c
        restJob?.cancel()
        restJob = scope.launch {
            delay((c.endsAt - SystemClock.elapsedRealtime()).coerceAtLeast(0))
            if (_rest.value === c) { if (repo.settings.vibrate) vibrate(); _rest.value = null }
        }
    }

    /** −15 s / +15 s on the running rest. */
    fun adjustRest(seconds: Int) {
        val c = _rest.value ?: return
        val endsAt = (c.endsAt + seconds * 1000L).coerceAtLeast(SystemClock.elapsedRealtime())
        runRest(c.copy(endsAt = endsAt, totalS = (c.totalS + seconds).coerceAtLeast(1)))
    }

    fun stopRest() { restJob?.cancel(); _rest.value = null }

    fun startItemTimer(id: String, label: String, seconds: Int, onDone: () -> Unit) {
        val c = Countdown(id, label, seconds, SystemClock.elapsedRealtime() + seconds * 1000L)
        runItem(c, onDone)
    }

    private fun runItem(c: Countdown, onDone: () -> Unit) {
        _itemTimer.value = c
        itemJob?.cancel()
        if (c.pausedLeft != null) return
        itemJob = scope.launch {
            delay((c.endsAt - SystemClock.elapsedRealtime()).coerceAtLeast(0))
            if (_itemTimer.value === c) { if (repo.settings.vibrate) vibrate(); _itemTimer.value = null; onDone() }
        }
    }

    fun pauseItemTimer(onDone: () -> Unit) {
        val c = _itemTimer.value ?: return
        if (c.pausedLeft == null) runItem(c.copy(pausedLeft = c.remainingS()), onDone)
        else runItem(c.copy(pausedLeft = null, endsAt = SystemClock.elapsedRealtime() + c.pausedLeft * 1000L), onDone)
    }

    fun stopItemTimer() { itemJob?.cancel(); _itemTimer.value = null }

    /** Save the run, apply each exercise's progression rule, and return the new workout's id. */
    suspend fun finish(active: ActivePlan): Long? {
        val d = _draft.value ?: return null
        // Nothing logged: nothing to save. Saving would count an empty session as done and move the schedule along.
        if (d.doneSets == 0) { discard(); return null }
        val session = active.plan.session(d.sessionKey)
        val now = System.currentTimeMillis()
        val db = repo.db
        val before = mutableListOf<ExerciseStateRow>()
        val lines = mutableListOf<String>()
        val id = db.withTransaction {
            val newStates = mutableListOf<ExerciseStateRow>()
            val bands = repo.bands.value
            if (session != null && active.plan.id == d.planId) for (de in d.exercises) {
                val ex = session.exercises.getOrNull(de.index)?.using(de.load) ?: continue
                val old = db.states().get(de.stateKey)
                old?.let { before += it }
                // A first band run has no stored band target yet: the band it started on stands in, so the
                // summary shows "Red → Green" and Undo puts Red back.
                if (old == null && de.isBand && de.band != null)
                    before += ExerciseStateRow(de.stateKey, de.name, null, de.targetReps, de.failStreak, d.startedAt, de.band)
                val usedWeight = de.sets.firstNotNullOfOrNull { s -> s.weight.takeIf { s.reps != null } } ?: de.weight
                val usedBand = de.sets.firstNotNullOfOrNull { s -> s.band.takeIf { s.reps != null } } ?: de.band
                val out = if (de.isBand) Progression.nextBand(ex, Target(null, de.targetReps, old?.failStreak ?: de.failStreak, old?.band ?: de.band),
                    Performance(null, de.sets.map { it.reps }, usedBand), bands)
                else Progression.next(ex, Target(old?.weight ?: de.weight, de.targetReps, old?.failStreak ?: de.failStreak),
                    Performance(usedWeight, de.sets.map { it.reps }), d.units, repo.weightStep(de.key, ex, d.units))
                out.summary?.let { lines += it }
                newStates += ExerciseStateRow(de.stateKey, de.name, out.next.weight, out.next.reps, out.next.failStreak, now, out.next.band)
            }
            db.states().upsertAll(newStates)
            val wid = db.workouts().insert(WorkoutRow(
                planId = d.planId, planVersion = d.planVersion, sessionKey = d.sessionKey, sessionName = d.sessionName,
                units = d.units, startedAt = d.startedAt, finishedAt = now,
                warmupDone = d.warmupDone.count { it } + d.cooldownDone.count { it },
                warmupTotal = d.warmupDone.size + d.cooldownDone.size,
                changes = lines.joinToString("\n"),
                undo = repo.json.encodeToString(ListSerializer(ExerciseStateRow.serializer()), before),
            ))
            db.workouts().insertSets(d.exercises.flatMapIndexed { order, de ->
                val ex = session?.exercises?.getOrNull(de.index)
                de.sets.mapIndexed { si, s ->
                    val band = if (s.reps != null && de.isBand) Bands.byId(bands, s.band ?: de.band)?.let { Bands.snapshot(it) } else null
                    SetRow(workoutId = wid, exerciseKey = de.key, exerciseName = de.name, exerciseOrder = order, setIndex = si,
                        targetReps = de.targetReps, reps = s.reps, weight = if (s.reps != null && !de.isBand) s.weight else null, durationS = ex?.durationS,
                        band = band)
                }
            })
            wid
        }
        discard()
        return id
    }

    @Suppress("DEPRECATION")
    private fun vibrate() {
        val v = if (Build.VERSION.SDK_INT >= 31) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
        } else context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        v.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 400, 200, 400, 200, 400), -1))
    }
}

private fun <T> List<T>.replace(i: Int, f: (T) -> T): List<T> = mapIndexed { j, v -> if (j == i) f(v) else v }
