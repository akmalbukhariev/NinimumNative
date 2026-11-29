package com.ninimum.app.ui.checkout

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.ninimum.app.AppState
import com.ninimum.app.R
import com.ninimum.app.ui.UiText
import com.ninimum.app.ui.payment.PaymentLinks
import uz.ninimum.shared.CreateOrderRequest
import uz.ninimum.shared.Quote

/**
 * Rasmiylashtirish. The steps are the same as in the MAUI app:
 * server quote → price check → stock check per product → address check → create order → Payme link.
 */
class CheckoutViewModel : ViewModel() {
    /** Prepared by the cart page; null when the page was opened without it (then the screen goes back). */
    val checkout: AppState.Checkout? = AppState.checkout

    var quote by mutableStateOf<Quote?>(null)
        private set
    var error by mutableStateOf<UiText?>(null)
        private set
    var busy by mutableStateOf(false)
        private set
    var address by mutableStateOf(checkout?.address.orEmpty())
        private set

    /** Pieces of every line together ("Mahsulotlar soni: N dona"). */
    val pieces: Int get() = checkout?.lines?.sumOf { it.quantity } ?: 0

    /** Products total before the server's quote arrives. */
    val linesTotal: Int get() = checkout?.lines?.sumOf { it.price * it.quantity } ?: 0

    /** A new address picked on the map page. */
    fun usePickedAddress(picked: AppState.PickedAddress) {
        val co = checkout ?: return
        co.address = picked.address
        co.latitude = picked.latitude
        co.longitude = picked.longitude
        address = picked.address
    }

    private fun request(co: AppState.Checkout, total: Int = 0, quoted: Int? = null) = CreateOrderRequest(
        userId = AppState.userId,
        deliveryAddress = co.address.trim(),
        deliveryLatitude = co.latitude,
        deliveryLongitude = co.longitude,
        totalPrice = total,
        quotedTotal = quoted,
        tariffSubscriptionId = co.subscriptionId,
        deliveryMethod = "COURIER",
        products = co.orderLines(),
    )

    /** Asks the server for today's prices and writes them into the lines. */
    suspend fun refreshQuote(): Quote? {
        val co = checkout ?: return null
        val result = AppState.shop.quote(request(co))
        val q = result.data
        if (!result.ok || q == null || q.total <= 0 || q.products.size != co.lines.size) {
            error = UiText.serverOr(result.message, R.string.OrderCouldNotBeCreated)
            return null
        }
        co.lines.forEachIndexed { i, line -> line.price = q.products[i].price }
        quote = q
        error = null
        return q
    }

    /**
     * "Buyurtmani rasmiylashtirish". Returns the new order id when the Payme page can open,
     * otherwise null with [error] set (nothing is left unpaid on the server in that case).
     * [cancelReason] is stored with the order if we must cancel it because Payme gave no link.
     */
    suspend fun placeOrder(cancelReason: String): Long? {
        val co = checkout ?: return null
        busy = true
        try {
            val shown = co.lines.sumOf { it.price * it.quantity }
            val q = refreshQuote() ?: return null
            if (q.total != shown) {
                error = UiText.Res(R.string.CheckoutPriceChanged)
                return null
            }
            stockProblem(co)?.let {
                error = it
                return null
            }
            val lat = co.latitude
            val lon = co.longitude
            val insideShahrisabz = lat != null && lon != null && lat in 39.0..39.15 && lon in 66.75..66.95
            if (co.address.isBlank() || !insideShahrisabz) {
                error = UiText.Res(R.string.PleaseSelectADeliveryAddress)
                return null
            }
            val created = AppState.shop.createOrder(request(co, q.total, q.total))
            val orderId = created.data
            if (!created.ok || orderId == null || orderId <= 0) {
                error = UiText.serverOr(created.message, R.string.OrderCouldNotBeCreated)
                return null
            }
            val link = AppState.shop.paymeCheckout(orderId)
            val url = link.data?.paymentUrl
            if (!link.ok || url.isNullOrBlank()) {
                AppState.shop.cancelUnpaidOrder(AppState.userId, orderId, cancelReason)
                error = UiText.serverOr(link.message, R.string.CouldNotGetThePaymePaymentURL)
                return null
            }
            PaymentLinks.url = url
            return orderId
        } finally {
            busy = false
        }
    }

    /** Every product is still for sale and has enough stock (MAUI checkout checks each one). */
    private suspend fun stockProblem(co: AppState.Checkout): UiText? {
        for (line in co.lines) {
            val details = AppState.shop.product(AppState.userId, line.product.id).data
            val stock = details?.stockQuantity
            if (details == null || stock == null) return UiText.Res(R.string.CheckoutStockCheckFailed)
            val name = line.product.name.orEmpty()
            if (stock == 0) {
                AppState.markDirty(AppState.Pages.Cart, AppState.Pages.Home)
                return UiText.Named(name, UiText.Res(R.string.CheckoutOutOfStock))
            }
            if (line.quantity > stock) return UiText.Named(name, UiText.Res(R.string.CheckoutInsufficientStock, stock))
        }
        return null
    }
}
