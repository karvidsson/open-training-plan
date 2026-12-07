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
import app.opentraining.otp.formatWeight
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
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
data class ActivePlan(val row: PlanRow, val plan: Plan, val raw: JsonObject, val startedAt: Long)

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

    /**
     * Save an imported plan and make it active. A weight written in the plan becomes the
     * exercise's next target (the app exports current weights into every follow-up
     * prompt, so a different number coming back is a deliberate change). Exercises
     * without a weight keep the saved target in its original unit.
     */
    suspend fun savePlan(result: ImportResult.Ok) {
        val plan = result.plan
        val now = System.currentTimeMillis()
        db.withTransaction {
            db.plans().deactivateAll()
            db.plans().insert(PlanRow(planId = plan.id, version = plan.version, name = plan.name,
                json = PlanJson.document(result.raw), importedAt = now, active = true))
            for (s in plan.sessions) for (e in s.exercises) {
                val key = exerciseKey(e)
                val old = db.states().get(key)
                if (old == null) {
                    db.states().upsert(ExerciseStateRow(key, e.name, null, e.reps, 0, now)
                        .withImportedWeight(e.weight, plan.units, now))
                } else {
                    val updated = old.withImportedWeight(e.weight, plan.units, now)
                    if (updated != old) db.states().upsert(updated)
                }
            }
        }
    }

    val states: Flow<Map<String, ExerciseStateRow>> = db.states().all().map { l -> l.associateBy { it.key } }

    suspend fun setWeight(key: String, name: String, weight: Double?, reps: Int, units: String) {
        val old = db.states().get(key)
        db.states().upsert((old ?: ExerciseStateRow(key, name, null, reps, 0, 0)).copy(weight = weight, weightUnits = units.takeIf { weight != null }, updatedAt = System.currentTimeMillis()))
    }

    /** The active plan as OTP JSON with current working weights written in. */
    suspend fun exportPlan(): String? {
        val a = activePlanNow() ?: return null
        val states = db.states().allNow().associateBy { it.key }
        return PlanJson.document(PlanJson.withCurrentWeights(a.raw) { id, name -> states[catalogue.keyFor(id, name)]?.weightIn(a.plan.units) })
    }

    // --- prompt inputs -------------------------------------------------------

    suspend fun knownWeights(units: String): String {
        val list = db.states().allNow().mapNotNull { state ->
            state.weightIn(units)?.let { "${state.name} ${formatWeight(it)} $units" }
        }
        return if (list.isEmpty()) "none yet" else list.joinToString("; ")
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
            "${fmt.format(Date(w.finishedAt))} ${w.sessionName}: $body"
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
        db.withTransaction {
            rows.forEach { db.states().upsert(it) }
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
    }

    fun prefsString(key: String): String? = prefs.getString(key, null)
    fun putPrefsString(key: String, value: String?) = prefs.edit().apply { if (value == null) remove(key) else putString(key, value) }.apply()
}
