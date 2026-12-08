package app.opentraining

import app.opentraining.otp.Exercise
import app.opentraining.otp.ImportResult
import app.opentraining.otp.OtpParser
import app.opentraining.otp.Progression as Rule
import app.opentraining.training.Performance
import app.opentraining.training.Progression
import app.opentraining.training.Target
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BodyweightTest {
    private fun ex(name: String, id: String? = null, weight: Double? = null, bw: Boolean? = null, nullW: Boolean = false, type: String? = "linear") =
        Exercise(exerciseId = id, name = name, sets = 3, reps = 10, weight = weight, bodyweight = bw,
            progression = type?.let { Rule(it, add = 2.5) }, weightExplicitNull = nullW)

    @Test fun knownMovementsAreBodyweight() {
        for (n in listOf("Push-Ups", "Pull-up", "Chin Ups", "Side Plank", "Dead Bug", "Bird Dog", "Box Jump", "Glute Bridge", "Burpees")) {
            val e = ex(n, nullW = true)
            assertTrue(n, e.isBodyweight); assertFalse(n, e.isWeighted)
        }
    }

    @Test fun catalogueIdWins() = assertTrue(ex("Anything", id = "push_up", nullW = true).isBodyweight)

    @Test fun loadedVariantsAskForWeight() {
        for (n in listOf("Barbell Glute Bridge", "Weighted Pull-Up", "Cable Crunch", "Trap Bar Deadlift", "Single-Arm Dumbbell Bench Press")) {
            val e = ex(n, nullW = true)
            assertFalse(n, e.isBodyweight); assertTrue(n, e.isWeighted)
        }
    }

    @Test fun extraLoadIsTracked() = assertTrue(ex("Pull-Up", weight = 10.0).isWeighted)

    @Test fun explicitFlagBothWays() {
        assertTrue(ex("Nordic Curl", bw = true, nullW = true).isBodyweight)
        assertFalse(ex("Push-Up", bw = false, nullW = true).isBodyweight)
    }

    @Test fun bodyweightLinearAddsReps() {
        val o = Progression.next(ex("Push-Up"), Target(null, 10), Performance(null, listOf(10, 10, 10)), "kg")
        assertEquals(null, o.next.weight); assertEquals(11, o.next.reps)
        assertEquals("Push-Up: 10 -> 11 reps next time", o.summary)
    }

    @Test fun parserAcceptsBodyweightField() {
        val text = """{"otp":"1.0","plan":{"id":"p","version":1,"name":"P","units":"kg","sessions":[{"key":"A","name":"A","exercises":[
            {"name":"Nordic Curl","sets":3,"reps":5,"bodyweight":true},
            {"name":"Pull-Up","sets":3,"reps":5,"bodyweight":true,"weight":10}]}]}}"""
        val r = OtpParser.parse(text)
        assertTrue("$r", r is ImportResult.Ok)
        val es = (r as ImportResult.Ok).plan.sessions[0].exercises
        assertTrue(es[0].isBodyweight); assertTrue(es[1].isWeighted)
    }

    @Test fun parserRejectsNonBoolean() {
        val text = """{"otp":"1.0","plan":{"id":"p","version":1,"name":"P","units":"kg","sessions":[{"key":"A","name":"A","exercises":[
            {"name":"Push-Up","sets":3,"reps":5,"bodyweight":"yes"}]}]}}"""
        assertTrue(OtpParser.parse(text) is ImportResult.Invalid)
    }
}
