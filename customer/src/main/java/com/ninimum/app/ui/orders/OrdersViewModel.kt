package com.ninimum.app.ui.orders

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ninimum.app.AppState
import com.ninimum.app.R
import com.ninimum.app.ui.UiText
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import uz.ninimum.shared.OrderItem
import uz.ninimum.shared.OrderSummary

/**
 * Buyurtmalar: the paid / finished orders of the signed-in customer, their products (loaded per order in the
 * background) and the customer's actions on them.
 */
class OrdersViewModel : ViewModel() {
    val orders = mutableStateListOf<OrderSummary>()

    /** Products of each order; missing = still loading. */
    val products = mutableStateMapOf<Long, List<OrderItem>>()

    /** Orders whose "Buyurtma holati" timeline is open. */
    val expanded = mutableStateMapOf<Long, Boolean>()

    var loading by mutableStateOf(true)
        private set
    var refreshing by mutableStateOf(false)
        private set

    /** Short messages for the screen to show as a toast (cancelled, could not delete…). */
    private val messageChannel = Channel<UiText>(Channel.BUFFERED)
    val messages = messageChannel.receiveAsFlow()

    val active: List<OrderSummary> get() = orders.filter { !it.isCompleted }
    val completed: List<OrderSummary> get() = orders.filter { it.isCompleted }

    /**
     * Runs while the page is open: loads the list, opens the order a push notification pointed to
     * ([onOpenOrder] gets its tab: 0 active, 1 completed), then refreshes every 15 s while any order is active.
     */
    suspend fun run(openOrderId: Long, onOpenOrder: (tab: Int) -> Unit) {
        load()
        orders.firstOrNull { it.orderId == openOrderId }?.let { order ->
            onOpenOrder(if (order.isCompleted) 1 else 0)
            expanded[order.orderId] = true
        }
        while (true) {
            delay(15_000)
            if (orders.any { !it.isCompleted }) load()
        }
    }

    suspend fun refresh() {
        refreshing = true
        products.clear()
        load()
        refreshing = false
    }

    /** Unpaid orders are not shown (they are still on the Payme page or were left there). */
    private suspend fun load() {
        val result = AppState.shop.orders(AppState.userId)
        if (result.ok) {
            orders.clear()
            orders += result.data.orEmpty()
                .filter { it.paymentStatus == "PAID" || it.isCompleted }
                .sortedByDescending { it.orderId }
        }
        orders.forEach { order ->
            if (products[order.orderId] == null) {
                viewModelScope.launch {
                    products[order.orderId] = AppState.shop.orderItems(AppState.userId, order.orderId).data.orEmpty()
                }
            }
        }
        loading = false
    }

    fun toggleTimeline(order: OrderSummary) {
        expanded[order.orderId] = expanded[order.orderId] != true
    }

    /** "Mahsulotni oldim" (courier or taxi). [onAccepted] runs as soon as the server accepts it, then the list reloads. */
    suspend fun confirmReceived(order: OrderSummary, onAccepted: () -> Unit) {
        if (AppState.shop.deliveryReceived(order.orderId, order.isTaxi).ok) {
            onAccepted()
            load()
        }
    }

    /** "Muammo bor" with the customer's words. Returns true when it was sent. */
    suspend fun reportProblem(order: OrderSummary, reason: String): Boolean {
        val result = AppState.shop.deliveryProblem(order.orderId, order.isTaxi, reason)
        if (result.ok) load() else messageChannel.send(UiText.Plain(result.message ?: "—"))
        return result.ok
    }

    /** Cancel with a reason (≥ 10 letters). Returns true when the order was cancelled. */
    suspend fun cancel(order: OrderSummary, reason: String): Boolean {
        val result = AppState.shop.cancelOrder(AppState.userId, order.orderId, reason)
        if (result.ok) {
            messageChannel.send(UiText.Res(R.string.OrderCancelledSuccessfully))
            load()
        } else {
            messageChannel.send(UiText.serverOr(result.message, R.string.CouldNotCancelTheOrder))
        }
        return result.ok
    }

    /** Hides a finished order from the customer's history (the order itself stays on the server). */
    suspend fun deleteFromHistory(order: OrderSummary) {
        val result = AppState.shop.deleteOrderHistory(AppState.userId, order.orderId)
        if (result.ok) orders.remove(order)
        else messageChannel.send(UiText.serverOr(result.message, R.string.CouldNotDeleteOrderHistory))
    }
}
