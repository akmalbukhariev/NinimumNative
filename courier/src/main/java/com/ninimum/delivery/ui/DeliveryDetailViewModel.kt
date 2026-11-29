package com.ninimum.delivery.ui

import android.content.Context
import android.util.Base64
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.ninimum.delivery.CourierApp
import com.ninimum.delivery.CourierLocation
import com.ninimum.delivery.Photos
import com.ninimum.delivery.R
import com.ninimum.delivery.ServerMessage
import com.ninimum.delivery.Texts
import uz.ninimum.shared.ApiResult
import uz.ninimum.shared.NETWORK_ERROR
import uz.ninimum.shared.delivery.DeliveryJob
import uz.ninimum.shared.delivery.ReturnQuantity

/** MAUI DeliveryDetailViewModel: one job and what the courier can do with it now. */
class DeliveryDetailViewModel(private val jobId: Long) : ViewModel() {
    private val delivery get() = CourierApp.instance.delivery

    var job by mutableStateOf(DeliveryJob())
        private set
    var isLoading by mutableStateOf(false)
        private set
    private var returnInProgress = false

    val showClaim get() = job.isWaiting
    val showStart get() = job.isAccepted
    val showComplete get() = job.isOnTheWay
    val showContact get() = job.isActive && !job.customerPhone.isNullOrBlank()
    val showFailure get() = job.isActive
    val showPartialReturn get() = job.isOnTheWay && job.products.sumOf { it.quantity.toLong() } > 1

    suspend fun load() {
        isLoading = true
        try {
            val result = delivery.detail(jobId)
            val loaded = result.data
            if (result.ok && loaded != null) {
                job = loaded
            } else {
                val message = if (result.code == NETWORK_ERROR) Texts[R.string.ConnectionError]
                else ServerMessage.show(result.code, result.message) ?: Texts[R.string.ActionFailed]
                Dialogs.alert(Texts[R.string.Error], message)
            }
        } finally {
            isLoading = false
        }
    }

    suspend fun claim(context: Context) {
        val confirmed = Dialogs.confirm(
            Texts[R.string.ClaimConfirmTitle],
            Texts[R.string.ClaimConfirmMessage],
            Texts[R.string.Accept],
            Texts[R.string.Close],
        )
        if (!confirmed) return
        runAction { delivery.claim(jobId, CourierLocation.current(context)) }
    }

    suspend fun startDelivery(context: Context) =
        runAction { delivery.updateStatus(jobId, "ON_THE_WAY", CourierLocation.current(context)) }

    /** "Yetkazib berdim": the goods are photographed at the door with the camera (no gallery), then it is sent. */
    suspend fun complete(context: Context) {
        val confirmed = Dialogs.confirm(
            Texts[R.string.DeliveryCompletedConfirmTitle],
            Texts[R.string.DeliveryCompletedConfirmMessage],
            Texts[R.string.Confirm],
            Texts[R.string.Close],
        )
        if (!confirmed || returnInProgress || isLoading) return
        returnInProgress = true
        try {
            if (!Photos.cameraAvailable(context)) {
                Dialogs.alert(Texts[R.string.Error], Texts.byName("DeliveryPhotoNoCamera"))
                return
            }
            Dialogs.alert(Texts.byName("DeliveryPhotoTitle"), Texts.byName("DeliveryPhotoHint"))
            when (val photo = Photos.capture(context)) {
                is Photos.Result.Ok -> runAction {
                    delivery.updateStatus(jobId, "DELIVERED", CourierLocation.current(context), photoBase64 = base64(photo.jpeg))
                }
                Photos.Result.Cancelled -> Dialogs.alert(Texts[R.string.Error], Texts.byName("DeliveryPhotoNeeded"))
                Photos.Result.NoPermission -> Dialogs.alert(Texts[R.string.Error], Texts.byName("ReturnPhotoPermission"))
                Photos.Result.TooLarge -> Dialogs.alert(Texts[R.string.Error], Texts.byName("RETURN_PHOTO_TOO_LARGE"))
                Photos.Result.Invalid -> Dialogs.alert(Texts[R.string.Error], Texts.byName("RETURN_PHOTO_INVALID"))
            }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Dialogs.alert(Texts[R.string.Error], Texts.byName("ReturnPhotoError"))
        } finally {
            returnInProgress = false
        }
    }

    suspend fun fail(context: Context) = submitReturn(context, partial = false)

    suspend fun partialReturn(context: Context) = submitReturn(context, partial = true)

    /**
     * "Yetkazib bo‘lmadi" / "Qisman qaytarish": confirm → (partial: pieces) → reason → camera or gallery → photo → sent.
     */
    private suspend fun submitReturn(context: Context, partial: Boolean) {
        if (returnInProgress || isLoading || !job.isActive) return
        returnInProgress = true
        try {
            val confirmed = Dialogs.confirm(
                if (partial) Texts.byName("PartialReturnTitle") else Texts[R.string.DeliveryFailedTitle],
                if (partial) Texts.byName("PartialReturnConfirm") else Texts[R.string.DeliveryFailedMessage],
                Texts[R.string.Yes],
                Texts[R.string.No],
            )
            if (!confirmed) return
            var quantities: List<ReturnQuantity>? = null
            if (partial) quantities = Dialogs.partialReturn(job.products) ?: return

            val reasons = listOf(Texts.byName("ReturnNoCustomer"), Texts.byName("ReturnAddress"), Texts.byName("ReturnRefused"))
            val reason = Dialogs.actionSheet(Texts.byName("ReturnReasonTitle"), Texts[R.string.Close], reasons)
            if (reason == null || reason !in reasons) return

            val camera = Texts.byName("ReturnPhotoCamera")
            val gallery = Texts.byName("ReturnPhotoGallery")
            val sources = if (Photos.cameraAvailable(context)) listOf(camera, gallery) else listOf(gallery)
            val source = Dialogs.actionSheet(Texts.byName("ReturnPhotoRequired"), Texts[R.string.Close], sources) ?: return

            val photo = if (source == camera) Photos.capture(context) else Photos.pick(context)
            when (photo) {
                is Photos.Result.Ok -> runAction {
                    delivery.updateStatus(
                        jobId,
                        if (partial) "PARTIAL_RETURN" else "FAILED",
                        CourierLocation.current(context),
                        note = reason,
                        photoBase64 = base64(photo.jpeg),
                        returnItems = quantities,
                    )
                }
                Photos.Result.Cancelled -> Unit
                Photos.Result.NoPermission -> Dialogs.alert(Texts[R.string.Error], Texts.byName("ReturnPhotoPermission"))
                Photos.Result.TooLarge -> Dialogs.alert(Texts[R.string.Error], Texts.byName("RETURN_PHOTO_TOO_LARGE"))
                Photos.Result.Invalid -> Dialogs.alert(Texts[R.string.Error], Texts.byName("RETURN_PHOTO_INVALID"))
            }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Dialogs.alert(Texts[R.string.Error], Texts.byName("ReturnPhotoError"))
        } finally {
            returnInProgress = false
        }
    }

    /** "Google Maps from here to the customer" (coordinates, else the address). Null when there is neither. */
    fun mapUrl(): String? {
        val destination = when {
            job.hasCoordinates -> "${job.locationLatitude},${job.locationLongitude}"
            job.deliveryAddress.isNotBlank() -> android.net.Uri.encode(job.deliveryAddress)
            else -> return null
        }
        return "https://www.google.com/maps/dir/?api=1&destination=$destination&travelmode=driving"
    }

    /** Runs an action; on success the job is loaded again, on failure the server's message is shown. */
    private suspend fun runAction(action: suspend () -> ApiResult<Unit>) {
        if (isLoading) return
        isLoading = true
        val ok: Boolean
        try {
            val result = action()
            ok = result.ok
            if (!ok) {
                val message = ServerMessage.show(result.code, result.message) ?: Texts[R.string.ActionFailed]
                val shown = if (message.startsWith("RETURN_PHOTO_") || message.startsWith("PARTIAL_RETURN_")) Texts.byName(message) else message
                isLoading = false
                Dialogs.alert(Texts[R.string.Error], shown)
            }
        } finally {
            isLoading = false
        }
        if (ok) load()
    }

    private fun base64(bytes: ByteArray): String = Base64.encodeToString(bytes, Base64.NO_WRAP)
}
