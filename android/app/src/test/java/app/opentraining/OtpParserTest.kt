package app.opentraining

import app.opentraining.otp.Catalogue
import app.opentraining.otp.ImportResult
import app.opentraining.otp.OtpParser
import app.opentraining.otp.PlanDiff
import app.opentraining.otp.Prompts
import app.opentraining.otp.YouTube
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class OtpParserTest {
    private val spec = File("../../spec")
    private fun read(path: String) = File(spec, path).readText()
    private fun ok(text: String) = OtpParser.parse(text).let {
        assertTrue("expected Ok, got $it", it is ImportResult.Ok); it as ImportResult.Ok
    }
    private fun invalid(text: String) = OtpParser.parse(text).let {
        assertTrue("expected Invalid, got $it", it is ImportResult.Invalid); it as ImportResult.Invalid
    }
    private val golf get() = read("examples/golf-power.json")

    @Test fun everyRepoExampleImports() {
        val files = File(spec, "examples").listFiles { f -> f.extension == "json" }!!
        assertTrue(files.size >= 2)
        files.forEach { ok(it.readText()) }
    }

    @Test fun golfExampleReadsAsWritten() {
        val r = ok(golf)
        assertEquals("example-golf-power", r.plan.id)
        assertEquals(2, r.plan.sessions.size)
        val trap = r.plan.sessions[0].exercises[0]
        assertNull(trap.weight)
        assertTrue(trap.weightExplicitNull)
        assertTrue(trap.isWeighted)
        assertEquals(274, trap.video!!.startS)
        assertEquals("linear", trap.progression!!.type)
        assertEquals(22.5, r.plan.sessions[0].exercises[2].weight!!, 0.0)
        assertTrue(r.warnings.isEmpty())
    }

    @Test fun revisionCarriesChangesAndDiff() {
        val v1 = ok(golf).plan
        val v2 = ok(read("examples/golf-power-v2-injury.json")).plan
        assertEquals(2, v2.version)
        assertEquals(1, v2.basedOn!!.version)
        assertEquals(2, v2.changes.size)
        val diff = PlanDiff.diff(v1, v2)
        assertTrue(diff.any { it.type == "removed" && it.target.contains("Single-Arm Dumbbell Bench Press") })
        assertTrue(diff.any { it.type == "added" && it.target.contains("Row") })
    }

    @Test fun extractsJsonFromChattyReply() {
        val reply = "Sure! Here is your plan.\n\n```json\n$golf\n```\n"
        assertEquals("example-golf-power", ok(reply).plan.id)
        val bare = "Plan below:\n$golf\nEnjoy"
        assertEquals("example-golf-power", ok(bare).plan.id)
    }

    @Test fun curlyQuotesAreStraightened() {
        val curly = golf.replace("\"otp\": \"1.0\"", "“otp”: “1.0”")
        ok(curly)
    }

    @Test fun malformedJsonGivesClearError() {
        val r = invalid("```json\n{\"otp\": \"1.0\", \"plan\": {\"id\": \"x\",}\n```")
        assertTrue(r.errors.single().startsWith("The JSON is not valid"))
        assertTrue(r.fixPrompt.contains("Return the whole corrected plan"))
    }

    @Test fun noJsonAtAll() {
        assertTrue(invalid("I can't help with that.").errors.single().contains("No JSON object"))
    }

    @Test fun missingRepsNamesTheExercise() {
        val bad = golf.replaceFirst("\"reps\": 8,", "")
        val r = invalid(bad)
        assertTrue(r.errors.toString(), r.errors.any { it.contains("Trap Bar Deadlift") && it.contains("\"reps\"") })
        assertTrue(r.fixPrompt.contains("Trap Bar Deadlift"))
    }

    @Test fun unknownFieldsAndBadValuesAreRejected() {
        val r = invalid(golf
            .replaceFirst("\"rest_s\": 180", "\"rest_s\": 180, \"tempo_bpm\": 3")
            .replace("\"units\": \"kg\"", "\"units\": \"stone\"")
            .replaceFirst("\"sets\": 3", "\"sets\": 0"))
        val all = r.errors.joinToString("\n")
        assertTrue(all, all.contains("unknown field \"tempo_bpm\""))
        assertTrue(all, all.contains("\"units\" must be"))
        assertTrue(all, all.contains("\"sets\" must be at least 1"))
    }

    @Test fun wrongOtpVersionAndScheduleKey() {
        val r = invalid(golf.replace("\"otp\": \"1.0\"", "\"otp\": \"2.0\"").replaceFirst("\"rest\",", "\"C\","))
        val all = r.errors.joinToString("\n")
        assertTrue(all, all.contains("\"otp\" must be the string \"1.0\""))
        assertTrue(all, all.contains("Schedule day 2 is \"C\""))
    }

    @Test fun badProgressionType() {
        val r = invalid(golf.replaceFirst("\"type\": \"linear\"", "\"type\": \"percent\""))
        assertTrue(r.errors.toString(), r.errors.any { it.contains("progression type \"percent\"") })
    }

    @Test fun exampleIdsAreInTheCatalogue() {
        val cat = Catalogue.parse(read("catalogue/exercises.json"))
        ok(golf).plan.sessions.flatMap { s -> s.exercises.map { it.exerciseId } + s.warmup.map { it.exerciseId } }
            .filterNotNull().forEach { assertNotNull("missing $it", cat.byId(it)) }
    }

    @Test fun catalogueMatchesLooseNames() {
        val cat = Catalogue.parse(read("catalogue/exercises.json"))
        assertEquals("deadlift.trap_bar", cat.match("trap-bar deadlifts")!!.id)
        assertTrue(cat.match("Trap Bar Deadlift")!!.exact)
        assertNull(cat.match("Underwater basket weaving"))
        assertEquals("custom:my_odd_move", cat.keyFor(null, "My odd move"))
    }

    @Test fun everyPromptFillsCompletely() {
        File(spec, "prompts").listFiles { f -> f.extension == "md" }!!.forEach { f ->
            val t = Prompts.template(f.readText())
            val filled = Prompts.fill(t, Prompts.placeholders(t).associateWith { "X" })
            assertTrue(f.name, Prompts.placeholders(filled).isEmpty())
            assertTrue(f.name, filled.contains("Open Training Plan"))
        }
        val build = Prompts.template(read("prompts/build.md"))
        assertTrue(Prompts.fill(build, mapOf("age" to "46")).contains("Age: 46"))
        assertTrue(Prompts.fill(build, emptyMap()).contains("Goal: not given"))
    }

    @Test fun youtubeLinks() {
        assertEquals("35xDJPzWM9E", YouTube.videoId("https://youtu.be/35xDJPzWM9E?t=90"))
        assertEquals(90, YouTube.startSeconds("https://youtu.be/35xDJPzWM9E?t=90"))
        assertEquals(90, YouTube.startSeconds("https://www.youtube.com/watch?v=35xDJPzWM9E&t=1m30s"))
        assertEquals(3723, YouTube.startSeconds("https://www.youtube.com/watch?v=abcdefg&t=1h2m3s"))
        assertEquals("https://www.youtube.com/watch?v=35xDJPzWM9E&t=274s", YouTube.watchUrl("https://www.youtube.com/watch?v=35xDJPzWM9E", 274))
        assertEquals("4:34", YouTube.clock(274))
        assertEquals(90, YouTube.parseClock("1:30"))
        assertTrue(YouTube.searchUrl("Box Jump").endsWith("Box+Jump+form"))
    }
}
