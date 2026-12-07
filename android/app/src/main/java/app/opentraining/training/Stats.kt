package app.opentraining.training

import app.opentraining.data.SetRow
import app.opentraining.data.WorkoutRow

/** Figures for summaries and the Progress tab, computed from logged sets. */
object Stats {
    fun doneSets(sets: List<SetRow>) = sets.count { it.reps != null }

    fun volume(sets: List<SetRow>): Double = sets.sumOf { s -> if (s.reps != null && s.weight != null) s.weight * s.reps else 0.0 }

    /** Heaviest weight lifted per exercise in these sets (sets with at least one rep). */
    fun heaviest(sets: List<SetRow>): Map<String, Double> =
        sets.filter { (it.reps ?: 0) > 0 && it.weight != null }.groupBy { it.exerciseKey }.mapValues { (_, l) -> l.maxOf { it.weight!! } }

    /**
     * Exercises where this workout beat every earlier workout's heaviest weight.
     * A first-ever run is not a "best": there is nothing to beat yet.
     */
    fun newBests(workout: WorkoutRow, workouts: List<WorkoutRow>, allSets: List<SetRow>): Map<String, Pair<Double, Double>> {
        val earlierIds = workouts.filter { it.finishedAt < workout.finishedAt }.map { it.id }.toSet()
        val before = heaviest(allSets.filter { it.workoutId in earlierIds })
        val now = heaviest(allSets.filter { it.workoutId == workout.id })
        return now.mapNotNull { (k, w) -> before[k]?.takeIf { w > it }?.let { k to (it to w) } }.toMap()
    }
}
