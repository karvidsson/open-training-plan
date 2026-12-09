package app.opentraining.training

import app.opentraining.otp.Exercise
import app.opentraining.otp.formatWeight
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToLong

/** What the next run of an exercise asks for. Weight null means bodyweight or not yet known. [band]: a band id, for band exercises. */
data class Target(val weight: Double?, val reps: Int, val failStreak: Int = 0, val band: String? = null)

/** What happened to one exercise in a finished run. Reps per set; null for a set never done. */
data class Performance(val usedWeight: Double?, val reps: List<Int?>, val usedBand: String? = null)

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
     *
     * With a weight [step] (a cable or machine stack), increases go to the next stack value at
     * least `add` above the stack value the user is on, and deloads go down to a stack value,
     * so the app never suggests a weight the stack can't make. Without one: `add`, rounded.
     */
    fun next(ex: Exercise, current: Target, perf: Performance, units: String, step: Double? = null, bands: List<UserBand> = emptyList()): Outcome {
        if (ex.isBand) return nextBand(ex, current, perf, bands)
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
                    val nw = weight?.let { up(it, add, units, step) }
                    Outcome(Target(nw, current.reps, 0), change(ex.name, weight, nw, units, step))
                } else {
                    val streak = current.failStreak + 1
                    val after = rule.deloadAfter
                    if (after != null && streak >= after && weight != null) {
                        val cut = weight * (1 - (rule.deloadPct ?: 10.0) / 100.0)
                        val nw = if (step != null) maxOf(stackDown(cut, step), step).coerceAtMost(weight) else round(cut, units)
                        Outcome(Target(nw, current.reps, 0), change(ex.name, weight, nw, units, step)?.let { "$it (deload after $streak missed)" })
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
                        val nw = weight?.let { up(it, add, units, step) }
                        Outcome(Target(nw, ex.reps, 0), change(ex.name, weight, nw, units, step)?.let { "$it, back to ${ex.reps} reps" }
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

    /**
     * Band exercises never get a weight. When every set hits the target (linear) or the top of
     * the range (double), the next target is the next heavier band in the user's list; with
     * double progression the reps drop back to the bottom of the range. On the heaviest band,
     * linear adds a rep instead. Linear deloads go one band lighter.
     */
    fun nextBand(ex: Exercise, current: Target, perf: Performance, bands: List<UserBand>): Outcome {
        val done = perf.reps.filterNotNull()
        val band = perf.usedBand ?: current.band
        val keep = current.copy(weight = null, band = band)
        if (done.isEmpty() || done.all { it == 0 }) return Outcome(keep, null)
        val allSets = perf.reps.size >= ex.sets && perf.reps.all { it != null }
        val i = bands.indexOfFirst { it.id == band }
        val heavier = if (i >= 0) bands.getOrNull(i + 1) else null
        val lighter = if (i > 0) bands[i - 1] else null
        val name = Bands.byId(bands, band)?.name ?: "band"
        val rule = ex.progression
        return when (rule?.type) {
            "linear" -> {
                val success = allSets && done.all { it >= current.reps }
                when {
                    success && heavier != null -> Outcome(Target(null, current.reps, 0, heavier.id), "${ex.name}: $name -> ${heavier.name} band next time")
                    success -> Outcome(Target(null, current.reps + 1, 0, band), "${ex.name}: heaviest band, ${current.reps} -> ${current.reps + 1} reps next time")
                    else -> {
                        val streak = current.failStreak + 1
                        val after = rule.deloadAfter
                        if (after != null && streak >= after && lighter != null)
                            Outcome(Target(null, current.reps, 0, lighter.id), "${ex.name}: $name -> ${lighter.name} band next time (deload after $streak missed)")
                        else Outcome(Target(null, current.reps, streak, band), "${ex.name}: stays at $name band, missed $streak${after?.let { " of $it" } ?: ""}")
                    }
                }
            }
            "double" -> {
                val top = ex.repsMax ?: ex.reps
                when {
                    allSets && done.all { it >= top } && heavier != null ->
                        Outcome(Target(null, ex.reps, 0, heavier.id), "${ex.name}: $name -> ${heavier.name} band next time, back to ${ex.reps} reps")
                    allSets && done.all { it >= top } -> Outcome(Target(null, current.reps, 0, band), "${ex.name}: top of range on your heaviest band")
                    allSets && done.all { it >= current.reps } && current.reps < top ->
                        Outcome(Target(null, current.reps + 1, 0, band), "${ex.name}: ${current.reps} -> ${current.reps + 1} reps next time")
                    else -> Outcome(Target(null, current.reps, 0, band), null)
                }
            }
            else -> Outcome(keep, null)
        }
    }

    /** Round to what a gym can load: 0.5 kg or 1 lb steps. */
    fun round(w: Double, units: String): Double {
        val step = if (units == "lb") 1.0 else 0.5
        return (w / step).roundToLong() * step
    }

    private fun up(w: Double, add: Double, units: String, step: Double?): Double =
        if (step != null) stackUp(w, add, step) else round(w + add, units)

    /**
     * The next stack value at least [add] above the stack value at or below [w]: on a 3 kg
     * stack with add 2.5, 27 -> 30 and 28 (between plates) -> 30. With no add, the nearest stack value.
     */
    fun stackUp(w: Double, add: Double, step: Double): Double =
        if (add <= 0.0) stackNearest(w, step) else stackCeil(stackDown(w, step) + add, step)

    /** The highest stack value at or below [w]. */
    fun stackDown(w: Double, step: Double): Double = clean(floor(w / step + EPS) * step)

    /** The lowest stack value at or above [w]. */
    fun stackCeil(w: Double, step: Double): Double = clean(ceil(w / step - EPS) * step)

    fun stackNearest(w: Double, step: Double): Double = clean((w / step).roundToLong() * step)

    /** True when [w] is a value the stack can make. */
    fun onStack(w: Double, step: Double): Boolean = abs(w / step - (w / step).roundToLong()) < EPS

    private const val EPS = 1e-6
    private fun clean(w: Double) = (w * 1000).roundToLong() / 1000.0

    private fun change(name: String, from: Double?, to: Double?, units: String, step: Double? = null): String? =
        if (from == null || to == null || from == to) null
        else "$name: ${formatWeight(from)} -> ${formatWeight(to)} $units next time" + (step?.let { " (${formatWeight(it)} $units steps)" } ?: "")

    private fun w(weight: Double?, units: String) = weight?.let { "${formatWeight(it)} $units" } ?: "bodyweight"

    /** Epley estimate of a one-rep max. */
    fun e1rm(weight: Double, reps: Int): Double = if (reps <= 1) weight else weight * (1 + reps / 30.0)
}
