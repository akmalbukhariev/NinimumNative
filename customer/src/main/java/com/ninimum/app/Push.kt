package com.ninimum.app

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/** Firebase pushes, like the MAUI PushRegistration: token sent after sign-in, removed on sign-out or when switched off. */
object Push {
    const val CHANNEL = "ninimum_orders"
    /** Order opened from a tapped push; the app moves to Buyurtmalar with it expanded. */
    val openOrder = MutableStateFlow(0L)
    private var token: String? = null
    private val scope = CoroutineScope(Dispatchers.IO)

    fun channel(ctx: Context) {
        if (Build.VERSION.SDK_INT >= 26) ctx.getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel(CHANNEL, "Buyurtmalar", NotificationManager.IMPORTANCE_HIGH))
    }
    fun enabled(ctx: Context) = ctx.getSharedPreferences("ninimum_settings", 0).getBoolean("push_enabled", true)

    /** Registers when on, forgets this phone on the server when off. */
    fun sync(ctx: Context) = scope.launch {
        runCatching {
            val t = FirebaseMessaging.getInstance().token.await(); token = t
            if (enabled(ctx) && AppState.userId > 0) AppState.shop.registerPush(t) else AppState.shop.removePush(t)
        }
    }
    suspend fun unregister() { runCatching { (token ?: FirebaseMessaging.getInstance().token.await()).let { AppState.shop.removePush(it) } } }
    fun needsPermission(ctx: Context) = Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
}

/** Shows pushes while the app is open (in the background Android shows them itself). */
class PushService : FirebaseMessagingService() {
    override fun onNewToken(token: String) { Push.sync(this) }
    override fun onMessageReceived(message: RemoteMessage) {
        val n = message.notification ?: return
        Push.channel(this)
        val orderId = message.data["order_id"]
        val open = PendingIntent.getActivity(this, orderId?.toIntOrNull() ?: 0,
            Intent(this, MainActivity::class.java).putExtra("order_id", orderId).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val notification = NotificationCompat.Builder(this, Push.CHANNEL).setSmallIcon(R.drawable.ic_push).setColor(0xFFFD473C.toInt())
            .setContentTitle(n.title).setContentText(n.body).setStyle(NotificationCompat.BigTextStyle().bigText(n.body)).setAutoCancel(true).setContentIntent(open).build()
        if (!Push.needsPermission(this)) runCatching { getSystemService(NotificationManager::class.java).notify(System.currentTimeMillis().toInt(), notification) }
    }
}
