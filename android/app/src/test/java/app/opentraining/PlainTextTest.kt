package app.opentraining

import app.opentraining.otp.ImportResult
import app.opentraining.otp.OtpParser
import app.opentraining.otp.PlainErrors
import app.opentraining.otp.RevisionDiff
import app.opentraining.ui.displayName
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class PlainTextTest {
    @Test fun missingRepsReadsPlainly() {
        val e = PlainErrors.of("session day-2, \"Pallof Press\": missing \"reps\".")
        assertEquals("Day 2 · Pallof Press", e.where)
        assertEquals("No reps given. Every exercise needs reps or a time.", e.what)
    }

    @Test fun unnamedExerciseByNumber() = assertEquals("Session A · exercise 3", PlainErrors.of("session A exercise 3: missing \"name\".").where)

    @Test fun scheduleKey() {
        val e = PlainErrors.of("Schedule day 4 is \"Day 4\", but no session has that key (use one of A, B or \"rest\").")
        assertEquals("Schedule", e.where)
        assertTrue(e.what.contains("\"Day 4\""))
    }

    @Test fun noJson() = assertEquals("No plan in the reply", PlainErrors.of("No JSON object found. The reply must contain one ```json code block.").where)

    @Test fun sessionNamesLoseTheRepeatedDayPrefix() {
        assertEquals("Ground Force & Rotational Power", displayName("Day 1 - Ground Force & Rotational Power"))
        assertEquals("Ground Force", displayName("Session A: Ground Force"))
        assertEquals("Upper Body", displayName("Upper Body"))
        assertEquals("Day 1", displayName("Day 1"))
    }

    @Test fun revisionDiffGroupsBySessionWithReasons() {
        val spec = File("../../spec/examples")
        val v1 = (OtpParser.parse(File(spec, "golf-power.json").readText()) as ImportResult.Ok).plan
        val v2 = (OtpParser.parse(File(spec, "golf-power-v2-injury.json").readText()) as ImportResult.Ok).plan
        val g = RevisionDiff.grouped(v1, v2)
        val a = g.first { it.key == "A" }
        assertTrue(a.changes.any { it.type == "removed" && it.name == "Single-Arm Dumbbell Bench Press" && it.reason != null })
        assertTrue(a.changes.any { it.type == "added" && it.name == "Single-Arm Dumbbell Row" })
    }
}
