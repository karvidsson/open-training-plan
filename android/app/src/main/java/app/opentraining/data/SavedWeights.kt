package app.opentraining.data

private const val KG_PER_LB = 0.45359237

/** Read in the requested unit without overwriting the original value or guessing legacy units. */
internal fun ExerciseStateRow.weightIn(units: String): Double? =
    weight?.let { convertWeight(it, weightUnits, units) }

internal fun convertWeight(value: Double, from: String?, units: String): Double? {
    return when (from to units) {
        "kg" to "kg", "lb" to "lb" -> value
        "lb" to "kg" -> value * KG_PER_LB
        "kg" to "lb" -> value / KG_PER_LB
        else -> null
    }
}

/** A missing target preserves the saved value and its unit. Explicit targets use the plan unit. */
internal fun ExerciseStateRow.withImportedWeight(value: Double?, units: String, now: Long): ExerciseStateRow =
    if (value == null || (weight == value && weightUnits == units)) this
    else copy(weight = value, weightUnits = units, failStreak = 0, updatedAt = now)
