package com.ninimum.delivery.tracking

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.BatteryManager
import android.os.Build
import android.os.IBinder
import android.os.Looper
import com.ninimum.delivery.CourierApp
import com.ninimum.delivery.CourierLocation
import com.ninimum.delivery.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.builtins.ListSerializer
import uz.ninimum.shared.NinimumJson
import uz.ninimum.shared.delivery.TrackPoint
import java.io.File

/**
 * Courier GPS V1b: records where the courier phone is during the shift ("Ishga tayyor" on), even with the screen off.
 * A point is kept when the courier moved 15 m or 60 s have passed; points wait in a file and are sent every 30 s,
 * so a weak signal leaves no gaps. A permanent notification shows that tracking is on. Same rules as the MAUI app,
 * and the same queue file (courier_points.json), so points recorded by the old app are still sent.
 */
class TrackingService : Service(), LocationListener {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var manager: LocationManager? = null
    private var uploader: Job? = null
    private var lastKept: Location? = null
    private var lastKeptAt = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        createChannel()
        val open = PendingIntent.getActivity(
            this,
            0,
            packageManager.getLaunchIntentForPackage(packageName) ?: Intent(),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = Notification.Builder(this, CHANNEL)
            .setContentTitle("Ninimum Go")
            .setContentText(getString(R.string.TrackingNotification))
            .setSmallIcon(R.drawable.ic_push)
            .setOngoing(true)
            .setContentIntent(open)
            .build()
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        if (!running) startUpdates()
        running = true
        return START_STICKY
    }

    @SuppressLint("MissingPermission")
    private fun startUpdates() {
        val lm = getSystemService(LocationManager::class.java)
        manager = lm
        try {
            if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 15_000L, 0f, this, Looper.getMainLooper())
            }
            if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                lm.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 30_000L, 0f, this, Looper.getMainLooper())
            }
        } catch (_: SecurityException) {
            // Permission missing: nothing is recorded; web admin shows the gap.
        }
        uploader = scope.launch {
            delay(10_000)
            while (isActive) {
                upload()
                delay(30_000)
            }
        }
    }

    override fun onLocationChanged(location: Location) {
        val now = System.currentTimeMillis()
        val previous = lastKept
        // A network fix is only used when GPS has been silent for a minute.
        val isGps = location.provider == LocationManager.GPS_PROVIDER
        if (!isGps && previous?.provider == LocationManager.GPS_PROVIDER && now - lastKeptAt < 60_000) return
        if (previous != null && previous.distanceTo(location) < 15 && now - lastKeptAt < 60_000) return
        lastKept = location
        lastKeptAt = now
        val point = TrackPoint(
            t = if (location.time > 0) location.time else now,
            lat = location.latitude,
            lon = location.longitude,
            acc = if (location.hasAccuracy()) location.accuracy else null,
            speed = if (location.hasSpeed()) location.speed else null,
            battery = battery(),
            mock = CourierLocation.isMock(location),
        )
        scope.launch {
            queueLock.withLock {
                val queue = load(this@TrackingService).toMutableList()
                queue += point
                if (queue.size > MAX_QUEUE) queue.subList(0, queue.size - MAX_QUEUE).clear()
                save(this@TrackingService, queue)
            }
        }
    }

    /** Sends up to 300 waiting points; they are removed from the file only after the server accepted them. */
    private suspend fun upload() {
        if (!uploadLock.tryLock()) return
        try {
            val batch = queueLock.withLock { load(this).take(300) }
            if (batch.isEmpty()) return
            val app = CourierApp.instance
            if (app.store.token.isBlank()) return
            app.api.token = app.store.token
            val result = app.delivery.uploadLocations(batch)
            if (!result.ok) return // kept for the next try
            val sent = batch.map { it.t }.toSet()
            queueLock.withLock { save(this, load(this).filterNot { it.t in sent }) }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            // Offline: the points stay in the file.
        } finally {
            uploadLock.unlock()
        }
    }

    private fun battery(): Int? = runCatching {
        getSystemService(BatteryManager::class.java).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
    }.getOrNull()

    private fun createChannel() {
        if (Build.VERSION.SDK_INT < 26) return
        val channel = NotificationChannel(CHANNEL, getString(R.string.TrackingChannel), NotificationManager.IMPORTANCE_LOW)
        channel.description = getString(R.string.TrackingChannelDescription)
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    override fun onDestroy() {
        running = false
        runCatching { manager?.removeUpdates(this) }
        uploader?.cancel()
        // One last upload of what is waiting, then the service's work stops.
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch { upload() }
        scope.cancel()
        super.onDestroy()
    }

    @Deprecated("Needed before API 29")
    override fun onStatusChanged(provider: String?, status: Int, extras: android.os.Bundle?) = Unit
    override fun onProviderEnabled(provider: String) = Unit
    override fun onProviderDisabled(provider: String) = Unit

    companion object {
        const val CHANNEL = "ninimum_tracking"
        private const val NOTIFICATION_ID = 4410
        private const val MAX_QUEUE = 5000

        @Volatile
        var running = false
            private set

        private val queueLock = Mutex()
        private val uploadLock = Mutex()

        private fun queueFile(context: Context) = File(context.filesDir, "courier_points.json")

        private fun load(context: Context): List<TrackPoint> = runCatching {
            val file = queueFile(context)
            if (!file.exists()) emptyList()
            else NinimumJson.decodeFromString(ListSerializer(TrackPoint.serializer()), file.readText())
        }.getOrDefault(emptyList())

        private fun save(context: Context, queue: List<TrackPoint>) {
            runCatching { queueFile(context).writeText(NinimumJson.encodeToString(ListSerializer(TrackPoint.serializer()), queue)) }
        }

        fun start(context: Context) {
            val intent = Intent(context, TrackingService::class.java)
            if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(intent) else context.startService(intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, TrackingService::class.java))
        }
    }
}
