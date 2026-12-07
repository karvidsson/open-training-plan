package app.opentraining.training

/** Pure scheduling and workout-flow rules, kept free of Android so they are unit-tested. */
object Schedule {
    const val STALE_MS = 6L * 3600 * 1000

    /**
     * A sensible spread of [n] training days over a Monday-first week (0 = Monday):
     * rest days fall between sessions where possible, and the weekend stays light.
     */
    fun defaultDays(n: Int): List<Int> = when (n.coerceIn(1, 7)) {
        1 -> listOf(0)
        2 -> listOf(0, 3)
        3 -> listOf(0, 2, 4)
        4 -> listOf(0, 1, 3, 4)
        5 -> listOf(0, 1, 2, 4, 5)
        6 -> listOf(0, 1, 2, 3, 4, 5)
        else -> (0..6).toList()
    }

    fun parseDays(s: String?): List<Int>? =
        s?.split(',')?.mapNotNull { it.trim().toIntOrNull() }?.filter { it in 0..6 }?.distinct()?.sorted()?.takeIf { it.isNotEmpty() }

    fun formatDays(days: Collection<Int>): String = days.sorted().joinToString(",")

    private val short = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
    fun dayNames(days: Collection<Int>): String = days.sorted().joinToString(" · ") { short[it] }

    /** A workout started more than six hours ago was almost certainly left running. */
    fun isStale(startedAt: Long, now: Long): Boolean = now - startedAt > STALE_MS

    /**
     * The session planned for each weekday (0 = Monday) from today onwards, or null for rest.
     *  - A 7-day schedule maps straight onto the week.
     *  - A schedule of another length repeats as a cycle counted from the first import.
     *  - No schedule but chosen training days: each training day takes the next session in
     *    plan order, continuing from the last one done ("your schedule moves along").
     *  - Neither: null for every day (Today then offers the next session every day).
     */
    fun week(
        sessionKeys: List<String>,
        schedule: List<String>,
        days: List<Int>?,
        today: Int,
        daysSinceStart: Int,
        lastKey: String?,
        doneToday: Boolean,
    ): List<String?> {
        if (schedule.size == 7) return schedule.map { it.takeIf { k -> k != "rest" } }
        if (schedule.isNotEmpty()) return (0..6).map { d -> schedule[(daysSinceStart + d - today).mod(schedule.size)].takeIf { it != "rest" } }
        if (days == null || sessionKeys.isEmpty()) return List(7) { null }
        val out = arrayOfNulls<String>(7)
        var next = lastKey?.let { sessionKeys.indexOf(it) }?.takeIf { it >= 0 }?.let { (it + 1) % sessionKeys.size } ?: 0
        if (doneToday && today in days) out[today] = lastKey
        for (off in (if (doneToday) 1 else 0)..6) {
            val d = (today + off) % 7
            if (d in days) { out[d] = sessionKeys[next]; next = (next + 1) % sessionKeys.size }
        }
        return out.toList()
    }
}

/** Where the next set is: exercise and set index in the draft. */
data class SetRef(val exercise: Int, val set: Int)

/** A rest to run after a logged set, and the set it leads to. */
data class RestPlan(val seconds: Int, val next: SetRef)

/** The first set not yet done, starting with exercise [from], then later exercises, then earlier ones. */
fun nextSet(d: WorkoutDraft, from: Int): SetRef? {
    val order = (from until d.exercises.size) + (0 until from.coerceAtMost(d.exercises.size))
    for (ei in order) {
        val si = d.exercises[ei].sets.indexOfFirst { it.reps == null }
        if (si >= 0) return SetRef(ei, si)
    }
    return null
}

/**
 * Rest after a set of exercise [ei]: between sets and between exercises, never after the
 * session's final set (then the next step is Finish). [restS] is the plan's rest for the
 * exercise; without one the user's default applies. Zero means no rest.
 */
fun restAfter(d: WorkoutDraft, ei: Int, restS: Int?, defaultS: Int): RestPlan? {
    val next = nextSet(d, ei) ?: return null
    val s = restS ?: defaultS
    return if (s > 0) RestPlan(s, next) else null
}

/** What the rest timer says comes next, or null when no set is left anywhere in the session. */
internal fun restLabel(d: WorkoutDraft, ei: Int, name: String): String? {
    val n = nextSet(d, ei) ?: return null
    return if (n.exercise == ei) "next: $name set ${n.set + 1}" else "next: ${d.exercises[n.exercise].name}"
}
