package app.opentraining

import app.opentraining.otp.Exercise
import app.opentraining.otp.Progression as Rule
import app.opentraining.training.Performance
import app.opentraining.training.Progression
import app.opentraining.training.Target
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressionTest {
    private val squat = Exercise(name = "Squat", sets = 3, reps = 5, weight = 60.0,
        progression = Rule("linear", add = 2.5, deloadAfter = 3, deloadPct = 10.0))
    private val curl = Exercise(name = "Curl", sets = 3, reps = 8, repsMax = 12, weight = 10.0, progression = Rule("double", add = 2.0))

    @Test fun linearAddsWhenAllSetsHitTarget() {
        val o = Progression.next(squat, Target(60.0, 5), Performance(60.0, listOf(5, 5, 5)), "kg")
        assertEquals(62.5, o.next.weight!!, 0.0)
        assertEquals(0, o.next.failStreak)
        assertEquals("Squat: 60 -> 62.5 kg next time", o.summary)
    }

    @Test fun linearMissKeepsWeightAndCounts() {
        val o = Progression.next(squat, Target(60.0, 5, 1), Performance(60.0, listOf(5, 4, 3)), "kg")
        assertEquals(60.0, o.next.weight!!, 0.0)
        assertEquals(2, o.next.failStreak)
    }

    @Test fun linearUnfinishedSetCountsAsMiss() {
        val o = Progression.next(squat, Target(60.0, 5), Performance(60.0, listOf(5, 5, null)), "kg")
        assertEquals(60.0, o.next.weight!!, 0.0)
        assertEquals(1, o.next.failStreak)
    }

    @Test fun linearDeloadsAfterThirdMiss() {
        val o = Progression.next(squat, Target(80.0, 5, 2), Performance(80.0, listOf(5, 4, 4)), "kg")
        assertEquals(72.0, o.next.weight!!, 0.0)
        assertEquals(0, o.next.failStreak)
        assertTrue(o.summary!!.contains("deload"))
    }

    @Test fun deloadRoundsToLoadableSteps() {
        val o = Progression.next(squat, Target(62.5, 5, 2), Performance(62.5, listOf(1, 1, 1)), "kg")
        assertEquals(56.5, o.next.weight!!, 0.0) // 56.25 -> nearest 0.5
        assertEquals(57.0, Progression.round(56.6, "lb"), 0.0)
    }

    @Test fun weightUsedTodayIsTheBase() {
        val o = Progression.next(squat, Target(60.0, 5), Performance(65.0, listOf(5, 5, 5)), "kg")
        assertEquals(67.5, o.next.weight!!, 0.0)
    }

    @Test fun skippedExerciseIsUnchanged() {
        val o = Progression.next(squat, Target(60.0, 5, 1), Performance(60.0, listOf(null, null, null)), "kg")
        assertEquals(Target(60.0, 5, 1), o.next)
        assertNull(o.summary)
    }

    @Test fun doubleClimbsRepsThenAddsWeight() {
        var t = Target(10.0, 8)
        t = Progression.next(curl, t, Performance(10.0, listOf(8, 8, 8)), "kg").next
        assertEquals(9, t.reps)
        assertEquals(10.0, t.weight!!, 0.0)
        val top = Progression.next(curl, Target(10.0, 12), Performance(10.0, listOf(12, 12, 12)), "kg")
        assertEquals(12.0, top.next.weight!!, 0.0)
        assertEquals(8, top.next.reps)
    }

    @Test fun doubleMissHoldsReps() {
        val o = Progression.next(curl, Target(10.0, 10), Performance(10.0, listOf(10, 9, 8)), "kg")
        assertEquals(10, o.next.reps)
        assertEquals(10.0, o.next.weight!!, 0.0)
    }

    @Test fun noneKeepsWhatWasUsed() {
        val ex = Exercise(name = "Throw", sets = 3, reps = 6, progression = Rule("none"))
        val o = Progression.next(ex, Target(4.0, 6), Performance(5.0, listOf(6, 6, 6)), "kg")
        assertEquals(5.0, o.next.weight!!, 0.0)
        assertNull(o.summary)
    }

    @Test fun bodyweightLinearStaysNull() {
        val ex = squat.copy(weight = null)
        val o = Progression.next(ex, Target(null, 5), Performance(null, listOf(5, 5, 5)), "kg")
        assertNull(o.next.weight)
    }

    @Test fun epley() {
        assertEquals(100.0, Progression.e1rm(100.0, 1), 0.0)
        assertEquals(120.0, Progression.e1rm(100.0, 6), 0.001)
    }
}
