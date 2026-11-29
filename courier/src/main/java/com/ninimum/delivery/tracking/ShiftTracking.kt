package com.ninimum.delivery.tracking

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import com.ninimum.delivery.ActivityBridge

/**
 * Courier GPS V1b: background tracking runs while the courier is signed in and "Ishga tayyor" is on.
 * Started from the app (sign-in, app start, the switch); Android keeps it running with a permanent notification.
 */
object ShiftTracking {
    private var askedBattery = false

    suspend fun sync(context: Context, shouldRun: Boolean) {
        try {
            if (!shouldRun) {
                TrackingService.stop(context)
                return
            }
            // Without location permission nothing is recorded; web admin shows the courier without a position.
            if (!ActivityBridge.requestLocation(context)) return
            TrackingService.start(context)
            askBatteryExemption(context)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            android.util.Log.w("ShiftTracking", e.message ?: "failed")
        }
    }

    /** Asks once per app start to let tracking run without battery limits (phones otherwise stop it in the background). */
    private fun askBatteryExemption(context: Context) {
        if (askedBattery) return
        askedBattery = true
        try {
            val power = context.getSystemService(PowerManager::class.java)
            if (power == null || power.isIgnoringBatteryOptimizations(context.packageName)) return
            val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + context.packageName))
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } catch (e: Exception) {
            android.util.Log.w("ShiftTracking", "battery exemption: ${e.message}")
        }
    }
}
