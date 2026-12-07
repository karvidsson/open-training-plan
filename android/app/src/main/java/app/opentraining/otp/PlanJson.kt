package app.opentraining.otp

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

object PlanJson {
    val pretty = Json { prettyPrint = true; prettyPrintIndent = "  " }

    /**
     * The stored plan with the current working weight of each weighted exercise written
     * in, so an AI revising it starts from what the user actually lifts. Fields the app
     * does not know about are left exactly as they were.
     */
    fun withCurrentWeights(raw: JsonObject, weightFor: (exerciseId: String?, name: String) -> Double?): JsonObject {
        val sessions = (raw["sessions"] as JsonArray).map { s ->
            val so = s.jsonObject
            val exercises = (so["exercises"] as JsonArray).map { e ->
                val eo = e.jsonObject
                val id = (eo["exercise_id"] as? JsonPrimitive)?.content
                val name = eo["name"]!!.jsonPrimitive.content
                val w = weightFor(id, name)
                if (w == null) eo else JsonObject(eo + ("weight" to JsonPrimitive(w)))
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
