package com.ninimum.delivery

import android.Manifest
import android.app.admin.DeviceAdminReceiver
import android.app.admin.DevicePolicyManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.UserManager
import com.ninimum.delivery.tracking.TrackingService

/**
 * Courier GPS V1c: the receiver Android needs to make this app the "device owner" of a company courier phone
 * (set once with adb, see tools/courier-phone-setup.md). Its name must stay com.ninimum.delivery.CourierDeviceAdmin:
 * phones already set up with the MAUI app point to exactly this name.
 */
class CourierDeviceAdmin : DeviceAdminReceiver() {
    override fun onEnabled(context: Context, intent: Intent) = DeviceLock.apply(context)
}

/** Rules applied on a company phone where this app is the device owner. Does nothing on other phones. */
object DeviceLock {
    fun isOwner(context: Context): Boolean =
        context.getSystemService(DevicePolicyManager::class.java)?.isDeviceOwnerApp(context.packageName) == true

    fun apply(context: Context) {
        try {
            val dpm = context.getSystemService(DevicePolicyManager::class.java) ?: return
            if (!dpm.isDeviceOwnerApp(context.packageName)) return
            val admin = ComponentName(context, CourierDeviceAdmin::class.java)
            val pkg = context.packageName
            // The courier can't delete or stop the app, and can't switch location off.
            dpm.setUninstallBlocked(admin, pkg, true)
            dpm.addUserRestriction(admin, UserManager.DISALLOW_CONFIG_LOCATION)
            dpm.addUserRestriction(admin, UserManager.DISALLOW_APPS_CONTROL)
            dpm.addUserRestriction(admin, UserManager.DISALLOW_SAFE_BOOT)
            if (Build.VERSION.SDK_INT >= 30) dpm.setLocationEnabled(admin, true)
            // Permissions are granted once and can't be turned off by the courier.
            listOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION,
                Manifest.permission.ACCESS_BACKGROUND_LOCATION,
                Manifest.permission.CAMERA,
                "android.permission.POST_NOTIFICATIONS",
            ).forEach { dpm.setPermissionGrantState(admin, pkg, it, DevicePolicyManager.PERMISSION_GRANT_STATE_GRANTED) }
        } catch (e: Exception) {
            android.util.Log.w("DeviceLock", e.message ?: "failed")
        }
    }
}

/**
 * Courier GPS V1c: after the phone restarts (or the app is updated), tracking comes back if the courier was on shift.
 * Name kept from the MAUI app: com.ninimum.delivery.CourierBootReceiver.
 */
class CourierBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        try {
            DeviceLock.apply(context)
            val store = CourierStore(context)
            if (store.token.isBlank() || store.worker?.online != true) return
            TrackingService.start(context)
        } catch (e: Exception) {
            android.util.Log.w("CourierBootReceiver", e.message ?: "failed")
        }
    }
}
