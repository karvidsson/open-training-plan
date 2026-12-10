package app.opentraining

import app.opentraining.otp.Catalogue
import app.opentraining.otp.Exercise
import app.opentraining.otp.Load
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Every library entry is loaded the way spec/catalogue/exercises.json says, with nothing hardcoded in the app. */
class CatalogueLoadTest {
    private val entries = Catalogue.default.entries
    private fun ex(id: String, name: String) = Exercise(exerciseId = id, name = name, sets = 3, reps = 10)

    @Test fun theBundledCatalogueIsFound() = assertTrue("${entries.size} entries", entries.size >= 200)

    @Test fun everyBandAndStackEntryIsDetected() {
        val band = entries.filter { it.load == "band" }
        val stack = entries.filter { it.load == "stack" }
        assertTrue(band.isNotEmpty() && stack.isNotEmpty())
        for (e in band) {
            assertTrue(e.id, ex(e.id, e.name).isBand)
            assertFalse(e.id, ex(e.id, e.name).isStack)
        }
        for (e in stack) {
            assertTrue(e.id, ex(e.id, e.name).isStack)
            assertFalse(e.id, ex(e.id, e.name).isBand)
        }
    }

    @Test fun everyEntryGetsItsLoadAndOptions() {
        for (e in entries) {
            val x = ex(e.id, e.name)
            val expected = Load.of(e.loadOptions.firstOrNull() ?: e.load) ?: Load.FREE
            assertEquals(e.id, expected, x.effectiveLoad)
            assertEquals(e.id, e.isBodyweight, x.isBodyweight)
            val options = e.loadOptions.mapNotNull { Load.of(it) }.distinct()
            assertEquals(e.id, if (options.size > 1) options else emptyList<Load>(), x.options)
        }
    }

    @Test fun machinesWithoutAStackAreNotStack() {
        // "Rowing Machine" sounds like a stack by name; the catalogue says it has no load.
        assertFalse(ex("rowing_machine", "Rowing Machine").isStack)
        assertEquals(Load.FREE, ex("rowing_machine", "Rowing Machine").effectiveLoad)
    }

    @Test fun everyIllustrationShips() {
        val spec = File("../../spec")
        for (e in entries) {
            val path = e.illustration ?: continue
            assertTrue(path, File(spec, path).isFile)
            assertEquals(e.id, "illustrations/${e.id}.svg", path)
            assertEquals(e.id, 3, e.cues.size)
        }
    }
}
