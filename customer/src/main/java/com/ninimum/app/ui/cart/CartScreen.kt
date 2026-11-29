package com.ninimum.app.ui.cart

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.ninimum.app.AppState
import com.ninimum.app.R
import com.ninimum.app.ui.Brand
import com.ninimum.app.ui.Haptics
import com.ninimum.app.ui.Loading
import com.ninimum.app.ui.LocalNav
import com.ninimum.app.ui.MauiColor
import com.ninimum.app.ui.MauiFont
import com.ninimum.app.ui.MauiImage
import com.ninimum.app.ui.PageHeader
import com.ninimum.app.ui.QuantitySelector
import com.ninimum.app.ui.R_
import com.ninimum.app.ui.imageUrl
import com.ninimum.app.ui.num
import com.ninimum.app.ui.toast
import kotlinx.coroutines.launch
import uz.ninimum.shared.Product
import uz.ninimum.shared.Referral

/**
 * MAUI CartPage: "Savatcha" header; count line with pink delete box and grey select-all box; white item cards
 * (picture box #EEF3F7 114 × 144, green-user price, red tariff pill, tick icon, title, quantity selector); pink summary
 * box (#F6EAEA) with the tariff comparison, saving line and the red tariff/invite button; bottom total + red "Rasmiylashtirish".
 */
@Suppress("UNUSED_PARAMETER") // openHome: kept for MainScreen; the empty cart has no "go shopping" button in MAUI either
@Composable
fun CartTab(openHome: () -> Unit, vm: CartViewModel = viewModel()) {
    val nav = LocalNav.current
    val scope = rememberCoroutineScope()
    val subscription by AppState.subscription.collectAsState()
    val referral by AppState.referral.collectAsState()
    var askDelete by remember { mutableStateOf<List<Product>?>(null) }
    val pleaseSelect = stringResource(R.string.PleaseSelectAtLeastOneProduct)

    LaunchedEffect(Unit) { vm.open() }

    val summary = vm.summary(subscription)

    Box(Modifier.fillMaxSize().background(Color.White)) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 20.dp),
        ) {
            PageHeader(stringResource(R.string.Cart))
            if (vm.items.isNotEmpty()) {
                CartToolbar(
                    count = vm.items.size,
                    allTicked = vm.allTicked,
                    onDelete = { if (summary.selected.isNotEmpty()) askDelete = summary.selected else toast(pleaseSelect) },
                    onToggleAll = vm::toggleAll,
                )
            }
            Box(Modifier.weight(1f)) {
                when {
                    vm.loading -> Loading()
                    vm.items.isEmpty() -> EmptyCart()
                    else -> PullToRefreshBox(
                        isRefreshing = vm.refreshing,
                        onRefresh = {
                            Haptics.like()
                            scope.launch { vm.refresh() }
                        },
                    ) {
                        LazyColumn(
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            items(vm.items, key = { vm.idOf(it) }) { product ->
                                CartItemCard(
                                    product = product,
                                    ticked = vm.isTicked(product),
                                    quantity = vm.quantityOf(product),
                                    onOpen = { nav.navigate(R_.product(product.id)) },
                                    onTick = { vm.setTicked(product, it) },
                                    onQuantity = { vm.setQuantity(product, it) },
                                )
                            }
                            item {
                                SummaryBox(
                                    summary = summary,
                                    referral = referral,
                                    onPlan = {
                                        Haptics.click()
                                        nav.navigate(if (referral?.promoMode == true) R_.Invite else R_.Tariffs)
                                    },
                                )
                            }
                        }
                    }
                }
            }
            if (vm.items.isNotEmpty()) {
                CheckoutBar(
                    total = summary.total,
                    count = summary.selected.size,
                    onCheckout = {
                        Haptics.click()
                        if (vm.prepareCheckout(subscription)) nav.navigate(R_.Checkout) else toast(pleaseSelect)
                    },
                )
            }
        }
    }

    askDelete?.let { products ->
        AlertDialog(
            onDismissRequest = { askDelete = null },
            containerColor = Color.White,
            title = { Text(stringResource(R.string.Delete), fontWeight = FontWeight.Bold) },
            text = { Text(stringResource(R.string.CartDeleteConfirm, products.size)) },
            confirmButton = {
                TextButton(onClick = {
                    askDelete = null
                    scope.launch { vm.remove(products) }
                }) { Text(stringResource(R.string.Delete), color = Brand.Red) }
            },
            dismissButton = {
                TextButton(onClick = { askDelete = null }) { Text(stringResource(R.string.Cancel), color = Brand.Gray) }
            },
        )
    }
}

/** "Savatchadagi mahsulotlar soni N ta" with the pink delete box and the grey select-all box. */
@Composable
private fun CartToolbar(count: Int, allTicked: Boolean, onDelete: () -> Unit, onToggleAll: () -> Unit) {
    Row(
        Modifier.padding(top = 22.dp, bottom = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            stringResource(R.string.CartProductCount, count),
            Modifier.weight(1f),
            color = MauiColor.Gray,
            fontSize = 16.sp,
            fontFamily = MauiFont.SfRegular,
        )
        Box(
            Modifier
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFFFDEEEE))
                .clickable(onClick = onDelete)
                .padding(16.dp),
        ) { MauiImage("ic_delete.png", Modifier.size(24.dp)) }
        Box(
            Modifier
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFFF1F2F6))
                .clickable(onClick = onToggleAll)
                .padding(16.dp),
        ) { MauiImage(if (allTicked) "ic_check.png" else "ic_uncheck.png", Modifier.size(24.dp)) }
    }
}

@Composable
private fun EmptyCart() {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, top = 80.dp, end = 20.dp, bottom = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            stringResource(R.string.YourCartIsEmpty),
            color = MauiColor.Title,
            fontSize = 21.sp,
            fontFamily = MauiFont.SfMedium,
        )
        Text(
            stringResource(R.string.ProductsYouAddToTheCartWillAppear),
            color = MauiColor.Gray,
            fontSize = 16.sp,
            fontFamily = MauiFont.SfRegular,
            textAlign = TextAlign.Center,
        )
    }
}

/** One white product card: picture, normal price, red tariff price pill, tick, name and the −/+ selector. */
@Composable
private fun CartItemCard(
    product: Product,
    ticked: Boolean,
    quantity: Int,
    onOpen: () -> Unit,
    onTick: (Boolean) -> Unit,
    onQuantity: (Int) -> Unit,
) {
    val stock = product.stockQuantity ?: 0
    val limitText = stringResource(R.string.CartStockLimit, stock)
    Row(
        Modifier
            .fillMaxWidth()
            .shadow(2.dp, RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White)
            .padding(18.dp),
        horizontalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Box(
            Modifier
                .size(width = 114.dp, height = 144.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFFEEF3F7))
                .clickable(onClick = onOpen),
            contentAlignment = Alignment.Center,
        ) {
            AsyncImage(
                imageUrl(product.firstImage),
                contentDescription = null,
                modifier = Modifier.size(width = 90.dp, height = 120.dp),
                contentScale = ContentScale.Fit,
            )
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        MauiImage("user_green.png", Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(num(product.priceInt), fontSize = 16.sp, fontFamily = MauiFont.SfBold, color = MauiColor.Red)
                    }
                    Row(
                        Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(MauiColor.Red)
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MauiImage("user_white.png", Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        MauiImage("lightning.png", Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(num(product.tariffPriceInt), color = Color.White, fontSize = 16.sp, fontFamily = MauiFont.SfBold)
                    }
                }
                MauiImage(
                    if (ticked) "ic_check.png" else "ic_uncheck.png",
                    Modifier.size(24.dp).clickable { onTick(!ticked) },
                )
            }
            Text(
                product.name.orEmpty(),
                color = MauiColor.Title,
                fontSize = 14.sp,
                fontFamily = MauiFont.SfRegular,
                maxLines = 3,
            )
            QuantitySelector(quantity, stock, onQuantity, onLimit = { toast(limitText) })
        }
    }
}

/** Pink box under the list: what is being bought, the price with/without a plan, the saving and the plan button. */
@Composable
private fun SummaryBox(summary: CartSummary, referral: Referral?, onPlan: () -> Unit) {
    val selectedCount = summary.selected.size
    val promo = referral?.promoMode == true
    val green = Color(0xFF16A34A)
    val greyText = Color(0xFF6B7280)
    val unit = stringResource(R.string.CartMoneyUnit)
    Column(
        Modifier
            .padding(top = 20.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xFFF6EAEA))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                if (selectedCount == 0) stringResource(R.string.CartTickToBuy)
                else stringResource(R.string.CartBuyingCount, selectedCount),
                color = MauiColor.Title,
                fontSize = 18.sp,
                fontFamily = MauiFont.SfMedium,
            )
            if (selectedCount > 0) {
                Text(
                    stringResource(R.string.UZS_02854f, num(summary.total)),
                    color = MauiColor.Title,
                    fontSize = 28.sp,
                    fontFamily = MauiFont.SfBold,
                )
            }
            if (selectedCount > 0 && summary.saving > 0) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFFF7F8FA))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row {
                        Text(stringResource(R.string.CartPriceWithoutPlan), Modifier.weight(1f), color = greyText, fontSize = 15.sp)
                        Text(
                            num(summary.regular) + " " + unit,
                            color = greyText,
                            fontSize = 15.sp,
                            textDecoration = TextDecoration.LineThrough,
                        )
                    }
                    Row {
                        Text(
                            if (summary.hasTariff) stringResource(R.string.CartPriceWithNamedPlan, summary.tariffName)
                            else stringResource(R.string.CartPriceWithPlan),
                            Modifier.weight(1f),
                            color = green,
                            fontSize = 15.sp,
                        )
                        Text(num(summary.tariffTotal) + " " + unit, color = green, fontSize = 15.sp, fontFamily = MauiFont.SfBold)
                    }
                }
            }
            if (selectedCount > 0 && (summary.saving > 0 || summary.hasTariff)) {
                val saving = num(summary.saving)
                Text(
                    when {
                        summary.saving <= 0 -> stringResource(R.string.CartPlanActive, summary.tariffName)
                        summary.hasTariff -> stringResource(R.string.CartSavingWithPlan, summary.tariffName, saving)
                        promo -> stringResource(R.string.CartSavingInvite, saving)
                        else -> stringResource(R.string.CartSavingSubscribe, saving)
                    },
                    color = green,
                    fontSize = 17.sp,
                    fontFamily = MauiFont.SfMedium,
                )
            }
        }
        if (!summary.hasTariff) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFFFF4A3F))
                    .clickable(onClick = onPlan),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    if (promo) stringResource(R.string.CartInviteFriends, referral?.friendsNeeded ?: 0)
                    else stringResource(R.string.SubscribeToATariff),
                    color = Color.White,
                    fontSize = 18.sp,
                    fontFamily = MauiFont.SfBold,
                )
            }
        }
    }
}

/** Bottom bar: total, "N ta mahsulot" and the red "Rasmiylashtirish" button. */
@Composable
private fun CheckoutBar(total: Int, count: Int, onCheckout: () -> Unit) {
    Row(
        Modifier.padding(start = 8.dp, top = 8.dp, end = 8.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(R.string.UZS_02854f, num(total)),
                color = MauiColor.Title,
                fontSize = 24.sp,
                fontFamily = MauiFont.SfMedium,
            )
            Text(
                stringResource(R.string.Products_48d782, count),
                color = MauiColor.Gray,
                fontSize = 17.sp,
                fontFamily = MauiFont.SfRegular,
            )
        }
        Box(
            Modifier
                .height(54.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(MauiColor.Red)
                .clickable(onClick = onCheckout)
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(stringResource(R.string.Checkout), color = Color.White, fontSize = 18.sp, fontFamily = MauiFont.SfMedium)
        }
    }
}
