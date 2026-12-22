package com.pacely.app

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.pacely.app.data.repository.WorkoutRepository
import com.pacely.app.di.ApplicationScope
import com.pacely.app.service.TrackingNotification
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import com.pacely.app.worker.StepSyncWorker
import dagger.hilt.android.HiltAndroidApp
import org.maplibre.android.MapLibre
import javax.inject.Inject

@HiltAndroidApp
class PacelyApp : Application(), Configuration.Provider {

    @Inject lateinit var workerFactory: HiltWorkerFactory
    @Inject lateinit var workouts: WorkoutRepository
    @Inject @ApplicationScope lateinit var appScope: CoroutineScope

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workerFactory).build()

    override fun onCreate() {
        super.onCreate()
        TrackingNotification.createChannel(this)
        MapLibre.getInstance(this)
        StepSyncWorker.schedule(this)
        appScope.launch(Dispatchers.IO) { runCatching { workouts.repairLegacyPolylines() } }
    }
}
