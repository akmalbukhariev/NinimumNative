package com.ninimum.warehouse.ui

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ninimum.warehouse.Messages
import com.ninimum.warehouse.R
import com.ninimum.warehouse.Session
import com.ninimum.warehouse.Texts
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import uz.ninimum.shared.warehouse.WarehouseOrder
import kotlin.math.ceil
import kotlin.math.max

/** The four order lists of the MAUI app (queue, mine, history, returns). */
enum class OrderView(val code: String) { Queue("queue"), Mine("mine"), History("history"), Returns("returns") }

private const val PAGE_SIZE = 20

/** MAUI OrdersViewModel. */
class OrdersViewModel(val view: OrderView) : WarehouseViewModel() {
    val orders = mutableStateListOf<WarehouseOrder>()
    var page by mutableIntStateOf(1)
        private set
    var total by mutableIntStateOf(0)
        private set
    var isRefreshing by mutableStateOf(false)
    private val loading = Mutex()

    /** Queue ids already shown; a new paid order buzzes the phone once. */
    private var seenIds: MutableSet<Long>? = null

    val showPagination get() = total > PAGE_SIZE
    val canPrevious get() = page > 1
    val canNext get() = page * PAGE_SIZE < total
    val pageCount get() = max(1, ceil(total.toDouble() / PAGE_SIZE).toInt())

    /** A refresh while one is running is dropped, unless [reload] asks for a fresh one after it. */
    suspend fun refresh(context: Context, reload: Boolean = false, showErrors: Boolean = false) {
        if (loading.isLocked && !reload) return
        loading.withLock { load(context, showErrors) }
    }

    suspend fun previous(context: Context) {
        if (!isBusy && canPrevious) { page--; refresh(context, reload = true, showErrors = true) }
    }

    suspend fun next(context: Context) {
        if (!isBusy && canNext) { page++; refresh(context, reload = true, showErrors = true) }
    }

    private suspend fun load(context: Context, showErrors: Boolean) {
        run(showErrors) {
            var result = warehouse.orders(view.code, page)
            // A shorter queue can remove the last page while workers are preparing orders.
            if (result.items.isEmpty() && page > 1) {
                page = max(1, ceil(result.total.toDouble() / PAGE_SIZE).toInt())
                result = warehouse.orders(view.code, page)
            }
            if (view == OrderView.Queue) {
                val ids = result.items.map { it.id }.toSet()
                val seen = seenIds
                if (seen != null && ids.any { it !in seen }) vibrate(context, 400)
                seenIds = (seen ?: mutableSetOf()).apply { addAll(ids) }
            }
            total = result.total
            orders.clear()
            orders += result.items
        }
        isRefreshing = false
    }
}

/** MAUI OrdersPage: title + refresh, hint, "Jami: N", error box, order cards, pages. */
@Composable
fun OrdersScreen(view: OrderView, openOrder: (Long) -> Unit) {
    val vm: OrdersViewModel = viewModel(key = "orders-${view.code}") { OrdersViewModel(view) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    // Like MAUI OnAppearing (and app resumed): rules, a full reload, then a quiet refresh every 5 s.
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            Session.refreshRules()
            vm.refresh(context, reload = true)
            while (true) {
                delay(5_000)
                vm.refresh(context)
            }
        }
    }

    val title = when (view) {
        OrderView.Returns -> Texts.byName("Returns")
        OrderView.Mine -> stringResource(R.string.MyOrders)
        OrderView.History -> stringResource(R.string.History)
        OrderView.Queue -> stringResource(R.string.Queue)
    }
    val subtitle = when (view) {
        OrderView.Returns -> Texts.byName("ReturnHint")
        OrderView.Mine -> stringResource(R.string.MyOrdersSubtitle)
        OrderView.History -> stringResource(R.string.HistorySubtitle)
        OrderView.Queue -> stringResource(R.string.QueueSubtitle)
    }

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(start = 24.dp, top = 24.dp, end = 24.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Text(title, style = TextStyles.PageTitle, modifier = Modifier.weight(1f))
                IconButton(R.drawable.refresh, stringResource(R.string.Refresh), enabled = !vm.isBusy) {
                    scope.launch { vm.refresh(context, reload = true, showErrors = true) }
                }
            }
            Text(subtitle, style = TextStyles.Muted)
            Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.TotalFormat, vm.total), style = TextStyles.Field, modifier = Modifier.weight(1f))
                if (vm.isBusy) CircularProgressIndicator(color = Palette.Primary, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            }
        }
        if (vm.hasError) {
            ErrorBox(vm.errorMessage, Modifier.padding(start = 24.dp, end = 24.dp, bottom = 12.dp)) {
                LinkButton(stringResource(R.string.TryAgain), Modifier.fillMaxWidth()) {
                    scope.launch { vm.refresh(context, reload = true, showErrors = true) }
                }
            }
        }
        PullToRefreshBox(
            isRefreshing = vm.isRefreshing,
            onRefresh = {
                vm.isRefreshing = true
                scope.launch { vm.refresh(context, reload = true, showErrors = true) }
            },
            modifier = Modifier.weight(1f),
        ) {
            LazyColumn(Modifier.fillMaxSize()) {
                if (vm.orders.isEmpty() && !vm.isBusy) item { EmptyOrders(view) }
                items(vm.orders, key = { it.id }) { order ->
                    OrderCard(order, Modifier.padding(start = 24.dp, end = 24.dp, bottom = 14.dp)) { openOrder(order.id) }
                }
            }
        }
        if (vm.showPagination) {
            Row(Modifier.padding(start = 24.dp, top = 8.dp, end = 24.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(R.drawable.back, stringResource(R.string.Previous), enabled = vm.canPrevious) { scope.launch { vm.previous(context) } }
                Text(stringResource(R.string.PageFormat, vm.page, vm.pageCount), style = TextStyles.Muted, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                IconButton(R.drawable.next, stringResource(R.string.Next), enabled = vm.canNext) { scope.launch { vm.next(context) } }
            }
        }
        BottomLine()
    }
}

@Composable
private fun EmptyOrders(view: OrderView) {
    val (title, message) = when (view) {
        OrderView.Returns -> Texts.byName("ReturnEmpty") to ""
        OrderView.Mine -> stringResource(R.string.EmptyMineTitle) to stringResource(R.string.EmptyMineMessage)
        OrderView.History -> stringResource(R.string.EmptyHistoryTitle) to stringResource(R.string.EmptyHistoryMessage)
        OrderView.Queue -> stringResource(R.string.EmptyQueueTitle) to stringResource(R.string.EmptyQueueMessage)
    }
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 52.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(Modifier.size(88.dp).filled(Palette.Surface, 24.dp), contentAlignment = Alignment.Center) {
            PlainIcon(R.drawable.queue_tab, 42.dp)
        }
        Text(title, style = TextStyles.SectionTitle, textAlign = TextAlign.Center)
        if (message.isNotEmpty()) Text(message, style = TextStyles.Muted, textAlign = TextAlign.Center)
    }
}

/** One order: brand box, "Buyurtma" + number (and TAXI), pieces, status, note, "Buyurtmani ochish". */
@Composable
private fun OrderCard(order: WarehouseOrder, modifier: Modifier, onOpen: () -> Unit) {
    Column(modifier.fillMaxWidth().card(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(44.dp).filled(Palette.PrimarySoft, 12.dp), contentAlignment = Alignment.Center) {
                PlainIcon(R.drawable.warehouse_brand, 26.dp)
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.Order), style = TextStyles.Muted)
                Text("#%06d".format(order.id) + order.taxiMark, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Palette.Text, maxLines = 2)
            }
        }
        // MAUI FlexLayout: pieces on the left, status on the right (wraps under it when narrow).
        androidx.compose.foundation.layout.FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                stringResource(R.string.QuantityFormat, order.quantity),
                style = TextStyles.Muted,
                modifier = Modifier.padding(end = 8.dp, bottom = 8.dp).align(Alignment.CenterVertically),
            )
            Box(Modifier.padding(bottom = 8.dp)) { StatusBadge(order.status, Messages.status(order.status)) }
        }
        if (!order.note.isNullOrBlank()) Text(order.note!!, style = TextStyles.Body.copy(color = Palette.Warning))
        SecondaryButton(stringResource(R.string.OpenOrder), Modifier.fillMaxWidth(), onClick = onOpen)
    }
}
