package app.opentraining.otp

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject

object PlanJson {
    val pretty = Json { prettyPrint = true; prettyPrintIndent = "  " }

    /** What an exported exercise gets from what the user does now. Null or empty: leave the field as it was. */
    data class Current(
        val weight: Double? = null,
        val load: String? = null,
        val loadOptions: List<String> = emptyList(),
        val band: String? = null,
    )

    /**
     * The stored plan with each exercise's current target written in, so an AI revising it
     * starts from what the user actually does: working weight, the load they picked (cable
     * or band, written with its options) and the level of their current band. [plan] is
     * [raw] parsed, exercise for exercise. Fields the app does not know about are left
     * exactly as they were.
     */
    fun withCurrent(raw: JsonObject, plan: Plan, current: (Exercise) -> Current): JsonObject {
        val sessions = (raw["sessions"] as JsonArray).mapIndexed { si, s ->
            val so = s.jsonObject
            val exercises = (so["exercises"] as JsonArray).mapIndexed { ei, e ->
                val eo = e.jsonObject
                val ex = plan.sessions.getOrNull(si)?.exercises?.getOrNull(ei) ?: return@mapIndexed eo
                val c = current(ex)
                val add = buildMap<String, JsonElement> {
                    c.weight?.let { put("weight", JsonPrimitive(it)) }
                    c.load?.let { put("load", JsonPrimitive(it)) }
                    if (c.loadOptions.isNotEmpty()) put("load_options", JsonArray(c.loadOptions.map { JsonPrimitive(it) }))
                    c.band?.let { put("band", JsonPrimitive(it)) }
                }
                if (add.isEmpty()) eo else JsonObject(eo + add)
            }
            JsonObject(so + ("exercises" to JsonArray(exercises)))
        }
        return JsonObject(raw + ("sessions" to JsonArray(sessions)))
    }

    fun document(plan: JsonObject): String = pretty.encodeToString(JsonObject.serializer(), buildJsonObject {
        put("otp", JsonPrimitive("1.0"))
        put("plan", plan)
    })
}
