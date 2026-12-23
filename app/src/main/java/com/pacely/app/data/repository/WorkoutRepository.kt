package com.pacely.app.data.repository

import com.pacely.app.data.db.SplitDao
import com.pacely.app.data.db.SplitEntity
import com.pacely.app.data.db.TrackPointDao
import com.pacely.app.data.db.TrackPointEntity
import com.pacely.app.data.db.WorkoutDao
import com.pacely.app.data.db.WorkoutEntity
import com.pacely.app.domain.model.ActivityType
import com.pacely.app.domain.model.GeoPoint
import com.pacely.app.domain.tracking.PolylineCodec
import com.pacely.app.domain.model.Split
import com.pacely.app.domain.model.WorkoutStatus
import java.time.Instant
import java.time.ZoneId
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WorkoutRepository @Inject constructor(
    private val workoutDao: WorkoutDao,
    private val trackPointDao: TrackPointDao,
    private val splitDao: SplitDao,
) {
    fun observeCompleted() = workoutDao.observeCompleted()
    fun observeLatest() = workoutDao.observeLatest()
    fun observeWorkout(id: Long) = workoutDao.observeById(id)
    fun observeSplits(id: Long) = splitDao.observeForWorkout(id)
    fun observeCount() = workoutDao.observeCount()
    fun observeTotalDistance() = workoutDao.observeTotalDistance()

    suspend fun getWorkout(id: Long) = workoutDao.getById(id)
    suspend fun getUnfinished() = workoutDao.getUnfinished()
    suspend fun getTrackPoints(id: Long) = trackPointDao.getForWorkout(id)
    suspend fun maxSegment(id: Long) = trackPointDao.maxSegment(id)

    suspend fun createWorkout(type: ActivityType, startTime: Long): Long =
        workoutDao.insert(
            WorkoutEntity(
                uuid = UUID.randomUUID().toString(),
                type = type,
                status = WorkoutStatus.ACTIVE,
                title = defaultTitle(type, startTime),
                startTime = startTime,
            ),
        )

    suspend fun addPoint(point: TrackPointEntity) = trackPointDao.insert(point)

    suspend fun update(workout: WorkoutEntity) =
        workoutDao.update(workout.copy(updatedAt = System.currentTimeMillis()))

    suspend fun replaceSplits(workoutId: Long, splits: List<Split>) {
        splitDao.deleteForWorkout(workoutId)
        splitDao.insertAll(
            splits.map {
                SplitEntity(
                    workoutId = workoutId,
                    splitIndex = it.index,
                    distanceM = it.distanceM,
                    durationMs = it.durationMs,
                    paceSecPerKm = it.paceSecPerKm,
                )
            },
        )
    }

    suspend fun rename(id: Long, title: String, notes: String?) {
        val w = workoutDao.getById(id) ?: return
        update(w.copy(title = title.ifBlank { w.title }, notes = notes))
    }

    /**
     * Rewrites routes saved in the old polyline format (which could crash the decoder) from
     * the raw track points. Idempotent; runs at startup and is a no-op once everything is v2.
     */
    suspend fun repairLegacyPolylines() {
        for (row in workoutDao.getLegacyPolylines()) {
            val segments = trackPointDao.getForWorkout(row.id)
                .groupBy { it.segment }
                .toSortedMap()
                .values
                .map { pts -> PolylineCodec.simplify(pts.map { GeoPoint(it.lat, it.lng) }) }
            val repaired = if (segments.any { it.isNotEmpty() }) {
                PolylineCodec.encodeSegments(segments)
            } else {
                PolylineCodec.encodeSegments(PolylineCodec.decodeSegments(row.polyline))
            }
            workoutDao.setPolyline(row.id, repaired.ifEmpty { null })
        }
    }

    private val _deleted = kotlinx.coroutines.flow.MutableSharedFlow<Long>(extraBufferCapacity = 4)

    /** Ids of workouts just soft-deleted — the app shows one "Undo" snackbar for these. */
    val deleted: kotlinx.coroutines.flow.SharedFlow<Long> = _deleted

    /** Soft delete (undo-able). */
    suspend fun delete(id: Long) {
        workoutDao.setDeleted(id, true)
        _deleted.tryEmit(id)
    }
    suspend fun undoDelete(id: Long) = workoutDao.setDeleted(id, false)

    /** Used when discarding a workout right after recording. */
    suspend fun discard(id: Long) = workoutDao.hardDelete(id)

    companion object {
        fun defaultTitle(type: ActivityType, startTime: Long): String {
            val hour = Instant.ofEpochMilli(startTime).atZone(ZoneId.systemDefault()).hour
            val part = when (hour) {
                in 5..11 -> "Morning"
                in 12..16 -> "Afternoon"
                in 17..20 -> "Evening"
                else -> "Night"
            }
            return "$part ${if (type == ActivityType.RUN) "Run" else "Walk"}"
        }
    }
}
