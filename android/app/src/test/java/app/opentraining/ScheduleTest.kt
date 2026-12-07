package app.opentraining

import app.opentraining.training.DraftExercise
import app.opentraining.training.DraftSet
import app.opentraining.training.Schedule
import app.opentraining.training.SetRef
import app.opentraining.training.WorkoutDraft
import app.opentraining.training.restAfter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScheduleTest {
    // --- default day spread -----------------------------------------------------------------

    @Test fun spreadKeepsRestBetweenSessions() {
        assertEquals(listOf(0), Schedule.defaultDays(1))
        assertEquals(listOf(0, 3), Schedule.defaultDays(2))
        assertEquals(listOf(0, 2, 4), Schedule.defaultDays(3))
        assertEquals(listOf(0, 1, 3, 4), Schedule.defaultDays(4))
    }

    @Test fun spreadHasOneDayPerSessionAndStaysInTheWeek() {
        for (n in 1..7) {
            val d = Schedule.defaultDays(n)
            assertEquals(n, d.size)
            assertEquals(d.sorted().distinct(), d)
            assertTrue(d.all { it in 0..6 })
        }
        assertEquals(7, Schedule.defaultDays(12).size)
        assertEquals(1, Schedule.defaultDays(0).size)
    }

    @Test fun daysRoundTrip() {
        assertEquals(listOf(0, 2, 4), Schedule.parseDays(Schedule.formatDays(setOf(4, 0, 2))))
        assertNull(Schedule.parseDays(null))
        assertNull(Schedule.parseDays(""))
        assertEquals(listOf(1, 6), Schedule.parseDays("6, 1, 9, x"))
        assertEquals("Mon · Wed · Fri", Schedule.dayNames(listOf(4, 0, 2)))
    }

    // --- stale workouts -----------------------------------------------------------------------

    @Test fun staleAfterSixHours() {
        val h = 3600_000L
        assertFalse(Schedule.isStale(0, 2 * h))
        assertFalse(Schedule.isStale(0, 6 * h))
        assertTrue(Schedule.isStale(0, 6 * h + 1))
        assertTrue(Schedule.isStale(0, 30 * h))
    }

    // --- week mapping -------------------------------------------------------------------------

    private val keys = listOf("d1", "d2", "d3")

    @Test fun sevenDayScheduleMapsStraight() {
        val w = Schedule.week(keys, listOf("d1", "rest", "d2", "rest", "d3", "rest", "rest"), null, 2, 10, null, false)
        assertEquals(listOf("d1", null, "d2", null, "d3", null, null), w)
    }

    @Test fun chosenDaysTakeSessionsInOrderFromTheLastDone() {
        // Today is Monday, last done d2: Mon d3, Wed d1, Fri d2.
        val w = Schedule.week(keys, emptyList(), listOf(0, 2, 4), 0, 3, "d2", false)
        assertEquals(listOf("d3", null, "d1", null, "d2", null, null), w)
    }

    @Test fun doneTodayKeepsTodaysSessionAndMovesOn() {
        val w = Schedule.week(keys, emptyList(), listOf(0, 2, 4), 0, 3, "d1", true)
        assertEquals("d1", w[0]); assertEquals("d2", w[2]); assertEquals("d3", w[4])
    }

    @Test fun noScheduleNoDaysIsAllNull() = assertEquals(List(7) { null }, Schedule.week(keys, emptyList(), null, 0, 0, null, false))

    // --- rest after a set ---------------------------------------------------------------------

    private fun ex(name: String, vararg reps: Int?) = DraftExercise(0, name, name, 8, 30.0, false, 0, reps.map { DraftSet(it) })
    private fun draft(vararg e: DraftExercise) = WorkoutDraft(1, "p", 1, "A", "A", "kg", 0, emptyList(), emptyList(), e.toList())

    @Test fun restBetweenSetsUsesThePlansRest() =
        assertEquals(SetRef(0, 1), restAfter(draft(ex("Squat", 8, null)), 0, 90, 120)?.next)

    @Test fun restBetweenExercises() {
        val r = restAfter(draft(ex("Squat", 8, 8), ex("Row", null, null)), 0, 90, 120)
        assertEquals(90, r?.seconds); assertEquals(SetRef(1, 0), r?.next)
    }

    @Test fun defaultRestWhenThePlanGivesNone() = assertEquals(120, restAfter(draft(ex("Squat", 8, null)), 0, null, 120)?.seconds)

    @Test fun noRestAfterTheFinalSet() = assertNull(restAfter(draft(ex("Squat", 8, 8), ex("Row", 8, 6)), 1, 90, 120))

    @Test fun noRestWhenThePlanSaysZero() = assertNull(restAfter(draft(ex("Squat", 8, null)), 0, 0, 120))

    @Test fun skippedEarlierSetIsStillNext() =
        assertEquals(SetRef(0, 1), restAfter(draft(ex("Squat", 8, null), ex("Row", 8, 8)), 1, 60, 120)?.next)
}
