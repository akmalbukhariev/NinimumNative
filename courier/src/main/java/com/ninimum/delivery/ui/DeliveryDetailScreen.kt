package com.ninimum.delivery.ui

import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.ninimum.delivery.R
import com.ninimum.delivery.Texts
import kotlinx.coroutines.launch
import uz.ninimum.shared.delivery.DeliveryProduct

/** MAUI DeliveryDetailPage: order card, customer, call / map, notes, returns, products and the action buttons. */
@Composable
fun DeliveryDetailScreen(jobId: Long, onBack: () -> Unit) {
    val vm: DeliveryDetailViewModel = viewModel(key = "job-$jobId") { DeliveryDetailViewModel(jobId) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    LaunchedEffect(jobId) { vm.load() }
    val job = vm.job

    Box(Modifier.fillMaxSize().background(Color.White)) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.padding(horizontal = 20.dp, vertical = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("←", fontSize = 25.sp, color = Palette.Text, modifier = Modifier.clickable(onClick = onBack))
                Spacer(Modifier.size(14.dp))
                Text(stringResource(R.string.DeliveryDetail), fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Palette.DefaultText)
            }
            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, top = 4.dp, end = 20.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // Order card: number, status, "To‘langan" + total, pieces.
                Column(Modifier.fillMaxWidth().filledCard(Palette.Surface).padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(JobText.number(job), fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Palette.DefaultText, maxLines = 1)
                    Box(Modifier.fillMaxWidth().filledCard(Palette.PrimarySoft, radius = 12.dp).padding(horizontal = 10.dp, vertical = 5.dp)) {
                        Text(JobText.status(job), color = Palette.Primary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.PaymentPaid), color = Palette.Success, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.weight(1f))
                        Text(JobText.price(job), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Palette.DefaultText)
                    }
                    Text(JobText.productCount(job), style = TextStyles.Muted)
                }

                Text(stringResource(R.string.Customer), style = TextStyles.SectionTitle)
                Column(Modifier.fillMaxWidth().outlinedCard().padding(18.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Text(job.customerName, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Palette.DefaultText)
                    Text(JobText.phone(job), style = TextStyles.Muted)
                    Box(Modifier.fillMaxWidth().height(1.dp).background(Palette.Border))
                    Text(job.deliveryAddress, fontSize = 16.sp, color = Palette.DefaultText)
                }
                if (vm.showContact) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SecondaryButton(stringResource(R.string.CallCustomer), Modifier.weight(1f)) {
                            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${job.customerPhone}")))
                        }
                        SecondaryButton(stringResource(R.string.OpenMap), Modifier.weight(1f)) {
                            vm.mapUrl()?.let { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(it))) }
                        }
                    }
                }
                // The note keeps its place even when empty, like the MAUI label.
                if (job.note.isNullOrEmpty()) Spacer(Modifier.height(0.dp)) else Text(job.note!!, style = TextStyles.Muted)

                if (job.partialReturn != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(Texts.byName("PartialReturnTitle"), style = TextStyles.SectionTitle)
                        Text(JobText.partialReturnLines(job), fontSize = 14.sp, color = Palette.DefaultText)
                        Text(Texts.byName("PartialRefundTitle"), fontSize = 14.sp, color = Palette.DefaultText)
                        Text(JobText.refund(job), fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Palette.DefaultText)
                    }
                }
                ReturnPhoto(job.returnPhoto)

                Text(stringResource(R.string.Products), style = TextStyles.SectionTitle)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    job.products.forEach { ProductRow(it) }
                }
            }
            // Buttons at the bottom, only those that fit the job's state.
            Column(
                Modifier.fillMaxWidth().background(Color.White).padding(start = 20.dp, top = 12.dp, end = 20.dp, bottom = 22.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (vm.showClaim) PrimaryButton(stringResource(R.string.ClaimDelivery), Modifier.fillMaxWidth()) { scope.launch { vm.claim(context) } }
                if (vm.showStart) PrimaryButton(stringResource(R.string.StartDelivery), Modifier.fillMaxWidth()) { scope.launch { vm.startDelivery(context) } }
                if (vm.showComplete) PrimaryButton(stringResource(R.string.MarkDelivered), Modifier.fillMaxWidth()) { scope.launch { vm.complete(context) } }
                if (vm.showPartialReturn) {
                    SecondaryButton(Texts.byName("PartialReturnTitle"), Modifier.fillMaxWidth()) { scope.launch { vm.partialReturn(context) } }
                }
                if (vm.showFailure) {
                    Box(
                        Modifier.fillMaxWidth().height(44.dp).clickable { scope.launch { vm.fail(context) } },
                        contentAlignment = Alignment.Center,
                    ) { Text(stringResource(R.string.CannotDeliver), color = Palette.Muted, fontSize = 14.sp) }
                }
            }
        }
        LoadingOverlay(vm.isLoading)
    }
}

/** The photo the courier attached to a return ("data:image/jpeg;base64,…"). */
@Composable
private fun ReturnPhoto(dataUrl: String?) {
    if (dataUrl.isNullOrBlank()) return
    val bitmap = remember(dataUrl) {
        runCatching {
            val bytes = Base64.decode(dataUrl.substringAfter(','), Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        }.getOrNull()
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(Texts.byName("ReturnPhotoTitle"), style = TextStyles.SectionTitle)
        if (bitmap != null) {
            Image(bitmap, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxWidth().height(240.dp))
        }
    }
}

/** A product: picture box, name, "x3", line total. */
@Composable
private fun ProductRow(product: DeliveryProduct) {
    Row(
        Modifier.fillMaxWidth().outlinedCard(radius = 15.dp).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(70.dp).filledCard(Palette.Surface, radius = 12.dp)) {
            AsyncImage(JobText.imageUrl(product.productImageUrl), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(product.productName, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Palette.DefaultText, maxLines = 2)
            Text(stringResource(R.string.Quantity, product.quantity), style = TextStyles.Muted)
        }
        Text(JobText.productTotal(product.totalPrice), fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Palette.DefaultText)
    }
}
