package app.opentraining.data

import app.opentraining.otp.ImportResult
import app.opentraining.otp.OtpParser
import app.opentraining.otp.PlanJson
import app.opentraining.otp.formatWeight
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class SavedWeightsTest {
    private val empty = ExerciseStateRow("deadlift.trap_bar", "Trap Bar Deadlift", null, 5, 0, 0)

    @Test
    fun blankKgRevisionKeepsAndConvertsTheSavedPoundTarget() {
        val first = parse(plan(1, "lb", "135"))
        val revision = parse(plan(2, "kg", "null"))
        val saved = empty.withImportedWeight(first.plan.sessions.single().exercises.single().weight, first.plan.units, 1)
        val revised = saved.withImportedWeight(revision.plan.sessions.single().exercises.single().weight, revision.plan.units, 2)

        assertSame(saved, revised)
        val target = revised.weightIn(revision.plan.units)!!
        assertEquals(61.23496995, target, 0.00000001)
        assertEquals("61.2", formatWeight(target))
        assertEquals(135.0, revised.weightIn("lb")!!, 0.0)

        val exported = PlanJson.withCurrentWeights(revision.raw) { _, _ -> revised.weightIn(revision.plan.units) }
        assertEquals(target, parse(PlanJson.document(exported)).plan.sessions.single().exercises.single().weight!!, 0.0)
    }

    @Test
    fun explicitTargetWithTheSameNumberButADifferentUnitReplacesTheOldTarget() {
        val saved = empty.withImportedWeight(135.0, "lb", 1).copy(failStreak = 2)
        val revised = saved.withImportedWeight(135.0, "kg", 2)
        assertEquals("kg", revised.weightUnits)
        assertEquals(135.0, revised.weightIn("kg")!!, 0.0)
        assertEquals(297.624, revised.weightIn("lb")!!, 0.001)
        assertEquals(0, revised.failStreak)
        assertSame(revised, revised.withImportedWeight(135.0, "kg", 3))
    }

    @Test
    fun legacyBackupKeepsItsNumberButDoesNotGuessItsUnit() {
        val legacy = Json.decodeFromString(
            ExerciseStateRow.serializer(),
            """{"key":"deadlift.trap_bar","name":"Trap Bar Deadlift","weight":135,"reps":5,"failStreak":0,"updatedAt":1}""",
        )
        assertEquals(135.0, legacy.weight!!, 0.0)
        assertNull(legacy.weightIn("kg"))
        assertNull(legacy.weightIn("lb"))
        assertSame(legacy, legacy.withImportedWeight(null, "kg", 2))
        assertEquals(60.0, legacy.withImportedWeight(60.0, "kg", 2).weightIn("kg")!!, 0.0)
    }

    @Test
    fun aTaggedWeightSurvivesBackupSerialization() {
        val original = empty.withImportedWeight(0.0, "kg", 1)
        val encoded = Json.encodeToString(ExerciseStateRow.serializer(), original)
        val restored = Json.decodeFromString(ExerciseStateRow.serializer(), encoded)
        assertEquals(original, restored)
        assertEquals(0.0, restored.weightIn("lb")!!, 0.0)
        assertNull(empty.weightIn("lb"))
    }

    private fun parse(text: String) = OtpParser.parse(text) as ImportResult.Ok

    private fun plan(version: Int, units: String, weight: String): String {
        val revision = if (version == 2) ""","based_on":{"id":"unit-demo","version":1},"changes":[{"type":"changed","target":"units","reason":"Use kilograms"}]""" else ""
        return """{"otp":"1.0","plan":{"id":"unit-demo","version":$version,"name":"Unit demo","units":"$units","sessions":[{"key":"A","name":"A","exercises":[{"exercise_id":"deadlift.trap_bar","name":"Trap Bar Deadlift","sets":1,"reps":5,"weight":$weight}]}]$revision}}"""
    }
}
