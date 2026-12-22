package com.pacely.app.data.repository

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.pacely.app.domain.model.ActivityType
import com.pacely.app.domain.model.TrackingState
import com.pacely.app.service.TrackingService
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Bridge between UI and [TrackingService]. The service is the single source of truth for a live
 * workout and publishes into [state]; the UI sends commands through here.
 */
@Singleton
class TrackingRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val _state = MutableStateFlow(TrackingState())
    val state: StateFlow<TrackingState> = _state.asStateFlow()

    private val _finished = MutableSharedFlow<Long>(extraBufferCapacity = 1)
    /** Emits the workout id when a workout has been stopped and saved. */
    val finished: SharedFlow<Long> = _finished.asSharedFlow()

    internal fun update(transform: (TrackingState) -> TrackingState) = _state.update(transform)
    internal fun reset() { _state.value = TrackingState() }
    internal fun emitFinished(id: Long) { _finished.tryEmit(id) }

    fun start(type: ActivityType) = send(TrackingService.ACTION_START) {
        putExtra(TrackingService.EXTRA_TYPE, type.name)
    }

    /** Continue a workout that was interrupted (process killed). */
    fun resumeUnfinished(workoutId: Long) = send(TrackingService.ACTION_START) {
        putExtra(TrackingService.EXTRA_WORKOUT_ID, workoutId)
    }

    fun pause() = send(TrackingService.ACTION_PAUSE)
    fun resume() = send(TrackingService.ACTION_RESUME)
    fun stop() = send(TrackingService.ACTION_STOP)

    private fun send(action: String, extras: Intent.() -> Unit = {}) {
        val intent = Intent(context, TrackingService::class.java).setAction(action).apply(extras)
        if (action == TrackingService.ACTION_START) {
            ContextCompat.startForegroundService(context, intent)
        } else {
            context.startService(intent)
        }
    }
}
