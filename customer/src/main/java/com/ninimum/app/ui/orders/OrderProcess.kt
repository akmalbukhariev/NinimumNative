package com.ninimum.app.ui.orders

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ninimum.app.R
import com.ninimum.app.ui.MauiFont
import com.ninimum.app.ui.MauiImage
import uz.ninimum.shared.OrderSummary

private val StepGreen = Color(0xFF33CC66)
private val NodeSize = 34.dp

/** One of the 5 steps: its icon name (order_step_<icon>_active / _inactive) and its short one-line name. */
private class Step(val icon: String, @StringRes val label: Int)

private val Steps = listOf(
    Step("payment", R.string.OrderStepPaid),
    Step("product", R.string.OrderStepPacking),
    Step("ready", R.string.OrderStepReady),
    Step("delivery", R.string.OrderStepOnTheWay),
    Step("delivered", R.string.OrderStepDelivered),
)

/** Which step (1–5) the order has reached; 0 for cancelled / returned orders. */
private fun stepOf(status: String?): Int = when (status) {
    "PENDING", "CONFIRMED" -> 1
    "PREPARING" -> 2
    "READY" -> 3
    "ON_THE_WAY" -> 4
    "DELIVERED" -> 5
    else -> 0
}

/** Title and sentence of the box. Most sentences start with the order number, e.g. "#000129 buyurtma …". */
@Composable
private fun headline(status: String?, number: String): Pair<String, String> = when (status) {
    "PENDING" -> stringResource(R.string.OrderStepTitlePending) to stringResource(R.string.OrderStepTextPending, number)
    "CONFIRMED" -> stringResource(R.string.OrderStepTitleConfirmed) to stringResource(R.string.OrderStepTextConfirmed, number)
    "PREPARING" -> stringResource(R.string.OrderStepTitlePreparing) to stringResource(R.string.OrderStepTextPreparing, number)
    "READY" -> stringResource(R.string.OrderStepTitleReady) to stringResource(R.string.OrderStepTextReady, number)
    "ON_THE_WAY" -> stringResource(R.string.OrderStepTitleOnTheWay) to stringResource(R.string.OrderStepTextOnTheWay, number)
    "DELIVERED" -> stringResource(R.string.OrderStepTitleDelivered) to stringResource(R.string.OrderStepTextDelivered, number)
    "CANCELLED" -> stringResource(R.string.OrderStepTitleCancelled) to stringResource(R.string.OrderStepTextCancelled, number)
    "RETURNING" -> stringResource(R.string.OrderStepTitleReturning) to stringResource(R.string.OrderStepTextReturning)
    "RETURNED" -> stringResource(R.string.OrderStepTitleReturned) to stringResource(R.string.OrderStepTextReturned)
    else -> stringResource(R.string.OrderStepTitleOther) to ""
}

/** MAUI OrderProcessView: dark-blue card (#314867, radius 24), white title, grey sentence, 5 green steps. */
@Composable
fun OrderProcess(order: OrderSummary) {
    val step = stepOf(order.status)
    val (title, sentence) = headline(order.status, "#%06d".format(order.orderId))
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Color(0xFF314867))
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Column(
            Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(title, fontSize = 26.sp, color = Color.White, fontFamily = MauiFont.SfBold, textAlign = TextAlign.Center)
            if (sentence.isNotEmpty()) {
                Text(sentence, fontSize = 13.sp, color = Color(0xFFD4DEE8), textAlign = TextAlign.Center)
            }
        }
        StepNodes(step)
        StepLabels(step)
    }
}

/** Circles joined by a full bar (step done) or 5 dots (still ahead). */
@Composable
private fun StepNodes(step: Int) {
    Row(Modifier.fillMaxWidth().height(42.dp), verticalAlignment = Alignment.CenterVertically) {
        Steps.forEachIndexed { i, item ->
            val number = i + 1
            val reached = number <= step
            Box(
                Modifier
                    .size(NodeSize)
                    .clip(CircleShape)
                    .background(if (reached) StepGreen else Color.White)
                    .border(if (reached) 0.dp else 1.dp, Color(0xFFD5DBE3), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                MauiImage("order_step_${item.icon}_${if (reached) "active" else "inactive"}", Modifier.size(22.dp))
            }
            if (i < Steps.lastIndex) {
                Box(Modifier.weight(1f).padding(horizontal = 1.dp), contentAlignment = Alignment.Center) {
                    if (step >= number + 1) {
                        Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(StepGreen))
                    } else {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            repeat(5) { Box(Modifier.size(5.dp).clip(CircleShape).background(StepGreen)) }
                        }
                    }
                }
            }
        }
    }
}

/** Each step name on one line, centred under its circle and kept inside the card. */
@Composable
private fun StepLabels(step: Int) {
    Layout(
        content = {
            Steps.forEachIndexed { i, item ->
                val number = i + 1
                Text(
                    stringResource(item.label),
                    fontSize = 11.sp,
                    maxLines = 1,
                    softWrap = false,
                    fontFamily = MauiFont.SfMedium,
                    color = when {
                        number == step -> Color.White
                        number < step -> Color(0xFFD7F0E1)
                        else -> Color(0xFFC8D1DB)
                    },
                )
            }
        },
        modifier = Modifier.fillMaxWidth(),
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val node = NodeSize.roundToPx()
        val labels = measurables.map { it.measure(Constraints()) }
        layout(width, labels.maxOf { it.height }) {
            labels.forEachIndexed { i, label ->
                val centre = node / 2 + i * (width - node) / (Steps.size - 1)
                val x = (centre - label.width / 2).coerceIn(0, (width - label.width).coerceAtLeast(0))
                label.placeRelative(x, 0)
            }
        }
    }
}
