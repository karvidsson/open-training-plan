package app.opentraining.otp

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject

/** Result of reading text that should contain an OTP 1.0 plan. */
sealed interface ImportResult {
    data class Ok(
        val plan: Plan,
        /** The plan object exactly as received, kept so exports round-trip untouched fields. */
        val raw: JsonObject,
        val warnings: List<String>,
    ) : ImportResult

    data class Invalid(val errors: List<String>) : ImportResult {
        /** A prompt the user pastes back into their AI; they never edit JSON themselves. */
        val fixPrompt: String
            get() = buildString {
                appendLine("The Open Training Plan JSON you gave me does not import. Problems:")
                errors.forEach { appendLine("- $it") }
                appendLine()
                appendLine("Rules: https://github.com/opentraining/open-training-plan/blob/main/spec/AI-GUIDE.md")
                append("Return the whole corrected plan as one JSON code block.")
            }
    }
}

object OtpParser {
    val json = Json { ignoreUnknownKeys = false; isLenient = false }

    private val fence = Regex("```[A-Za-z0-9_-]*[ \\t]*\\r?\\n?([\\s\\S]*?)```")

    /**
     * Pull the JSON object out of whatever text arrives: a fenced block in a chatty
     * reply, a bare object, or an object with prose around it.
     */
    fun extractJson(text: String): String? {
        val blocks = fence.findAll(text).map { it.groupValues[1].trim() }.filter { it.startsWith("{") }.toList()
        blocks.firstOrNull { it.contains("\"otp\"") }?.let { return it }
        blocks.firstOrNull()?.let { return it }
        val start = text.indexOf('{')
        val end = text.lastIndexOf('}')
        return if (start >= 0 && end > start) text.substring(start, end + 1) else null
    }

    fun parse(text: String): ImportResult {
        val body = extractJson(text)
            ?: return ImportResult.Invalid(listOf("No JSON object found. The reply must contain one ```json code block."))
        val element = try {
            json.parseToJsonElement(body)
        } catch (e: Exception) {
            // Chat apps sometimes turn straight quotes into curly ones on copy.
            val straightened = body.replace('“', '"').replace('”', '"')
            if (straightened != body) {
                try {
                    json.parseToJsonElement(straightened)
                } catch (_: Exception) {
                    return ImportResult.Invalid(listOf("The JSON is not valid: ${cleanMessage(e)}"))
                }
            } else {
                return ImportResult.Invalid(listOf("The JSON is not valid: ${cleanMessage(e)}"))
            }
        }
        val errors = mutableListOf<String>()
        val warnings = mutableListOf<String>()
        Validator(errors, warnings).document(element)
        if (errors.isNotEmpty()) return ImportResult.Invalid(errors)
        val doc = try {
            json.decodeFromJsonElement(OtpDocument.serializer(), element)
        } catch (e: Exception) {
            return ImportResult.Invalid(listOf("The plan could not be read: ${cleanMessage(e)}"))
        }
        val rawPlan = element.jsonObject["plan"]!!.jsonObject
        return ImportResult.Ok(markExplicitNullWeights(doc.plan, rawPlan), rawPlan, warnings)
    }

    private fun markExplicitNullWeights(plan: Plan, raw: JsonObject): Plan {
        val rawSessions = raw["sessions"] as JsonArray
        return plan.copy(sessions = plan.sessions.mapIndexed { si, s ->
            val rawEx = (rawSessions[si] as JsonObject)["exercises"] as JsonArray
            s.copy(exercises = s.exercises.mapIndexed { ei, e ->
                val w = (rawEx[ei] as JsonObject)["weight"]
                if (w is JsonNull) e.copy(weightExplicitNull = true) else e
            })
        })
    }

    private fun cleanMessage(e: Exception): String =
        (e.message ?: e.javaClass.simpleName).lineSequence().first().take(240)
}

/** Hand-written check of spec/schema/otp-v1.schema.json with messages a person (or an AI) can act on. */
private class Validator(val errors: MutableList<String>, val warnings: MutableList<String>) {
    private val idPattern = Regex("^([a-z0-9_]+(\\.[a-z0-9_]+)*|custom:[a-z0-9_.-]+)$")

    fun document(el: JsonElement) {
        val o = el as? JsonObject ?: return err("The top level must be a JSON object like {\"otp\": \"1.0\", \"plan\": {...}}.")
        allowed(o, setOf("otp", "plan"), "top level")
        val otp = o["otp"]
        if (otp == null) err("Missing \"otp\": \"1.0\" at the top level.")
        else if (otp !is JsonPrimitive || !otp.isString || otp.content != "1.0") err("\"otp\" must be the string \"1.0\".")
        val plan = o["plan"] ?: return err("Missing \"plan\" at the top level.")
        plan(plan)
    }

    private fun plan(el: JsonElement) {
        val w = "plan"
        val o = el as? JsonObject ?: return err("$w must be an object.")
        allowed(o, setOf("id", "version", "based_on", "name", "goal", "units", "weeks", "schedule", "sessions",
            "changes", "created_by", "disclaimer", "notes"), w)
        string(o, "id", w, required = true, nonEmpty = true)
        val version = int(o, "version", w, required = true, min = 1)
        string(o, "name", w, required = true, nonEmpty = true)
        string(o, "goal", w)
        string(o, "created_by", w)
        string(o, "disclaimer", w)
        string(o, "notes", w)
        int(o, "weeks", w, min = 1)
        when (val u = o["units"]) {
            null -> err("$w: missing \"units\" (\"kg\" or \"lb\").")
            else -> if (u !is JsonPrimitive || !u.isString || u.content !in setOf("kg", "lb")) err("$w: \"units\" must be \"kg\" or \"lb\".")
        }
        val basedOn = o["based_on"]
        if (basedOn != null && basedOn !is JsonNull) {
            val b = basedOn as? JsonObject
            if (b == null) err("$w: \"based_on\" must be null or {\"id\", \"version\"}.")
            else {
                allowed(b, setOf("id", "version"), "$w.based_on")
                string(b, "id", "$w.based_on", required = true)
                int(b, "version", "$w.based_on", required = true, min = 1)
            }
        }
        val keys = mutableListOf<String>()
        when (val s = o["sessions"]) {
            null -> err("$w: missing \"sessions\".")
            !is JsonArray -> err("$w: \"sessions\" must be a list.")
            else -> {
                if (s.isEmpty()) err("$w: \"sessions\" needs at least one session.")
                s.forEachIndexed { i, se -> session(se, i)?.let { keys += it } }
            }
        }
        keys.groupBy { it }.filter { it.value.size > 1 }.keys.forEach { err("Session key \"$it\" is used by more than one session.") }
        when (val sch = o["schedule"]) {
            null -> {}
            !is JsonArray -> err("$w: \"schedule\" must be a list of session keys or \"rest\".")
            else -> {
                sch.forEachIndexed { i, d ->
                    val day = (d as? JsonPrimitive)?.takeIf { it.isString }?.content
                    if (day == null) err("$w: schedule day ${i + 1} must be a string.")
                    else if (day != "rest" && keys.isNotEmpty() && day !in keys)
                        err("Schedule day ${i + 1} is \"$day\", but no session has that key (use one of ${keys.joinToString()} or \"rest\").")
                }
                if (sch.size != 7) warnings += "The schedule has ${sch.size} days, not 7; it is read as a repeating cycle."
            }
        }
        when (val ch = o["changes"]) {
            null -> {}
            !is JsonArray -> err("$w: \"changes\" must be a list.")
            else -> ch.forEachIndexed { i, c -> change(c, "change ${i + 1}") }
        }
        if (version != null && version > 1 && (o["changes"] as? JsonArray).isNullOrEmpty())
            warnings += "Version $version has no \"changes\" list, so the reasons for this revision are unknown."
    }

    private fun session(el: JsonElement, index: Int): String? {
        val o = el as? JsonObject ?: run { err("Session ${index + 1} must be an object."); return null }
        val key = (o["key"] as? JsonPrimitive)?.takeIf { it.isString }?.content
        val w = "session ${key ?: index + 1}"
        allowed(o, setOf("key", "name", "warmup", "exercises", "cooldown", "notes"), w)
        string(o, "key", w, required = true, nonEmpty = true)
        string(o, "name", w, required = true, nonEmpty = true)
        string(o, "notes", w)
        for (block in listOf("warmup", "cooldown")) {
            when (val b = o[block]) {
                null -> {}
                !is JsonArray -> err("$w: \"$block\" must be a list.")
                else -> b.forEachIndexed { i, it -> item(it, "$w $block", i) }
            }
        }
        when (val ex = o["exercises"]) {
            null -> err("$w: missing \"exercises\".")
            !is JsonArray -> err("$w: \"exercises\" must be a list.")
            else -> {
                if (ex.isEmpty()) err("$w: \"exercises\" needs at least one exercise.")
                ex.forEachIndexed { i, it -> exercise(it, w, i) }
            }
        }
        return key
    }

    private fun item(el: JsonElement, block: String, index: Int) {
        val o = el as? JsonObject ?: return err("$block item ${index + 1} must be an object.")
        val w = label(o, block, "$block item ${index + 1}")
        allowed(o, setOf("exercise_id", "name", "duration_s", "sets", "reps", "per_side", "video", "notes"), w)
        exerciseId(o, w)
        string(o, "name", w, required = true, nonEmpty = true)
        int(o, "duration_s", w, min = 1)
        int(o, "sets", w, min = 1)
        int(o, "reps", w, min = 1)
        bool(o, "per_side", w)
        string(o, "notes", w)
        o["video"]?.let { video(it, w) }
    }

    private fun exercise(el: JsonElement, sessionWhere: String, index: Int) {
        val o = el as? JsonObject ?: return err("$sessionWhere exercise ${index + 1} must be an object.")
        val w = label(o, sessionWhere, "$sessionWhere exercise ${index + 1}")
        allowed(o, setOf("exercise_id", "name", "sets", "reps", "reps_max", "duration_s", "weight", "bodyweight", "load", "load_options", "band",
            "per_side", "rest_s", "rpe", "tempo", "progression", "video", "notes"), w)
        exerciseId(o, w)
        string(o, "name", w, required = true, nonEmpty = true)
        int(o, "sets", w, required = true, min = 1)
        val reps = int(o, "reps", w, required = true, min = 1)
        val max = int(o, "reps_max", w, min = 1)
        if (reps != null && max != null && max < reps) err("$w: \"reps_max\" ($max) is below \"reps\" ($reps).")
        int(o, "duration_s", w, min = 1)
        int(o, "rest_s", w, min = 0)
        string(o, "tempo", w)
        string(o, "notes", w)
        bool(o, "per_side", w)
        o["weight"]?.let { if (it !is JsonNull) number(it, "weight", w, min = 0.0) }
        if (o["bodyweight"] != null && o["bodyweight"] !is JsonNull) bool(o, "bodyweight", w)
        loads(o, w)
        o["rpe"]?.let { number(it, "rpe", w, min = 1.0, max = 10.0) }
        o["progression"]?.let { progression(it, w) }
        o["video"]?.let { video(it, w) }
    }

    /** "load", "load_options" and "band": known values only; a load outside its options is ignored with a warning. */
    private fun loads(o: JsonObject, w: String) {
        val loadNames = Load.ids.joinToString { "\"$it\"" }
        val load = string(o, "load", w)
        if (load != null && Load.of(load) == null) err("$w: \"load\" must be one of $loadNames.")
        val options = when (val opts = o["load_options"]) {
            null -> emptyList()
            !is JsonArray -> { err("$w: \"load_options\" must be a list such as [\"stack\", \"band\"]."); emptyList() }
            else -> opts.mapNotNull { v ->
                val id = (v as? JsonPrimitive)?.takeIf { it.isString }?.content
                if (id == null || Load.of(id) == null) { err("$w: \"load_options\" may only contain $loadNames."); null } else id
            }.also {
                if (opts.size < 2) err("$w: \"load_options\" needs at least two ways, e.g. [\"stack\", \"band\"]; for one way use \"load\".")
                if (it.distinct().size != it.size) err("$w: \"load_options\" lists the same load twice.")
            }
        }
        if (load != null && Load.of(load) != null && options.isNotEmpty() && load !in options)
            warnings += "$w: \"load\" is \"$load\" but \"load_options\" are ${options.joinToString()}; using ${options.first()}."
        val band = string(o, "band", w)
        if (band != null && band !in BandLevel.all) err("$w: \"band\" must be one of ${BandLevel.all.joinToString { "\"$it\"" }} (a level, not a colour).")
        val usesBand = load == "band" || "band" in options
        if (load == "band" && options.isEmpty() && o["weight"].let { it != null && it !is JsonNull })
            warnings += "$w: a band exercise has no weight, so \"weight\" is ignored; the band level is in \"band\"."
        if (band != null && load != null && !usesBand) warnings += "$w: \"band\" is ignored because the exercise is not done with a band (set \"load\": \"band\")."
    }

    private fun progression(el: JsonElement, w: String) {
        val o = el as? JsonObject ?: return err("$w: \"progression\" must be an object.")
        val type = (o["type"] as? JsonPrimitive)?.takeIf { it.isString }?.content
        when (type) {
            "linear" -> {
                allowed(o, setOf("type", "add", "deload_after", "deload_pct"), "$w progression")
                requirePositive(o, "add", w)
                int(o, "deload_after", "$w progression", min = 1)
                o["deload_pct"]?.let { number(it, "deload_pct", "$w progression", exclusiveMin = 0.0, max = 50.0) }
            }
            "double" -> {
                allowed(o, setOf("type", "add"), "$w progression")
                requirePositive(o, "add", w)
            }
            "none" -> allowed(o, setOf("type"), "$w progression")
            null -> err("$w: \"progression\" needs a \"type\" of \"linear\", \"double\" or \"none\".")
            else -> err("$w: progression type \"$type\" is unknown; use \"linear\", \"double\" or \"none\".")
        }
    }

    private fun requirePositive(o: JsonObject, key: String, w: String) {
        val v = o[key] ?: return err("$w: progression needs \"$key\" (the weight added each step).")
        number(v, key, "$w progression", exclusiveMin = 0.0)
    }

    private fun video(el: JsonElement, w: String) {
        val o = el as? JsonObject ?: return err("$w: \"video\" must be an object with a \"url\".")
        allowed(o, setOf("url", "start_s", "moments"), "$w video")
        val url = string(o, "url", "$w video", required = true)
        if (url != null && !Regex("^[a-zA-Z][a-zA-Z0-9+.-]*://\\S+$").matches(url)) err("$w: video url \"$url\" is not a full link.")
        int(o, "start_s", "$w video", min = 0)
        when (val m = o["moments"]) {
            null -> {}
            !is JsonArray -> err("$w: video \"moments\" must be a list.")
            else -> m.forEachIndexed { i, me ->
                val mo = me as? JsonObject ?: return@forEachIndexed err("$w: video moment ${i + 1} must be an object.")
                allowed(mo, setOf("label", "at_s"), "$w video moment ${i + 1}")
                string(mo, "label", "$w video moment ${i + 1}", required = true)
                int(mo, "at_s", "$w video moment ${i + 1}", required = true, min = 0)
            }
        }
    }

    private fun change(el: JsonElement, w: String) {
        val o = el as? JsonObject ?: return err("$w must be an object.")
        allowed(o, setOf("type", "target", "reason"), w)
        val t = string(o, "type", w, required = true)
        if (t != null && t !in setOf("added", "removed", "changed")) err("$w: \"type\" must be \"added\", \"removed\" or \"changed\".")
        string(o, "target", w, required = true)
        string(o, "reason", w, required = true, nonEmpty = true)
    }

    private fun exerciseId(o: JsonObject, w: String) {
        val id = string(o, "exercise_id", w) ?: return
        if (!idPattern.matches(id)) err("$w: exercise_id \"$id\" is not a catalogue id or custom:<slug> (lowercase, dots, underscores).")
    }

    // --- primitives ---------------------------------------------------------

    private fun label(o: JsonObject, prefix: String, fallback: String): String {
        val name = (o["name"] as? JsonPrimitive)?.takeIf { it.isString }?.content
        return if (name.isNullOrBlank()) fallback else "$prefix, \"$name\""
    }

    private fun allowed(o: JsonObject, keys: Set<String>, w: String) {
        (o.keys - keys).forEach { err("$w: unknown field \"$it\" (not in OTP 1.0).") }
    }

    private fun string(o: JsonObject, key: String, w: String, required: Boolean = false, nonEmpty: Boolean = false): String? {
        val v = o[key]
        if (v == null) { if (required) err("$w: missing \"$key\"."); return null }
        if (v !is JsonPrimitive || !v.isString) { err("$w: \"$key\" must be text."); return null }
        if (nonEmpty && v.content.isBlank()) err("$w: \"$key\" is empty.")
        return v.content
    }

    private fun int(o: JsonObject, key: String, w: String, required: Boolean = false, min: Int? = null): Int? {
        val v = o[key]
        if (v == null) { if (required) err("$w: missing \"$key\"."); return null }
        val d = (v as? JsonPrimitive)?.takeIf { !it.isString }?.doubleOrNull
        if (d == null || d != Math.floor(d) || d.isInfinite()) { err("$w: \"$key\" must be a whole number."); return null }
        if (min != null && d < min) err("$w: \"$key\" must be at least $min.")
        return d.toInt()
    }

    private fun number(v: JsonElement, key: String, w: String, min: Double? = null, max: Double? = null, exclusiveMin: Double? = null) {
        val d = (v as? JsonPrimitive)?.takeIf { !it.isString }?.doubleOrNull
        if (d == null) return err("$w: \"$key\" must be a number.")
        if (min != null && d < min) err("$w: \"$key\" must be at least ${fmt(min)}.")
        if (exclusiveMin != null && d <= exclusiveMin) err("$w: \"$key\" must be above ${fmt(exclusiveMin)}.")
        if (max != null && d > max) err("$w: \"$key\" must be at most ${fmt(max)}.")
    }

    private fun bool(o: JsonObject, key: String, w: String) {
        val v = o[key] ?: return
        if ((v as? JsonPrimitive)?.takeIf { !it.isString }?.booleanOrNull == null) err("$w: \"$key\" must be true or false.")
    }

    private fun fmt(d: Double) = if (d == Math.floor(d)) d.toLong().toString() else d.toString()

    private fun err(msg: String) { errors += msg }
}
