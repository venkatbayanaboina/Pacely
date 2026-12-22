package com.pacely.app.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import com.pacely.app.domain.model.ActivityType
import com.pacely.app.domain.model.WorkoutStatus

@Database(
    entities = [WorkoutEntity::class, TrackPointEntity::class, SplitEntity::class, DailyStepsEntity::class],
    version = 1,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class PacelyDatabase : RoomDatabase() {
    abstract fun workoutDao(): WorkoutDao
    abstract fun trackPointDao(): TrackPointDao
    abstract fun splitDao(): SplitDao
    abstract fun dailyStepsDao(): DailyStepsDao

    companion object {
        const val NAME = "pacely.db"
    }
}

class Converters {
    @TypeConverter fun fromType(v: ActivityType): String = v.name
    @TypeConverter fun toType(v: String): ActivityType = ActivityType.valueOf(v)
    @TypeConverter fun fromStatus(v: WorkoutStatus): String = v.name
    @TypeConverter fun toStatus(v: String): WorkoutStatus = WorkoutStatus.valueOf(v)
}
