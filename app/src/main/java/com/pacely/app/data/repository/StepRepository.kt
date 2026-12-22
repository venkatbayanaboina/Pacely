package com.pacely.app.data.repository

import com.pacely.app.data.db.DailyStepsDao
import com.pacely.app.data.db.DailyStepsEntity
import com.pacely.app.data.prefs.UserPreferencesRepository
import com.pacely.app.data.sensors.StepSensorSource
import com.pacely.app.domain.calc.StepBaseline
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/** All-day step counting (docs/03-sensors-tracking.md §2). */
@Singleton
class StepRepository @Inject constructor(
    private val sensors: StepSensorSource,
    private val dao: DailyStepsDao,
    private val prefs: UserPreferencesRepository,
) {
    private val mutex = Mutex()

    val hasStepSensor get() = sensors.hasStepCounter

    fun observeToday(): Flow<DailyStepsEntity?> = dao.observeDay(LocalDate.now().toString())

    fun observeLastDays(days: Int): Flow<List<DailyStepsEntity>> {
        val today = LocalDate.now()
        return dao.observeRange(today.minusDays(days - 1L).toString(), today.toString())
    }

    /** Live counting while something (Home screen, service) is collecting. */
    fun liveCounter(maxLatencyUs: Int = 10_000_000) = sensors.stepCounter(maxLatencyUs)

    /** Apply a raw counter reading and persist today's totals. */
    suspend fun onCounter(counter: Long) = mutex.withLock {
        val today = LocalDate.now().toString()
        val prev = prefs.stepState()
        val next = StepBaseline.update(prev, counter, today)
        prefs.saveStepState(next)

        // Day rolled over → close yesterday's row with its final count.
        if (prev != null && prev.date != today) {
            writeDay(prev.date, prev.stepsToday)
        }
        writeDay(today, next.stepsToday)
    }

    /** One-shot read used by the periodic worker. */
    suspend fun syncOnce() {
        val value = withTimeoutOrNull(5_000) { sensors.stepCounter(maxLatencyUs = 0).first() } ?: return
        onCounter(value)
    }

    private suspend fun writeDay(date: String, steps: Int) {
        val profile = prefs.current()
        val distance = steps * profile.strideWalkM.toDouble()
        // ~0.04 kcal per step per 70 kg, scaled by weight.
        val kcal = (steps * 0.04 * profile.weightKg / 70f).toInt()
        dao.upsert(
            DailyStepsEntity(
                date = date,
                steps = steps,
                distanceM = distance,
                calories = kcal,
                activeMinutes = steps / 100,
                goal = profile.dailyStepGoal,
            ),
        )
    }
}
