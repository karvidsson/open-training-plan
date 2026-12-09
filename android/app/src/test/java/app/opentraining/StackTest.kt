package app.opentraining

import app.opentraining.otp.Exercise
import app.opentraining.otp.Stack
import app.opentraining.otp.formatWeight
import app.opentraining.otp.Progression as Rule
import app.opentraining.training.Performance
import app.opentraining.training.Progression
import app.opentraining.training.Target
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StackTest {
    private fun ex(name: String, id: String? = null, weight: Double? = 20.0, rule: Rule? = Rule("linear", add = 2.5)) =
        Exercise(exerciseId = id, name = name, sets = 3, reps = 10, weight = weight, progression = rule)

    private val press = Exercise(exerciseId = "cable.rotation.press", name = "Cable Rotational Press", sets = 3, reps = 8, repsMax = 12,
        weight = 15.0, progression = Rule("double", add = 2.5))
    private val pulldown = Exercise(exerciseId = "lat_pulldown", name = "Lat Pulldown", sets = 3, reps = 8, weight = 28.0,
        progression = Rule("linear", add = 2.5, deloadAfter = 3, deloadPct = 10.0))

    private fun assertOnStack(w: Double, step: Double) = assertTrue("$w is not a multiple of $step", Progression.onStack(w, step))

    @Test fun cableAndMachineNamesAreStack() {
        for (n in listOf("Cable Crunch", "Cable Fly", "Machine Chest Press", "Seated Pull-Down", "Pec Deck", "Leg Extension",
            "Lying Leg Curls", "Stack Row", "Selectorized Shoulder Press")) assertTrue(n, ex(n).isStack)
    }

    @Test fun freeWeightsAreNot() {
        for (n in listOf("Barbell Back Squat", "Dumbbell Curl", "Trap Bar Deadlift", "Smith Machine Squat", "Plate-Loaded Machine Row"))
            assertFalse(n, ex(n).isStack)
        assertFalse(ex("Back Squat", id = "squat.back").isStack)
    }

    @Test fun catalogueIds() {
        for (id in Stack.ids) assertTrue(id, ex("Anything", id = id).isStack)
        assertTrue(ex("Cable Tricep Pushdown", id = "custom:cable_pushdown").isStack)
    }

    @Test fun bodyweightIsNeverStack() = assertFalse(ex("Push-Up", weight = null, rule = null).isStack)

    @Test fun nextStackValue() {
        assertEquals(30.0, Progression.stackUp(28.0, 2.5, 3.0), 0.0)
        assertEquals(30.0, Progression.stackUp(27.0, 2.5, 3.0), 0.0)
        assertEquals(18.0, Progression.stackUp(15.0, 2.5, 3.0), 0.0)
        assertEquals(25.0, Progression.stackUp(20.0, 2.5, 5.0), 0.0)
        assertEquals(50.0, Progression.stackUp(40.0, 2.5, 10.0), 0.0)
        assertEquals(23.75, Progression.stackUp(21.25, 2.5, 1.25), 0.0)
    }

    @Test fun linearGoesToNextStackValue() {
        val o = Progression.next(pulldown, Target(28.0, 8), Performance(28.0, listOf(8, 8, 8)), "kg", 3.0)
        assertEquals(30.0, o.next.weight!!, 0.0)
        assertEquals("Lat Pulldown: 28 -> 30 kg next time (3 kg steps)", o.summary)
        assertEquals(30.0, Progression.next(pulldown, Target(27.0, 8), Performance(27.0, listOf(8, 8, 8)), "kg", 3.0).next.weight!!, 0.0)
    }

    @Test fun doubleGoesToNextStackValue() {
        val top = Progression.next(press, Target(15.0, 12), Performance(15.0, listOf(12, 12, 12)), "kg", 3.0)
        assertEquals(18.0, top.next.weight!!, 0.0)
        assertEquals(8, top.next.reps)
        assertOnStack(top.next.weight!!, 3.0)
        // Climbing reps keeps the weight.
        val climb = Progression.next(press, Target(15.0, 8), Performance(15.0, listOf(8, 8, 8)), "kg", 3.0)
        assertEquals(15.0, climb.next.weight!!, 0.0); assertEquals(9, climb.next.reps)
    }

    @Test fun deloadGoesDownToStackValue() {
        val o = Progression.next(pulldown, Target(33.0, 8, 2), Performance(33.0, listOf(8, 6, 5)), "kg", 3.0)
        assertEquals(27.0, o.next.weight!!, 0.0) // 29.7 -> 27, never 30 (above the cut) or 29.5
        assertTrue(o.summary!!.contains("deload"))
        // Never below one plate.
        assertEquals(3.0, Progression.next(pulldown, Target(3.0, 8, 2), Performance(3.0, listOf(1, 1, 1)), "kg", 3.0).next.weight!!, 0.0)
    }

    @Test fun pounds() {
        val lb = pulldown.copy(progression = Rule("linear", add = 5.0))
        assertEquals(70.0, Progression.next(lb, Target(60.0, 8), Performance(60.0, listOf(8, 8, 8)), "lb", 10.0).next.weight!!, 0.0)
        assertEquals(65.0, Progression.next(lb, Target(62.0, 8), Performance(62.0, listOf(8, 8, 8)), "lb", 5.0).next.weight!!, 0.0)
        assertEquals(97.5, Progression.stackUp(95.0, 2.5, 2.5), 0.0)
        assertEquals(10.0, Stack.defaultStep("lb"), 0.0)
        assertEquals(listOf(1.0, 2.5, 5.0, 10.0), Stack.choices("lb"))
    }

    @Test fun resultsAreAlwaysOnTheStack() {
        for (step in Stack.choices("kg")) for (w in listOf(7.0, 13.3, 28.0, 41.25, 60.0)) for (add in listOf(1.0, 2.5, 5.0)) {
            val up = Progression.stackUp(w, add, step)
            assertOnStack(up, step); assertTrue("$w+$add/$step -> $up", up > w)
        }
    }

    @Test fun quarterKiloStepsDisplay() {
        assertEquals("1.25", formatWeight(1.25)); assertEquals("21.25", formatWeight(21.25)); assertEquals("62.5", formatWeight(62.5)); assertEquals("60", formatWeight(60.0))
    }

    @Test fun nonStackUnchanged() {
        val squat = ex("Barbell Back Squat", weight = 60.0)
        assertFalse(squat.isStack)
        val o = Progression.next(squat, Target(61.0, 10), Performance(61.0, listOf(10, 10, 10)), "kg")
        assertEquals(63.5, o.next.weight!!, 0.0)
        assertEquals("Barbell Back Squat: 61 -> 63.5 kg next time", o.summary)
    }
}
