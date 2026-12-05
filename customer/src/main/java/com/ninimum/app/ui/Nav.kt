package com.ninimum.app.ui

import androidx.compose.ui.unit.dp
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import com.ninimum.app.ui.checkout.CheckoutScreen
import com.ninimum.app.ui.payment.PaymentScreen
import com.ninimum.app.ui.orders.OrdersScreen
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.ninimum.app.AppState
import com.ninimum.app.NinimumApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

val LocalNav = staticCompositionLocalOf<NavHostController> { error("no nav") }

object R_ {  // route names
    const val Start = "start"; const val Login = "login"; const val Authorization = "authorization"; const val Address = "address"; const val FirstLaunch = "firstlaunch"; const val Onboarding = "onboarding"
    const val Main = "main"; const val Search = "search"; const val Checkout = "checkout"; const val Tariffs = "tariffs"; const val MyTariff = "mytariff"
    const val Invite = "invite"; const val Language = "language"; const val Password = "password"; const val Phone = "phone"; const val Delete = "delete"; const val WriteReview = "writereview"; const val AskQuestion = "askquestion"
    fun register(phone: String, code: String) = "register/$phone/$code"; fun forgot(phone: String) = "forgot?phone=${android.net.Uri.encode(phone)}"
    fun product(id: Long) = "product/$id"; fun reviews(id: Long) = "reviews/$id"; fun questions(id: Long) = "questions/$id"
    fun list(categoryId: Long, title: String) = "list/$categoryId/${android.net.Uri.encode(title)}"
    fun payment(kind: String, id: Long) = "payment/$kind/$id"; fun orders(open: Long = 0) = "orders/$open"
}

@Composable
fun AppNav() {
    val nav = rememberNavController()
    guestLogin = { requireLogin(nav) }
    val pushOrder by com.ninimum.app.Push.openOrder.collectAsState()
    val signedIn by AppState.user.collectAsState()
    // Push tapped: once signed in, open Buyurtmalar with that order (no stacked copies).
    LaunchedEffect(pushOrder, signedIn) { if (pushOrder > 0 && signedIn != null) { nav.navigate(R_.orders(pushOrder)) { popUpTo(R_.Main) }; com.ninimum.app.Push.openOrder.value = 0 } }
    // Keyboard: the whole app ends at the top of the keyboard, so fields and buttons move up and stay tappable
    // (edge-to-edge drawing turns off Android's own resize). Pages' own imePadding/navigationBarsPadding then add nothing extra.
    androidx.compose.runtime.CompositionLocalProvider(LocalNav provides nav) { androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.White).imePadding().edgeSwipeBack(nav)) {
        NavHost(nav, startDestination = R_.Start,
            // iPhone-style page changes: new page slides in from the right, closing slides it out to the right.
            enterTransition = { androidx.compose.animation.slideInHorizontally(androidx.compose.animation.core.tween(300)) { it } },
            exitTransition = { androidx.compose.animation.slideOutHorizontally(androidx.compose.animation.core.tween(300)) { -it / 4 } },
            popEnterTransition = { androidx.compose.animation.slideInHorizontally(androidx.compose.animation.core.tween(300)) { -it / 4 } },
            popExitTransition = { androidx.compose.animation.slideOutHorizontally(androidx.compose.animation.core.tween(300)) { it } }) {
            composable(R_.Start) { StartScreen(onSignedIn = { nav.navigate(R_.Main) { popUpTo(0) } }, onNeedLogin = { nav.navigate(R_.Login) { popUpTo(0) } }) }
            composable(R_.FirstLaunch) { FirstLaunchScreen() }
            composable(R_.Onboarding) { OnboardingScreen() }
            // Login opens over the shop for guests (MAUI EnsureAuthenticatedAsync); after signing in it closes.
            composable(R_.Login) { LoginScreen(onSignedIn = { if (!nav.popBackStack()) nav.navigate(R_.Main) { popUpTo(0) } }) }
            composable(R_.Authorization) { AuthorizationScreen() }
            composable("register/{phone}/{code}") { RegisterScreen(it.arguments!!.getString("phone")!!, it.arguments!!.getString("code")!!) }
            composable("forgot?phone={phone}", listOf(navArgument("phone") { type = NavType.StringType; defaultValue = "" })) { ForgotPasswordScreen(it.arguments!!.getString("phone").orEmpty()) }
            composable(R_.Address) { AddressPickerScreen() }
            composable(R_.Main) { MainScreen() }
            composable(R_.Search) { SearchScreen() }
            composable("product/{id}", listOf(navArgument("id") { type = NavType.LongType })) { ProductScreen(it.arguments!!.getLong("id")) }
            composable("reviews/{id}", listOf(navArgument("id") { type = NavType.LongType })) { ReviewsScreen(it.arguments!!.getLong("id")) }
            composable("questions/{id}", listOf(navArgument("id") { type = NavType.LongType })) { QuestionsScreen(it.arguments!!.getLong("id")) }
            composable("list/{cat}/{title}", listOf(navArgument("cat") { type = NavType.LongType }, navArgument("title") { type = NavType.StringType })) {
                ProductListScreen(it.arguments!!.getLong("cat"), it.arguments!!.getString("title").orEmpty())
            }
            composable(R_.WriteReview) { WriteReviewScreen() }
            composable(R_.AskQuestion) { AskQuestionScreen() }
            composable(R_.Checkout) { CheckoutScreen() }
            composable("payment/{kind}/{id}", listOf(navArgument("kind") { type = NavType.StringType }, navArgument("id") { type = NavType.LongType })) {
                PaymentScreen(it.arguments!!.getString("kind")!!, it.arguments!!.getLong("id"))
            }
            composable("orders/{open}", listOf(navArgument("open") { type = NavType.LongType })) { OrdersScreen(it.arguments!!.getLong("open")) }
            composable(R_.Tariffs) { TariffsScreen() }
            composable(R_.MyTariff) { MyTariffScreen() }
            composable(R_.Invite) { InviteScreen() }
            composable(R_.Language) { LanguageScreen() }
            composable(R_.Password) { ChangePasswordScreen() }
            composable(R_.Phone) { ChangePhoneScreen() }
            composable(R_.Delete) { DeleteAccountScreen() }
        }
        FlashBox()
    } }
}

fun toast(text: String) = Toast.makeText(NinimumApp.instance, text, Toast.LENGTH_SHORT).show()

/** Adds to the cart (the server adds to an existing line) and refreshes the badge. */
fun CoroutineScope.addToCart(productId: Long, quantity: Int, done: String, failed: String, after: () -> Unit = {}) = launch {
    if (AppState.userId <= 0) { guestLogin?.invoke(); return@launch }
    val r = AppState.shop.addToCart(AppState.userId, productId, quantity)
    if (r.ok) { AppState.flash("cart"); AppState.refreshCart(); AppState.markDirty(AppState.Pages.Cart); after() } else toast(r.message ?: failed)
}

/** Heart button: add or remove a favourite. Returns the new state, or null when the server refused. */
/** Set by AppNav: opens the login page for a guest action (add to cart, heart). */
var guestLogin: (() -> Unit)? = null

suspend fun toggleFavorite(productId: Long, liked: Boolean): Boolean? {
    if (AppState.userId <= 0) { guestLogin?.invoke(); return null }
    val r = if (liked) AppState.shop.removeFavorite(AppState.userId, productId) else AppState.shop.addFavorite(AppState.userId, productId)
    if (r.ok) { AppState.markDirty(AppState.Pages.Favorites); AppState.flash(if (liked) "unliked" else "liked") }
    return if (r.ok) !liked else null
}

/** MAUI EnsureAuthenticatedAsync: a guest is sent to the login page; returns true when signed in. */
fun requireLogin(nav: NavHostController): Boolean {
    if (AppState.userId > 0) return true
    if (nav.currentDestination?.route != R_.Login) nav.navigate(R_.Login)
    return false
}

/**
 * Swipe from the left edge to the right closes the page with the page following the finger (like the iPhone): the swipe
 * drives Android's predictive-back animation of the NavHost (previous page underneath, slide transitions). Let go past a
 * third of the screen (or with a quick flick) and the page closes; earlier and it slides back. It goes through Android's
 * normal back handling, so pages with their own back behaviour (Payme page, popups) still get it. Taps and normal
 * scrolling are untouched; the first page (no page behind it) ignores it.
 */
@Composable
fun androidx.compose.ui.Modifier.edgeSwipeBack(nav: NavHostController): androidx.compose.ui.Modifier {
    val dispatcher = androidx.activity.compose.LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    return this.then(androidx.compose.ui.Modifier.pointerInput(nav, dispatcher) {
        val edge = 24.dp.toPx()
        val slop = viewConfiguration.touchSlop
        val width = size.width.toFloat()
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            if (down.position.x > edge || nav.previousBackStackEntry == null || dispatcher == null) return@awaitEachGesture
            var dx = 0f; var dy = 0f; var started = false
            val velocity = androidx.compose.ui.input.pointer.util.VelocityTracker()
            velocity.addPosition(down.uptimeMillis, down.position)
            fun event(x: Float, y: Float, p: Float) = androidx.activity.BackEventCompat(x, y, p.coerceIn(0f, 1f), androidx.activity.BackEventCompat.EDGE_LEFT)
            while (true) {
                val ev = awaitPointerEvent(PointerEventPass.Initial)
                val change = ev.changes.firstOrNull { it.id == down.id } ?: break
                velocity.addPosition(change.uptimeMillis, change.position)
                if (!change.pressed) {
                    if (started) {
                        val fast = velocity.calculateVelocity().x > 1200f
                        if (dx > width / 3 || fast) { Haptics.click(); dispatcher.onBackPressed() } else dispatcher.dispatchOnBackCancelled()
                    }
                    break
                }
                val d = change.positionChange(); dx += d.x; dy += d.y
                if (!started) {
                    if (kotlin.math.abs(dy) > slop && kotlin.math.abs(dy) > dx) break
                    if (dx > slop) { started = true; dispatcher.dispatchOnBackStarted(event(change.position.x, change.position.y, 0f)) }
                }
                if (started) {
                    change.consume()
                    dispatcher.dispatchOnBackProgressed(event(change.position.x, change.position.y, dx / width))
                }
            }
        }
    })
}
