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
        append(e.sets).append('×')
        if (e.durationS != null) append(e.durationS).append('s')
        else {
            append(e.reps)
            if (e.repsMax != null && e.repsMax != e.reps) append('-').append(e.repsMax)
        }
        if (e.perSide) append(" each side")
        if (e.weight != null) append(' ').append(formatWeight(e.weight)).append(' ').append(units)
    }
}

fun formatWeight(w: Double): String = if (w == Math.floor(w)) w.toLong().toString() else "%.1f".format(java.util.Locale.ROOT, w).trimEnd('0').trimEnd('.')
