package com.pacely.app.data.sensors

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.fitness.FitnessLocal
import com.google.android.gms.fitness.LocalRecordingClient
import com.google.android.gms.fitness.data.LocalDataType
import com.google.android.gms.fitness.data.LocalField
import com.google.android.gms.fitness.request.LocalDataReadRequest
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.tasks.await
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The phone's own step history, kept by Google Play services' Recording API. It records in
 * the background without Pacely running, so daily totals stay right even when Android delays
 * our own readings. Keeps up to 10 days, starting from when we first subscribe.
 */
@Singleton
class StepHistorySource @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val client: LocalRecordingClient by lazy { FitnessLocal.getLocalRecordingClient(context) }

    /** Play services is new enough and we may read activity data. */
    fun isSupported(): Boolean {
        val permitted = Build.VERSION.SDK_INT < 29 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED
        if (!permitted) return false
        return runCatching {
            GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(
                context, LocalRecordingClient.LOCAL_RECORDING_CLIENT_MIN_VERSION_CODE,
            ) == ConnectionResult.SUCCESS
        }.getOrDefault(false)
    }

    /** Start (or renew) background step recording. Safe to call repeatedly. */
    suspend fun subscribe(): Boolean =
        runCatching { client.subscribe(LocalDataType.TYPE_STEP_COUNT_DELTA).await(); true }.getOrDefault(false)

    /** Steps per day for the last [days] days, today included, or null if it can't be read. */
    suspend fun dailySteps(days: Int, zone: ZoneId = ZoneId.systemDefault()): Map<LocalDate, Int>? = runCatching {
        val start = LocalDate.now(zone).minusDays(days - 1L).atStartOfDay(zone)
        val end = ZonedDateTime.now(zone)
        val request = LocalDataReadRequest.Builder()
            .aggregate(LocalDataType.TYPE_STEP_COUNT_DELTA)
            .bucketByTime(1, TimeUnit.DAYS)
            .setTimeRange(start.toEpochSecond(), end.toEpochSecond(), TimeUnit.SECONDS)
            .build()
        client.readData(request).await().buckets.associate { bucket ->
            val day = Instant.ofEpochMilli(bucket.getStartTime(TimeUnit.MILLISECONDS)).atZone(zone).toLocalDate()
            day to bucket.dataSets.sumOf { set -> set.dataPoints.sumOf { it.getValue(LocalField.FIELD_STEPS).asInt() } }
        }
    }.getOrNull()
}
