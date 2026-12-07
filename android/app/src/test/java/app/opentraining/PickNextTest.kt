package app.opentraining

import app.opentraining.ui.pickNext
import app.opentraining.ui.sessionTitle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PickNextTest {
    private val keys = listOf("A", "B", "C")
    // Mon A, Wed B, Fri C
    private val week = mapOf(0 to "A", 2 to "B", 4 to "C")

    @Test fun noScheduleRotatesAfterLastDone() {
        val p = pickNext(keys, { null }, false, 0, "Power", "A")
        assertEquals("B", p.key); assertEquals("Done today: Power. Next time:", p.label)
    }

    @Test fun noScheduleFirstTime() {
        val p = pickNext(keys, { null }, false, 0, null, null)
        assertEquals("A", p.key); assertNull(p.label)
    }

    @Test fun noScheduleWrapsAround() = assertEquals("A", pickNext(keys, { null }, false, 3, null, "C").key)

    @Test fun scheduledTodayNotDone() {
        val p = pickNext(keys, { week[it] }, true, 0, null, null)
        assertEquals("A", p.key); assertNull(p.label)
    }

    @Test fun scheduledTodayDoneShowsNextDay() {
        val p = pickNext(keys, { week[it] }, true, 0, "Power", "A")
        assertEquals("B", p.key); assertEquals("Done today: Power. Next up, Wednesday:", p.label)
    }

    @Test fun restDayTomorrow() {
        val p = pickNext(keys, { week[it] }, true, 1, null, "A")
        assertEquals("B", p.key); assertEquals("Rest day. Next up, tomorrow:", p.label)
    }

    @Test fun titles() {
        assertEquals("Session A · Power", sessionTitle("A", "Power"))
        assertEquals("Day 1 - Ground Force", sessionTitle("day-1", "Day 1 - Ground Force"))
    }
}
