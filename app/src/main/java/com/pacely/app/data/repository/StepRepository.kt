package com.pacely.app.data.repository

import com.pacely.app.data.db.DailyStepsDao
import com.pacely.app.data.db.DailyStepsEntity
import com.pacely.app.data.prefs.UserPreferencesRepository
import com.pacely.app.data.sensors.StepHistorySource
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
    private val history: StepHistorySource,
) {
    private val mutex = Mutex()
    private var subscribed = false
    /** Today's total from the phone's step history, so live sensor updates never write less. */
    private var historyToday: Pair<String, Int>? = null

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

        // Day rolled over → close the earlier day's row; unseen steps never land on today.
        if (prev != null && prev.date != today) {
            writeDay(prev.date, StepBaseline.closingSteps(prev, counter, today))
        }
        writeDay(today, maxOf(next.stepsToday, historyToday?.takeIf { it.first == today }?.second ?: 0))
    }

    /**
     * Correct the last week's totals from the phone's own step history (Recording API), which
     * keeps counting while Pacely is closed. Days after the subscription started are complete
     * and replace our numbers; the first, partial day and today only ever go up.
     */
    suspend fun syncHistory() = mutex.withLock {
        if (!history.isSupported()) return@withLock
        if (!subscribed) {
            if (!history.subscribe()) return@withLock
            subscribed = true
        }
        val today = LocalDate.now()
        val since = prefs.stepHistorySince()?.let(LocalDate::parse)
            ?: today.also { prefs.setStepHistorySince(it.toString()) }
        val days = history.dailySteps(7) ?: return@withLock
        // History with no steps at all means recording isn't working here: never let it lower our counts.
        val trusted = days.values.any { it > 0 }
        days.forEach { (day, steps) ->
            if (day < since) return@forEach
            val key = day.toString()
            val current = dao.getDay(key)?.steps ?: 0
            when {
                day == today -> {
                    historyToday = key to steps
                    if (steps > current) writeDay(key, steps)
                }
                day == since -> if (steps > current) writeDay(key, steps)
                steps > current || (trusted && steps != current) -> writeDay(key, steps)
            }
        }
    }

    /** One-shot read used by the periodic worker. */
    suspend fun syncOnce() {
        syncHistory()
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
