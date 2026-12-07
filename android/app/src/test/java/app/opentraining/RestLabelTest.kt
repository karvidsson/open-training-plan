package app.opentraining

import app.opentraining.training.DraftExercise
import app.opentraining.training.DraftSet
import app.opentraining.training.WorkoutDraft
import app.opentraining.training.restLabel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RestLabelTest {
    private fun ex(i: Int, name: String, vararg reps: Int?) =
        DraftExercise(i, name, name, 8, null, false, 0, reps.map { DraftSet(it) })

    private fun draft(vararg e: DraftExercise) =
        WorkoutDraft(1, "p", 1, "A", "A", "kg", 0, emptyList(), emptyList(), e.toList())

    @Test fun nextSetOfSameExercise() =
        assertEquals("next: Squat set 2", restLabel(draft(ex(0, "Squat", 8, null)), 0, "Squat"))

    @Test fun nextExercise() =
        assertEquals("next: Row", restLabel(draft(ex(0, "Squat", 8, 8), ex(1, "Row", null)), 0, "Squat"))

    @Test fun earlierExerciseLeft() =
        assertEquals("next: Squat", restLabel(draft(ex(0, "Squat", null), ex(1, "Row", 8)), 1, "Row"))

    @Test fun noRestAfterLastSetOfSession() =
        assertNull(restLabel(draft(ex(0, "Squat", 8, 8), ex(1, "Row", 8, 7)), 1, "Row"))
}
