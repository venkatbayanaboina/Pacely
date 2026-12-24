package com.pacely.app.domain.model

enum class ActivityType { RUN, WALK }

enum class WorkoutStatus { ACTIVE, PAUSED, COMPLETED }

enum class TrackingStatus { IDLE, ACTIVE, PAUSED }

/** Quality of the distance source right now. */
enum class GpsMode { SEARCHING, GOOD, WEAK, STEPS_ONLY }

enum class UnitSystem { METRIC, IMPERIAL }

enum class Sex { FEMALE, MALE, UNSPECIFIED }

/** App appearance; SYSTEM follows the phone's dark-mode setting. */
enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** How see-through glass surfaces are (Settings → Appearance). */
enum class GlassStyle { CLEAR, FROSTED, TINTED, SOLID }

data class GlassPrefs(
    val style: GlassStyle = GlassStyle.FROSTED,
    /** 0 = least see-through, 1 = most. */
    val transparency: Float = 0.6f,
    /** Real backdrop blur (Android 12+). */
    val blur: Boolean = true,
    /** Strength of the colour glow behind the glass, 0..1. */
    val glow: Float = 0.6f,
    /** Accessibility: everything solid, highest contrast. */
    val reduceTransparency: Boolean = false,
    /** Stops the background drift. */
    val reduceMotion: Boolean = false,
)

/** A plain lat/lng pair, free of any map SDK so the domain layer stays pure Kotlin. */
data class GeoPoint(val lat: Double, val lng: Double)

/** A raw location fix coming from the location provider. */
data class LocationFix(
    val lat: Double,
    val lng: Double,
    val accuracyM: Float,
    val altitudeM: Double?,
    val speedMps: Float?,
    val timeMs: Long,
    val isMock: Boolean = false,
)

data class Split(
    val index: Int,
    val distanceM: Double,
    val durationMs: Long,
    val paceSecPerKm: Double,
)

data class TrackingState(
    val status: TrackingStatus = TrackingStatus.IDLE,
    val workoutId: Long? = null,
    val activityType: ActivityType = ActivityType.RUN,
    val movingTimeMs: Long = 0,
    val distanceM: Double = 0.0,
    val steps: Int = 0,
    val currentPaceSecPerKm: Double? = null,
    val cadenceSpm: Int = 0,
    val calories: Int = 0,
    val gpsAccuracyM: Float? = null,
    val gpsMode: GpsMode = GpsMode.SEARCHING,
    /** Route segments; a new segment starts after every pause. */
    val segments: List<List<GeoPoint>> = emptyList(),
    /** Increments whenever [segments] changes — cheap change detection for the UI. */
    val routeVersion: Int = 0,
    val lastLocation: GeoPoint? = null,
    val splits: List<Split> = emptyList(),
    /** Active, but stopped by auto-pause (no movement); the timer isn't running. */
    val autoPaused: Boolean = false,
    val elevationGainM: Double = 0.0,
)

data class UserProfile(
    val name: String = "",
    val birthYear: Int? = null,
    val sex: Sex = Sex.UNSPECIFIED,
    val heightCm: Float = 170f,
    val weightKg: Float = 70f,
    val units: UnitSystem = UnitSystem.METRIC,
    val dailyStepGoal: Int = 8000,
    val strideWalkM: Float = 0.70f,
    val strideRunM: Float = 1.10f,
    /** false = strides derived from height automatically. */
    val strideCustom: Boolean = false,
    val keepScreenOn: Boolean = false,
    /** Pause the workout by itself when you stop moving, resume when you move again. */
    val autoPause: Boolean = true,
    val batteryPromptDismissed: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val glass: GlassPrefs = GlassPrefs(),
    val onboardingDone: Boolean = false,
) {
    fun strideFor(type: ActivityType) = if (type == ActivityType.RUN) strideRunM else strideWalkM

    companion object {
        fun defaultStrideWalk(heightCm: Float) = heightCm / 100f * 0.415f
        fun defaultStrideRun(heightCm: Float) = heightCm / 100f * 0.65f
    }
}
