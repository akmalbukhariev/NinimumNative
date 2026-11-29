package com.ninimum.app.ui.orders

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.ninimum.app.R
import com.ninimum.app.ui.Loading
import com.ninimum.app.ui.MauiColor
import com.ninimum.app.ui.MauiFont
import com.ninimum.app.ui.MauiImage
import com.ninimum.app.ui.imageUrl
import com.ninimum.app.ui.money
import com.ninimum.app.ui.num
import com.ninimum.app.ui.tashkentTime
import uz.ninimum.shared.OrderItem
import uz.ninimum.shared.OrderSummary

private val RedText = Color(0xFFEA1111)
private val PinkBox = Color(0xFFFEF1F2)
private val Green = Color(0xFF16A34A)
private val ProblemRed = Color(0xFFDC2626)

/** What the customer can do on a card; the screen decides what each one opens. */
class OrderCardActions(
    val onProduct: (OrderItem) -> Unit,
    val onReceived: (OrderSummary) -> Unit,
    val onProblem: (OrderSummary) -> Unit,
    val onToggleTimeline: (OrderSummary) -> Unit,
    val onCancel: (OrderSummary) -> Unit,
    val onDelete: (OrderSummary) -> Unit,
)

/**
 * One white order card (MAUI OrdersPage item): date dd.MM.yy and #000131, divider, status, taxi box, receipt
 * confirmation, products, then "Buyurtma holati" + "Bekor qilish" (active) or "Buyurtmalar tarixidan o‘chirish"
 * (finished). The dark-blue timeline opens under an active card.
 */
@Composable
fun OrderCard(order: OrderSummary, products: List<OrderItem>?, timelineOpen: Boolean, actions: OrderCardActions) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Color.White)
            .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                shortDate(order.orderedAt),
                Modifier.weight(1f),
                fontSize = 19.sp,
                color = MauiColor.Title,
                fontFamily = MauiFont.SfBold,
            )
            Text("#%06d".format(order.orderId), fontSize = 14.sp, color = MauiColor.Gray)
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFFEEEEEE)))
        Text(orderStatusText(order.status), fontSize = 18.sp, color = MauiColor.Title, fontFamily = MauiFont.SfBold)

        if (order.isTaxi) TaxiBox(order, actions)
        if (order.canConfirmDelivery) DeliveryConfirmBox(order, actions)
        ConfirmationNote(order)

        if (products == null) {
            Loading(Modifier.fillMaxWidth().height(60.dp))
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                products.forEach { item -> ProductRow(item, onClick = { actions.onProduct(item) }) }
            }
        }

        if ((order.partialRefundAmount ?: 0.0) > 0) {
            Text(
                stringResource(R.string.OrderRefundAmount, money(order.partialRefundAmount)),
                color = MauiColor.Red,
                fontSize = 14.sp,
            )
        }

        if (order.isCompleted) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(PinkBox)
                    .border(1.dp, MauiColor.Red, RoundedCornerShape(8.dp))
                    .clickable { actions.onDelete(order) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    stringResource(R.string.DeleteFromOrderHistory),
                    fontSize = 16.sp,
                    color = RedText,
                    fontFamily = MauiFont.SfMedium,
                )
            }
        } else {
            ActiveButtons(order, timelineOpen, actions)
        }
        if (!order.isCompleted && timelineOpen) OrderProcess(order)
    }
}

/** "2026-10-30 14:05" in Tashkent → "30.10.26" (MAUI dd.MM.yy). */
private fun shortDate(orderedAt: String?): String {
    val day = tashkentTime(orderedAt).substringBefore(' ')
    return day.take(6) + day.takeLast(2)
}

/** Yellow taxi box: company, car, driver, fare (tap = call the driver) and the receipt buttons on the way. */
@Composable
private fun TaxiBox(order: OrderSummary, actions: OrderCardActions) {
    val context = LocalContext.current
    val text = if (order.taxiCarNumber.isNullOrBlank()) {
        stringResource(R.string.OrderTaxiInfo)
    } else {
        val driver = listOfNotNull(order.taxiDriverName?.takeIf { it.isNotBlank() }, order.taxiDriverPhone).joinToString(", ")
        listOfNotNull(
            "🚕 ${order.taxiCompany.orEmpty()} · ${order.taxiCarNumber}",
            stringResource(R.string.OrderTaxiDriver, driver),
            order.taxiFare?.let { stringResource(R.string.OrderTaxiFare, num(it)) },
        ).joinToString("\n")
    }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFFFFF8E1))
            .clickable {
                order.taxiDriverPhone?.let { phone ->
                    val dial = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(dial)
                }
            }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(text, fontSize = 15.sp, color = Color(0xFF5C3B00))
        if (order.canConfirmTaxi) ReceiptButtons(onReceived = { actions.onReceived(order) }, onProblem = { actions.onProblem(order) })
    }
}

/** Green box on a delivered courier order: "Mahsulotni oldingizmi?" with the two buttons. */
@Composable
private fun DeliveryConfirmBox(order: OrderSummary, actions: OrderCardActions) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFFECFDF3))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(stringResource(R.string.OrderConfirmQuestion), fontSize = 15.sp, color = Color(0xFF14532D))
        ReceiptButtons(onReceived = { actions.onReceived(order) }, onProblem = { actions.onProblem(order) })
    }
}

/** After the customer answered on a courier order: green "confirmed" or red "problem sent". */
@Composable
private fun ConfirmationNote(order: OrderSummary) {
    if (order.isTaxi) return
    val received = order.deliveryConfirm.equals("RECEIVED", true)
    val problem = order.deliveryConfirm.equals("PROBLEM", true)
    if (!received && !problem) return
    Text(
        stringResource(if (received) R.string.OrderConfirmedNote else R.string.OrderProblemSentNote),
        fontSize = 14.sp,
        color = if (received) Green else ProblemRed,
    )
}

/** Green "Mahsulotni oldim" and white "Muammo bor" (Uzbek in every language, as in the MAUI app). */
@Composable
private fun ReceiptButtons(onReceived: () -> Unit, onProblem: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Green)
                .clickable(onClick = onReceived),
            contentAlignment = Alignment.Center,
        ) { Text(stringResource(R.string.OrderReceivedButton), color = Color.White, fontSize = 15.sp) }
        Box(
            Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color.White)
                .border(1.dp, ProblemRed, RoundedCornerShape(10.dp))
                .clickable(onClick = onProblem),
            contentAlignment = Alignment.Center,
        ) { Text(stringResource(R.string.OrderProblemButton), color = ProblemRed, fontSize = 15.sp) }
    }
}

@Composable
private fun ProductRow(item: OrderItem, onClick: () -> Unit) {
    Row(Modifier.clickable(onClick = onClick), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(90.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFFF5FAFC))
                .padding(7.dp),
        ) {
            AsyncImage(
                imageUrl(item.productImageUrl),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit,
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(
                item.productName.orEmpty(),
                fontSize = 16.sp,
                color = MauiColor.Title,
                fontFamily = MauiFont.SfRegular,
                maxLines = 2,
            )
            Text(
                num(item.unitPrice) + " " + stringResource(R.string.UZS_b3b773).trim(),
                fontSize = 15.sp,
                color = Color(0xFF666666),
            )
            Text(stringResource(R.string.OrderPieces, item.quantity), fontSize = 14.sp, color = MauiColor.Gray)
        }
    }
}

/** "Buyurtma holati" toggle and, while the order can still be cancelled, the pink "Bekor qilish". */
@Composable
private fun ActiveButtons(order: OrderSummary, timelineOpen: Boolean, actions: OrderCardActions) {
    Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            Modifier
                .weight(1f)
                .height(48.dp)
                .clip(RoundedCornerShape(8.dp))
                .border(1.dp, Color(0xFFE7E7E7), RoundedCornerShape(8.dp))
                .background(Color.White)
                .clickable { actions.onToggleTimeline(order) },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(R.string.OrderStatus),
                Modifier.weight(1f).padding(start = 10.dp),
                fontSize = 16.sp,
                color = MauiColor.Title,
                fontFamily = MauiFont.SfMedium,
            )
            MauiImage(
                if (timelineOpen) "ic_arrow_up.png" else "ic_arrow_down.png",
                Modifier.padding(end = 10.dp).size(14.dp),
            )
        }
        if (order.canCancel) {
            Box(
                Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(PinkBox)
                    .clickable { actions.onCancel(order) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    stringResource(R.string.Cancel),
                    fontSize = 16.sp,
                    color = RedText,
                    fontFamily = MauiFont.SfMedium,
                    maxLines = 1,
                )
            }
        }
    }
}
