package com.ninimum.app.ui.cart

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.ninimum.app.AppState
import uz.ninimum.shared.Product
import uz.ninimum.shared.Subscription

/**
 * Ticks survive for the whole app session, even when the cart page is left and opened again
 * (MAUI CartPageViewModel.checkedCartIds). Items start unticked.
 */
private val checkedCartIds = mutableSetOf<Long>()

/** Money figures of the ticked items, as the summary box and the bottom bar show them. */
data class CartSummary(
    val selected: List<Product>,
    val hasTariff: Boolean,
    val tariffName: String,
    /** What the customer pays now: tariff price when a tariff is active, else the normal price. */
    val total: Int,
    /** Everything at the normal price (shown struck through). */
    val regular: Int,
    /** Everything at the tariff price. */
    val tariffTotal: Int,
) {
    val saving: Int get() = regular - tariffTotal
}

/** Savatcha: loads the cart, keeps local quantities and ticks, and prepares the checkout. */
class CartViewModel : ViewModel() {
    val items = mutableStateListOf<Product>()
    private val quantities = mutableStateMapOf<Long, Int>()
    private val ticked = mutableStateMapOf<Long, Boolean>()

    var loading by mutableStateOf(true)
        private set
    var refreshing by mutableStateOf(false)
        private set

    /** The cart row id the server uses for removing; old rows without one fall back to the product id. */
    fun idOf(product: Product): Long = product.cartId ?: product.id

    fun quantityOf(product: Product): Int = quantities[idOf(product)] ?: 1

    fun isTicked(product: Product): Boolean = ticked[idOf(product)] == true

    val allTicked: Boolean get() = items.isNotEmpty() && items.all { isTicked(it) }

    /**
     * Called every time the cart page is shown. It starts from the server's data again, like the page did
     * before the ViewModel existed (local quantities go back to the server's, ticks come from the session).
     */
    suspend fun open() {
        items.clear()
        quantities.clear()
        ticked.clear()
        loading = true
        AppState.takeDirty(AppState.Pages.Cart)
        AppState.refreshTariff()
        load()
    }

    suspend fun refresh() {
        refreshing = true
        load()
        refreshing = false
    }

    private suspend fun load() {
        val result = AppState.shop.cart(AppState.userId)
        if (result.ok) {
            items.clear()
            items += result.data.orEmpty()
            items.forEach { product ->
                val id = idOf(product)
                quantities.putIfAbsent(id, (product.quantity ?: 1).coerceAtLeast(1))
                ticked[id] = id in checkedCartIds
            }
            AppState.cartCount.value = items.size
        }
        loading = false
    }

    fun setTicked(product: Product, value: Boolean) {
        val id = idOf(product)
        ticked[id] = value
        if (value) checkedCartIds += id else checkedCartIds -= id
    }

    fun toggleAll() {
        val tickAll = !allTicked
        items.forEach { setTicked(it, tickAll) }
    }

    /** Quantity is local until checkout (MAUI); the selector already stops at the stock. */
    fun setQuantity(product: Product, value: Int) {
        quantities[idOf(product)] = value
    }

    fun summary(subscription: Subscription?): CartSummary {
        val hasTariff = subscription?.subscriptionStatus.equals("ACTIVE", true)
        val selected = items.filter { isTicked(it) }
        fun tariffPrice(p: Product) = if (p.tariffPriceInt > 0) p.tariffPriceInt else p.priceInt
        fun payPrice(p: Product) = if (hasTariff) tariffPrice(p) else p.priceInt
        return CartSummary(
            selected = selected,
            hasTariff = hasTariff,
            tariffName = subscription?.tariffName.orEmpty(),
            total = selected.sumOf { payPrice(it) * quantityOf(it) },
            regular = selected.sumOf { it.priceInt * quantityOf(it) },
            tariffTotal = selected.sumOf { tariffPrice(it) * quantityOf(it) },
        )
    }

    suspend fun remove(products: List<Product>) {
        products.forEach { product ->
            AppState.shop.removeFromCart(AppState.userId, idOf(product))
            checkedCartIds -= idOf(product)
        }
        load()
    }

    /**
     * Hands the ticked items to the checkout page. Returns false when nothing is ticked.
     * The price of each line is what the customer pays now; the checkout page asks the server again.
     */
    fun prepareCheckout(subscription: Subscription?): Boolean {
        val summary = summary(subscription)
        if (summary.selected.isEmpty()) return false
        val user = AppState.user.value
        AppState.checkout = AppState.Checkout(
            lines = summary.selected.map { product ->
                val price = if (summary.hasTariff && product.tariffPriceInt > 0) product.tariffPriceInt else product.priceInt
                AppState.CheckoutLine(product, quantityOf(product), price)
            },
            address = user?.address.orEmpty(),
            latitude = user?.latitude,
            longitude = user?.longitude,
            subscriptionId = subscription?.subscriptionId?.takeIf { summary.hasTariff },
        )
        return true
    }
}
