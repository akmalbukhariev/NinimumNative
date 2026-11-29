package com.ninimum.delivery.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ninimum.delivery.Courier
import com.ninimum.delivery.R
import com.ninimum.delivery.Texts
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import uz.ninimum.shared.delivery.DeliveryJob

private val ActiveOrange = Color(0xFFD98C00)

/** MAUI DeliveriesPage: title, greeting, offer notice, three counters, new jobs (tick to take) and the courier's jobs. */
@Composable
fun DeliveriesScreen(openJob: (Long) -> Unit, vm: DeliveriesViewModel = viewModel()) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val worker by Courier.worker.collectAsState()
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    // Like MAUI OnAppearing / app resumed: reload, then check offers every 15 s; stop when the page or app is left.
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            try {
                vm.reload(context).join()
                while (true) {
                    delay(15_000)
                    vm.refreshOffers(context)
                }
            } finally {
                vm.cancelLoading()
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        PullToRefreshBox(isRefreshing = vm.isLoading, onRefresh = { vm.reload(context) }) {
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 22.dp, top = 24.dp, end = 22.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                Text("Ninimum Delivery", style = TextStyles.PageTitle)
                Text(stringResource(R.string.Hello, worker?.fullName.orEmpty()), style = TextStyles.Muted)
                // Empty most of the time, but it keeps its place like the MAUI label does.
                if (vm.offerNotice.isEmpty()) Spacer(Modifier.height(0.dp))
                else Text(vm.offerNotice, color = Palette.Primary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Counters(vm)

                Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.AvailableOrders), style = TextStyles.SectionTitle, modifier = Modifier.weight(1f))
                    if (vm.selectedCount > 0) {
                        Text(stringResource(R.string.SelectedCount, vm.selectedCount), color = Palette.Primary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                }
                Text(stringResource(R.string.PickOrdersHint), style = TextStyles.Muted)
                if (vm.available.isEmpty()) Text(stringResource(R.string.NoAvailableOrders), style = TextStyles.Muted)
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    vm.available.forEach { job ->
                        AvailableJobCard(
                            job = job,
                            ticked = vm.isTicked(job),
                            onTick = { vm.setTicked(job, it) },
                            onOpen = { openJob(job.jobId) },
                            onDecline = { scope.launch { vm.decline(context, job) } },
                        )
                    }
                }
                if (vm.selectedCount > 0) {
                    PrimaryButton(stringResource(R.string.ClaimSelected), Modifier.fillMaxWidth()) {
                        scope.launch { vm.claimSelected(context) }
                    }
                }

                Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.MyDeliveries), style = TextStyles.SectionTitle, modifier = Modifier.weight(1f))
                    if (vm.hasMultipleActive) {
                        SecondaryButton(
                            stringResource(R.string.RouteOnMap),
                            height = 44.dp,
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                        ) {
                            val url = vm.routeMapUrl()
                            if (url == null) {
                                scope.launch { Dialogs.alert(Texts[R.string.MapTitle], Texts[R.string.MapNoCoordinates]) }
                            } else {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                            }
                        }
                    }
                }
                if (vm.hasMultipleActive) {
                    Box(Modifier.fillMaxWidth().filledCard(Color(0xFFFFF8E8), radius = 14.dp).padding(14.dp)) {
                        Text(stringResource(R.string.RouteHint), color = Color(0xFF8A5A00), fontSize = 13.sp)
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    vm.active.forEach { job ->
                        ActiveJobCard(job, vm.routeOrder[job.jobId], vm.routeDistanceKm[job.jobId], onOpen = { openJob(job.jobId) })
                    }
                }
                if (vm.hasAccepted) {
                    PrimaryButton(stringResource(R.string.StartRoute), Modifier.fillMaxWidth()) {
                        scope.launch { vm.startRoute(context) }
                    }
                }
            }
        }
        LoadingOverlay(vm.isLoading)
    }
}

/** Yangi · Jarayonda · Bugun tugatildi. */
@Composable
private fun Counters(vm: DeliveriesViewModel) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Counter(vm.dashboard.availableCount, stringResource(R.string.Available), Palette.PrimarySoft, Palette.Primary, Modifier.weight(1f))
        Counter(vm.dashboard.activeCount, stringResource(R.string.Active), Color(0xFFFFF8E8), ActiveOrange, Modifier.weight(1f))
        Counter(vm.dashboard.completedTodayCount, stringResource(R.string.CompletedToday), Color(0xFFEDF9F0), Palette.Success, Modifier.weight(1f))
    }
}

@Composable
private fun Counter(value: Int, label: String, background: Color, color: Color, modifier: Modifier) {
    Column(modifier.filledCard(background, radius = 16.dp).padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text("$value", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = color)
        Text(label, fontSize = 12.sp, color = Palette.Muted)
    }
}

/** A new job: tick box, number + address, red status box, pieces and price, "Ko‘rish" and (offers only) "Rad etish". */
@Composable
private fun AvailableJobCard(job: DeliveryJob, ticked: Boolean, onTick: (Boolean) -> Unit, onOpen: () -> Unit, onDecline: () -> Unit) {
    Row(Modifier.fillMaxWidth().outlinedCard().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Checkbox(
            checked = ticked,
            onCheckedChange = onTick,
            colors = CheckboxDefaults.colors(checkedColor = Palette.Primary, uncheckedColor = Palette.Primary),
            modifier = Modifier.size(24.dp),
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(JobText.number(job), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Palette.DefaultText)
                    Text(job.deliveryAddress, style = TextStyles.Muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                Box(
                    Modifier.fillMaxHeight().filledCard(Palette.PrimarySoft, radius = 12.dp).padding(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    Text(JobText.status(job), fontSize = 12.sp, color = Palette.Primary, fontWeight = FontWeight.Bold)
                }
            }
            Row {
                Text(JobText.productCount(job), style = TextStyles.Muted, modifier = Modifier.weight(1f))
                Text(JobText.price(job), fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Palette.DefaultText)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SecondaryButton(stringResource(R.string.View), Modifier.weight(1f), onClick = onOpen)
                if (job.dispatchOffer) {
                    SecondaryButton(stringResource(R.string.DeclineButton), textColor = Color(0xFFD93025), onClick = onDecline)
                }
            }
        }
    }
}

/** One of the courier's jobs: red stop number, number + status, address, distance and the red "Ko‘rish". */
@Composable
private fun ActiveJobCard(job: DeliveryJob, stop: Int?, distanceKm: Double?, onOpen: () -> Unit) {
    Row(Modifier.fillMaxWidth().outlinedCard().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (stop != null && stop > 0) {
            Box(Modifier.size(38.dp).clip(CircleShape).background(Palette.Primary), contentAlignment = Alignment.Center) {
                Text("$stop", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
        } else {
            // The empty number column still keeps its 12 dp gap in the MAUI grid.
            Spacer(Modifier.width(0.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Text(JobText.number(job), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Palette.DefaultText, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(12.dp))
                Text(JobText.status(job), color = Palette.Primary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(job.deliveryAddress, style = TextStyles.Muted, maxLines = 2)
                if (distanceKm != null) {
                    Text(JobText.km(distanceKm), color = ActiveOrange, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
            PrimaryButton(stringResource(R.string.View), Modifier.fillMaxWidth(), onClick = onOpen)
        }
    }
}
