package com.pacely.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.pacely.app.MainActivity
import com.pacely.app.R
import com.pacely.app.core.util.Formatters
import com.pacely.app.domain.model.ActivityType
import com.pacely.app.domain.model.TrackingState
import com.pacely.app.domain.model.TrackingStatus
import com.pacely.app.domain.model.UnitSystem

object TrackingNotification {
    const val ID = 42
    // New id: channel importance can't be raised after creation, so the old low-importance
    // "tracking" channel (which sat in the Silent section) is replaced and deleted.
    const val CHANNEL_ID = "workout_live"
    private const val OLD_CHANNEL_ID = "tracking"
    const val INTERRUPTED_ID = 43
    private const val ALERT_CHANNEL_ID = "tracking_alerts"

    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.tracking_channel_name),
            // DEFAULT keeps it in the main section with a status-bar icon; no sound/vibration.
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = context.getString(R.string.tracking_channel_desc)
            setShowBadge(false)
            setSound(null, null)
            enableVibration(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        val alerts = NotificationChannel(
            ALERT_CHANNEL_ID,
            "Workout alerts",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply { description = "Tells you if a workout was interrupted by the system" }
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.deleteNotificationChannel(OLD_CHANNEL_ID)
        nm.createNotificationChannels(listOf(channel, alerts))
    }

    /** Shown when Android stopped tracking and we couldn't restart it in the background. */
    fun notifyInterrupted(context: Context, type: ActivityType) {
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) return
        val open = PendingIntent.getActivity(
            context, 2,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val label = if (type == ActivityType.RUN) "run" else "walk"
        val n = NotificationCompat.Builder(context, ALERT_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Your $label was paused by the system")
            .setContentText("Everything so far is saved. Tap to resume or finish.")
            .setCategory(NotificationCompat.CATEGORY_WORKOUT)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(open)
            .build()
        context.getSystemService(NotificationManager::class.java).notify(INTERRUPTED_ID, n)
    }

    fun cancelInterrupted(context: Context) {
        context.getSystemService(NotificationManager::class.java).cancel(INTERRUPTED_ID)
    }

    fun build(context: Context, state: TrackingState, units: UnitSystem = UnitSystem.METRIC): Notification {
        val openIntent = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val paused = state.status == TrackingStatus.PAUSED
        val toggle = PendingIntent.getService(
            context, 1,
            Intent(context, TrackingService::class.java)
                .setAction(if (paused) TrackingService.ACTION_RESUME else TrackingService.ACTION_PAUSE),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val label = if (state.activityType == ActivityType.RUN) "Run" else "Walk"
        val unit = Formatters.distanceUnit(units)
        val distance = "${Formatters.distanceValue(state.distanceM, units)} $unit"
        // Auto-paused: still a running workout (Pause stays the action), but the clock is stopped.
        val frozen = paused || state.autoPaused
        val title = when {
            paused -> "$label paused · ${Formatters.duration(state.movingTimeMs)}"
            state.autoPaused -> "$label auto-paused · ${Formatters.duration(state.movingTimeMs)}"
            else -> "$label in progress"
        }
        val parts = buildList {
            add(distance)
            if (!frozen) add("${Formatters.pace(state.currentPaceSecPerKm, units)} min/$unit")
            if (state.steps > 0) add("${Formatters.steps(state.steps)} steps")
        }

        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(parts.joinToString(" · "))
            // Live, smoothly ticking timer drawn by the system (no per-second updates needed).
            .setShowWhen(!frozen)
            .setUsesChronometer(!frozen)
            .setWhen(System.currentTimeMillis() - state.movingTimeMs)
            // Android 16+: promote to a Live Update — shown at the top of the shade, on the
            // lock screen and as a status-bar chip with the distance.
            .setRequestPromotedOngoing(true)
            .setShortCriticalText(if (paused) "Paused" else distance)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_WORKOUT)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(openIntent)
            .addAction(0, if (paused) "Resume" else "Pause", toggle)
            .build()
    }
}
