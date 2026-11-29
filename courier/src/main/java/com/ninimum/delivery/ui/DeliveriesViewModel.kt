package com.ninimum.delivery.ui

import android.content.Context
import android.location.Location
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ninimum.delivery.CourierApp
import com.ninimum.delivery.Courier
import com.ninimum.delivery.CourierLocation
import com.ninimum.delivery.R
import com.ninimum.delivery.ServerMessage
import com.ninimum.delivery.Texts
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import uz.ninimum.shared.ApiResult
import uz.ninimum.shared.delivery.DeliveryDashboard
import uz.ninimum.shared.delivery.DeliveryJob
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Yetkazmalar (MAUI DeliveriesViewModel): new jobs to pick, the courier's own jobs in a suggested order,
 * and the actions "take the ticked ones", "decline an offer", "start the route", "route on the map".
 */
class DeliveriesViewModel : ViewModel() {
    private val delivery get() = CourierApp.instance.delivery

    val available = mutableStateListOf<DeliveryJob>()
    val active = mutableStateListOf<DeliveryJob>()
    var dashboard by mutableStateOf(DeliveryDashboard())
        private set
    var isLoading by mutableStateOf(false)
        private set
    var offerNotice by mutableStateOf("")
        private set

    /** Ticked new jobs (cleared whenever the list is reloaded, like the MAUI page). */
    private val ticked = mutableStateMapOf<Long, Boolean>()

    /** Suggested stop number and distance from the previous stop, per active job. */
    val routeOrder = mutableStateMapOf<Long, Int>()
    val routeDistanceKm = mutableStateMapOf<Long, Double>()

    private var loadJob: Job? = null
    private var batchRunning = false

    fun isTicked(job: DeliveryJob) = ticked[job.jobId] == true
    fun setTicked(job: DeliveryJob, value: Boolean) {
        if (value) ticked[job.jobId] = true else ticked.remove(job.jobId)
    }

    val selectedCount: Int get() = available.count { isTicked(it) }
    val hasAccepted: Boolean get() = active.any { it.isAccepted }
    val hasMultipleActive: Boolean get() = active.size > 1

    /** Reloads everything; a newer reload replaces an older one. Returns the job so a caller can wait for it. */
    fun reload(context: Context): Job {
        loadJob?.cancel()
        val job = viewModelScope.launch { load(context) }
        loadJob = job
        job.invokeOnCompletion { if (loadJob === job) isLoading = false }
        return job
    }

    /** The page was left or the app went to the background. */
    fun cancelLoading() {
        loadJob?.cancel()
        loadJob = null
        isLoading = false
    }

    private suspend fun load(context: Context) {
        isLoading = true
        withTimeoutOrNull(20_000) {
            Courier.refreshWorker(context)
            if (!Courier.signedIn.value) return@withTimeoutOrNull
            val dashboardCall = async { delivery.dashboard() }
            val availableCall = async { delivery.available() }
            val activeCall = async { delivery.active() }
            val dashboardResult = dashboardCall.await()
            val availableResult = availableCall.await()
            val activeResult = activeCall.await()

            if (dashboardResult.ok) dashboardResult.data?.let { dashboard = it }
            available.clear()
            ticked.clear()
            if (availableResult.ok) available += availableResult.data.orEmpty()
            active.clear()
            if (activeResult.ok) {
                active += activeResult.data.orEmpty()
                applySuggestedRoute(context)
            }
        }
    }

    /**
     * Checked every 15 s while the page is open: new offers appear without a full reload, and a new one
     * buzzes the phone. Skipped while loading, while something is ticked or while an action runs.
     */
    suspend fun refreshOffers(context: Context) {
        if (isLoading || selectedCount > 0 || batchRunning || !Courier.signedIn.value) return
        val started = loadJob
        val result = withTimeoutOrNull(12_000) { delivery.available() } ?: return
        val incoming = result.data
        if (loadJob !== started || !Courier.signedIn.value || !result.ok || incoming == null || isLoading || selectedCount > 0) return
        val previous = available.map { it.jobId }.toSet()
        val added = incoming.any { it.jobId !in previous }
        available.clear()
        available += incoming
        dashboard = dashboard.copy(availableCount = available.size)
        if (added) {
            offerNotice = Texts[R.string.OfferNotice]
            vibrate(context, 200)
        } else if (available.isEmpty()) {
            offerNotice = ""
        }
    }

    suspend fun claimSelected(context: Context) {
        val selected = available.filter { isTicked(it) }.map { it.jobId }
        if (selected.isEmpty()) return
        val confirmed = Dialogs.confirm(
            Texts[R.string.ClaimBatchTitle],
            Texts[R.string.ClaimBatchMessage, selected.size],
            Texts[R.string.UzYes],
            Texts[R.string.UzNo],
        )
        if (!confirmed) return
        runBatchAction(context) { delivery.claimBatch(selected, CourierLocation.current(context)) }
    }

    suspend fun decline(context: Context, job: DeliveryJob) {
        val confirmed = Dialogs.confirm(
            Texts[R.string.DeclineTitle],
            Texts[R.string.DeclineMessage, JobText.number(job)],
            Texts[R.string.DeclineButton],
            Texts[R.string.UzNo],
        )
        if (!confirmed) return
        runBatchAction(context) { delivery.decline(job.jobId) }
    }

    suspend fun startRoute(context: Context) {
        val accepted = active.filter { it.isAccepted }.sortedBy { routeOrder[it.jobId] ?: 0 }.map { it.jobId }
        if (accepted.isEmpty()) return
        val confirmed = Dialogs.confirm(
            Texts[R.string.StartRouteTitle],
            Texts[R.string.StartRouteMessage, accepted.size],
            Texts[R.string.StartRouteAccept],
            Texts[R.string.StartRouteCancel],
        )
        if (!confirmed) return
        runBatchAction(context) { delivery.startBatch(accepted, CourierLocation.current(context)) }
    }

    /** Google Maps with every stop in the suggested order (the last stop is the destination). Null = no coordinates. */
    fun routeMapUrl(): String? {
        val stops = active.filter { it.isActive && it.hasCoordinates }.sortedBy { routeOrder[it.jobId] ?: 0 }
        if (stops.isEmpty()) return null
        fun point(job: DeliveryJob) = "${job.locationLatitude},${job.locationLongitude}"
        var url = "https://www.google.com/maps/dir/?api=1&destination=${point(stops.last())}&travelmode=driving"
        if (stops.size > 1) url += "&waypoints=" + stops.dropLast(1).joinToString("%7C") { point(it) }
        return url
    }

    /**
     * Runs an action, shows the server's message when it failed, then reloads in every case
     * (the list may be out of date, for example another courier took a job).
     */
    private suspend fun runBatchAction(context: Context, action: suspend () -> ApiResult<Unit>) {
        if (isLoading) return
        batchRunning = true
        isLoading = true
        try {
            val result = action()
            if (!result.ok) {
                val message = ServerMessage.show(result.code, result.message) ?: Texts[R.string.ActionFailed]
                Dialogs.alert(Texts[R.string.Error], message)
            }
        } finally {
            isLoading = false
            batchRunning = false
        }
        reload(context).join()
    }

    /**
     * Numbers the courier's own jobs nearest-first: from the courier's position when known, otherwise the
     * shortest path through all of them. Jobs without coordinates come last, unnumbered.
     */
    private suspend fun applySuggestedRoute(context: Context) {
        routeOrder.clear()
        routeDistanceKm.clear()
        val located = active.filter { it.isActive && it.hasCoordinates }
        if (located.isEmpty()) return
        val origin: Location? = CourierLocation.rough(context)
        val route = Route.nearestFirst(located, origin?.latitude, origin?.longitude)
        route.forEachIndexed { i, job ->
            routeOrder[job.jobId] = i + 1
            when {
                i == 0 && origin != null -> routeDistanceKm[job.jobId] =
                    Route.distanceKm(origin.latitude, origin.longitude, job.locationLatitude!!, job.locationLongitude!!)
                i > 0 -> routeDistanceKm[job.jobId] = Route.distanceKm(
                    route[i - 1].locationLatitude!!, route[i - 1].locationLongitude!!, job.locationLatitude!!, job.locationLongitude!!,
                )
            }
        }
        val ordered = active.sortedWith(compareBy<DeliveryJob> { routeOrder[it.jobId] ?: Int.MAX_VALUE }.thenBy { it.createdAt })
        active.clear()
        active += ordered
    }

    private fun vibrate(context: Context, ms: Long) {
        runCatching {
            @Suppress("DEPRECATION")
            val vibrator = context.getSystemService(Vibrator::class.java)
            vibrator.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }
}

/** Nearest-first route, the same rules as the MAUI app. */
object Route {
    fun nearestFirst(jobs: List<DeliveryJob>, originLat: Double?, originLon: Double?): List<DeliveryJob> {
        if (jobs.size <= 1) return jobs
        if (originLat != null && originLon != null) return fromStart(jobs, originLat, originLon)
        // No courier GPS: try every customer as the first stop and keep the shortest path.
        return jobs.map { fromFirstJob(jobs, it) }.minByOrNull { total(it) } ?: jobs
    }

    private fun fromStart(jobs: List<DeliveryJob>, lat: Double, lon: Double): List<DeliveryJob> {
        val remaining = jobs.toMutableList()
        val route = mutableListOf<DeliveryJob>()
        var currentLat = lat
        var currentLon = lon
        while (remaining.isNotEmpty()) {
            val next = remaining.minBy { distanceKm(currentLat, currentLon, it.locationLatitude!!, it.locationLongitude!!) }
            route += next
            remaining -= next
            currentLat = next.locationLatitude!!
            currentLon = next.locationLongitude!!
        }
        return route
    }

    private fun fromFirstJob(jobs: List<DeliveryJob>, first: DeliveryJob): List<DeliveryJob> =
        listOf(first) + fromStart(jobs - first, first.locationLatitude!!, first.locationLongitude!!)

    private fun total(route: List<DeliveryJob>): Double = route.zipWithNext { a, b ->
        distanceKm(a.locationLatitude!!, a.locationLongitude!!, b.locationLatitude!!, b.locationLongitude!!)
    }.sum()

    /** Straight-line distance on the Earth (haversine). */
    fun distanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2) * sin(dLon / 2)
        return r * 2 * atan2(sqrt(a), sqrt(1 - a))
    }
}
