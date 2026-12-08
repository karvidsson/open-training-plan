package app.opentraining.training

import app.opentraining.otp.Exercise
import app.opentraining.otp.formatWeight
import kotlin.math.roundToLong

/** What the next run of an exercise asks for. Weight null means bodyweight or not yet known. */
data class Target(val weight: Double?, val reps: Int, val failStreak: Int = 0)

/** What happened to one exercise in a finished run. Reps per set; null for a set never done. */
data class Performance(val usedWeight: Double?, val reps: List<Int?>)

data class Outcome(val next: Target, val summary: String?)

object Progression {
    /**
     * Apply the exercise's rule to a finished run.
     *  - linear: every planned set at target reps adds `add`; `deload_after` failed runs in
     *    a row cut the weight by `deload_pct` (default 10 %).
     *  - double: work up the rep range one rep at a time; once every set reaches reps_max,
     *    add `add` and drop back to the bottom of the range.
     *  - none / absent: keep whatever weight was used.
     * An exercise with no completed sets is left alone (skipped is not failed).
     */
    fun next(ex: Exercise, current: Target, perf: Performance, units: String): Outcome {
        val done = perf.reps.filterNotNull()
        val weight = perf.usedWeight ?: current.weight
        if (done.isEmpty() || done.all { it == 0 }) return Outcome(current.copy(weight = weight), null)
        val allSets = perf.reps.size >= ex.sets && perf.reps.all { it != null }
        val rule = ex.progression
        return when (rule?.type) {
            "linear" -> {
                val add = rule.add ?: 0.0
                val success = allSets && done.all { it >= current.reps }
                if (success && weight == null && ex.isBodyweight && ex.durationS == null) {
                    // Bodyweight: nothing to add to the bar, so progress one rep at a time.
                    Outcome(Target(null, current.reps + 1, 0), "${ex.name}: ${current.reps} -> ${current.reps + 1} reps next time")
                } else if (success) {
                    val nw = weight?.let { round(it + add, units) }
                    Outcome(Target(nw, current.reps, 0), change(ex.name, weight, nw, units))
                } else {
                    val streak = current.failStreak + 1
                    val after = rule.deloadAfter
                    if (after != null && streak >= after && weight != null) {
                        val nw = round(weight * (1 - (rule.deloadPct ?: 10.0) / 100.0), units)
                        Outcome(Target(nw, current.reps, 0), change(ex.name, weight, nw, units)?.let { "$it (deload after $streak missed)" })
                    } else {
                        Outcome(Target(weight, current.reps, streak), "${ex.name}: stays at ${w(weight, units)}, missed $streak${after?.let { " of $it" } ?: ""}")
                    }
                }
            }
            "double" -> {
                val top = ex.repsMax ?: ex.reps
                val add = rule.add ?: 0.0
                when {
                    allSets && done.all { it >= top } -> {
                        val nw = weight?.let { round(it + add, units) }
                        Outcome(Target(nw, ex.reps, 0), change(ex.name, weight, nw, units)?.let { "$it, back to ${ex.reps} reps" }
                            ?: "${ex.name}: top of range reached")
                    }
                    allSets && done.all { it >= current.reps } && current.reps < top -> {
                        Outcome(Target(weight, current.reps + 1, 0), "${ex.name}: ${current.reps} -> ${current.reps + 1} reps next time")
                    }
                    else -> Outcome(Target(weight, current.reps, 0), null)
                }
            }
            else -> Outcome(current.copy(weight = weight), null)
        }
    }

    /** Round to what a gym can load: 0.5 kg or 1 lb steps. */
    fun round(w: Double, units: String): Double {
        val step = if (units == "lb") 1.0 else 0.5
        return (w / step).roundToLong() * step
    }

    private fun change(name: String, from: Double?, to: Double?, units: String): String? =
        if (from == null || to == null || from == to) null else "$name: ${formatWeight(from)} -> ${formatWeight(to)} $units next time"

    private fun w(weight: Double?, units: String) = weight?.let { "${formatWeight(it)} $units" } ?: "bodyweight"

    /** Epley estimate of a one-rep max. */
    fun e1rm(weight: Double, reps: Int): Double = if (reps <= 1) weight else weight * (1 + reps / 30.0)
}
