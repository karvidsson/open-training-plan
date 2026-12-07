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
    /** A weight is expected (but may be unknown) for this exercise. */
    val isWeighted: Boolean
        get() = weight != null || weightExplicitNull ||
            progression?.type == "linear" || progression?.type == "double"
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
