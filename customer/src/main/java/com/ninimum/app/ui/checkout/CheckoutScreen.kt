package com.ninimum.app.ui.checkout

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.ninimum.app.AppState
import com.ninimum.app.R
import com.ninimum.app.ui.Haptics
import com.ninimum.app.ui.LocalNav
import com.ninimum.app.ui.MauiColor
import com.ninimum.app.ui.MauiFont
import com.ninimum.app.ui.MauiImage
import com.ninimum.app.ui.MauiLoading
import com.ninimum.app.ui.PageHeader
import com.ninimum.app.ui.R_
import com.ninimum.app.ui.imageUrl
import com.ninimum.app.ui.num
import com.ninimum.app.ui.resolve
import kotlinx.coroutines.launch

private val BoxBorder = Color(0xFFE7E7E7)

/** MAUI FormalizationPage: address box, product tiles, "Buyurtma tavsiloti" box and the red order button. */
@Composable
fun CheckoutScreen(vm: CheckoutViewModel = viewModel()) {
    val nav = LocalNav.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val checkout = vm.checkout
    if (checkout == null) {
        LaunchedEffect(Unit) { nav.popBackStack() }
        return
    }
    val picked by AppState.pickedAddress.collectAsState()
    LaunchedEffect(picked) {
        picked?.let {
            vm.usePickedAddress(it)
            AppState.pickedAddress.value = null
        }
    }
    LaunchedEffect(Unit) { vm.refreshQuote() }

    Box(Modifier.fillMaxSize().background(Color.White)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            PageHeader(stringResource(R.string.Checkout), onBack = { nav.popBackStack() })
            Spacer(Modifier.height(20.dp))
            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, bottom = 30.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                SectionLabel(stringResource(R.string.DeliveryAddress))
                AddressBox(vm.address, onClick = { checkout.let { AppState.addressStart = AppState.PickedAddress(it.address, it.latitude ?: 0.0, it.longitude ?: 0.0) }; nav.navigate(R_.Address) })
                SectionLabel(stringResource(R.string.Products))
                ProductsBox(checkout.lines)
                SectionLabel(stringResource(R.string.OrderDetails))
                OrderDetailsBox(vm)
                vm.error?.let { Text(it.resolve(), color = MauiColor.Red, fontSize = 15.sp) }
                Text(
                    stringResource(R.string.YourDataIsProtected),
                    fontSize = 14.sp,
                    color = MauiColor.Gray,
                    fontFamily = MauiFont.SfRegular,
                )
            }
            val ready = vm.quote != null
            Box(
                Modifier
                    .navigationBarsPadding()
                    .padding(start = 16.dp, end = 16.dp, bottom = 8.dp)
                    .fillMaxWidth()
                    .height(56.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (ready) MauiColor.Red else MauiColor.Red.copy(alpha = 0.5f))
                    .clickable(enabled = ready && !vm.busy) {
                        Haptics.click()
                        scope.launch {
                            val reason = context.getString(R.string.CouldNotOpenThePaymePaymentPage)
                            val orderId = vm.placeOrder(cancelReason = reason)
                            if (orderId != null) nav.navigate(R_.payment("ORDER", orderId))
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(stringResource(R.string.PlaceOrder), color = Color.White, fontSize = 18.sp, fontFamily = MauiFont.SfMedium)
            }
        }
        MauiLoading(vm.busy)
    }
}

@Composable
private fun SectionLabel(text: String) =
    Text(text, fontSize = 22.sp, color = MauiColor.Title, fontFamily = MauiFont.SfMedium)

@Composable
private fun AddressBox(address: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .border(1.dp, BoxBorder, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MauiImage("ic_location.png", Modifier.size(28.dp))
        Spacer(Modifier.width(14.dp))
        Text(
            address.ifBlank { stringResource(R.string.SampleDeliveryAddress) },
            Modifier.weight(1f),
            fontSize = 17.sp,
            color = MauiColor.Title,
            fontFamily = MauiFont.SfRegular,
        )
        Spacer(Modifier.width(14.dp))
        MauiImage("ic_arrow_right.png", Modifier.size(20.dp))
    }
}

/** Picture tiles with the quantity badge; "N ta mahsulot ko‘rish" opens the full list. */
@Composable
private fun ProductsBox(lines: List<AppState.CheckoutLine>) {
    var expanded by remember { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .border(1.dp, BoxBorder, RoundedCornerShape(14.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(lines) { line ->
                Box(
                    Modifier
                        .size(80.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFFF7F8FB)),
                    contentAlignment = Alignment.Center,
                ) {
                    AsyncImage(
                        imageUrl(line.product.firstImage),
                        contentDescription = null,
                        modifier = Modifier.size(70.dp),
                        contentScale = ContentScale.Fit,
                    )
                    Box(
                        Modifier
                            .align(Alignment.BottomEnd)
                            .size(28.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(Color(0x88000000)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("${line.quantity}", color = Color.White, fontSize = 18.sp, fontFamily = MauiFont.SfMedium)
                    }
                }
            }
        }
        Row(Modifier.clickable { expanded = !expanded }, verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (expanded) stringResource(R.string.HideProducts, lines.size)
                else stringResource(R.string.ViewProducts, lines.size),
                fontSize = 17.sp,
                color = MauiColor.Title,
                fontFamily = MauiFont.SfMedium,
            )
            Spacer(Modifier.width(6.dp))
            MauiImage(if (expanded) "ic_arrow_up.png" else "ic_arrow_down.png", Modifier.size(18.dp))
        }
        if (expanded) {
            lines.forEach { line ->
                Row(Modifier.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    AsyncImage(
                        imageUrl(line.product.firstImage),
                        contentDescription = null,
                        modifier = Modifier.size(60.dp),
                        contentScale = ContentScale.Fit,
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            line.product.name.orEmpty(),
                            fontSize = 16.sp,
                            color = MauiColor.Title,
                            fontFamily = MauiFont.SfRegular,
                            maxLines = 2,
                        )
                        Text(
                            stringResource(R.string.PiecesCount, line.quantity) + " / " +
                                stringResource(R.string.UZS_02854f, num(line.price)),
                            fontSize = 15.sp,
                            color = MauiColor.Gray,
                        )
                    }
                }
            }
        }
    }
}

/** Pieces, products total, free delivery and the total to pay (the server's quote once it arrives). */
@Composable
private fun OrderDetailsBox(vm: CheckoutViewModel) {
    val quote = vm.quote
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .border(1.dp, BoxBorder, RoundedCornerShape(14.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        DetailRow(stringResource(R.string.NumberOfProducts), stringResource(R.string.PiecesCount, vm.pieces))
        val productsTotal = quote?.let { it.total - it.deliveryPrice } ?: vm.linesTotal
        DetailRow(stringResource(R.string.ProductsTotal), stringResource(R.string.UZS_02854f, num(productsTotal)))
        val delivery = quote?.deliveryPrice ?: 0
        DetailRow(
            stringResource(R.string.Delivery),
            if (delivery == 0) stringResource(R.string.Free) else stringResource(R.string.UZS_02854f, num(delivery)),
            MauiColor.Green,
        )
        Box(Modifier.fillMaxWidth().height(1.dp).background(BoxBorder))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.TotalPayment),
                Modifier.weight(1f),
                fontSize = 17.sp,
                color = MauiColor.Title,
                fontFamily = MauiFont.SfRegular,
            )
            Text(
                if (quote == null) "…" else stringResource(R.string.UZS_02854f, num(quote.total)),
                fontSize = 22.sp,
                color = MauiColor.Title,
                fontFamily = MauiFont.SfMedium,
            )
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String, valueColor: Color = MauiColor.Title) {
    Row {
        Text(label, Modifier.weight(1f), fontSize = 16.sp, color = MauiColor.Title, fontFamily = MauiFont.SfRegular)
        Text(value, fontSize = 16.sp, color = valueColor, fontFamily = MauiFont.SfMedium)
    }
}
