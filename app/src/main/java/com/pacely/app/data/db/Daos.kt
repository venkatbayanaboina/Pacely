package com.pacely.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface WorkoutDao {
    @Insert
    suspend fun insert(workout: WorkoutEntity): Long

    @Update
    suspend fun update(workout: WorkoutEntity)

    @Query("SELECT * FROM workouts WHERE id = :id")
    suspend fun getById(id: Long): WorkoutEntity?

    @Query("SELECT * FROM workouts WHERE id = :id")
    fun observeById(id: Long): Flow<WorkoutEntity?>

    @Query("SELECT * FROM workouts WHERE status != 'COMPLETED' AND deleted = 0 ORDER BY startTime DESC LIMIT 1")
    suspend fun getUnfinished(): WorkoutEntity?

    @Query(
        """SELECT id, type, title, startTime, movingTimeMs, distanceM, avgPaceSecPerKm, steps, polyline
           FROM workouts WHERE status = 'COMPLETED' AND deleted = 0 ORDER BY startTime DESC""",
    )
    fun observeCompleted(): Flow<List<WorkoutSummary>>

    @Query(
        """SELECT id, type, title, startTime, movingTimeMs, distanceM, avgPaceSecPerKm, steps, polyline
           FROM workouts WHERE status = 'COMPLETED' AND deleted = 0 ORDER BY startTime DESC LIMIT 1""",
    )
    fun observeLatest(): Flow<WorkoutSummary?>

    @Query("UPDATE workouts SET deleted = :deleted, updatedAt = :now WHERE id = :id")
    suspend fun setDeleted(id: Long, deleted: Boolean, now: Long = System.currentTimeMillis())

    @Query("DELETE FROM workouts WHERE id = :id")
    suspend fun hardDelete(id: Long)

    @Query("SELECT id, polyline FROM workouts WHERE polyline IS NOT NULL AND polyline != '' AND polyline NOT LIKE '2:%'")
    suspend fun getLegacyPolylines(): List<WorkoutPolyline>

    @Query("UPDATE workouts SET polyline = :polyline WHERE id = :id")
    suspend fun setPolyline(id: Long, polyline: String?)

    @Query("SELECT COUNT(*) FROM workouts WHERE status = 'COMPLETED' AND deleted = 0")
    fun observeCount(): Flow<Int>

    @Query("SELECT COALESCE(SUM(distanceM), 0) FROM workouts WHERE status = 'COMPLETED' AND deleted = 0")
    fun observeTotalDistance(): Flow<Double>
}

data class WorkoutPolyline(val id: Long, val polyline: String?)

@Dao
interface TrackPointDao {
    @Insert
    suspend fun insert(point: TrackPointEntity)

    @Query("SELECT * FROM track_points WHERE workoutId = :workoutId ORDER BY timestamp")
    suspend fun getForWorkout(workoutId: Long): List<TrackPointEntity>

    @Query("SELECT COALESCE(MAX(segment), 0) FROM track_points WHERE workoutId = :workoutId")
    suspend fun maxSegment(workoutId: Long): Int
}

@Dao
interface SplitDao {
    @Insert
    suspend fun insertAll(splits: List<SplitEntity>)

    @Query("DELETE FROM splits WHERE workoutId = :workoutId")
    suspend fun deleteForWorkout(workoutId: Long)

    @Query("SELECT * FROM splits WHERE workoutId = :workoutId ORDER BY splitIndex")
    fun observeForWorkout(workoutId: Long): Flow<List<SplitEntity>>
}

@Dao
interface DailyStepsDao {
    @Upsert
    suspend fun upsert(day: DailyStepsEntity)

    @Query("SELECT * FROM daily_steps WHERE date = :date")
    fun observeDay(date: String): Flow<DailyStepsEntity?>

    @Query("SELECT * FROM daily_steps WHERE date = :date")
    suspend fun getDay(date: String): DailyStepsEntity?

    @Query("SELECT * FROM daily_steps WHERE date BETWEEN :from AND :to ORDER BY date")
    fun observeRange(from: String, to: String): Flow<List<DailyStepsEntity>>
}
