package com.ninimum.app.ui.orders

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ninimum.app.R
import com.ninimum.app.ui.Haptics
import com.ninimum.app.ui.Loading
import com.ninimum.app.ui.LocalNav
import com.ninimum.app.ui.MauiColor
import com.ninimum.app.ui.MauiFont
import com.ninimum.app.ui.PageHeader
import com.ninimum.app.ui.R_
import com.ninimum.app.ui.ReasonDialog
import com.ninimum.app.ui.resolve
import com.ninimum.app.ui.toast
import kotlinx.coroutines.launch
import uz.ninimum.shared.OrderSummary

/**
 * MAUI OrdersPage: "Buyurtmalar" header; grey segmented tabs "Amaldagi / Tugatilgani" with count badges and the
 * order cards. [openOrderId] (from a push notification) opens that order's tab and timeline.
 */
@Composable
fun OrdersScreen(openOrderId: Long, vm: OrdersViewModel = viewModel()) {
    val nav = LocalNav.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var cancelFor by remember { mutableStateOf<OrderSummary?>(null) }
    var problemFor by remember { mutableStateOf<OrderSummary?>(null) }
    var deleteFor by remember { mutableStateOf<OrderSummary?>(null) }

    LaunchedEffect(Unit) { vm.run(openOrderId, onOpenOrder = { tab = it }) }
    LaunchedEffect(Unit) { vm.messages.collect { toast(it.resolve(context)) } }

    val active = vm.active
    val completed = vm.completed
    val shown = if (tab == 0) active else completed

    val actions = OrderCardActions(
        onProduct = { item ->
            Haptics.like()
            nav.navigate(R_.product(item.productId))
        },
        onReceived = { order -> scope.launch { vm.confirmReceived(order, onAccepted = Haptics::success) } },
        onProblem = { problemFor = it },
        onToggleTimeline = vm::toggleTimeline,
        onCancel = { cancelFor = it },
        onDelete = { deleteFor = it },
    )

    Box(Modifier.fillMaxSize().background(Color.White)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            PageHeader(stringResource(R.string.Orders), onBack = { nav.popBackStack() })
            OrderTabs(tab, active.size, completed.size, onSelect = { tab = it })
            if (vm.loading) {
                Loading()
            } else {
                PullToRefreshBox(
                    isRefreshing = vm.refreshing,
                    onRefresh = {
                        Haptics.like()
                        scope.launch { vm.refresh() }
                    },
                ) {
                    LazyColumn(Modifier.fillMaxSize(), contentPadding = WindowInsets.navigationBars.asPaddingValues()) {
                        if (shown.isEmpty()) {
                            item {
                                Text(
                                    stringResource(R.string.NoCurrentOrders),
                                    color = MauiColor.Gray,
                                    fontSize = 16.sp,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 20.dp, vertical = 80.dp),
                                )
                            }
                        }
                        items(shown, key = { it.orderId }) { order ->
                            OrderCard(
                                order = order,
                                products = vm.products[order.orderId],
                                timelineOpen = vm.expanded[order.orderId] == true,
                                actions = actions,
                            )
                            Box(Modifier.fillMaxWidth().height(10.dp).background(Color(0xFFF4F5F6)))
                        }
                    }
                }
            }
        }
    }

    cancelFor?.let { order ->
        ReasonDialog(
            title = stringResource(R.string.CancelOrder),
            label = stringResource(R.string.CancellationReason),
            minLetters = 10,
            onDismiss = { cancelFor = null },
            confirmText = stringResource(R.string.OrderCancelConfirm),
            dismissText = stringResource(R.string.OrderCancelBack),
        ) { reason ->
            scope.launch { if (vm.cancel(order, reason)) cancelFor = null }
        }
    }

    deleteFor?.let { order ->
        AlertDialog(
            onDismissRequest = { deleteFor = null },
            containerColor = Color.White,
            title = { Text(stringResource(R.string.DeleteFromOrderHistory), fontWeight = FontWeight.Bold) },
            text = { Text(stringResource(R.string.ThisOrderWillBeRemovedFromOrderHistory)) },
            confirmButton = {
                TextButton(onClick = {
                    deleteFor = null
                    scope.launch { vm.deleteFromHistory(order) }
                }) { Text(stringResource(R.string.Delete), color = MauiColor.Red) }
            },
            dismissButton = {
                TextButton(onClick = { deleteFor = null }) { Text(stringResource(R.string.Close), color = MauiColor.Gray) }
            },
        )
    }

    problemFor?.let { order ->
        ReasonDialog(
            title = stringResource(R.string.OrderProblemTitle),
            label = stringResource(R.string.OrderProblemQuestion),
            minLetters = 3,
            onDismiss = { problemFor = null },
        ) { reason ->
            scope.launch { if (vm.reportProblem(order, reason)) problemFor = null }
        }
    }
}

/** Grey segmented control: "Amaldagi N" / "Tugatilgani N"; the chosen half is white. */
@Composable
private fun OrderTabs(selected: Int, activeCount: Int, completedCount: Int, onSelect: (Int) -> Unit) {
    val tabs = listOf(
        stringResource(R.string.Current) to activeCount,
        stringResource(R.string.Completed) to completedCount,
    )
    Row(
        Modifier
            .padding(start = 20.dp, top = 18.dp, end = 20.dp, bottom = 16.dp)
            .fillMaxWidth()
            .height(56.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFFF5F6F8))
            .padding(4.dp),
    ) {
        tabs.forEachIndexed { index, (title, count) ->
            Row(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selected == index) Color.White else Color.Transparent)
                    .clickable { onSelect(index) },
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(title, fontSize = 17.sp, color = MauiColor.Title, fontFamily = MauiFont.SfMedium)
                Spacer(Modifier.width(7.dp))
                Box(
                    Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFFDADBDD))
                        .padding(horizontal = 6.dp, vertical = 1.dp),
                ) { Text("$count", fontSize = 12.sp, color = MauiColor.Gray) }
            }
        }
    }
}
