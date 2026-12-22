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

object TrackingNotification {
    const val ID = 42
    const val CHANNEL_ID = "tracking"

    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.tracking_channel_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = context.getString(R.string.tracking_channel_desc)
            setShowBadge(false)
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    fun build(context: Context, state: TrackingState): Notification {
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
        val title = "$label · ${Formatters.duration(state.movingTimeMs)}" + if (paused) " · Paused" else ""
        val text = "${Formatters.distanceKm(state.distanceM)} km · ${Formatters.pace(state.currentPaceSecPerKm)}/km"

        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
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
