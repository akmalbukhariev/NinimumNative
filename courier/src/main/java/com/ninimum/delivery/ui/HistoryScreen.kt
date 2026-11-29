package com.ninimum.delivery.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ninimum.delivery.CourierApp
import com.ninimum.delivery.R
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import uz.ninimum.shared.delivery.DeliveryJob

/** MAUI HistoryViewModel: the courier's finished jobs. */
class HistoryViewModel : ViewModel() {
    val jobs = mutableStateListOf<DeliveryJob>()
    var isLoading by mutableStateOf(false)
        private set
    var isRefreshing by mutableStateOf(false)
        private set

    suspend fun load(pulled: Boolean = false) {
        if (isLoading) return
        isLoading = true
        isRefreshing = pulled
        try {
            val result = withTimeoutOrNull(20_000) { CourierApp.instance.delivery.history() }
            if (result != null && result.ok && result.data != null) {
                jobs.clear()
                jobs += result.data!!
            }
        } finally {
            isLoading = false
            isRefreshing = false
        }
    }
}

/** MAUI HistoryPage: "Tarix" and a card per finished job (number, green status, address, "Ko‘rish"). */
@Composable
fun HistoryScreen(openJob: (Long) -> Unit, vm: HistoryViewModel = viewModel()) {
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { vm.load() }

    Box(Modifier.fillMaxSize().padding(start = 22.dp, top = 24.dp, end = 22.dp, bottom = 16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Text(stringResource(R.string.History), style = TextStyles.PageTitle)
            PullToRefreshBox(isRefreshing = vm.isRefreshing, onRefresh = { scope.launch { vm.load(pulled = true) } }) {
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 0.dp)) {
                    if (vm.jobs.isEmpty() && !vm.isLoading) {
                        item {
                            Box(Modifier.fillMaxWidth().padding(vertical = 50.dp), contentAlignment = Alignment.Center) {
                                Text(stringResource(R.string.NoHistory), style = TextStyles.Muted)
                            }
                        }
                    }
                    items(vm.jobs, key = { it.jobId }) { job ->
                        Column(
                            Modifier.padding(bottom = 12.dp).fillMaxWidth().outlinedCard().padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(JobText.number(job), fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Palette.DefaultText, maxLines = 1)
                            Text(JobText.status(job), color = Palette.Success, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text(job.deliveryAddress, style = TextStyles.Muted, maxLines = 2)
                            SecondaryButton(stringResource(R.string.View), Modifier.fillMaxWidth()) { openJob(job.jobId) }
                        }
                    }
                }
            }
        }
        LoadingOverlay(vm.isLoading && !vm.isRefreshing)
    }
}
