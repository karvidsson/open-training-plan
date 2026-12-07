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
import app.opentraining.data.weightIn
import app.opentraining.data.SetRow
import app.opentraining.data.WorkoutRow
import app.opentraining.otp.Session
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer

@Serializable
data class DraftSet(val reps: Int? = null, val weight: Double? = null)

@Serializable
data class DraftExercise(
    val index: Int,
    val key: String,
    val name: String,
    val targetReps: Int,
    val weight: Double?,
    /** The plan expects a weight but nobody knows it yet: ask before the first set. */
    val weightUnknown: Boolean,
    val failStreak: Int,
    val sets: List<DraftSet>,
)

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
)

/** A running countdown: a rest between sets, or a timed warm-up item. */
data class Countdown(val id: String, val label: String, val totalS: Int, val endsAt: Long) {
    fun remainingS(now: Long = SystemClock.elapsedRealtime()) = ((endsAt - now + 999) / 1000).toInt().coerceAtLeast(0)
}

data class FinishSummary(val workoutId: Long, val lines: List<String>)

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

    private fun update(f: (WorkoutDraft) -> WorkoutDraft) {
        val d = _draft.value ?: return
        val n = f(d)
        _draft.value = n
        repo.putPrefsString("draft", repo.json.encodeToString(WorkoutDraft.serializer(), n))
    }

    fun start(active: ActivePlan, session: Session, states: Map<String, ExerciseStateRow>) {
        val d = WorkoutDraft(
            planRowId = active.row.rowId, planId = active.plan.id, planVersion = active.plan.version,
            sessionKey = session.key, sessionName = session.name, units = active.plan.units,
            startedAt = System.currentTimeMillis(),
            warmupDone = session.warmup.map { false }, cooldownDone = session.cooldown.map { false },
            exercises = session.exercises.mapIndexed { i, e ->
                val key = repo.exerciseKey(e)
                val st = states[key]
                val weight = st?.weightIn(active.plan.units) ?: e.weight
                val top = e.repsMax ?: e.reps
                val reps = if (e.progression?.type == "double") (st?.reps ?: e.reps).coerceIn(e.reps, top) else e.reps
                DraftExercise(i, key, e.name, reps, weight, e.isWeighted && weight == null, st?.failStreak ?: 0, List(e.sets) { DraftSet() })
            },
        )
        _draft.value = d
        repo.putPrefsString("draft", repo.json.encodeToString(WorkoutDraft.serializer(), d))
    }

    fun discard() {
        _draft.value = null
        repo.putPrefsString("draft", null)
        stopRest(); stopItemTimer()
    }

    /** Tap: done at target. Tap again: one rep fewer, down to 0. Once more: back to not done. */
    fun tapSet(session: Session, ei: Int, si: Int) {
        val d = _draft.value ?: return
        val ex = d.exercises[ei]
        val set = ex.sets[si]
        val next = when {
            set.reps == null -> DraftSet(ex.targetReps, ex.weight)
            set.reps > 0 -> set.copy(reps = set.reps - 1)
            else -> DraftSet()
        }
        update { it.copy(exercises = it.exercises.replace(ei) { e -> e.copy(sets = e.sets.replace(si) { next }) }) }
        if (set.reps == null) startRest(session, ei, si)
    }

    fun editSet(ei: Int, si: Int, reps: Int?, weight: Double?) = update {
        it.copy(exercises = it.exercises.replace(ei) { e -> e.copy(sets = e.sets.replace(si) { DraftSet(reps, weight) }) })
    }

    /** Change today's weight; sets not yet done follow it. */
    fun setWeight(ei: Int, weight: Double?) = update {
        it.copy(exercises = it.exercises.replace(ei) { e -> e.copy(weight = weight, weightUnknown = false) })
    }

    fun toggleWarmup(i: Int) = update { it.copy(warmupDone = it.warmupDone.replace(i) { v -> !v }) }
    fun toggleCooldown(i: Int) = update { it.copy(cooldownDone = it.cooldownDone.replace(i) { v -> !v }) }

    private fun startRest(session: Session, ei: Int, si: Int) {
        val ex = session.exercises[ei]
        val restS = ex.restS ?: 90
        if (restS <= 0) return
        val d = _draft.value ?: return
        // No rest once every set of the session is done: the next step is the cool-down or Finish.
        val nextLabel = restLabel(d, ei, ex.name) ?: run { stopRest(); return }
        val c = Countdown("rest", nextLabel, restS, SystemClock.elapsedRealtime() + restS * 1000L)
        _rest.value = c
        restJob?.cancel()
        restJob = scope.launch {
            delay(restS * 1000L)
            if (_rest.value === c) { vibrate(); _rest.value = null }
        }
    }

    fun stopRest() { restJob?.cancel(); _rest.value = null }

    fun startItemTimer(id: String, label: String, seconds: Int, onDone: () -> Unit) {
        val c = Countdown(id, label, seconds, SystemClock.elapsedRealtime() + seconds * 1000L)
        _itemTimer.value = c
        itemJob?.cancel()
        itemJob = scope.launch {
            delay(seconds * 1000L)
            if (_itemTimer.value === c) { vibrate(); _itemTimer.value = null; onDone() }
        }
    }

    fun stopItemTimer() { itemJob?.cancel(); _itemTimer.value = null }

    /** Save the run, apply each exercise's progression rule, and say what changed. */
    suspend fun finish(active: ActivePlan): FinishSummary? {
        val d = _draft.value ?: return null
        val session = active.plan.session(d.sessionKey) ?: return null
        val now = System.currentTimeMillis()
        val db = repo.db
        val before = mutableListOf<ExerciseStateRow>()
        val lines = mutableListOf<String>()
        val id = db.withTransaction {
            val newStates = mutableListOf<ExerciseStateRow>()
            for (de in d.exercises) {
                val ex = session.exercises.getOrNull(de.index) ?: continue
                val old = db.states().get(de.key)
                old?.let { before += it }
                val usedWeight = de.sets.firstNotNullOfOrNull { s -> s.weight.takeIf { s.reps != null } } ?: de.weight
                val out = Progression.next(ex, Target(old?.weightIn(d.units) ?: de.weight, de.targetReps, old?.failStreak ?: de.failStreak),
                    Performance(usedWeight, de.sets.map { it.reps }), d.units)
                out.summary?.let { lines += it }
                val legacyWeight = old?.takeIf { it.weightUnits == null }?.weight
                newStates += ExerciseStateRow(de.key, de.name, out.next.weight ?: legacyWeight,
                    out.next.reps, out.next.failStreak, now, d.units.takeIf { out.next.weight != null })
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
                val ex = session.exercises.getOrNull(de.index)
                de.sets.mapIndexed { si, s ->
                    SetRow(workoutId = wid, exerciseKey = de.key, exerciseName = de.name, exerciseOrder = order, setIndex = si,
                        targetReps = de.targetReps, reps = s.reps, weight = if (s.reps != null) s.weight else null, durationS = ex?.durationS)
                }
            })
            wid
        }
        discard()
        return FinishSummary(id, lines)
    }

    @Suppress("DEPRECATION")
    private fun vibrate() {
        val v = if (Build.VERSION.SDK_INT >= 31) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
        } else context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        v.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 300, 150, 300), -1))
    }
}

/** What the rest timer says comes next, or null when no set is left anywhere in the session. */
internal fun restLabel(d: WorkoutDraft, ei: Int, name: String): String? {
    val left = d.exercises[ei].sets.indexOfFirst { it.reps == null }
    if (left >= 0) return "next: $name set ${left + 1}"
    val later = d.exercises.drop(ei + 1).firstOrNull { e -> e.sets.any { it.reps == null } }
        ?: d.exercises.take(ei).firstOrNull { e -> e.sets.any { it.reps == null } }
    return later?.let { "next: ${it.name}" }
}

private fun <T> List<T>.replace(i: Int, f: (T) -> T): List<T> = mapIndexed { j, v -> if (j == i) f(v) else v }
