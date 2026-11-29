package com.ninimum.app.ui.payment

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.ninimum.app.AppState
import com.ninimum.app.R
import com.ninimum.app.ui.UiText
import kotlinx.coroutines.delay

/** The Payme page link, handed over by the page that created the order or the tariff payment. */
object PaymentLinks {
    var url: String = ""
}

/**
 * Watches one Payme payment. kind = ORDER (id = order id) or TARIFF (id = subscription id).
 * The screen owns the WebView and navigation; this class only asks the server and decides the outcome.
 */
class PaymentViewModel(val kind: String, val id: Long) : ViewModel() {
    enum class Outcome { Paid, Closed }

    /** Set once: paid, or the page should close (failed / the customer left). The screen then navigates. */
    var outcome by mutableStateOf<Outcome?>(null)
        private set

    /** Why the payment failed (Payme's reason), shown in a dialog before the page closes. */
    var failure by mutableStateOf<UiText?>(null)
        private set

    private val isOrder get() = kind == "ORDER"

    /** Status every 2 s while the page is open; the screen restarts it when the app comes back from Payme. */
    suspend fun pollWhileOpen() {
        while (outcome == null && failure == null) {
            check()
            delay(2000)
        }
    }

    /** Asks the server once. Returns the payment status it reported, or null when it could not be read. */
    suspend fun check(): String? {
        if (isOrder) {
            val status = AppState.shop.paymentStatus(AppState.userId, id).data ?: return null
            when (status.paymentStatus?.uppercase()) {
                "PAID" -> finish(paid = true)
                "FAILED", "CANCELLED" -> failure = reasonText(status.paymentReason)
            }
            return status.paymentStatus
        }
        val status = AppState.shop.tariffPaymentStatus(AppState.userId, id).data ?: return null
        val failed = status.paymentStatus.equals("FAILED", true) ||
            status.paymentStatus.equals("CANCELLED", true) ||
            status.subscriptionStatus.equals("CANCELLED", true)
        when {
            status.paymentStatus.equals("PAID", true) -> finish(paid = true)
            failed -> failure = UiText.Res(R.string.PaymentFailedUnknown)
        }
        return status.paymentStatus
    }

    /** The customer read the failure message. */
    fun failureSeen() {
        failure = null
        finish(paid = false)
    }

    /**
     * The customer confirmed leaving. An unpaid order is cancelled on the server; if that fails because
     * the payment went through meanwhile, the page finishes as paid instead.
     */
    suspend fun leave(cancelReason: String) {
        if (isOrder) {
            val cancelled = AppState.shop.cancelUnpaidOrder(AppState.userId, id, cancelReason)
            if (!cancelled.ok && check() == "PAID") return
        }
        finish(paid = false)
    }

    private fun finish(paid: Boolean) {
        if (outcome != null) return
        AppState.markDirty(AppState.Pages.Orders, AppState.Pages.Cart, AppState.Pages.Home, AppState.Pages.Favorites)
        AppState.refreshCart()
        AppState.refreshTariff()
        if (paid) AppState.checkout = null
        outcome = if (paid) Outcome.Paid else Outcome.Closed
    }

    /** Payme's reason codes: 1 receiver, 2 card/bank, 3 processing, 4 timeout, 5 refund. */
    private fun reasonText(code: Int?): UiText = UiText.Res(
        when (code) {
            1 -> R.string.PaymentFailedReason1
            2 -> R.string.PaymentFailedReason2
            3 -> R.string.PaymentFailedReason3
            4 -> R.string.PaymentFailedReason4
            5 -> R.string.PaymentFailedReason5
            else -> R.string.PaymentFailedUnknown
        },
    )
}
