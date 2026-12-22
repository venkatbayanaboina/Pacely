package com.pacely.app.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.pacely.app.domain.model.ActivityType
import com.pacely.app.domain.model.WorkoutStatus

@Entity(
    tableName = "workouts",
    indices = [Index("startTime"), Index("status"), Index(value = ["uuid"], unique = true)],
)
data class WorkoutEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uuid: String,
    val type: ActivityType,
    val status: WorkoutStatus,
    val title: String,
    val startTime: Long,
    val endTime: Long? = null,
    val movingTimeMs: Long = 0,
    val distanceM: Double = 0.0,
    val steps: Int = 0,
    val avgPaceSecPerKm: Double? = null,
    val bestPaceSecPerKm: Double? = null,
    val avgCadence: Int? = null,
    val elevationGainM: Double = 0.0,
    val elevationLossM: Double = 0.0,
    val calories: Int = 0,
    val polyline: String? = null,
    val notes: String? = null,
    val updatedAt: Long = System.currentTimeMillis(),
    val syncedAt: Long? = null,
    val deleted: Boolean = false,
)

@Entity(
    tableName = "track_points",
    foreignKeys = [
        ForeignKey(
            entity = WorkoutEntity::class,
            parentColumns = ["id"],
            childColumns = ["workoutId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("workoutId")],
)
data class TrackPointEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val workoutId: Long,
    val segment: Int,
    val lat: Double,
    val lng: Double,
    val altitude: Double?,
    val accuracy: Float,
    val speed: Float,
    val cumulativeDistanceM: Double,
    val timestamp: Long,
)

@Entity(
    tableName = "splits",
    foreignKeys = [
        ForeignKey(
            entity = WorkoutEntity::class,
            parentColumns = ["id"],
            childColumns = ["workoutId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("workoutId")],
)
data class SplitEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val workoutId: Long,
    val splitIndex: Int,
    val distanceM: Double,
    val durationMs: Long,
    val paceSecPerKm: Double,
    val elevationDeltaM: Double = 0.0,
)

@Entity(tableName = "daily_steps")
data class DailyStepsEntity(
    /** ISO local date, e.g. 2026-12-22 */
    @PrimaryKey val date: String,
    val steps: Int,
    val distanceM: Double,
    val calories: Int,
    val activeMinutes: Int = 0,
    val goal: Int,
)

/** Lightweight projection for the history list (no notes etc.). */
data class WorkoutSummary(
    val id: Long,
    val type: ActivityType,
    val title: String,
    val startTime: Long,
    val movingTimeMs: Long,
    val distanceM: Double,
    val avgPaceSecPerKm: Double?,
    val steps: Int,
    val polyline: String?,
)
