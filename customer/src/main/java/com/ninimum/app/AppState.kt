package com.ninimum.app

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import uz.ninimum.shared.OrderLine
import uz.ninimum.shared.Product
import uz.ninimum.shared.Referral
import uz.ninimum.shared.ShopService
import uz.ninimum.shared.Subscription
import uz.ninimum.shared.UserDto

/** App-wide state shared by the screens: who is signed in, cart badge, tariff/promo, the checkout being prepared. */
object AppState {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    val user = MutableStateFlow<UserDto?>(null)
    val cartCount = MutableStateFlow(0)
    val subscription = MutableStateFlow<Subscription?>(null)
    val referral = MutableStateFlow<Referral?>(null)
    /** Pages whose data changed elsewhere (after a payment, a cart change…) reload when shown. */
    val dirty = MutableStateFlow(setOf<String>())
    /** MAUI CustomCartView / CustomLikedView: a short dark box ("cart", "liked", "unliked") in the middle of the screen. */
    val flash = MutableStateFlow<Pair<String, Long>?>(null)
    fun flash(kind: String) { flash.value = kind to System.currentTimeMillis() }

    val userId: Long get() = user.value?.id ?: 0L
    val shop: ShopService get() = NinimumApp.instance.shop
    val promoMode: Boolean get() = referral.value?.promoMode == true
    val hasTariff: Boolean get() = subscription.value?.let { it.subscriptionStatus.equals("ACTIVE", true) } == true

    fun markDirty(vararg pages: String) { dirty.value = dirty.value + pages }
    fun takeDirty(page: String): Boolean { val d = page in dirty.value; if (d) dirty.value = dirty.value - page; return d }

    fun refreshCart() = scope.launch { shop.cart(userId).data?.let { cartCount.value = it.size } }
    fun refreshTariff() = scope.launch {
        referral.value = shop.referralSettings().data ?: referral.value
        subscription.value = shop.activeSubscription(userId).data
    }

    fun signedIn(u: UserDto) { user.value = u; refreshCart(); refreshTariff(); Push.sync(NinimumApp.instance) }
    fun signedOut() { user.value = null; cartCount.value = 0; subscription.value = null; checkout = null }

    /** Checkout prepared on the cart page and finished on the checkout page. */
    data class CheckoutLine(val product: Product, val quantity: Int, var price: Int)
    data class Checkout(val lines: List<CheckoutLine>, var address: String, var latitude: Double?, var longitude: Double?, val subscriptionId: Long?) {
        fun orderLines() = lines.map { OrderLine(productId = it.product.id, price = it.price, quantity = it.quantity) }
    }
    var checkout: Checkout? = null

    /** Picked on the map page; read by the page that opened it. */
    data class PickedAddress(val address: String, val latitude: Double, val longitude: Double)
    val pickedAddress = MutableStateFlow<PickedAddress?>(null)
    /** The address the map page opens on (checkout's current address, or the one picked earlier at registration). */
    var addressStart: PickedAddress? = null

    object Pages { const val Cart = "cart"; const val Orders = "orders"; const val Home = "home"; const val Favorites = "favorites" }
}
