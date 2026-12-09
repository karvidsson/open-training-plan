package app.opentraining.data

import android.content.Context
import androidx.room.withTransaction
import app.opentraining.otp.Catalogue
import app.opentraining.otp.Exercise
import app.opentraining.otp.ImportResult
import app.opentraining.otp.OtpParser
import app.opentraining.otp.Plan
import app.opentraining.otp.PlanJson
import app.opentraining.otp.Prompts
import app.opentraining.otp.Stack
import app.opentraining.otp.formatWeight
import app.opentraining.training.Schedule
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Serializable
data class Profile(
    val age: String = "",
    val gender: String = "",
    val height: String = "",
    val weight: String = "",
    val units: String = "kg",
    val goal: String = "",
    val daysPerWeek: String = "",
    val equipment: String = "",
    val injuries: String = "",
) {
    val heightUnit get() = if (units == "lb") "in" else "cm"
}

/** The active plan, parsed. */
data class ActivePlan(val row: PlanRow, val plan: Plan, val raw: JsonObject, val startedAt: Long) {
    /** Chosen training weekdays (0 = Monday) when the plan has no weekly schedule. */
    val days: List<Int>? get() = Schedule.parseDays(row.days)
}

/** What a plan save changed, so the Undo snackbar can put it back. */
data class SaveUndo(val newRowId: Long, val previousRowId: Long?, val states: List<ExerciseStateRow>)

/** Workout preferences from Settings. */
class Settings(private val prefs: android.content.SharedPreferences) {
    var vibrate: Boolean
        get() = prefs.getBoolean("vibrate", true)
        set(v) = prefs.edit().putBoolean("vibrate", v).apply()
    var keepScreenOn: Boolean
        get() = prefs.getBoolean("keepScreenOn", true)
        set(v) = prefs.edit().putBoolean("keepScreenOn", v).apply()
    /** Rest when the plan gives none. */
    var defaultRestS: Int
        get() = prefs.getInt("defaultRestS", 120)
        set(v) = prefs.edit().putInt("defaultRestS", v).apply()
    var lastBackup: String?
        get() = prefs.getString("lastBackup", null)
        set(v) = prefs.edit().putString("lastBackup", v).apply()
    /**
     * "Cable & machine steps": the step for stack exercises the user hasn't set one for.
     * Picking a step on any stack exercise also sets it, so the last choice carries over.
     */
    fun stackStep(units: String): Double =
        prefs.getFloat("stackStep_$units", -1f).takeIf { it > 0f }?.toDouble() ?: Stack.defaultStep(units)
    fun setStackStep(units: String, step: Double) = prefs.edit().putFloat("stackStep_$units", step.toFloat()).apply()
}

@Serializable
data class Backup(
    val app: String = "open-training",
    val backup: Int = 1,
    val profile: Profile?,
    val plans: List<PlanRow>,
    val states: List<ExerciseStateRow>,
    val workouts: List<WorkoutRow>,
    val sets: List<SetRow>,
)

class Repository(private val context: Context) {
    val db = AppDb.open(context)
    private val prefs = context.getSharedPreferences("open-training", Context.MODE_PRIVATE)
    val settings = Settings(prefs)
    val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    val catalogue: Catalogue by lazy { Catalogue.parse(asset("catalogue/exercises.json")) }

    fun asset(path: String): String = context.assets.open(path).bufferedReader().use { it.readText() }

    fun promptTemplate(name: String): String = Prompts.template(asset("prompts/$name.md"))

    fun exampleText(name: String): String = asset("examples/$name.json")

    // --- profile -------------------------------------------------------------

    private val _profile = MutableStateFlow(loadProfile())
    val profile: StateFlow<Profile?> = _profile

    private fun loadProfile(): Profile? = prefs.getString("profile", null)?.let {
        runCatching { json.decodeFromString(Profile.serializer(), it) }.getOrNull()
    }

    fun saveProfile(p: Profile) {
        prefs.edit().putString("profile", json.encodeToString(Profile.serializer(), p)).apply()
        _profile.value = p
    }

    // --- plans ---------------------------------------------------------------

    val activePlan: Flow<ActivePlan?> = db.plans().active().map { row -> row?.let { parseRow(it) } }

    suspend fun activePlanNow(): ActivePlan? = db.plans().activeNow()?.let { parseRow(it) }

    private suspend fun parseRow(row: PlanRow): ActivePlan? {
        val r = OtpParser.parse(row.json) as? ImportResult.Ok ?: return null
        return ActivePlan(row, r.plan, r.raw, db.plans().firstImport(row.planId) ?: row.importedAt)
    }

    fun versions(planId: String) = db.plans().versions(planId)

    suspend fun activate(rowId: Long) = db.plans().activate(rowId)

    fun exerciseKey(e: Exercise) = catalogue.keyFor(e.exerciseId, e.name)

    // --- weight steps ------------------------------------------------------------

    private val _steps = MutableStateFlow(loadSteps())
    /** Steps the user chose per exercise key, in the plan's units. */
    val steps: StateFlow<Map<String, Double>> = _steps

    private fun loadSteps(): Map<String, Double> = prefs.getString("weightSteps", null)?.let {
        runCatching { json.decodeFromString(MapSerializer(String.serializer(), Double.serializer()), it) }.getOrNull()
    } ?: emptyMap()

    /**
     * The step an exercise's weight moves in, or null for "no fixed step" (the plan's `add`,
     * rounded to 0.5 kg / 1 lb). Stack exercises default to the "Cable & machine steps" setting.
     */
    fun weightStep(key: String, e: Exercise?, units: String): Double? =
        _steps.value[key] ?: if (e?.isStack == true) settings.stackStep(units) else null

    fun setWeightStep(key: String, e: Exercise?, units: String, step: Double) {
        val m = _steps.value + (key to step)
        prefs.edit().putString("weightSteps", json.encodeToString(MapSerializer(String.serializer(), Double.serializer()), m)).apply()
        _steps.value = m
        if (e?.isStack == true) settings.setStackStep(units, step)
    }

    /**
     * Save an imported plan and make it active. A weight written in the plan becomes the
     * exercise's next target (the app exports current weights into every follow-up
     * prompt, so a different number coming back is a deliberate change). Exercises
     * without a weight keep whatever the user last lifted.
     */
    suspend fun savePlan(result: ImportResult.Ok, days: List<Int>? = null): SaveUndo {
        val plan = result.plan
        val now = System.currentTimeMillis()
        return db.withTransaction {
            val prev = db.plans().activeNow()
            val statesBefore = db.states().allNow()
            // A revision keeps the training days already chosen for this plan.
            val keepDays = days?.let { Schedule.formatDays(it) }
                ?: prev?.takeIf { it.planId == plan.id && plan.schedule.isEmpty() }?.days
            db.plans().deactivateAll()
            val rowId = db.plans().insert(PlanRow(planId = plan.id, version = plan.version, name = plan.name,
                json = PlanJson.document(result.raw), importedAt = now, active = true, days = keepDays))
            for (s in plan.sessions) for (e in s.exercises) {
                val key = exerciseKey(e)
                val old = db.states().get(key)
                if (old == null) {
                    db.states().upsert(ExerciseStateRow(key, e.name, e.weight, e.reps, 0, now))
                } else if (e.weight != null && e.weight != old.weight) {
                    db.states().upsert(old.copy(weight = e.weight, failStreak = 0, updatedAt = now))
                }
            }
            SaveUndo(rowId, prev?.rowId, statesBefore)
        }
    }

    /** Take back a plan save: the new version goes, the previous one is active again, targets as before. */
    suspend fun undoSave(u: SaveUndo) = db.withTransaction {
        db.plans().deleteRow(u.newRowId)
        if (u.previousRowId != null) db.plans().activate(u.previousRowId) else db.plans().activateLatest()
        db.states().clear()
        db.states().upsertAll(u.states)
    }

    suspend fun setDays(planId: String, days: List<Int>?) = db.plans().setDays(planId, days?.let { Schedule.formatDays(it) })

    suspend fun setFeel(workoutId: Long, feel: String?) = db.workouts().setFeel(workoutId, feel)

    fun watchWorkout(id: Long) = db.workouts().watch(id)
    fun watchSets(id: Long) = db.workouts().watchSets(id)

    /** Undo one exercise's target change from a workout: its target goes back to what it was before. */
    /** Puts one exercise's target back as it was before the workout. A first-time weight goes back to the weight used, not to blank. */
    suspend fun undoTarget(workoutId: Long, key: String, firstWeight: Double? = null) {
        val snapshot = db.workouts().get(workoutId)?.undo ?: return
        val rows = json.decodeFromString(ListSerializer(ExerciseStateRow.serializer()), snapshot)
        rows.firstOrNull { it.key == key }?.let { db.states().upsert(if (it.weight == null && firstWeight != null) it.copy(weight = firstWeight) else it) }
    }

    /** The before-snapshot of a workout's targets, keyed by exercise. Empty once undone. */
    suspend fun targetsBefore(workoutId: Long): Map<String, ExerciseStateRow> {
        val snapshot = db.workouts().get(workoutId)?.undo ?: return emptyMap()
        return json.decodeFromString(ListSerializer(ExerciseStateRow.serializer()), snapshot).associateBy { it.key }
    }

    suspend fun counts(): Pair<Int, Int> = db.plans().count() to db.workouts().count()

    val states: Flow<Map<String, ExerciseStateRow>> = db.states().all().map { l -> l.associateBy { it.key } }

    suspend fun setWeight(key: String, name: String, weight: Double?, reps: Int) {
        val old = db.states().get(key)
        db.states().upsert((old ?: ExerciseStateRow(key, name, null, reps, 0, 0)).copy(weight = weight, updatedAt = System.currentTimeMillis()))
    }

    /** The active plan as OTP JSON with current working weights written in. */
    suspend fun exportPlan(): String? {
        val a = activePlanNow() ?: return null
        val states = db.states().allNow().associateBy { it.key }
        return PlanJson.document(PlanJson.withCurrentWeights(a.raw) { id, name -> states[catalogue.keyFor(id, name)]?.weight })
    }

    // --- prompt inputs -------------------------------------------------------

    suspend fun knownWeights(units: String): String {
        val list = db.states().allNow().filter { it.weight != null }
        return if (list.isEmpty()) "none yet" else list.joinToString("; ") { "${it.name} ${formatWeight(it.weight!!)} $units" }
    }

    /** Recent runs as plain text, for "Export for AI" and the review prompt. */
    suspend fun logSummary(limit: Int = 12): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT)
        val workouts = db.workouts().recentNow(limit)
        if (workouts.isEmpty()) return "no sessions logged yet"
        val setsBy = workouts.associate { it.id to db.workouts().sets(it.id) }
        return workouts.reversed().joinToString("\n") { w ->
            val sets = setsBy.getValue(w.id).groupBy { it.exerciseOrder }
            val body = sets.values.joinToString("; ") { s ->
                val first = s.first()
                val reps = s.joinToString(",") { it.reps?.toString() ?: "-" }
                val wt = s.firstNotNullOfOrNull { it.weight }?.let { " ${formatWeight(it)} ${w.units} x" } ?: ""
                "${first.exerciseName}$wt $reps"
            }
            val felt = when (w.feel) { "too-easy" -> " (felt too easy)"; "too-hard" -> " (felt too hard)"; "about-right" -> " (felt about right)"; else -> "" }
            "${fmt.format(Date(w.finishedAt))} ${w.sessionName}$felt: $body"
        }
    }

    // --- history ---------------------------------------------------------------

    val workouts = db.workouts().recent()
    val allSets = db.workouts().allSets()
    fun setsFor(key: String) = db.workouts().setsFor(key)
    val trainedExercises = db.workouts().exercises()

    suspend fun undoProgression(workoutId: Long) {
        val w = db.workouts().get(workoutId) ?: return
        val snapshot = w.undo ?: return
        val rows = json.decodeFromString(ListSerializer(ExerciseStateRow.serializer()), snapshot)
        // A first-time weight goes back to the weight used in this workout, not to blank.
        val used = db.workouts().sets(workoutId).filter { (it.reps ?: 0) > 0 && it.weight != null }.groupBy { it.exerciseKey }.mapValues { e -> e.value.maxOf { it.weight!! } }
        db.withTransaction {
            rows.forEach { r -> db.states().upsert(if (r.weight == null && used[r.key] != null) r.copy(weight = used[r.key]) else r) }
            db.workouts().markUndone(workoutId, "Progression undone; targets are as before this session.")
        }
    }

    suspend fun deleteWorkout(id: Long) = db.workouts().deleteWorkout(id)

    // --- backup --------------------------------------------------------------

    suspend fun backup(): String = Json { prettyPrint = true; encodeDefaults = true }.encodeToString(Backup.serializer(), Backup(
        profile = profile.value,
        plans = db.plans().all(),
        states = db.states().allNow(),
        workouts = db.workouts().allWorkouts(),
        sets = db.workouts().allSetsNow(),
    ))

    /** Replace everything with a backup. Throws with a readable message if the file is not one. */
    suspend fun restore(text: String) {
        val b = try {
            json.decodeFromString(Backup.serializer(), text)
        } catch (e: Exception) {
            throw IllegalArgumentException("This is not an Open Training backup file.")
        }
        require(b.app == "open-training") { "This is not an Open Training backup file." }
        db.withTransaction {
            db.plans().clear(); db.states().clear(); db.workouts().clearSets(); db.workouts().clearWorkouts()
            db.plans().insertAll(b.plans)
            db.states().upsertAll(b.states)
            db.workouts().insertWorkouts(b.workouts)
            db.workouts().insertSets(b.sets)
        }
        b.profile?.let { saveProfile(it) }
    }

    /** Delete every version of a plan. Logged sessions and exercise weights stay. The newest remaining plan becomes active. */
    suspend fun deletePlan(planId: String) = db.withTransaction {
        db.plans().deletePlan(planId)
        db.plans().activateLatest()
    }

    /** Wipe plans, history, weights, profile and settings. */
    suspend fun resetAll() {
        db.withTransaction { db.plans().clear(); db.states().clear(); db.workouts().clearSets(); db.workouts().clearWorkouts() }
        prefs.edit().clear().apply()
        _profile.value = null
        _steps.value = emptyMap()
    }

    fun prefsString(key: String): String? = prefs.getString(key, null)
    fun putPrefsString(key: String, value: String?) = prefs.edit().apply { if (value == null) remove(key) else putString(key, value) }.apply()
}
