package app.opentraining.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Upsert
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable

/** Every imported plan version. Exactly one row is active: the plan Today trains from. */
@Serializable
@Entity(tableName = "plans", indices = [Index("planId")])
data class PlanRow(
    @PrimaryKey(autoGenerate = true) val rowId: Long = 0,
    val planId: String,
    val version: Int,
    val name: String,
    /** The full OTP document as text, exactly as imported. */
    val json: String,
    val importedAt: Long,
    val active: Boolean,
    /** Training weekdays (0 = Monday), comma separated, for plans without a weekly schedule. Added in DB version 2. */
    val days: String? = null,
)

/** The next target per exercise, shared by every session and plan version it appears in. */
@Serializable
@Entity(tableName = "exercise_state")
data class ExerciseStateRow(
    @PrimaryKey val key: String,
    val name: String,
    val weight: Double?,
    val reps: Int?,
    val failStreak: Int,
    val updatedAt: Long,
    /** Band exercises (key "<exercise>@band"): the id of the next target band in Settings › My bands. DB version 3. */
    val band: String? = null,
)

/** One finished run of a session: a snapshot, so history stays true when the plan changes. */
@Serializable
@Entity(tableName = "workouts")
data class WorkoutRow(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val planId: String,
    val planVersion: Int,
    val sessionKey: String,
    val sessionName: String,
    val units: String,
    val startedAt: Long,
    val finishedAt: Long,
    val warmupDone: Int,
    val warmupTotal: Int,
    /** Progression messages shown at the end of the run, one per line. */
    val changes: String,
    /** JSON list of the exercise_state rows before this run, for undo. */
    val undo: String?,
    /** "too-easy", "about-right" or "too-hard": how the run felt. Stays on the phone; goes into review prompts. DB version 2. */
    val feel: String? = null,
)

@Serializable
@Entity(tableName = "sets", indices = [Index("workoutId"), Index("exerciseKey")])
data class SetRow(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val workoutId: Long,
    val exerciseKey: String,
    val exerciseName: String,
    val exerciseOrder: Int,
    val setIndex: Int,
    val targetReps: Int,
    /** Null when the set was not done. */
    val reps: Int?,
    val weight: Double?,
    val durationS: Int?,
    /** The band used, as it was then (Bands.snapshot): colour, label and id. Null when no band. DB version 3. */
    val band: String? = null,
)

data class SetWithDate(
    val workoutId: Long,
    val finishedAt: Long,
    val sessionName: String,
    val units: String,
    val exerciseKey: String,
    val exerciseName: String,
    val setIndex: Int,
    val reps: Int?,
    val weight: Double?,
    val band: String? = null,
)

data class ExerciseSummary(val exerciseKey: String, val exerciseName: String, val lastAt: Long)

@Dao
interface PlanDao {
    @Query("SELECT * FROM plans WHERE active = 1 LIMIT 1")
    fun active(): Flow<PlanRow?>

    @Query("SELECT * FROM plans WHERE active = 1 LIMIT 1")
    suspend fun activeNow(): PlanRow?

    @Query("SELECT * FROM plans WHERE planId = :planId ORDER BY version DESC, importedAt DESC")
    fun versions(planId: String): Flow<List<PlanRow>>

    @Query("SELECT MIN(importedAt) FROM plans WHERE planId = :planId")
    suspend fun firstImport(planId: String): Long?

    @Query("UPDATE plans SET active = 0")
    suspend fun deactivateAll()

    @Query("UPDATE plans SET active = (rowId = :rowId)")
    suspend fun activate(rowId: Long)

    @Insert
    suspend fun insert(row: PlanRow): Long

    @Query("SELECT * FROM plans")
    suspend fun all(): List<PlanRow>

    @Query("DELETE FROM plans")
    suspend fun clear()

    @Query("DELETE FROM plans WHERE planId = :planId")
    suspend fun deletePlan(planId: String)

    @Query("UPDATE plans SET active = (rowId = (SELECT rowId FROM plans ORDER BY importedAt DESC, rowId DESC LIMIT 1))")
    suspend fun activateLatest()

    @Insert
    suspend fun insertAll(rows: List<PlanRow>)

    @Query("DELETE FROM plans WHERE rowId = :rowId")
    suspend fun deleteRow(rowId: Long)

    @Query("UPDATE plans SET days = :days WHERE planId = :planId")
    suspend fun setDays(planId: String, days: String?)

    @Query("SELECT COUNT(*) FROM plans")
    suspend fun count(): Int
}

@Dao
interface StateDao {
    @Query("SELECT * FROM exercise_state")
    fun all(): Flow<List<ExerciseStateRow>>

    @Query("SELECT * FROM exercise_state")
    suspend fun allNow(): List<ExerciseStateRow>

    @Query("SELECT * FROM exercise_state WHERE `key` = :key")
    suspend fun get(key: String): ExerciseStateRow?

    @Upsert
    suspend fun upsert(row: ExerciseStateRow)

    @Upsert
    suspend fun upsertAll(rows: List<ExerciseStateRow>)

    @Query("DELETE FROM exercise_state WHERE `key` = :key")
    suspend fun delete(key: String)

    @Query("DELETE FROM exercise_state")
    suspend fun clear()
}

@Dao
interface WorkoutDao {
    @Insert
    suspend fun insert(row: WorkoutRow): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSets(rows: List<SetRow>)

    @Query("SELECT * FROM workouts ORDER BY finishedAt DESC")
    fun recent(): Flow<List<WorkoutRow>>

    @Query("SELECT * FROM workouts ORDER BY finishedAt DESC LIMIT :limit")
    suspend fun recentNow(limit: Int): List<WorkoutRow>

    @Query("SELECT * FROM workouts WHERE id = :id")
    suspend fun get(id: Long): WorkoutRow?

    @Query("SELECT * FROM sets WHERE workoutId = :id ORDER BY exerciseOrder, setIndex")
    suspend fun sets(id: Long): List<SetRow>

    @Query("SELECT * FROM sets ORDER BY workoutId, exerciseOrder, setIndex")
    fun allSets(): Flow<List<SetRow>>

    @Query(
        """SELECT s.workoutId, w.finishedAt, w.sessionName, w.units, s.exerciseKey, s.exerciseName, s.setIndex, s.reps, s.weight, s.band
           FROM sets s JOIN workouts w ON w.id = s.workoutId
           WHERE s.exerciseKey = :key ORDER BY w.finishedAt, s.setIndex"""
    )
    fun setsFor(key: String): Flow<List<SetWithDate>>

    @Query(
        """SELECT s.exerciseKey, s.exerciseName, MAX(w.finishedAt) AS lastAt
           FROM sets s JOIN workouts w ON w.id = s.workoutId
           WHERE s.reps IS NOT NULL GROUP BY s.exerciseKey ORDER BY lastAt DESC"""
    )
    fun exercises(): Flow<List<ExerciseSummary>>

    @Query("UPDATE workouts SET undo = NULL, changes = :changes WHERE id = :id")
    suspend fun markUndone(id: Long, changes: String)

    @Query("DELETE FROM workouts WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM sets WHERE workoutId = :id")
    suspend fun deleteSets(id: Long)

    @Query("SELECT * FROM workouts")
    suspend fun allWorkouts(): List<WorkoutRow>

    @Query("SELECT * FROM sets")
    suspend fun allSetsNow(): List<SetRow>

    @Query("DELETE FROM workouts")
    suspend fun clearWorkouts()

    @Query("DELETE FROM sets")
    suspend fun clearSets()

    @Insert
    suspend fun insertWorkouts(rows: List<WorkoutRow>)

    @Query("UPDATE workouts SET feel = :feel WHERE id = :id")
    suspend fun setFeel(id: Long, feel: String?)

    @Query("SELECT * FROM workouts WHERE id = :id")
    fun watch(id: Long): Flow<WorkoutRow?>

    @Query("SELECT * FROM sets WHERE workoutId = :id ORDER BY exerciseOrder, setIndex")
    fun watchSets(id: Long): Flow<List<SetRow>>

    /** The sets of the latest workout that did this exercise, for the "last time" column. */
    @Query(
        """SELECT * FROM sets WHERE exerciseKey = :key AND workoutId = (
             SELECT s.workoutId FROM sets s JOIN workouts w ON w.id = s.workoutId
             WHERE s.exerciseKey = :key AND s.reps IS NOT NULL ORDER BY w.finishedAt DESC LIMIT 1)
           ORDER BY setIndex"""
    )
    suspend fun lastSets(key: String): List<SetRow>

    @Query("SELECT COUNT(*) FROM workouts")
    suspend fun count(): Int

    @Transaction
    suspend fun deleteWorkout(id: Long) {
        deleteSets(id)
        delete(id)
    }
}

@Database(entities = [PlanRow::class, ExerciseStateRow::class, WorkoutRow::class, SetRow::class], version = 3, exportSchema = true)
abstract class AppDb : RoomDatabase() {
    abstract fun plans(): PlanDao
    abstract fun states(): StateDao
    abstract fun workouts(): WorkoutDao

    companion object {
        fun open(context: Context): AppDb =
            Room.databaseBuilder(context, AppDb::class.java, "open-training.db").addMigrations(MIGRATION_1_2, MIGRATION_2_3).build()

        /** v0.2.0: training days per plan, and how a workout felt. Both new columns are nullable; nothing is lost. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE plans ADD COLUMN days TEXT")
                db.execSQL("ALTER TABLE workouts ADD COLUMN feel TEXT")
            }
        }

        /** v0.3.0: the band used per logged set, and the next band per band exercise. Nullable columns; nothing is lost. */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE sets ADD COLUMN band TEXT")
                db.execSQL("ALTER TABLE exercise_state ADD COLUMN band TEXT")
            }
        }
    }
}
