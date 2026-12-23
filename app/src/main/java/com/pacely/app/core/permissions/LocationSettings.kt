package com.pacely.app.core.permissions

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.location.LocationManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.google.android.gms.common.api.ResolvableApiException
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.LocationSettingsRequest
import com.google.android.gms.location.Priority
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/** The phone-wide Location switch (separate from Pacely's location *permission*). */
object LocationSettings {

    fun isOn(context: Context): Boolean {
        val lm = context.getSystemService(LocationManager::class.java) ?: return false
        return LocationManagerCompat.isLocationEnabled(lm)
    }

    /**
     * Google Play services' one-tap "Turn on location?" dialog, or null when location is already
     * on or Play services can't offer the dialog (then use [openSystemSettings]).
     */
    suspend fun resolution(context: Context): IntentSenderRequest? = try {
        val request = LocationSettingsRequest.Builder()
            .addLocationRequest(LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1_000).build())
            .setAlwaysShow(true)
            .build()
        LocationServices.getSettingsClient(context).checkLocationSettings(request).await()
        null
    } catch (e: ResolvableApiException) {
        IntentSenderRequest.Builder(e.resolution).build()
    } catch (e: Exception) {
        null
    }

    fun openSystemSettings(context: Context) {
        runCatching {
            context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    /** Pacely's page in system settings (for a permission the user blocked for good). */
    fun openAppSettings(context: Context) {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }
}

/** Whether phone location is on, kept current while on screen (quick settings toggles included). */
@Composable
fun rememberLocationOn(): State<Boolean> {
    val context = LocalContext.current
    val state = remember { mutableStateOf(LocationSettings.isOn(context)) }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, intent: Intent?) {
                state.value = LocationSettings.isOn(context)
            }
        }
        val filter = IntentFilter().apply {
            addAction(LocationManager.PROVIDERS_CHANGED_ACTION)
            addAction(LocationManager.MODE_CHANGED_ACTION)
        }
        // System broadcasts still reach a not-exported receiver; other apps can't fake them.
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        state.value = LocationSettings.isOn(context)
        onDispose { runCatching { context.unregisterReceiver(receiver) } }
    }
    LifecycleResumeEffect(Unit) {
        state.value = LocationSettings.isOn(context)
        onPauseOrDispose { }
    }
    return state
}

/** Asks the user to turn phone location on. Get one with [rememberLocationEnabler]. */
@Stable
class LocationEnabler internal constructor() {
    internal var launch: ((onResult: (Boolean) -> Unit) -> Unit)? = null

    /**
     * Shows the system "Turn on location?" dialog. [onResult] gets whether location is now on.
     * If the dialog isn't available, opens Location settings instead and [onResult] isn't called.
     */
    fun request(onResult: (Boolean) -> Unit = {}) {
        launch?.invoke(onResult)
    }
}

@Composable
fun rememberLocationEnabler(): LocationEnabler {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pending = remember { arrayOfNulls<(Boolean) -> Unit>(1) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        val on = result.resultCode == Activity.RESULT_OK || LocationSettings.isOn(context)
        pending[0]?.invoke(on)
        pending[0] = null
    }
    val enabler = remember { LocationEnabler() }
    enabler.launch = { onResult ->
        if (LocationSettings.isOn(context)) {
            onResult(true)
        } else {
            scope.launch {
                val request = LocationSettings.resolution(context)
                val shown = request != null && runCatching {
                    pending[0] = onResult
                    launcher.launch(request)
                }.isSuccess
                if (!shown) {
                    pending[0] = null
                    LocationSettings.openSystemSettings(context)
                }
            }
        }
    }
    return enabler
}
