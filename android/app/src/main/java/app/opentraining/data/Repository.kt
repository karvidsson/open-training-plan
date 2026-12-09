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
import app.opentraining.otp.Load
import app.opentraining.training.Bands
import app.opentraining.training.Schedule
import app.opentraining.training.UserBand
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
    /** Settings › My bands and the cable-or-band picks per exercise. Absent in backups before 0.3.0. */
    val bands: List<UserBand>? = null,
    val loadChoices: Map<String, String>? = null,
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

    // --- bands and load choices ------------------------------------------------

    private val _bands = MutableStateFlow(loadBands())
    /** Settings › My bands, lightest first. */
    val bands: StateFlow<List<UserBand>> = _bands

    private fun loadBands(): List<UserBand> = prefs.getString("bands", null)?.let {
        runCatching { json.decodeFromString(ListSerializer(UserBand.serializer()), it) }.getOrNull()
    } ?: Bands.defaults

    fun saveBands(list: List<UserBand>) {
        prefs.edit().putString("bands", json.encodeToString(ListSerializer(UserBand.serializer()), list)).apply()
        _bands.value = list
    }

    private val _loadChoices = MutableStateFlow(loadChoicesNow())
    /** The way the user picked per exercise key ("stack" or "band"), for exercises with load options. */
    val loadChoices: StateFlow<Map<String, String>> = _loadChoices

    private fun loadChoicesNow(): Map<String, String> = prefs.getString("loadChoices", null)?.let {
        runCatching { json.decodeFromString(MapSerializer(String.serializer(), String.serializer()), it) }.getOrNull()
    } ?: emptyMap()

    fun setLoadChoice(key: String, load: Load) {
        val m = _loadChoices.value + (key to load.id)
        prefs.edit().putString("loadChoices", json.encodeToString(MapSerializer(String.serializer(), String.serializer()), m)).apply()
        _loadChoices.value = m
    }

    /** The exercise done the way the user picked (cable or band), when the plan offers a choice. */
    fun resolve(e: Exercise): Exercise = e.using(_loadChoices.value[exerciseKey(e)])

    /** Where a (resolved) exercise's next target lives: band targets apart from weight targets, so each way keeps its own. */
    fun stateKey(e: Exercise): String = stateKey(exerciseKey(e), e.isBand)

    /** The next band for a (resolved) band exercise: the one it progressed to, else the plan's level on the user's list. */
    fun bandTarget(e: Exercise, st: ExerciseStateRow?): UserBand? = Bands.target(_bands.value, st?.band, e.band)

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
                // Same for bands: export writes the current band's level, so a different level coming back is deliberate.
                val bandState = db.states().get(stateKey(key, true))
                if (bandState != null && e.band != null && Bands.levelOf(_bands.value, bandState.band) != e.band) {
                    Bands.forLevel(_bands.value, e.band)?.let { db.states().upsert(bandState.copy(band = it.id, failStreak = 0, updatedAt = now)) }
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

    /**
     * The active plan as OTP JSON with current targets written in: working weights, the
     * load the user picked (cable or band) and the level of their current band.
     */
    suspend fun exportPlan(): String? {
        val a = activePlanNow() ?: return null
        val states = db.states().allNow().associateBy { it.key }
        return PlanJson.document(PlanJson.withCurrent(a.raw, a.plan) { e -> current(e, states) })
    }

    /** The fields an exported exercise gets from what the user does now. */
    private fun current(e: Exercise, states: Map<String, ExerciseStateRow>): PlanJson.Current {
        val key = exerciseKey(e)
        val r = resolve(e)
        val bandOnly = e.isBand && e.options.isEmpty()
        val level = if (r.isBand || Load.BAND in e.options) Bands.levelOf(_bands.value, states[stateKey(key, true)]?.band) else null
        return PlanJson.Current(
            weight = if (bandOnly) null else states[key]?.weight,
            load = if (e.options.isNotEmpty()) r.effectiveLoad.id else null,
            loadOptions = e.options.map { it.id },
            band = level,
        )
    }

    // --- prompt inputs -------------------------------------------------------

    suspend fun knownWeights(units: String): String {
        val all = db.states().allNow()
        val weights = all.filter { it.weight != null && !isBandKey(it.key) }.map { "${it.name} ${formatWeight(it.weight!!)} $units" }
        val bands = all.filter { isBandKey(it.key) }.mapNotNull { st ->
            Bands.levelOf(_bands.value, st.band)?.let { "${st.name} ${bandText(Bands.byId(_bands.value, st.band))}" }
        }
        val list = weights + bands
        return if (list.isEmpty()) "none yet" else list.joinToString("; ")
    }

    /** "red band (medium)": the colour for the user, the level for the AI. */
    fun bandText(b: UserBand?): String {
        b ?: return "band"
        val level = Bands.levelOf(_bands.value, b.id)
        return "${b.name.lowercase()} band" + (level?.let { " ($it)" } ?: "")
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
                val band = Bands.fromSnapshot(s.firstNotNullOfOrNull { it.band })
                val wt = band?.let { " ${bandText(it)} x" } ?: s.firstNotNullOfOrNull { it.weight }?.let { " ${formatWeight(it)} ${w.units} x" } ?: ""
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
        bands = _bands.value,
        loadChoices = _loadChoices.value,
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
        b.bands?.takeIf { it.isNotEmpty() }?.let { saveBands(it) }
        b.loadChoices?.let { m ->
            prefs.edit().putString("loadChoices", json.encodeToString(MapSerializer(String.serializer(), String.serializer()), m)).apply()
            _loadChoices.value = m
        }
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
        _bands.value = Bands.defaults
        _loadChoices.value = emptyMap()
    }

    fun prefsString(key: String): String? = prefs.getString(key, null)
    fun putPrefsString(key: String, value: String?) = prefs.edit().apply { if (value == null) remove(key) else putString(key, value) }.apply()
}

/** Band targets live under "<exercise key>@band", apart from the weight target, so cable and band each keep their own. */
fun stateKey(exerciseKey: String, band: Boolean): String = if (band) "$exerciseKey@band" else exerciseKey

fun isBandKey(key: String): Boolean = key.endsWith("@band")
