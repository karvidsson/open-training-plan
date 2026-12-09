package app.opentraining.otp

/** One line of the difference between two versions of a plan, as the app computes it. */
data class DiffLine(val type: String, val target: String, val detail: String? = null)

object PlanDiff {
    fun diff(old: Plan, new: Plan): List<DiffLine> {
        val out = mutableListOf<DiffLine>()
        val oldS = old.sessions.associateBy { it.key }
        val newS = new.sessions.associateBy { it.key }
        for (k in oldS.keys - newS.keys) out += DiffLine("removed", "session $k: ${oldS[k]!!.name}")
        for (k in newS.keys - oldS.keys) out += DiffLine("added", "session $k: ${newS[k]!!.name}")
        for (k in oldS.keys intersect newS.keys) {
            val a = oldS[k]!!.exercises.associateBy { exerciseKey(it) }
            val b = newS[k]!!.exercises.associateBy { exerciseKey(it) }
            for (e in a.keys - b.keys) out += DiffLine("removed", "session $k: ${a[e]!!.name}")
            for (e in b.keys - a.keys) out += DiffLine("added", "session $k: ${b[e]!!.name}", prescription(b[e]!!, new.units))
            for (e in a.keys intersect b.keys) {
                val pa = prescription(a[e]!!, old.units)
                val pb = prescription(b[e]!!, new.units)
                if (pa != pb) out += DiffLine("changed", "session $k: ${b[e]!!.name}", "$pa -> $pb")
            }
        }
        if (old.schedule != new.schedule) out += DiffLine("changed", "schedule", "${old.schedule.joinToString(" ")} -> ${new.schedule.joinToString(" ")}")
        return out
    }

    private fun exerciseKey(e: Exercise) = e.exerciseId ?: Catalogue.slug(e.name)

    fun prescription(e: Exercise, units: String): String = buildString {
        append(e.sets).append(" × ")
        if (e.durationS != null) append(e.durationS).append(" s")
        else {
            append(e.reps)
            if (e.repsMax != null && e.repsMax != e.reps) append('–').append(e.repsMax)
        }
        if (e.perSide) append(" each side")
        if (e.isBand) append(" · ").append(e.band ?: "").append(if (e.band != null) " band" else "band")
        else if (e.weight != null) append(" · ").append(formatWeight(e.weight)).append(' ').append(units)
        if (e.options.isNotEmpty()) append(" · ").append(e.options.joinToString(" or ") { it.id })
    }
}

fun formatWeight(w: Double): String = if (w == Math.floor(w)) w.toLong().toString() else "%.2f".format(java.util.Locale.ROOT, w).trimEnd('0').trimEnd('.')

/** One exercise-level change in a revision, with the AI's reason when it gave one. */
data class ExChange(val type: String, val name: String, val before: String?, val after: String?, val reason: String?)

/** A session's changes; an empty list means the session is unchanged. */
data class SessionChanges(val key: String, val name: String, val changes: List<ExChange>)

object RevisionDiff {
    /** Changes grouped by session, in the new plan's order, removed sessions last. */
    fun grouped(old: Plan, new: Plan): List<SessionChanges> {
        val oldS = old.sessions.associateBy { it.key }
        fun reason(name: String) = new.changes.firstOrNull { it.target.contains(name, ignoreCase = true) }?.reason
        val out = new.sessions.map { s ->
            val o = oldS[s.key] ?: return@map SessionChanges(s.key, s.name,
                listOf(ExChange("added", "Whole session", null, "${s.exercises.size} exercises", reason(s.name))))
            val a = o.exercises.associateBy { key(it) }
            val b = s.exercises.associateBy { key(it) }
            val ch = mutableListOf<ExChange>()
            for (e in a.keys - b.keys) ch += ExChange("removed", a[e]!!.name, PlanDiff.prescription(a[e]!!, old.units), null, reason(a[e]!!.name))
            for (e in b.keys - a.keys) ch += ExChange("added", b[e]!!.name, null, PlanDiff.prescription(b[e]!!, new.units), reason(b[e]!!.name))
            for (e in a.keys intersect b.keys) {
                val pa = PlanDiff.prescription(a[e]!!, old.units)
                val pb = PlanDiff.prescription(b[e]!!, new.units)
                if (pa != pb) ch += ExChange("changed", b[e]!!.name, pa, pb, reason(b[e]!!.name))
            }
            SessionChanges(s.key, s.name, ch)
        }
        val removed = old.sessions.filter { o -> new.sessions.none { it.key == o.key } }
            .map { SessionChanges(it.key, it.name, listOf(ExChange("removed", "Whole session", null, null, reason(it.name)))) }
        return out + removed
    }

    private fun key(e: Exercise) = e.exerciseId ?: Catalogue.slug(e.name)
}

/** A validator message in plain words: where, and what to do about it. */
data class PlainError(val where: String, val what: String)

object PlainErrors {
    private val located = Regex("^(session|warmup|cooldown) ([^,:]+?)(?:, \"([^\"]*)\")?(?: exercise (\\d+))?: (.*)$")

    fun of(raw: String): PlainError {
        val m = located.find(raw)
        val where: String
        val rest: String
        if (m != null) {
            val key = m.groupValues[2].trim()
            val day = Regex("(?i)^day[-_ ]?(\\d+)$").find(key)?.groupValues?.get(1)?.let { "Day $it" } ?: "Session $key"
            val name = m.groupValues[3].ifBlank { m.groupValues[4].takeIf { it.isNotBlank() }?.let { "exercise $it" } ?: "" }
            where = if (name.isBlank()) day else "$day · $name"
            rest = m.groupValues[5]
        } else if (raw.startsWith("Schedule day") || raw.startsWith("plan: \"schedule\"")) {
            return PlainError("Schedule", Regex("is \"([^\"]+)\"").find(raw)?.groupValues?.get(1)
                ?.let { "Mentions \"$it\", but no session has that key." } ?: raw.substringAfter(": "))
        } else if (raw.startsWith("plan:")) {
            where = "Plan"; rest = raw.removePrefix("plan:").trim()
        } else if (raw.startsWith("No JSON")) {
            return PlainError("No plan in the reply", "The reply has no plan block. Ask your AI for the plan as one JSON code block.")
        } else if (raw.startsWith("The JSON is not valid")) {
            return PlainError("The plan is cut off or garbled", "Often the reply was too long and stopped early. Ask for the whole plan again.")
        } else return PlainError("Plan", raw)
        val missing = Regex("^missing \"([a-z_]+)\"").find(rest)?.groupValues?.get(1)
        val what = when (missing) {
            "reps" -> "No reps given. Every exercise needs reps or a time."
            "sets" -> "No number of sets given."
            "name" -> "It has no name."
            "exercises" -> "It has no exercises."
            "units" -> "It doesn't say kg or lb."
            "sessions" -> "It has no sessions."
            null -> when {
                rest.contains("unknown field") -> "Has a field the format doesn't know: ${Regex("\"([^\"]+)\"").find(rest)?.value ?: ""}."
                rest.contains("whole number") -> "${Regex("\"([^\"]+)\"").find(rest)?.groupValues?.get(1) ?: "A number"} should be a whole number."
                else -> rest.replaceFirstChar { it.uppercase() }
            }
            else -> "\"$missing\" is missing."
        }
        return PlainError(where, what)
    }
}
