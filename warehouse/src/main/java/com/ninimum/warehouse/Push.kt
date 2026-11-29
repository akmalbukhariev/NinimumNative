package com.ninimum.warehouse

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/**
 * Push notifications (Firebase), like the MAUI PushRegistration: asks the notification permission once, then gives
 * the server this phone's address. The profile switch turns them off (the server then forgets this phone).
 */
object Push {
    const val CHANNEL = "ninimum_orders"
    private var lastToken: String? = null
    private val app get() = WarehouseApp.instance

    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val channel = NotificationChannel(CHANNEL, context.getString(R.string.PushChannel), NotificationManager.IMPORTANCE_HIGH)
        channel.enableVibration(true)
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    val enabled: Boolean get() = app.store.pushEnabled

    /** Right after start-up Firebase may not be ready yet: tries up to 5 times, 3 s apart. */
    suspend fun register(context: Context) {
        if (!enabled) return
        repeat(5) { attempt ->
            try {
                if (attempt == 0 && Build.VERSION.SDK_INT >= 33) {
                    ActivityBridge.request(context, Manifest.permission.POST_NOTIFICATIONS)
                }
                val token = FirebaseMessaging.getInstance().token.await()
                if (token.isNullOrBlank()) return
                lastToken = token
                app.warehouse.savePushToken(token)
                return
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                delay(3000)
            }
        }
    }

    /** Profile switch; kept per phone, so it also holds after signing in again. */
    suspend fun setEnabled(context: Context, on: Boolean) {
        if (on == enabled) return
        app.store.pushEnabled = on
        if (on) {
            if (Session.signedIn.value) register(context)
        } else {
            forget()
        }
    }

    /** Sign-out: this phone no longer gets the account's notifications. */
    suspend fun unregister() = forget()

    private suspend fun forget() {
        val token = lastToken ?: return
        lastToken = null
        runCatching { app.warehouse.savePushToken(token, remove = true) }
    }

    /** Firebase gave a new address while signed in. */
    fun tokenChanged(token: String) {
        lastToken = token
        if (!enabled || !Session.signedIn.value) return
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch { runCatching { app.warehouse.savePushToken(token) } }
    }
}

/** Shows pushes while the app is open (in the background Android shows them itself). */
class PushService : FirebaseMessagingService() {
    override fun onNewToken(token: String) = Push.tokenChanged(token)

    override fun onMessageReceived(message: RemoteMessage) {
        val notification = message.notification ?: return
        Push.createChannel(this)
        val open = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val shown = NotificationCompat.Builder(this, Push.CHANNEL)
            .setSmallIcon(R.drawable.ic_push)
            .setContentTitle(notification.title)
            .setContentText(notification.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(notification.body))
            .setAutoCancel(true)
            .setContentIntent(open)
            .build()
        val allowed = Build.VERSION.SDK_INT < 33 || ActivityBridge.granted(this, Manifest.permission.POST_NOTIFICATIONS)
        if (allowed) runCatching { getSystemService(NotificationManager::class.java).notify(System.currentTimeMillis().toInt(), shown) }
    }
}
