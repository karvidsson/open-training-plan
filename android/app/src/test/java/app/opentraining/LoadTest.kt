package app.opentraining

import app.opentraining.data.isBandKey
import app.opentraining.data.stateKey
import app.opentraining.otp.BandLevel
import app.opentraining.otp.Exercise
import app.opentraining.otp.ImportResult
import app.opentraining.otp.Load
import app.opentraining.otp.OtpParser
import app.opentraining.otp.PlanDiff
import app.opentraining.otp.PlanJson
import app.opentraining.otp.Progression as Rule
import app.opentraining.training.Bands
import app.opentraining.training.Performance
import app.opentraining.training.Progression
import app.opentraining.training.Target
import app.opentraining.training.UserBand
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class LoadTest {
    private val spec = File("../../spec")
    private fun ok(text: String) = OtpParser.parse(text).let {
        assertTrue("expected Ok, got $it", it is ImportResult.Ok); it as ImportResult.Ok
    }
    private fun invalid(text: String) = OtpParser.parse(text).let {
        assertTrue("expected Invalid, got $it", it is ImportResult.Invalid); it as ImportResult.Invalid
    }

    /** A one-exercise plan with [fields] spliced into the exercise. */
    private fun plan(fields: String) = """{"otp":"1.0","plan":{"id":"t","version":1,"name":"T","units":"kg","sessions":[{"key":"A","name":"A",
        "exercises":[{"name":"Pallof Press","exercise_id":"pallof_press","sets":3,"reps":10,"reps_max":12$fields}]}]}}"""

    private val bands = Bands.defaults // yellow, red, green, blue, black
    private fun id(color: String) = bands.first { it.color == color }.id

    // --- parsing and validation ------------------------------------------------

    @Test fun bandExampleReadsAsWritten() {
        val r = ok(File(spec, "examples/home-band-core.json").readText())
        val a = r.plan.sessions[0].exercises
        val pallof = a[0]
        assertEquals(listOf("stack", "band"), pallof.loadOptions)
        assertEquals("medium", pallof.band)
        assertEquals(Load.STACK, pallof.effectiveLoad)
        assertEquals(listOf(Load.STACK, Load.BAND), pallof.options)
        assertTrue(pallof.isStack)
        assertFalse(pallof.isBand)
        val pullApart = a[1]
        assertEquals("band", pullApart.load)
        assertTrue(pullApart.isBand)
        assertFalse(pullApart.isWeighted)
        assertEquals(Load.FREE, a[2].effectiveLoad)
        assertTrue(a[3].isBodyweight)
        // "load" picks the way among the options: the face pull starts on a band.
        val face = r.plan.sessions[1].exercises[0]
        assertEquals(Load.BAND, face.effectiveLoad)
        assertTrue(face.isBand)
        assertTrue(r.warnings.isEmpty())
    }

    @Test fun unknownLoadOrLevelIsRejectedWithAFix() {
        val bad = invalid(plan(""","load":"elastic""""))
        assertTrue(bad.errors.joinToString(), bad.errors.any { it.contains("\"load\" must be one of") })
        val colour = invalid(plan(""","load":"band","band":"red""""))
        assertTrue(colour.errors.any { it.contains("a level, not a colour") })
        val one = invalid(plan(""","load_options":["band"]"""))
        assertTrue(one.errors.any { it.contains("at least two") })
        val wrong = invalid(plan(""","load_options":["stack","rope"]"""))
        assertTrue(wrong.errors.any { it.contains("may only contain") })
        assertTrue(invalid(plan(""","load_options":"band"""")).errors.any { it.contains("must be a list") })
    }

    @Test fun loadOutsideOptionsWarnsAndUsesTheFirst() {
        val r = ok(plan(""","load":"free","load_options":["stack","band"]"""))
        assertTrue(r.warnings.joinToString(), r.warnings.any { it.contains("using stack") })
        assertEquals(Load.STACK, r.plan.sessions[0].exercises[0].effectiveLoad)
    }

    @Test fun weightOnABandIsIgnoredNotGuessed() {
        val r = ok(plan(""","load":"band","band":"light","weight":10"""))
        assertTrue(r.warnings.any { it.contains("no weight") })
        assertTrue(r.plan.sessions[0].exercises[0].isBand)
        assertFalse(r.plan.sessions[0].exercises[0].isWeighted)
    }

    @Test fun bodyweightTrueEqualsLoadBodyweight() {
        val a = ok(plan(""","bodyweight":true""")).plan.sessions[0].exercises[0]
        val b = ok(plan(""","load":"bodyweight"""")).plan.sessions[0].exercises[0]
        assertTrue(a.isBodyweight); assertTrue(b.isBodyweight)
        assertEquals(Load.BODYWEIGHT, a.effectiveLoad); assertEquals(Load.BODYWEIGHT, b.effectiveLoad)
        // With extra load, the weight counts.
        val vest = ok(plan(""","load":"bodyweight","weight":10""")).plan.sessions[0].exercises[0]
        assertFalse(vest.isBodyweight)
        assertTrue(vest.isWeighted)
    }

    @Test fun olderPlansStillImport() {
        // Plans without any of the new fields read exactly as before.
        File(spec, "examples").listFiles { f -> f.extension == "json" }!!.forEach { ok(it.readText()) }
    }

    // --- inference ------------------------------------------------------------------

    private fun ex(name: String, id: String? = null, weight: Double? = null, load: String? = null, options: List<String> = emptyList()) =
        Exercise(exerciseId = id, name = name, sets = 3, reps = 10, weight = weight, load = load, loadOptions = options, progression = Rule("linear", add = 2.5))

    @Test fun inferredWhenAbsent() {
        assertEquals(Load.BODYWEIGHT, ex("Push-Up", "push_up").effectiveLoad)
        assertEquals(Load.STACK, ex("Lat Pulldown", "lat_pulldown").effectiveLoad)
        assertEquals(Load.STACK, ex("Cable Fly").effectiveLoad)
        assertEquals(Load.FREE, ex("Back Squat", "squat.back.barbell").effectiveLoad)
        assertEquals(Load.BAND, ex("Band Pull-Apart", "band.pull_apart").effectiveLoad)
        assertEquals(Load.BAND, ex("Banded External Rotation", "custom:banded_external_rotation").effectiveLoad)
        // A name with "band" but loaded equipment is not a band exercise.
        assertEquals(Load.FREE, ex("Banded Barbell Squat", weight = 60.0).effectiveLoad)
        assertEquals(Load.STACK, ex("Cable Row with Band", "custom:x").effectiveLoad)
    }

    @Test fun catalogueOptionsApplyWhenThePlanSaysNothing() {
        val pallof = ex("Pallof Press", "pallof_press")
        assertEquals(listOf(Load.STACK, Load.BAND), pallof.options)
        assertEquals(Load.STACK, pallof.effectiveLoad)
        // An explicit load turns the catalogue options off.
        assertTrue(ex("Pallof Press", "pallof_press", load = "stack").options.isEmpty())
        assertTrue(ex("Squat", "squat.back.barbell").options.isEmpty())
    }

    // --- switching ------------------------------------------------------------------

    @Test fun usingSwitchesBetweenOptionsOnly() {
        val pallof = ex("Pallof Press", "pallof_press")
        val band = pallof.using("band")
        assertTrue(band.isBand)
        assertFalse(band.isStack)
        assertEquals(listOf(Load.STACK, Load.BAND), band.options) // the switch stays
        assertTrue(band.using("stack").isStack)
        assertTrue(pallof.using("stack") === pallof || pallof.using("stack") == pallof)
        // Not an option: unchanged.
        assertEquals(pallof, pallof.using("free"))
        assertEquals(pallof, pallof.using(null))
        val squat = ex("Squat", "squat.back.barbell")
        assertEquals(squat, squat.using("band"))
    }

    @Test fun eachWayKeepsItsOwnTarget() {
        assertEquals("pallof_press", stateKey("pallof_press", false))
        assertEquals("pallof_press@band", stateKey("pallof_press", true))
        assertTrue(isBandKey("pallof_press@band"))
        assertFalse(isBandKey("pallof_press"))
    }

    // --- band levels ----------------------------------------------------------------

    @Test fun levelsMapByPosition() {
        assertEquals(listOf(0, 1, 3, 4), BandLevel.all.map { BandLevel.position(it, 5) })
        assertEquals(listOf(0, 1, 2, 3), BandLevel.all.map { BandLevel.position(it, 4) })
        assertEquals(listOf(0, 0, 1, 1), BandLevel.all.map { BandLevel.position(it, 2) })
        assertEquals(0, BandLevel.position("medium", 1))
        assertEquals(0, BandLevel.position(null, 5))
        assertEquals("red", Bands.forLevel(bands, "medium")!!.color)
        assertEquals("blue", Bands.forLevel(bands, "heavy")!!.color)
        assertEquals("black", Bands.forLevel(bands, "x-heavy")!!.color)
        // And back, for export: each band's level.
        assertEquals(listOf("light", "medium", "heavy", "heavy", "x-heavy"), bands.map { Bands.levelOf(bands, it.id) })
        assertNull(Bands.levelOf(bands, "gone"))
    }

    @Test fun snapshotsKeepTheBand() {
        val b = UserBand("b9", "purple", "Loop 3")
        assertEquals(b, Bands.fromSnapshot(Bands.snapshot(b)))
        assertNull(Bands.fromSnapshot("not json"))
        assertEquals("Loop 3", b.name)
        assertEquals("Red", UserBand("x", "red").name)
        assertEquals("b6", Bands.newId(bands))
        // Rank: place in the list; a removed band falls back to its colour.
        assertEquals(1.0, Bands.rank(bands, UserBand("old", "red")), 0.0)
    }

    // --- band progression -----------------------------------------------------------

    private val pullApart = Exercise(exerciseId = "band.pull_apart", name = "Band Pull-Apart", sets = 3, reps = 15, repsMax = 20,
        load = "band", band = "light", progression = Rule("double", add = 1.0))
    private val rotation = Exercise(name = "Banded External Rotation", sets = 3, reps = 12, load = "band",
        progression = Rule("linear", add = 1.0, deloadAfter = 2))

    @Test fun doubleGoesToTheNextBandAndDropsReps() {
        val o = Progression.next(pullApart, Target(null, 20, band = id("yellow")), Performance(null, listOf(20, 20, 20), id("yellow")), "kg", bands = bands)
        assertEquals(id("red"), o.next.band)
        assertEquals(15, o.next.reps)
        assertNull(o.next.weight)
        assertEquals("Band Pull-Apart: Yellow -> Red band next time, back to 15 reps", o.summary)
    }

    @Test fun doubleClimbsRepsFirst() {
        val o = Progression.next(pullApart, Target(null, 15, band = id("red")), Performance(null, listOf(15, 15, 15), id("red")), "kg", bands = bands)
        assertEquals(id("red"), o.next.band)
        assertEquals(16, o.next.reps)
    }

    @Test fun linearGoesUpABandWhenAllRepsHit() {
        val o = Progression.next(rotation, Target(null, 12, band = id("green")), Performance(null, listOf(12, 12, 12), id("green")), "kg", bands = bands)
        assertEquals(id("blue"), o.next.band)
        assertEquals(12, o.next.reps)
        assertNull(o.next.weight)
    }

    @Test fun heaviestBandAddsARep() {
        val o = Progression.next(rotation, Target(null, 12, band = id("black")), Performance(null, listOf(12, 12, 12), id("black")), "kg", bands = bands)
        assertEquals(id("black"), o.next.band)
        assertEquals(13, o.next.reps)
    }

    @Test fun missesStayThenDeloadOneBand() {
        val miss = Progression.next(rotation, Target(null, 12, band = id("green")), Performance(null, listOf(12, 10, 9), id("green")), "kg", bands = bands)
        assertEquals(id("green"), miss.next.band)
        assertEquals(1, miss.next.failStreak)
        val deload = Progression.next(rotation, miss.next, Performance(null, listOf(12, 10, 9), id("green")), "kg", bands = bands)
        assertEquals(id("red"), deload.next.band)
        assertEquals(0, deload.next.failStreak)
    }

    @Test fun theBandUsedCountsAndSkippedIsNotFailed() {
        // Logged on blue though the target was green: progression starts from blue.
        val o = Progression.next(rotation, Target(null, 12, band = id("green")), Performance(null, listOf(12, 12, 12), id("blue")), "kg", bands = bands)
        assertEquals(id("black"), o.next.band)
        val skipped = Progression.next(rotation, Target(null, 12, 1, id("green")), Performance(null, listOf(null, null, null)), "kg", bands = bands)
        assertEquals(Target(null, 12, 1, id("green")), skipped.next)
    }

    @Test fun neverInventsKgForABand() {
        // A stray weight on a band exercise is never carried into the next target.
        val o = Progression.next(rotation, Target(20.0, 12, band = id("red")), Performance(20.0, listOf(12, 12, 12), id("red")), "kg", bands = bands)
        assertNull(o.next.weight)
    }

    // --- export ---------------------------------------------------------------------

    @Test fun exportWritesTheLoadAndTheBandLevel() {
        val r = ok(File(spec, "examples/home-band-core.json").readText())
        val out = PlanJson.withCurrent(r.raw, r.plan) { e ->
            when (e.exerciseId) {
                "pallof_press" -> PlanJson.Current(weight = 12.5, load = "band", loadOptions = listOf("stack", "band"), band = "heavy")
                "band.pull_apart" -> PlanJson.Current(band = "medium")
                else -> PlanJson.Current()
            }
        }
        val ex = out["sessions"]!!.jsonArray[0].jsonObject["exercises"]!!.jsonArray
        val pallof = ex[0].jsonObject
        assertEquals("band", pallof["load"]!!.jsonPrimitive.content)
        assertEquals(JsonArray(listOf(JsonPrimitive("stack"), JsonPrimitive("band"))), pallof["load_options"])
        assertEquals("heavy", pallof["band"]!!.jsonPrimitive.content)
        assertEquals(12.5, pallof["weight"]!!.jsonPrimitive.content.toDouble(), 0.0)
        assertEquals("medium", ex[1].jsonObject["band"]!!.jsonPrimitive.content)
        // Untouched fields stay, and the result imports again with the band picked.
        assertEquals("Cable or band: switch in the app. Press straight out and hold two seconds without turning.", pallof["notes"]!!.jsonPrimitive.content)
        val again = ok(PlanJson.document(out)).plan.sessions[0].exercises[0]
        assertTrue(again.isBand)
        assertEquals("heavy", again.band)
        assertEquals(listOf(Load.STACK, Load.BAND), again.options)
    }

    @Test fun diffNamesTheBandNotAWeight() {
        assertEquals("3 × 12 · light band", PlanDiff.prescription(Exercise(name = "X band", sets = 3, reps = 12, load = "band", band = "light", weight = 5.0), "kg"))
        assertTrue(PlanDiff.prescription(ex("Pallof Press", "pallof_press"), "kg").endsWith("stack or band"))
    }

    @Suppress("unused") private fun JsonObject.str(k: String) = this[k]?.jsonPrimitive?.content
}
