package com.ninimum.delivery

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import android.os.Looper
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import uz.ninimum.shared.delivery.LocationStamp
import kotlin.coroutines.resume

/**
 * Courier GPS V1a: where the phone is when the courier presses a button. Never blocks the courier: without a
 * location the reason is sent instead (PERMISSION_DENIED / GPS_OFF / TIMEOUT), and web admin shows it.
 */
object CourierLocation {
    private const val FRESH_WAIT_MS = 10_000L
    private const val LAST_KNOWN_MAX_AGE_MS = 2 * 60_000L

    suspend fun current(context: Context): LocationStamp = try {
        if (!ActivityBridge.requestLocation(context)) {
            error("PERMISSION_DENIED")
        } else {
            val manager = context.getSystemService(LocationManager::class.java)
            val gps = manager.isProviderEnabled(LocationManager.GPS_PROVIDER)
            val network = manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
            if (!gps && !network) {
                error("GPS_OFF")
            } else {
                // A fresh fix is best; a recent last-known one (under 2 minutes) is accepted when the sky is blocked.
                val provider = if (gps) LocationManager.GPS_PROVIDER else LocationManager.NETWORK_PROVIDER
                val location = withTimeoutOrNull(FRESH_WAIT_MS) { fresh(manager, provider) }
                    ?: lastKnown(manager)?.takeIf { System.currentTimeMillis() - it.time < LAST_KNOWN_MAX_AGE_MS }
                if (location == null) error("TIMEOUT") else stamp(location)
            }
        }
    } catch (_: SecurityException) {
        error("PERMISSION_DENIED")
    } catch (e: Exception) {
        if (e is kotlinx.coroutines.CancellationException) throw e
        error("TIMEOUT")
    }

    /**
     * A rough position for numbering the route: last known, else a quick (5 s) network fix; null without
     * permission (it is not asked for here).
     */
    suspend fun rough(context: Context): Location? = try {
        if (!ActivityBridge.granted(context, android.Manifest.permission.ACCESS_COARSE_LOCATION) &&
            !ActivityBridge.granted(context, android.Manifest.permission.ACCESS_FINE_LOCATION)
        ) {
            null
        } else {
            val manager = context.getSystemService(LocationManager::class.java)
            lastKnown(manager) ?: run {
                val provider = when {
                    manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER) -> LocationManager.NETWORK_PROVIDER
                    manager.isProviderEnabled(LocationManager.GPS_PROVIDER) -> LocationManager.GPS_PROVIDER
                    else -> null
                }
                provider?.let { withTimeoutOrNull(5_000) { fresh(manager, it) } }
            }
        }
    } catch (e: Exception) {
        if (e is kotlinx.coroutines.CancellationException) throw e
        null
    }

    fun isMock(location: Location): Boolean =
        if (Build.VERSION.SDK_INT >= 31) location.isMock else @Suppress("DEPRECATION") location.isFromMockProvider

    private fun stamp(location: Location) = LocationStamp(
        latitude = location.latitude,
        longitude = location.longitude,
        accuracy = if (location.hasAccuracy()) location.accuracy.toDouble() else null,
        mock = isMock(location),
        locationError = null,
    )

    private fun error(reason: String) = LocationStamp(null, null, null, false, reason)

    @SuppressLint("MissingPermission")
    private fun lastKnown(manager: LocationManager): Location? =
        listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            .mapNotNull { runCatching { manager.getLastKnownLocation(it) }.getOrNull() }
            .maxByOrNull { it.time }

    @SuppressLint("MissingPermission")
    private suspend fun fresh(manager: LocationManager, provider: String): Location? =
        suspendCancellableCoroutine { continuation ->
            if (Build.VERSION.SDK_INT >= 30) {
                val cancel = CancellationSignal()
                continuation.invokeOnCancellation { cancel.cancel() }
                manager.getCurrentLocation(provider, cancel, { it.run() }) { continuation.resume(it) }
            } else {
                val listener = object : LocationListener {
                    override fun onLocationChanged(location: Location) {
                        manager.removeUpdates(this)
                        if (continuation.isActive) continuation.resume(location)
                    }
                }
                continuation.invokeOnCancellation { manager.removeUpdates(listener) }
                manager.requestLocationUpdates(provider, 0L, 0f, listener, Looper.getMainLooper())
            }
        }
}
