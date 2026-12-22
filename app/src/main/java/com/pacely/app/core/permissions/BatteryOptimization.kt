package com.pacely.app.core.permissions

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings

/**
 * Android's battery optimisation (Doze + OEM "app killers" on Xiaomi, Samsung, OnePlus…)
 * can stop the tracking service mid-workout. Being exempt keeps long runs reliable.
 *
 * Play policy: REQUEST_IGNORE_BATTERY_OPTIMIZATIONS must be declared in the Play Console
 * with the justification "workout tracking must not be interrupted" (see docs/07).
 */
object BatteryOptimization {

    fun isExempt(context: Context): Boolean =
        context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)

    /** Opens the one-tap system dialog; falls back to the full list if a ROM doesn't support it. */
    @SuppressLint("BatteryLife")
    fun request(context: Context) {
        val direct = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}"))
        val list = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
        runCatching { context.startActivity(direct) }
            .recoverCatching { context.startActivity(list) }
    }

    /** For users who are already exempt and want to review it. */
    fun openSettings(context: Context) {
        runCatching { context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
    }
}
