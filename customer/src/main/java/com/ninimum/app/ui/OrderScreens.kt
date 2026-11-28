package com.ninimum.app.ui

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.border
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.LocalTaxi
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.ninimum.app.AppState
import com.ninimum.app.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import uz.ninimum.shared.CreateOrderRequest
import uz.ninimum.shared.OrderItem
import uz.ninimum.shared.OrderSummary
import uz.ninimum.shared.Product

// Cart ticks are kept for the app session (MAUI CartPageViewModel.checkedCartIds); items start unticked.
private val checkedCartIds = mutableSetOf<Long>()

@Composable
fun orderStatusText(status: String?): String = when (status) {
    "PENDING" -> stringResource(R.string.OrderReceived); "CONFIRMED" -> stringResource(R.string.OrderConfirmed)
    "PREPARING" -> stringResource(R.string.BeingPrepared); "READY" -> stringResource(R.string.OrderReady)
    "ON_THE_WAY" -> stringResource(R.string.OutForDelivery); "DELIVERED" -> stringResource(R.string.Delivered)
    "RETURNING" -> stringResource(R.string.OrderReturning); "RETURNED" -> stringResource(R.string.OrderReturned)
    "CANCELLED" -> stringResource(R.string.OrderCancelled); else -> status ?: "—"
}

// ---------------------------------------------------------------- cart

/**
 * MAUI CartPage: "Savatcha" header; count line with pink delete box and grey select-all box; white item cards
 * (picture box #EEF3F7 114 × 144, green-user price, red tariff pill, tick icon, title, quantity selector); pink summary
 * box (#F6EAEA) with the tariff comparison, saving line and the red tariff/invite button; bottom total + red "Rasmiylashtirish".
 */
@Composable
fun CartTab(openHome: () -> Unit) {
    val nav = LocalNav.current
    val scope = rememberCoroutineScope()
    val items = remember { mutableStateListOf<Product>() }
    val qty = remember { mutableStateMapOf<Long, Int>() }
    val checked = remember { mutableStateMapOf<Long, Boolean>() }
    var loading by remember { mutableStateOf(true) }
    var refreshing by remember { mutableStateOf(false) }
    var askDelete by remember { mutableStateOf<List<Product>?>(null) }
    val sub by AppState.subscription.collectAsState()
    val ref by AppState.referral.collectAsState()
    suspend fun load() {
        val r = AppState.shop.cart(AppState.userId)
        if (r.ok) {
            items.clear(); items += r.data.orEmpty()
            items.forEach { p -> val id = p.cartId ?: p.id; qty.putIfAbsent(id, (p.quantity ?: 1).coerceAtLeast(1)); checked[id] = id in checkedCartIds }
            AppState.cartCount.value = items.size
        }
        loading = false
    }
    LaunchedEffect(Unit) { AppState.takeDirty(AppState.Pages.Cart); AppState.refreshTariff(); load() }
    fun id(p: Product) = p.cartId ?: p.id
    fun setChecked(p: Product, v: Boolean) { checked[id(p)] = v; if (v) checkedCartIds += id(p) else checkedCartIds -= id(p) }
    val hasTariff = sub?.subscriptionStatus.equals("ACTIVE", true)
    fun effective(p: Product) = if (hasTariff && p.tariffPriceInt > 0) p.tariffPriceInt else p.priceInt
    val selected = items.filter { checked[id(it)] == true }
    val total = selected.sumOf { effective(it) * (qty[id(it)] ?: 1) }
    val regular = selected.sumOf { it.priceInt * (qty[id(it)] ?: 1) }
    val tariffTotal = selected.sumOf { (if (it.tariffPriceInt > 0) it.tariffPriceInt else it.priceInt) * (qty[id(it)] ?: 1) }
    val saving = regular - tariffTotal
    val tariffName = sub?.tariffName.orEmpty()
    val pleaseSelect = stringResource(R.string.PleaseSelectAtLeastOneProduct)
    val allChecked = items.isNotEmpty() && items.all { checked[id(it)] == true }
    Box(Modifier.fillMaxSize().background(Color.White)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 20.dp)) {
            PageHeader(stringResource(R.string.Cart))
            if (items.isNotEmpty()) Row(Modifier.padding(top = 22.dp, bottom = 18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.CartProductCount, items.size), Modifier.weight(1f), color = MauiColor.Gray, fontSize = 16.sp, fontFamily = MauiFont.SfRegular)
                Box(Modifier.clip(RoundedCornerShape(14.dp)).background(Color(0xFFFDEEEE)).clickable { if (selected.isNotEmpty()) askDelete = selected else toast(pleaseSelect) }.padding(16.dp)) { MauiImage("ic_delete.png", Modifier.size(24.dp)) }
                Box(Modifier.clip(RoundedCornerShape(14.dp)).background(Color(0xFFF1F2F6)).clickable { items.forEach { setChecked(it, !allChecked) } }.padding(16.dp)) { MauiImage(if (allChecked) "ic_check.png" else "ic_uncheck.png", Modifier.size(24.dp)) }
            }
            Box(Modifier.weight(1f)) {
                if (loading) Loading()
                else if (items.isEmpty()) Column(Modifier.fillMaxWidth().padding(start = 20.dp, top = 80.dp, end = 20.dp, bottom = 20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(stringResource(R.string.YourCartIsEmpty), color = MauiColor.Title, fontSize = 21.sp, fontFamily = MauiFont.SfMedium)
                    Text(stringResource(R.string.ProductsYouAddToTheCartWillAppear), color = MauiColor.Gray, fontSize = 16.sp, fontFamily = MauiFont.SfRegular, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                }
                else PullToRefreshBox(refreshing, onRefresh = { Haptics.like(); scope.launch { refreshing = true; load(); refreshing = false } }) {
                    LazyColumn(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp), verticalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.fillMaxSize()) {
                        items(items, key = { id(it) }) { p ->
                            val on = checked[id(p)] == true
                            val stock = p.stockQuantity ?: 0
                            val limit = l("Boshqa qolmadi — omborda faqat $stock dona qolgan.", "Больше нет — на складе осталось только $stock шт.", "No more left — only $stock in stock.")
                            Row(Modifier.fillMaxWidth().shadow(2.dp, RoundedCornerShape(16.dp)).clip(RoundedCornerShape(16.dp)).background(Color.White).padding(18.dp), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                                Box(Modifier.size(width = 114.dp, height = 144.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFFEEF3F7)).clickable { nav.navigate(R_.product(p.id)) }, contentAlignment = Alignment.Center) {
                                    coil.compose.AsyncImage(imageUrl(p.firstImage), null, Modifier.size(width = 90.dp, height = 120.dp), contentScale = androidx.compose.ui.layout.ContentScale.Fit)
                                }
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row {
                                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) { MauiImage("user_green.png", Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text(num(p.priceInt), fontSize = 16.sp, fontFamily = MauiFont.SfBold, color = MauiColor.Red) }
                                            Row(Modifier.clip(RoundedCornerShape(16.dp)).background(MauiColor.Red).padding(horizontal = 8.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                                                MauiImage("user_white.png", Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); MauiImage("lightning.png", Modifier.size(14.dp)); Spacer(Modifier.width(4.dp))
                                                Text(num(p.tariffPriceInt), color = Color.White, fontSize = 16.sp, fontFamily = MauiFont.SfBold)
                                            }
                                        }
                                        MauiImage(if (on) "ic_check.png" else "ic_uncheck.png", Modifier.size(24.dp).clickable { setChecked(p, !on) })
                                    }
                                    Text(p.name.orEmpty(), color = MauiColor.Title, fontSize = 14.sp, fontFamily = MauiFont.SfRegular, maxLines = 3)
                                    QuantitySelector(qty[id(p)] ?: 1, stock, { qty[id(p)] = it }, onLimit = { toast(limit) })
                                }
                            }
                        }
                        item {
                            Column(Modifier.padding(top = 20.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color(0xFFF6EAEA)).padding(18.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(if (selected.isEmpty()) l("Xarid qilish uchun mahsulotlarni belgilang", "Отметьте товары, которые хотите купить", "Tick the products you want to buy")
                                        else l("Siz ${selected.size} ta mahsulot xarid qilyapsiz", "Вы покупаете ${selected.size} товар(ов)", "You are buying ${selected.size} products"), color = MauiColor.Title, fontSize = 18.sp, fontFamily = MauiFont.SfMedium)
                                    if (selected.isNotEmpty()) Text(stringResource(R.string.UZS_02854f, num(total)), color = MauiColor.Title, fontSize = 28.sp, fontFamily = MauiFont.SfBold)
                                    if (selected.isNotEmpty() && saving > 0) Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xFFF7F8FA)).padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row { Text(l("Tarifsiz narx", "Цена без тарифа", "Price without a plan"), Modifier.weight(1f), color = Color(0xFF6B7280), fontSize = 15.sp); Text(num(regular) + " " + l("so‘m", "сум", "so‘m"), color = Color(0xFF6B7280), fontSize = 15.sp, textDecoration = androidx.compose.ui.text.style.TextDecoration.LineThrough) }
                                        Row { Text(if (hasTariff) l("$tariffName tarifi bilan", "С тарифом $tariffName", "With your $tariffName plan") else l("Tarif bilan narx", "Цена с тарифом", "Price with a plan"), Modifier.weight(1f), color = Color(0xFF16A34A), fontSize = 15.sp); Text(num(tariffTotal) + " " + l("so‘m", "сум", "so‘m"), color = Color(0xFF16A34A), fontSize = 15.sp, fontFamily = MauiFont.SfBold) }
                                    }
                                    if (selected.isNotEmpty() && (saving > 0 || hasTariff)) Text(when {
                                        saving <= 0 -> l("$tariffName tarifingiz faol", "Ваш тариф $tariffName активен", "Your $tariffName plan is active")
                                        hasTariff -> l("🎉 $tariffName tarifi bilan ${num(saving)} so‘m tejayapsiz", "🎉 С тарифом $tariffName вы экономите ${num(saving)} сум", "🎉 You save ${num(saving)} so‘m with your $tariffName plan")
                                        ref?.promoMode == true -> l("Do‘stlaringizni taklif qilsangiz, ${num(saving)} so‘m tejaysiz", "Пригласите друзей и сэкономьте ${num(saving)} сум", "Invite friends and save ${num(saving)} so‘m")
                                        else -> l("Tarifga obuna bo‘lsangiz, ${num(saving)} so‘m tejaysiz", "С подпиской на тариф вы сэкономите ${num(saving)} сум", "Subscribe to a plan and save ${num(saving)} so‘m")
                                    }, color = Color(0xFF16A34A), fontSize = 17.sp, fontFamily = MauiFont.SfMedium)
                                }
                                if (!hasTariff) Box(Modifier.fillMaxWidth().height(64.dp).clip(RoundedCornerShape(16.dp)).background(Color(0xFFFF4A3F)).clickable { Haptics.click(); nav.navigate(if (ref?.promoMode == true) R_.Invite else R_.Tariffs) }, contentAlignment = Alignment.Center) {
                                    Text(if (ref?.promoMode == true) l("${ref?.friendsNeeded ?: 0} ta do‘stni taklif qiling", "Пригласить друзей: ${ref?.friendsNeeded ?: 0}", "Invite ${ref?.friendsNeeded ?: 0} friends") else stringResource(R.string.SubscribeToATariff), color = Color.White, fontSize = 18.sp, fontFamily = MauiFont.SfBold)
                                }
                            }
                        }
                    }
                }
            }
            if (items.isNotEmpty()) Row(Modifier.padding(start = 8.dp, top = 8.dp, end = 8.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.UZS_02854f, num(total)), color = MauiColor.Title, fontSize = 24.sp, fontFamily = MauiFont.SfMedium)
                    Text(stringResource(R.string.Products_48d782, selected.size), color = MauiColor.Gray, fontSize = 17.sp, fontFamily = MauiFont.SfRegular)
                }
                Box(Modifier.height(54.dp).clip(RoundedCornerShape(8.dp)).background(MauiColor.Red).clickable {
                    Haptics.click()
                    if (selected.isEmpty()) { toast(pleaseSelect); return@clickable }
                    val u = AppState.user.value
                    AppState.checkout = AppState.Checkout(selected.map { AppState.CheckoutLine(it, qty[id(it)] ?: 1, effective(it)) }, u?.address.orEmpty(), u?.latitude, u?.longitude, sub?.subscriptionId?.takeIf { hasTariff })
                    nav.navigate(R_.Checkout)
                }.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) { Text(stringResource(R.string.Checkout), color = Color.White, fontSize = 18.sp, fontFamily = MauiFont.SfMedium) }
            }
        }
    }
    askDelete?.let { list ->
        AlertDialog(onDismissRequest = { askDelete = null }, containerColor = Color.White,
            title = { Text(stringResource(R.string.Delete), fontWeight = FontWeight.Bold) },
            text = { Text(l("${list.size} ta mahsulot savatchadan o‘chirilsinmi?", "Удалить из корзины: ${list.size}?", "Remove ${list.size} item(s) from the cart?")) },
            confirmButton = { TextButton(onClick = { askDelete = null; scope.launch { list.forEach { AppState.shop.removeFromCart(AppState.userId, id(it)); checkedCartIds -= id(it) }; load() } }) { Text(stringResource(R.string.Delete), color = Brand.Red) } },
            dismissButton = { TextButton(onClick = { askDelete = null }) { Text(stringResource(R.string.Cancel), color = Brand.Gray) } })
    }
}

// ---------------------------------------------------------------- checkout

/** Server quote → stock check → createOrder → Payme link → payment page (same order of steps as the MAUI app). */
@Composable
fun CheckoutScreen() {
    val nav = LocalNav.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val co = AppState.checkout
    var quote by remember { mutableStateOf<uz.ninimum.shared.Quote?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var address by remember { mutableStateOf(co?.address.orEmpty()) }
    val picked by AppState.pickedAddress.collectAsState()
    LaunchedEffect(picked) { picked?.let { co?.address = it.address; co?.latitude = it.latitude; co?.longitude = it.longitude; address = it.address; AppState.pickedAddress.value = null } }
    fun request(total: Int = 0, quoted: Int? = null) = CreateOrderRequest(userId = AppState.userId, deliveryAddress = co!!.address.trim(), deliveryLatitude = co.latitude, deliveryLongitude = co.longitude,
        totalPrice = total, quotedTotal = quoted, tariffSubscriptionId = co.subscriptionId, deliveryMethod = "COURIER", products = co.orderLines())
    suspend fun refreshQuote(): uz.ninimum.shared.Quote? {
        val r = AppState.shop.quote(request()); val q = r.data
        if (!r.ok || q == null || q.total <= 0 || q.products.size != co!!.lines.size) { error = r.message ?: ctx.getString(R.string.OrderCouldNotBeCreated); return null }
        co.lines.forEachIndexed { i, line -> line.price = q.products[i].price }
        quote = q; error = null; return q
    }
    LaunchedEffect(Unit) { if (co != null) refreshQuote() }
    if (co == null) { LaunchedEffect(Unit) { nav.popBackStack() }; return }
    val priceChanged = l("Narx yangilandi. Summani tekshirib, buyurtmani qayta tasdiqlang.", "Цена обновилась. Проверьте сумму и подтвердите заказ снова.", "The price changed. Check the total and confirm again.")

    var expanded by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize().background(Color.White)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            PageHeader(stringResource(R.string.Checkout), onBack = { nav.popBackStack() })
            Spacer(Modifier.height(20.dp))
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 30.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
                SectionLabel(stringResource(R.string.DeliveryAddress))
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).border(1.dp, Color(0xFFE7E7E7), RoundedCornerShape(14.dp)).clickable { nav.navigate(R_.Address) }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    MauiImage("ic_location.png", Modifier.size(28.dp)); Spacer(Modifier.width(14.dp))
                    Text(address.ifBlank { stringResource(R.string.SampleDeliveryAddress) }, Modifier.weight(1f), fontSize = 17.sp, color = MauiColor.Title, fontFamily = MauiFont.SfRegular)
                    Spacer(Modifier.width(14.dp)); MauiImage("ic_arrow_right.png", Modifier.size(20.dp))
                }
                SectionLabel(stringResource(R.string.Products))
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).border(1.dp, Color(0xFFE7E7E7), RoundedCornerShape(14.dp)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(co.lines.size) { i -> val line = co.lines[i]
                            Box(Modifier.size(80.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFFF7F8FB)), contentAlignment = Alignment.Center) {
                                coil.compose.AsyncImage(imageUrl(line.product.firstImage), null, Modifier.size(70.dp), contentScale = androidx.compose.ui.layout.ContentScale.Fit)
                                Box(Modifier.align(Alignment.BottomEnd).size(28.dp).clip(RoundedCornerShape(2.dp)).background(Color(0x88000000)), contentAlignment = Alignment.Center) { Text("${line.quantity}", color = Color.White, fontSize = 18.sp, fontFamily = MauiFont.SfMedium) }
                            }
                        }
                    }
                    Row(Modifier.clickable { expanded = !expanded }, verticalAlignment = Alignment.CenterVertically) {
                        Text(if (expanded) stringResource(R.string.HideProducts, co.lines.size) else stringResource(R.string.ViewProducts, co.lines.size), fontSize = 17.sp, color = MauiColor.Title, fontFamily = MauiFont.SfMedium)
                        Spacer(Modifier.width(6.dp)); MauiImage(if (expanded) "ic_arrow_up.png" else "ic_arrow_down.png", Modifier.size(18.dp))
                    }
                    if (expanded) co.lines.forEach { line ->
                        Row(Modifier.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            coil.compose.AsyncImage(imageUrl(line.product.firstImage), null, Modifier.size(60.dp), contentScale = androidx.compose.ui.layout.ContentScale.Fit); Spacer(Modifier.width(12.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(line.product.name.orEmpty(), fontSize = 16.sp, color = MauiColor.Title, fontFamily = MauiFont.SfRegular, maxLines = 2)
                                Text(stringResource(R.string.PiecesCount, line.quantity) + " / " + stringResource(R.string.UZS_02854f, num(line.price)), fontSize = 15.sp, color = MauiColor.Gray)
                            }
                        }
                    }
                }
                SectionLabel(stringResource(R.string.OrderDetails))
                val q = quote
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).border(1.dp, Color(0xFFE7E7E7), RoundedCornerShape(14.dp)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    DetailRow(stringResource(R.string.NumberOfProducts), stringResource(R.string.PiecesCount, co.lines.sumOf { it.quantity }))
                    DetailRow(stringResource(R.string.ProductsTotal), stringResource(R.string.UZS_02854f, num(q?.let { it.total - it.deliveryPrice } ?: co.lines.sumOf { it.price * it.quantity })))
                                        DetailRow(stringResource(R.string.Delivery), if ((q?.deliveryPrice ?: 0) == 0) stringResource(R.string.Free) else stringResource(R.string.UZS_02854f, num(q!!.deliveryPrice)), MauiColor.Green)
                    Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFFE7E7E7)))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.TotalPayment), Modifier.weight(1f), fontSize = 17.sp, color = MauiColor.Title, fontFamily = MauiFont.SfRegular)
                        Text(if (q == null) "…" else stringResource(R.string.UZS_02854f, num(q.total)), fontSize = 22.sp, color = MauiColor.Title, fontFamily = MauiFont.SfMedium)
                    }
                }
                if (error != null) Text(error!!, color = MauiColor.Red, fontSize = 15.sp)
                Text(stringResource(R.string.YourDataIsProtected), fontSize = 14.sp, color = MauiColor.Gray, fontFamily = MauiFont.SfRegular)
            }
            Box(Modifier.navigationBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = 8.dp).fillMaxWidth().height(56.dp).clip(RoundedCornerShape(8.dp)).background(if (quote != null) MauiColor.Red else MauiColor.Red.copy(alpha = 0.5f)).clickable(enabled = quote != null && !busy) {
                Haptics.click(); busy = true
                scope.launch {
                    try {
                        val shown = co.lines.sumOf { it.price * it.quantity }
                        val q = refreshQuote() ?: return@launch
                        if (q.total != shown) { error = priceChanged; return@launch }
                        // Stock check per product, like the MAUI checkout.
                        for (line in co.lines) {
                            val d = AppState.shop.product(AppState.userId, line.product.id).data
                            val stock = d?.stockQuantity
                            if (d == null || stock == null) { error = ctx.getString(R.string.CheckoutStockCheckFailed); return@launch }
                            if (stock == 0) { error = "${line.product.name}: ${ctx.getString(R.string.CheckoutOutOfStock)}"; AppState.markDirty(AppState.Pages.Cart, AppState.Pages.Home); return@launch }
                            if (line.quantity > stock) { error = "${line.product.name}: ${ctx.getString(R.string.CheckoutInsufficientStock, stock)}"; return@launch }
                        }
                        val lat = co.latitude; val lon = co.longitude
                        if (co.address.isBlank() || lat == null || lon == null || lat !in 39.0..39.15 || lon !in 66.75..66.95) { error = ctx.getString(R.string.PleaseSelectADeliveryAddress); return@launch }
                        val created = AppState.shop.createOrder(request(q.total, q.total))
                        val orderId = created.data
                        if (!created.ok || orderId == null || orderId <= 0) { error = created.message ?: ctx.getString(R.string.OrderCouldNotBeCreated); return@launch }
                        val url = AppState.shop.paymeCheckout(orderId)
                        if (!url.ok || url.data?.paymentUrl.isNullOrBlank()) {
                            AppState.shop.cancelUnpaidOrder(AppState.userId, orderId, ctx.getString(R.string.CouldNotOpenThePaymePaymentPage))
                            error = url.message ?: ctx.getString(R.string.CouldNotGetThePaymePaymentURL); return@launch
                        }
                        PaymentLinks.url = url.data!!.paymentUrl!!
                        nav.navigate(R_.payment("ORDER", orderId))
                    } finally { busy = false }
                }
            }, contentAlignment = Alignment.Center) { Text(stringResource(R.string.PlaceOrder), color = Color.White, fontSize = 18.sp, fontFamily = MauiFont.SfMedium) }
        }
        MauiLoading(busy)
    }
}

@Composable
private fun SectionLabel(text: String) = Text(text, fontSize = 22.sp, color = MauiColor.Title, fontFamily = MauiFont.SfMedium)

@Composable
private fun DetailRow(label: String, value: String, valueColor: Color = MauiColor.Title) {
    Row { Text(label, Modifier.weight(1f), fontSize = 16.sp, color = MauiColor.Title, fontFamily = MauiFont.SfRegular); Text(value, fontSize = 16.sp, color = valueColor, fontFamily = MauiFont.SfMedium) }
}

@Composable
fun Card(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) =
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White).padding(14.dp), content = content)

object PaymentLinks { var url: String = "" }

// ---------------------------------------------------------------- payment (Payme in a WebView)

/**
 * Payme page. Status is checked every 2 s (and when the app comes back from the Payme app). "Pay in the Payme app"
 * links (intent://, payme://) open the installed app. Leaving asks to cancel the unpaid order (MAUI PaymentPage rules).
 * kind = ORDER (order id) or TARIFF (subscription id).
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun PaymentScreen(kind: String, id: Long) {
    val nav = LocalNav.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var finished by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf<String?>(null) }
    var askLeave by remember { mutableStateOf(false) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var resumes by remember { mutableStateOf(0) }
    DisposableEffect(lifecycle) { val o = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) resumes++ }; lifecycle.addObserver(o); onDispose { lifecycle.removeObserver(o) } }
    // Payme's reason codes (1 receiver, 2 card/bank, 3 processing, 4 timeout, 5 refund) → the MAUI texts.
    val reasons = mapOf(1 to stringResource(R.string.PaymentFailedReason1), 2 to stringResource(R.string.PaymentFailedReason2), 3 to stringResource(R.string.PaymentFailedReason3),
        4 to stringResource(R.string.PaymentFailedReason4), 5 to stringResource(R.string.PaymentFailedReason5))
    val paidText = stringResource(R.string.PaymentWasSuccessfulYourOrderWillBePrepared)
    val tariffOn = l("Tarif faollashtirildi", "Тариф активирован", "Plan activated")
    val noPayme = l("Payme ilovasi topilmadi. To‘lovni shu sahifada davom ettiring.", "Приложение Payme не найдено. Продолжите оплату на этой странице.", "The Payme app is not installed. Continue paying on this page.")
    val unknown = stringResource(R.string.PaymentFailedUnknown)
    fun done(paid: Boolean) {
        if (finished) return; finished = true
        AppState.markDirty(AppState.Pages.Orders, AppState.Pages.Cart, AppState.Pages.Home, AppState.Pages.Favorites)
        AppState.refreshCart(); AppState.refreshTariff()
        if (paid) { toast(if (kind == "ORDER") paidText else tariffOn); AppState.checkout = null }
        if (kind == "ORDER" && paid) nav.navigate(R_.orders(id)) { popUpTo(R_.Main) } else if (kind == "TARIFF" && paid) nav.navigate(R_.MyTariff) { popUpTo(R_.Main) } else nav.popBackStack()
    }
    suspend fun check(): String? {
        if (kind == "ORDER") {
            val s = AppState.shop.paymentStatus(AppState.userId, id).data ?: return null
            when (s.paymentStatus?.uppercase()) { "PAID" -> done(true); "FAILED", "CANCELLED" -> failure = reasons[s.paymentReason] ?: unknown }
            return s.paymentStatus
        } else {
            val s = AppState.shop.tariffPaymentStatus(AppState.userId, id).data ?: return null
            when { s.paymentStatus.equals("PAID", true) -> done(true); s.paymentStatus.equals("FAILED", true) || s.paymentStatus.equals("CANCELLED", true) || s.subscriptionStatus.equals("CANCELLED", true) -> failure = unknown }
            return s.paymentStatus
        }
    }
    LaunchedEffect(resumes) { while (isActive && !finished && failure == null) { check(); delay(2000) } }
    BackHandler { askLeave = true }
    var pageLoading by remember { mutableStateOf(true) }
    Column(Modifier.fillMaxSize().background(Color.White).statusBarsPadding()) {
        PageHeader(stringResource(R.string.Payment), onBack = { askLeave = true })
        Box(Modifier.weight(1f).fillMaxWidth()) {
        AndroidView(modifier = Modifier.fillMaxSize(), factory = { c ->
            WebView(c).apply {
                settings.javaScriptEnabled = true; settings.domStorageEnabled = true
                webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView, url: String) { pageLoading = false }
                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                        val url = request.url.toString()
                        if (url.startsWith("http")) return false
                        if (url.startsWith("ninimum://")) { scope.launch { check() }; return true }
                        // Payme app link: open the installed app; if it's missing, the page's fallback or a message.
                        runCatching {
                            val intent = if (url.startsWith("intent:")) Intent.parseUri(url, Intent.URI_INTENT_SCHEME).apply { component = null; selector = null } else Intent(Intent.ACTION_VIEW, Uri.parse(url))
                            try { c.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                            catch (_: Exception) { intent.getStringExtra("browser_fallback_url")?.let { view.loadUrl(it) } ?: toast(noPayme) }
                        }
                        return true
                    }
                }
                loadUrl(PaymentLinks.url)
            }
        })
        // MAUI: white veil with the red spinner and "To'lov sahifasi yuklanmoqda..." until Payme's page is shown.
        if (pageLoading) Column(Modifier.fillMaxSize().background(Color(0x80FFFFFF)), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            androidx.compose.material3.CircularProgressIndicator(color = MauiColor.Red, modifier = Modifier.size(44.dp))
            Spacer(Modifier.height(12.dp)); Text(stringResource(R.string.LoadingPaymentPage), color = MauiColor.Title, fontSize = 16.sp)
        }
        }
    }
    failure?.let { msg ->
        AlertDialog(onDismissRequest = {}, containerColor = Color.White, title = { Text(stringResource(R.string.PaymentFailedTitle), fontWeight = FontWeight.Bold) }, text = { Text(msg) },
            confirmButton = { TextButton(onClick = { failure = null; done(false) }) { Text(stringResource(R.string.Ok), color = Brand.Red) } })
    }
    if (askLeave) AlertDialog(onDismissRequest = { askLeave = false }, containerColor = Color.White,
        title = { Text(stringResource(R.string.PaymentNotCompleted), fontWeight = FontWeight.Bold) },
        text = { Text(l("To‘lov oynasidan chiqasizmi? To‘lanmagan buyurtmani bekor qilishga urinamiz. Payme to‘lovni qayta ishlayotgan bo‘lsa, buyurtma holatini tarixdan tekshiring.",
            "Выйти из окна оплаты? Мы попробуем отменить неоплаченный заказ. Если Payme обрабатывает платёж, проверьте статус заказа в истории.",
            "Leave the payment page? We will try to cancel the unpaid order. If Payme is processing payment, check the order status in history.")) },
        confirmButton = { TextButton(onClick = {
            askLeave = false
            scope.launch {
                if (kind == "ORDER") {
                    val r = AppState.shop.cancelUnpaidOrder(AppState.userId, id, ctx.getString(R.string.PaymentPageWasClosed))
                    if (!r.ok && check() == "PAID") return@launch   // paid while the customer was deciding
                }
                done(false)
            }
        }) { Text(stringResource(R.string.Yes), color = Brand.Red) } },
        dismissButton = { TextButton(onClick = { askLeave = false }) { Text(stringResource(R.string.No), color = Brand.Gray) } })
}

// ---------------------------------------------------------------- orders

/**
 * MAUI OrdersPage: "Buyurtmalar" header; grey segmented tabs "Amaldagi / Tugatilgani" with count badges; white order
 * cards (date dd.MM.yy bold, #000131 grey, divider, status bold, taxi box, confirm box, product rows, "Buyurtma holati"
 * toggle + pink cancel / delete); the dark-blue status timeline opens under the card. Products load on demand;
 * active orders refresh every 15 s.
 */
@Composable
fun OrdersScreen(openOrderId: Long) {
    val nav = LocalNav.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val orders = remember { mutableStateListOf<OrderSummary>() }
    val products = remember { mutableStateMapOf<Long, List<OrderItem>>() }
    val open = remember { mutableStateMapOf<Long, Boolean>() }
    var loading by remember { mutableStateOf(true) }
    var refreshing by remember { mutableStateOf(false) }
    var tab by rememberSaveable { mutableStateOf(0) }
    var cancelFor by remember { mutableStateOf<OrderSummary?>(null) }
    var problemFor by remember { mutableStateOf<OrderSummary?>(null) }
    var deleteFor by remember { mutableStateOf<OrderSummary?>(null) }
    suspend fun load() {
        val r = AppState.shop.orders(AppState.userId)
        if (r.ok) { orders.clear(); orders += r.data.orEmpty().filter { it.paymentStatus == "PAID" || it.isCompleted }.sortedByDescending { it.orderId } }
        orders.forEach { o -> if (products[o.orderId] == null) scope.launch { products[o.orderId] = AppState.shop.orderItems(AppState.userId, o.orderId).data.orEmpty() } }
        loading = false
    }
    LaunchedEffect(Unit) {
        load()
        orders.firstOrNull { it.orderId == openOrderId }?.let { o -> tab = if (o.isCompleted) 1 else 0; open[o.orderId] = true }
        while (isActive) { delay(15_000); if (orders.any { !it.isCompleted }) load() }
    }
    val active = orders.filter { !it.isCompleted }; val done = orders.filter { it.isCompleted }
    val shown = if (tab == 0) active else done
    Box(Modifier.fillMaxSize().background(Color.White)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            PageHeader(stringResource(R.string.Orders), onBack = { nav.popBackStack() })
            Row(Modifier.padding(start = 20.dp, top = 18.dp, end = 20.dp, bottom = 16.dp).fillMaxWidth().height(56.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFFF5F6F8)).padding(4.dp)) {
                listOf(stringResource(R.string.Current) to active.size, stringResource(R.string.Completed) to done.size).forEachIndexed { i, (t, n) ->
                    Row(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(10.dp)).background(if (tab == i) Color.White else Color.Transparent).clickable { tab = i }, horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                        Text(t, fontSize = 17.sp, color = MauiColor.Title, fontFamily = MauiFont.SfMedium); Spacer(Modifier.width(7.dp))
                        Box(Modifier.clip(RoundedCornerShape(10.dp)).background(Color(0xFFDADBDD)).padding(horizontal = 6.dp, vertical = 1.dp)) { Text("$n", fontSize = 12.sp, color = MauiColor.Gray) }
                    }
                }
            }
            if (loading) Loading()
            else PullToRefreshBox(refreshing, onRefresh = { Haptics.like(); scope.launch { refreshing = true; products.clear(); load(); refreshing = false } }) {
                LazyColumn(Modifier.fillMaxSize(), contentPadding = WindowInsets.navigationBars.asPaddingValues()) {
                    if (shown.isEmpty()) item { Text(stringResource(R.string.NoCurrentOrders), color = MauiColor.Gray, fontSize = 16.sp, modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 80.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center) }
                    items(shown, key = { it.orderId }) { o ->
                        Column(Modifier.fillMaxWidth().background(Color.White).padding(horizontal = 20.dp, vertical = 18.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(tashkentTime(o.orderedAt).substringBefore(' ').let { d -> d.take(6) + d.takeLast(2) }, Modifier.weight(1f), fontSize = 19.sp, color = MauiColor.Title, fontFamily = MauiFont.SfBold)
                                Text("#%06d".format(o.orderId), fontSize = 14.sp, color = MauiColor.Gray)
                            }
                            Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFFEEEEEE)))
                            Text(orderStatusText(o.status), fontSize = 18.sp, color = MauiColor.Title, fontFamily = MauiFont.SfBold)
                            if (o.isTaxi) Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color(0xFFFFF8E1)).clickable {
                                o.taxiDriverPhone?.let { ctx.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$it")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(if (o.taxiCarNumber.isNullOrBlank()) l("🚕 Taksi orqali tezkor yetkazish. Taksi haqini haydovchiga o‘zingiz to‘laysiz.", "🚕 Срочная доставка на такси. Стоимость такси вы платите водителю.", "🚕 Fast delivery by taxi. You pay the taxi fare to the driver.")
                                    else listOfNotNull("🚕 ${o.taxiCompany.orEmpty()} · ${o.taxiCarNumber}", l("Haydovchi", "Водитель", "Driver") + ": " + listOfNotNull(o.taxiDriverName?.takeIf { it.isNotBlank() }, o.taxiDriverPhone).joinToString(", "),
                                        o.taxiFare?.let { l("Taksi haqi: ~${num(it)} so‘m (haydovchiga to‘lanadi)", "Такси: ~${num(it)} сум (оплата водителю)", "Taxi fare: ~${num(it)} so‘m (pay the driver)") }).joinToString("\n"), fontSize = 15.sp, color = Color(0xFF5C3B00))
                                if (o.canConfirmTaxi) ConfirmButtons({ scope.launch { if (AppState.shop.deliveryReceived(o.orderId, true).ok) { Haptics.success(); load() } } }, { problemFor = o })
                            }
                            if (o.canConfirmDelivery) Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color(0xFFECFDF3)).padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(l("Mahsulotni oldingizmi? Iltimos, tasdiqlang.", "Вы получили заказ? Пожалуйста, подтвердите.", "Did you receive the order? Please confirm."), fontSize = 15.sp, color = Color(0xFF14532D))
                                ConfirmButtons({ scope.launch { if (AppState.shop.deliveryReceived(o.orderId, false).ok) { Haptics.success(); load() } } }, { problemFor = o })
                            }
                            if (!o.isTaxi && (o.deliveryConfirm.equals("RECEIVED", true) || o.deliveryConfirm.equals("PROBLEM", true)))
                                Text(if (o.deliveryConfirm.equals("RECEIVED", true)) l("✓ Siz mahsulotni olganingizni tasdiqladingiz.", "✓ Вы подтвердили получение.", "✓ You confirmed receipt.") else l("Muammo yuborildi. Operator siz bilan bog‘lanadi.", "Проблема отправлена. Оператор свяжется с вами.", "Problem sent. An operator will contact you."),
                                    fontSize = 14.sp, color = if (o.deliveryConfirm.equals("RECEIVED", true)) Color(0xFF16A34A) else Color(0xFFDC2626))
                            val list = products[o.orderId]
                            if (list == null) Loading(Modifier.fillMaxWidth().height(60.dp))
                            else Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                list.forEach { it2 ->
                                    Row(Modifier.clickable { Haptics.like(); nav.navigate(R_.product(it2.productId)) }, verticalAlignment = Alignment.CenterVertically) {
                                        Box(Modifier.size(90.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFFF5FAFC)).padding(7.dp)) { coil.compose.AsyncImage(imageUrl(it2.productImageUrl), null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Fit) }
                                        Spacer(Modifier.width(14.dp))
                                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                            Text(it2.productName.orEmpty(), fontSize = 16.sp, color = MauiColor.Title, fontFamily = MauiFont.SfRegular, maxLines = 2)
                                            Text(num(it2.unitPrice) + " " + stringResource(R.string.UZS_b3b773).trim(), fontSize = 15.sp, color = Color(0xFF666666))
                                            Text("${it2.quantity} ta", fontSize = 14.sp, color = MauiColor.Gray)
                                        }
                                    }
                                }
                            }
                            if ((o.partialRefundAmount ?: 0.0) > 0) Text(l("Qaytariladigan summa: ", "К возврату: ", "To refund: ") + money(o.partialRefundAmount), color = MauiColor.Red, fontSize = 14.sp)
                            if (o.isCompleted) Box(Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFFFEF1F2)).border(1.dp, MauiColor.Red, RoundedCornerShape(8.dp)).clickable { deleteFor = o }, contentAlignment = Alignment.Center) {
                                Text(stringResource(R.string.DeleteFromOrderHistory), fontSize = 16.sp, color = Color(0xFFEA1111), fontFamily = MauiFont.SfMedium)
                            }
                            else Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                val isOpen = open[o.orderId] == true
                                Row(Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(8.dp)).border(1.dp, Color(0xFFE7E7E7), RoundedCornerShape(8.dp)).background(Color.White).clickable { open[o.orderId] = !isOpen }, verticalAlignment = Alignment.CenterVertically) {
                                    Text(stringResource(R.string.OrderStatus), Modifier.weight(1f).padding(start = 10.dp), fontSize = 16.sp, color = MauiColor.Title, fontFamily = MauiFont.SfMedium)
                                    MauiImage(if (isOpen) "ic_arrow_up.png" else "ic_arrow_down.png", Modifier.padding(end = 10.dp).size(14.dp))
                                }
                                if (o.canCancel) Box(Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFFFEF1F2)).clickable { cancelFor = o }, contentAlignment = Alignment.Center) {
                                    Text(stringResource(R.string.Cancel), fontSize = 16.sp, color = Color(0xFFEA1111), fontFamily = MauiFont.SfMedium, maxLines = 1)
                                }
                            }
                            if (!o.isCompleted && open[o.orderId] == true) OrderProcess(o)
                        }
                        Box(Modifier.fillMaxWidth().height(10.dp).background(Color(0xFFF4F5F6)))
                    }
                }
            }
        }
    }
    cancelFor?.let { o -> ReasonDialog(stringResource(R.string.CancelOrder), stringResource(R.string.CancellationReason), minLetters = 10, onDismiss = { cancelFor = null },
        confirmText = l("Tasdiqlash", "Подтвердить", "Confirm"), dismissText = l("Ortga", "Назад", "Back")) { reason ->
        scope.launch { val r = AppState.shop.cancelOrder(AppState.userId, o.orderId, reason); if (r.ok) { toast(ctx.getString(R.string.OrderCancelledSuccessfully)); cancelFor = null; load() } else toast(r.message ?: ctx.getString(R.string.CouldNotCancelTheOrder)) }
    } }
    deleteFor?.let { o -> AlertDialog(onDismissRequest = { deleteFor = null }, containerColor = Color.White,
        title = { Text(stringResource(R.string.DeleteFromOrderHistory), fontWeight = FontWeight.Bold) }, text = { Text(stringResource(R.string.ThisOrderWillBeRemovedFromOrderHistory)) },
        confirmButton = { TextButton(onClick = { deleteFor = null; scope.launch { val r = AppState.shop.deleteOrderHistory(AppState.userId, o.orderId); if (r.ok) orders.remove(o) else toast(r.message ?: ctx.getString(R.string.CouldNotDeleteOrderHistory)) } }) { Text(stringResource(R.string.Delete), color = MauiColor.Red) } },
        dismissButton = { TextButton(onClick = { deleteFor = null }) { Text(stringResource(R.string.Close), color = MauiColor.Gray) } }) }
    problemFor?.let { o -> ReasonDialog(l("Muammo bor", "Есть проблема", "There is a problem"), l("Nima bo‘ldi?", "Что случилось?", "What happened?"), minLetters = 3, onDismiss = { problemFor = null }) { reason ->
        scope.launch { val r = AppState.shop.deliveryProblem(o.orderId, o.isTaxi, reason); if (r.ok) { problemFor = null; load() } else toast(r.message ?: "—") }
    } }
}

@Composable
private fun ConfirmButtons(onReceived: () -> Unit, onProblem: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF16A34A)).clickable(onClick = onReceived), contentAlignment = Alignment.Center) { Text("Mahsulotni oldim", color = Color.White, fontSize = 15.sp) }
        Box(Modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(10.dp)).background(Color.White).border(1.dp, Color(0xFFDC2626), RoundedCornerShape(10.dp)).clickable(onClick = onProblem), contentAlignment = Alignment.Center) { Text("Muammo bor", color = Color(0xFFDC2626), fontSize = 15.sp) }
    }
}

/** MAUI OrderProcessView: dark-blue card (#314867, radius 24), white title + grey subtitle, 5 steps with green nodes and connectors. */
@Composable
fun OrderProcess(o: OrderSummary) {
    val step = when (o.status) { "PENDING", "CONFIRMED" -> 1; "PREPARING" -> 2; "READY" -> 3; "ON_THE_WAY" -> 4; "DELIVERED" -> 5; else -> 0 }
    val prefix = "#%06d ".format(o.orderId)
    val (title, subtitle) = when (o.status) {
        "PENDING" -> l("To'lov qabul qilindi", "Оплата принята", "Payment received") to l("${prefix}buyurtma uchun to'lov muvaffaqiyatli qabul qilindi.", "${prefix}оплата за заказ успешно принята.", "${prefix}payment for the order was received successfully.")
        "CONFIRMED" -> l("Buyurtma tasdiqlandi", "Заказ подтверждён", "Order confirmed") to l("${prefix}buyurtma omborda tayyorlashni kutmoqda.", "${prefix}заказ ожидает подготовки на складе.", "${prefix}order is waiting for warehouse preparation.")
        "PREPARING" -> l("Mahsulot tayyorlanmoqda", "Товар готовится", "Product is being prepared") to l("${prefix}buyurtma yig'ilish jarayonida.", "${prefix}заказ комплектуется.", "${prefix}order is being prepared.")
        "READY" -> l("Yetkazishga tayyor", "Готов к доставке", "Ready for delivery") to l("${prefix}buyurtma kuryerga topshirishga tayyor.", "${prefix}заказ готов к передаче курьеру.", "${prefix}order is ready for the courier.")
        "ON_THE_WAY" -> l("Bugun yetib boradi", "Доставим сегодня", "Arriving today") to l("${prefix}buyurtma hozir yo'lda.", "${prefix}заказ уже в пути.", "${prefix}order is on the way.")
        "DELIVERED" -> l("Buyurtma yetkazildi", "Заказ доставлен", "Order delivered") to l("${prefix}buyurtma muvaffaqiyatli yetkazildi.", "${prefix}заказ успешно доставлен.", "${prefix}order was delivered.")
        "CANCELLED" -> l("Buyurtma bekor qilindi", "Заказ отменён", "Order cancelled") to l("${prefix}buyurtma bekor qilindi.", "${prefix}заказ отменён.", "${prefix}order was cancelled.")
        "RETURNING" -> l("Buyurtma qaytarilmoqda", "Заказ возвращается", "Order returning") to l("Buyurtma yetkazilmadi. Qaytarish ko‘rib chiqilmoqda.", "Доставка не выполнена. Возврат рассматривается.", "Delivery could not be completed. The return is being reviewed.")
        "RETURNED" -> l("Omborga qaytarildi", "Принято на склад", "Received by warehouse") to l("Qaytarilgan mahsulotlar omborga qabul qilindi. Pul qaytarish alohida amalga oshiriladi.", "Возвращённые товары приняты на склад. Возврат оплаты выполняется отдельно.", "Returned products have been received by the warehouse. Payment is refunded separately.")
        else -> l("Buyurtma holati", "Статус заказа", "Order status") to ""
    }
    // Short one-line step names (user 2026-11-28: the MAUI two-line names wrapped into 3 rows).
    val labels = listOf(l("To‘landi", "Оплачен", "Paid"), l("Yig‘ilmoqda", "Сборка", "Packing"), l("Tayyor", "Готов", "Ready"), l("Yo‘lda", "В пути", "On the way"), l("Yetkazildi", "Доставлен", "Delivered"))
    val icons = listOf("payment", "product", "ready", "delivery", "delivered")
    val green = Color(0xFF33CC66)
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Color(0xFF314867)).padding(20.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, fontSize = 26.sp, color = Color.White, fontFamily = MauiFont.SfBold, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            if (subtitle.isNotEmpty()) Text(subtitle, fontSize = 13.sp, color = Color(0xFFD4DEE8), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
        Row(Modifier.fillMaxWidth().height(42.dp), verticalAlignment = Alignment.CenterVertically) {
            icons.forEachIndexed { i, name ->
                val n = i + 1; val on = n <= step
                Box(Modifier.size(34.dp).clip(CircleShape).background(if (on) green else Color.White).border(if (on) 0.dp else 1.dp, Color(0xFFD5DBE3), CircleShape), contentAlignment = Alignment.Center) {
                    MauiImage("order_step_${name}_${if (on) "active" else "inactive"}", Modifier.size(22.dp))
                }
                if (i < icons.lastIndex) Box(Modifier.weight(1f).padding(horizontal = 1.dp), contentAlignment = Alignment.Center) {
                    if (step >= n + 1) Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(green))
                    else Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) { repeat(5) { Box(Modifier.size(5.dp).clip(CircleShape).background(green)) } }
                }
            }
        }
        // Each name is centred under its circle (circles: 34 dp, spread edge to edge), kept inside the card.
        androidx.compose.ui.layout.Layout(content = {
            labels.forEachIndexed { i, t ->
                val n = i + 1
                Text(t, fontSize = 11.sp, maxLines = 1, softWrap = false, color = if (n == step) Color.White else if (n < step) Color(0xFFD7F0E1) else Color(0xFFC8D1DB), fontFamily = MauiFont.SfMedium)
            }
        }, modifier = Modifier.fillMaxWidth()) { measurables, constraints ->
            val w = constraints.maxWidth; val node = 34.dp.roundToPx()
            val places = measurables.map { it.measure(androidx.compose.ui.unit.Constraints()) }
            layout(w, places.maxOf { it.height }) {
                places.forEachIndexed { i, p ->
                    val centre = node / 2 + i * (w - node) / 4
                    p.placeRelative((centre - p.width / 2).coerceIn(0, (w - p.width).coerceAtLeast(0)), 0)
                }
            }
        }
    }
}

/** Reason box; the order cancel reason needs at least 10 letters (TZ v13 item 7, server checks it too). */
@Composable
fun ReasonDialog(title: String, label: String, minLetters: Int, onDismiss: () -> Unit, confirmText: String? = null, dismissText: String? = null, onSend: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    val letters = text.count { it.isLetter() }
    AlertDialog(onDismissRequest = onDismiss, containerColor = Color.White, title = { Text(title, fontWeight = FontWeight.Bold) },
        text = { Column {
            OutlinedTextField(text, { text = it }, label = { Text("$label *") }, minLines = 3, modifier = Modifier.fillMaxWidth())
            if (letters in 1 until minLetters) Text(stringResource(R.string.CancelReasonTooShort), color = Brand.Red, fontSize = 13.sp)
        } },
        confirmButton = { TextButton(enabled = letters >= minLetters, onClick = { onSend(text.trim()) }) { Text(confirmText ?: stringResource(R.string.Send), color = if (letters >= minLetters) Brand.Red else Brand.Hint, fontWeight = FontWeight.SemiBold) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(dismissText ?: stringResource(R.string.Close), color = Brand.Gray) } })
}
