package app.opentraining.otp

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

/** Open Training Plan 1.0, as defined by spec/schema/otp-v1.schema.json. */
@Serializable
data class OtpDocument(val otp: String, val plan: Plan)

@Serializable
data class Plan(
    val id: String,
    val version: Int,
    @SerialName("based_on") val basedOn: PlanRef? = null,
    val name: String,
    val goal: String? = null,
    val units: String,
    val weeks: Int? = null,
    val schedule: List<String> = emptyList(),
    val sessions: List<Session>,
    val changes: List<Change> = emptyList(),
    @SerialName("created_by") val createdBy: String? = null,
    val disclaimer: String? = null,
    val notes: String? = null,
) {
    fun session(key: String): Session? = sessions.firstOrNull { it.key == key }
}

@Serializable
data class PlanRef(val id: String, val version: Int)

@Serializable
data class Session(
    val key: String,
    val name: String,
    val warmup: List<Item> = emptyList(),
    val exercises: List<Exercise>,
    val cooldown: List<Item> = emptyList(),
    val notes: String? = null,
)

@Serializable
data class Item(
    @SerialName("exercise_id") val exerciseId: String? = null,
    val name: String,
    @SerialName("duration_s") val durationS: Int? = null,
    val sets: Int? = null,
    val reps: Int? = null,
    @SerialName("per_side") val perSide: Boolean = false,
    val video: Video? = null,
    val notes: String? = null,
)

@Serializable
data class Exercise(
    @SerialName("exercise_id") val exerciseId: String? = null,
    val name: String,
    val sets: Int,
    val reps: Int,
    @SerialName("reps_max") val repsMax: Int? = null,
    @SerialName("duration_s") val durationS: Int? = null,
    val weight: Double? = null,
    /** True: done with body weight (any "weight" is extra load, e.g. a weighted pull-up). */
    val bodyweight: Boolean? = null,
    /** "free", "stack", "bodyweight" or "band"; null means infer it. With [loadOptions], the way it is done now. */
    val load: String? = null,
    /** Ways the user can switch between, e.g. ["stack", "band"] for a Pallof press. */
    @SerialName("load_options") val loadOptions: List<String> = emptyList(),
    /** Suggested band level ("light", "medium", "heavy", "x-heavy") when done with a band. */
    val band: String? = null,
    @SerialName("per_side") val perSide: Boolean = false,
    @SerialName("rest_s") val restS: Int? = null,
    val rpe: Double? = null,
    val tempo: String? = null,
    val progression: Progression? = null,
    val video: Video? = null,
    val notes: String? = null,
    /** True when the JSON said `"weight": null`: the AI did not know, so the app asks. */
    @Transient val weightExplicitNull: Boolean = false,
) {
    /**
     * Done with body weight and no extra load: the plan says so, or (when it says nothing
     * and gives no weight) the exercise is a known bodyweight movement.
     */
    val isBodyweight: Boolean
        get() = when {
            mode == Load.BODYWEIGHT -> weight == null
            mode != null || bodyweight == false -> false
            else -> weight == null && Bodyweight.looksLike(exerciseId, name)
        }

    /** Loaded from a pin-selected weight stack (cable, machine): weights come in the stack's steps. */
    val isStack: Boolean
        get() = when (mode) {
            Load.STACK -> true
            null -> !isBodyweight && Stack.looksLike(exerciseId, name)
            else -> false
        }

    /** Done with a resistance band: the target is a band, never a weight. */
    val isBand: Boolean get() = effectiveLoad == Load.BAND

    /** A weight is expected (but may be unknown) for this exercise. */
    val isWeighted: Boolean
        get() = !isBodyweight && !isBand && (weight != null || weightExplicitNull ||
            progression?.type == "linear" || progression?.type == "double")

    /** The load the plan states: "load", else the first of the load options, else "bodyweight": true. Null: not stated. */
    private val mode: Load?
        get() = Load.of(load)?.takeIf { loadOptions.isEmpty() || it.id in loadOptions }
            ?: allOptions.firstNotNullOfOrNull { Load.of(it) }
            ?: if (bodyweight == true) Load.BODYWEIGHT else null

    /** The plan's load_options, or the catalogue's when the plan says nothing about the load. */
    private val allOptions: List<String>
        get() = loadOptions.ifEmpty { if (load == null && bodyweight == null) Band.catalogueOptions[exerciseId].orEmpty() else emptyList() }

    /** How the exercise is loaded: stated, or inferred from the name and catalogue (bodyweight, stack, band, else free). */
    val effectiveLoad: Load
        get() = mode ?: when {
            isBodyweight -> Load.BODYWEIGHT
            isStack -> Load.STACK
            weight == null && Band.looksLike(exerciseId, name) -> Load.BAND
            else -> Load.FREE
        }

    /** The ways the user can switch between, valid ones only; empty when there is no choice. */
    val options: List<Load> get() = allOptions.mapNotNull { Load.of(it) }.distinct().takeIf { it.size > 1 } ?: emptyList()

    /**
     * This exercise done the way the user picked ([choice], when the plan offers it), with the
     * load spelled out so every later check (band, stack, bodyweight) agrees with it.
     */
    fun using(choice: String?): Exercise {
        val l = Load.of(choice)?.takeIf { it in options } ?: return this
        return if (l == effectiveLoad) this else copy(load = l.id, loadOptions = options.map { it.id })
    }
}

/** How an exercise is loaded (OTP "load"). */
enum class Load(val id: String) {
    FREE("free"), STACK("stack"), BODYWEIGHT("bodyweight"), BAND("band");

    companion object {
        fun of(id: String?): Load? = entries.firstOrNull { it.id == id }
        val ids = entries.map { it.id }
    }
}

/** Band levels an AI can name. The AI never knows the user's colours; apps map levels onto the user's bands by position. */
object BandLevel {
    val all = listOf("light", "medium", "heavy", "x-heavy")

    /** Position in a list of [count] bands (light to heavy) for a level; unknown levels count as light. */
    fun position(level: String?, count: Int): Int {
        if (count <= 0) return 0
        val i = all.indexOf(level).coerceAtLeast(0)
        return Math.round(i * (count - 1) / 3.0).toInt().coerceIn(0, count - 1)
    }

    /** The level a band at [position] in a list of [count] bands stands for. */
    fun of(position: Int, count: Int): String {
        if (count <= 1) return all.first()
        return all[Math.floor(position * 3.0 / (count - 1) + 0.5).toInt().coerceIn(0, 3)]
    }
}

/** Recognises bodyweight movements so the app never asks "what weight?" for a push-up. */
object Bodyweight {
    /** Catalogue ids marked "bodyweight": true in spec/catalogue/exercises.json. */
    val ids = setOf("push_up", "pull_up", "chin_up", "dip", "plank", "plank.side", "dead_bug", "box_jump")

    private val words = Regex(
        "\\b(push[ -]?ups?|press[ -]?ups?|pull[ -]?ups?|chin[ -]?ups?|dips?|planks?|dead[ -]?bugs?|bird[ -]?dogs?|" +
            "burpees?|sit[ -]?ups?|crunch(es)?|mountain climbers?|hollow (body|hold|rock)s?|superman|" +
            "air squats?|bodyweight|body weight|jumping jacks?|(box|broad|squat|tuck) jumps?|bear crawls?|" +
            "glute bridges?|wall sits?|inchworms?|leg raises?|v[ -]?ups?|flutter kicks?|copenhagen)\\b",
        RegexOption.IGNORE_CASE,
    )

    /** Equipment words that mean the movement is loaded even if its name sounds bodyweight. */
    private val loaded = Regex("\\b(barbell|dumbbell|kettlebell|cable|machine|weighted|band|banded|med ?ball|landmine|smith|sled)\\b", RegexOption.IGNORE_CASE)

    fun looksLike(exerciseId: String?, name: String): Boolean {
        if (exerciseId != null && exerciseId in ids) return true
        if (exerciseId != null && !exerciseId.startsWith("custom:")) return false
        return words.containsMatchIn(name) && !loaded.containsMatchIn(name)
    }
}

/** Recognises stack-loaded movements (cables, selectorized machines), whose weights come in fixed steps. */
object Stack {
    /** Catalogue ids in spec/catalogue/exercises.json that are done on a cable or machine stack. */
    val ids = setOf("cable.rotation.press", "woodchop.cable", "lat_pulldown", "row.cable.seated", "face_pull", "pallof_press", "leg_press")

    private val words = Regex(
        "\\b(cables?|machines?|pull[ -]?downs?|pec[ -]?decks?|leg extensions?|leg curls?|stack|selectori[sz]ed)\\b",
        RegexOption.IGNORE_CASE,
    )

    /** Loaded with plates or free weights even if the name says "machine". */
    private val free = Regex("\\b(smith|plate[ -]?loaded|barbell|dumbbell|kettlebell)\\b", RegexOption.IGNORE_CASE)

    fun looksLike(exerciseId: String?, name: String): Boolean {
        if (exerciseId != null && exerciseId in ids) return true
        return words.containsMatchIn(name) && !free.containsMatchIn(name)
    }

    /** Steps the user can pick, in the plan's units. */
    fun choices(units: String): List<Double> =
        if (units == "lb") listOf(1.0, 2.5, 5.0, 10.0) else listOf(1.0, 1.25, 2.0, 2.5, 3.0, 4.0, 5.0, 10.0)

    /** The global "Cable & machine steps" default before the user picks one. */
    fun defaultStep(units: String): Double = if (units == "lb") 10.0 else 5.0
}

/** Resistance bands: catalogue entries done with a band, and names that say so. */
object Band {
    /** Catalogue ids marked "load": "band" in spec/catalogue/exercises.json. */
    val ids = setOf("band.pull_apart")

    /** "load_options" from spec/catalogue/exercises.json, used when a plan says nothing about the load. */
    val catalogueOptions = mapOf(
        "pallof_press" to listOf("stack", "band"),
        "face_pull" to listOf("stack", "band"),
        "woodchop.cable" to listOf("stack", "band"),
        "cable.rotation.press" to listOf("stack", "band"),
        "row.cable.seated" to listOf("stack", "band"),
    )

    private val words = Regex("\\b(bands?|banded|theraband)\\b", RegexOption.IGNORE_CASE)
    private val other = Regex("\\b(barbell|dumbbell|kettlebell|cable|machine|stack|smith|landmine)\\b", RegexOption.IGNORE_CASE)

    fun looksLike(exerciseId: String?, name: String): Boolean {
        if (exerciseId != null && exerciseId in ids) return true
        if (exerciseId != null && !exerciseId.startsWith("custom:")) return false
        return words.containsMatchIn(name) && !other.containsMatchIn(name)
    }
}

@Serializable
data class Progression(
    val type: String,
    val add: Double? = null,
    @SerialName("deload_after") val deloadAfter: Int? = null,
    @SerialName("deload_pct") val deloadPct: Double? = null,
)

@Serializable
data class Video(
    val url: String,
    @SerialName("start_s") val startS: Int? = null,
    val moments: List<Moment> = emptyList(),
)

@Serializable
data class Moment(val label: String, @SerialName("at_s") val atS: Int)

@Serializable
data class Change(val type: String, val target: String, val reason: String)
