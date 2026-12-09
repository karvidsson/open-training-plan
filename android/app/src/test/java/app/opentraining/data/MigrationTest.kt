package app.opentraining.data

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import app.opentraining.BuildConfig
import org.junit.After
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Upgrading keeps every plan, target, workout and set; the new band columns start empty. Checked against the exported schemas. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MigrationTest {
    private val name = "migration-test.db"

    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), AppDb::class.java)

    private var room: AppDb? = null

    /** The exported schemas are debug assets only (see build.gradle.kts), so release unit-test runs skip this. */
    @Before fun debugOnly() = assumeTrue("Room schemas ship in debug assets only", BuildConfig.DEBUG)

    @After fun close() { room?.close() }

    private fun seedV2() = helper.createDatabase(name, 2).apply {
        execSQL("INSERT INTO plans (rowId, planId, version, name, json, importedAt, active, days) VALUES (1, 'p', 1, 'Plan', '{}', 100, 1, '0,2,4')")
        execSQL("INSERT INTO exercise_state (`key`, name, weight, reps, failStreak, updatedAt) VALUES ('lat_pulldown', 'Lat Pulldown', 30.0, 8, 1, 200)")
        execSQL("INSERT INTO workouts (id, planId, planVersion, sessionKey, sessionName, units, startedAt, finishedAt, warmupDone, warmupTotal, changes, undo, feel) " +
            "VALUES (7, 'p', 1, 'A', 'Pull', 'kg', 1000, 2000, 2, 3, 'Lat Pulldown: 27 -> 30 kg next time', '[]', 'about-right')")
        execSQL("INSERT INTO sets (id, workoutId, exerciseKey, exerciseName, exerciseOrder, setIndex, targetReps, reps, weight, durationS) VALUES (1, 7, 'lat_pulldown', 'Lat Pulldown', 0, 0, 8, 8, 27.0, NULL)")
        execSQL("INSERT INTO sets (id, workoutId, exerciseKey, exerciseName, exerciseOrder, setIndex, targetReps, reps, weight, durationS) VALUES (2, 7, 'lat_pulldown', 'Lat Pulldown', 0, 1, 8, NULL, NULL, NULL)")
        close()
    }

    @Test fun migrate2To3KeepsEverything() {
        seedV2()
        // Room validates the migrated tables against schemas/3.json.
        helper.runMigrationsAndValidate(name, 3, true, AppDb.MIGRATION_2_3).use { db ->
            db.query("SELECT weight, reps, band FROM sets ORDER BY id").use { c ->
                c.moveToFirst(); assertEquals(27.0, c.getDouble(0), 0.0); assertEquals(8, c.getInt(1)); assertEquals(true, c.isNull(2))
                c.moveToNext(); assertEquals(true, c.isNull(1))
            }
            db.query("SELECT weight, failStreak, band FROM exercise_state").use { c ->
                c.moveToFirst(); assertEquals(30.0, c.getDouble(0), 0.0); assertEquals(1, c.getInt(1)); assertEquals(true, c.isNull(2))
            }
        }
        // And the app's own DAOs read it, then store a band set.
        val db = Room.databaseBuilder(ApplicationProvider.getApplicationContext(), AppDb::class.java, name)
            .addMigrations(AppDb.MIGRATION_1_2, AppDb.MIGRATION_2_3).allowMainThreadQueries().build().also { room = it }
        runBlocking {
            assertEquals("0,2,4", db.plans().activeNow()!!.days)
            assertEquals("about-right", db.workouts().get(7)!!.feel)
            val sets = db.workouts().sets(7)
            assertEquals(2, sets.size)
            assertNull(sets[0].band)
            assertEquals(30.0, db.states().get("lat_pulldown")!!.weight!!, 0.0)
            db.workouts().insertSets(listOf(SetRow(workoutId = 7, exerciseKey = "pallof_press", exerciseName = "Pallof Press", exerciseOrder = 1,
                setIndex = 0, targetReps = 10, reps = 10, weight = null, durationS = null, band = "{\"id\":\"b2\",\"color\":\"red\"}")))
            db.states().upsert(ExerciseStateRow("pallof_press@band", "Pallof Press", null, 10, 0, 3000, band = "b3"))
            assertEquals("{\"id\":\"b2\",\"color\":\"red\"}", db.workouts().sets(7).last().band)
            assertEquals("b3", db.states().get("pallof_press@band")!!.band)
        }
    }

    @Test fun migrate1To3() {
        helper.createDatabase(name, 1).apply {
            execSQL("INSERT INTO plans (rowId, planId, version, name, json, importedAt, active) VALUES (1, 'p', 1, 'Plan', '{}', 100, 1)")
            execSQL("INSERT INTO workouts (id, planId, planVersion, sessionKey, sessionName, units, startedAt, finishedAt, warmupDone, warmupTotal, changes, undo) " +
                "VALUES (1, 'p', 1, 'A', 'A', 'kg', 1, 2, 0, 0, '', NULL)")
            execSQL("INSERT INTO sets (id, workoutId, exerciseKey, exerciseName, exerciseOrder, setIndex, targetReps, reps, weight, durationS) VALUES (1, 1, 'squat', 'Squat', 0, 0, 5, 5, 60.0, NULL)")
            close()
        }
        helper.runMigrationsAndValidate(name, 3, true, AppDb.MIGRATION_1_2, AppDb.MIGRATION_2_3).use { db ->
            db.query("SELECT COUNT(*) FROM sets WHERE weight = 60.0 AND band IS NULL").use { c -> c.moveToFirst(); assertEquals(1, c.getInt(0)) }
        }
    }
}
