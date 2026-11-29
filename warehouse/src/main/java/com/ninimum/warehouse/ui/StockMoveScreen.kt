package com.ninimum.warehouse.ui

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ninimum.warehouse.Photos
import com.ninimum.warehouse.R
import com.ninimum.warehouse.Session
import com.ninimum.warehouse.Texts
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import uz.ninimum.shared.warehouse.BatchRow
import uz.ninimum.shared.warehouse.BinInfo
import uz.ninimum.shared.warehouse.WarehouseError

/** MAUI StockMoveViewModel: transfer (moved at once) or write-off (the owner approves it in web admin). */
class StockMoveViewModel(val isTransfer: Boolean) : WarehouseViewModel() {
    val reasonCodes = listOf("EXPIRED", "WAREHOUSE_DAMAGE", "DELIVERY_DAMAGE", "LOST", "SAMPLE", "INTERNAL", "OTHER")

    var source by mutableStateOf<BinInfo?>(null)
        private set
    val batches = mutableStateListOf<BatchRow>()
    var selected by mutableStateOf<BatchRow?>(null)
        private set
    var sourceInput by mutableStateOf("")
    var quantityInput by mutableStateOf("")
    var barcodeInput by mutableStateOf("")
    var scannedBarcode by mutableStateOf("")
        private set
    var overrideReason by mutableStateOf("")
    var destinationInput by mutableStateOf("")
    var comment by mutableStateOf("")
    var reasonIndex by mutableIntStateOf(-1)
    var photo by mutableStateOf<String?>(null)
        private set

    val needsProductScan get() = isTransfer && !selected?.barcode.isNullOrEmpty() && scannedBarcode.isEmpty()
    val noBarcode get() = isTransfer && selected != null && selected?.barcode.isNullOrBlank()
    fun reasonLabels() = reasonCodes.map { Texts.byName("WriteOff_$it") }

    suspend fun scanSource(context: Context) = run {
        val code = Dialogs.scan(context)
        if (!code.isNullOrBlank()) load(code)
    }

    suspend fun loadTyped() = run {
        if (sourceInput.isBlank()) throw WarehouseError("BARCODE_REQUIRED")
        load(sourceInput)
    }

    private suspend fun load(code: String) {
        val bin = warehouse.bin(code)
        source = bin
        selected = null
        scannedBarcode = ""
        batches.clear()
        batches += bin.batches.filter { it.available > 0 && it.countDocument == null }
        if (batches.isEmpty()) throw WarehouseError("INVENTORY_BIN_EMPTY")
        sourceInput = ""
    }

    fun select(batch: BatchRow) {
        selected = batch
        scannedBarcode = ""
        barcodeInput = ""
    }

    suspend fun scanProduct(context: Context) = run { acceptBarcode(Dialogs.scan(context)) }

    suspend fun confirmBarcode() = run { acceptBarcode(barcodeInput) }

    /** The server checks the code again; this gives instant feedback. */
    private fun acceptBarcode(code: String?) {
        val batch = selected
        if (code.isNullOrBlank() || batch == null) return
        if (code.trim() != batch.barcode?.trim()) throw WarehouseError("WAREHOUSE_BARCODE_MISMATCH")
        scannedBarcode = code.trim()
        barcodeInput = ""
    }

    suspend fun scanDestination(context: Context) = run {
        val code = Dialogs.scan(context)
        if (!code.isNullOrBlank()) destinationInput = code.trim().uppercase()
    }

    suspend fun takePhoto(context: Context) = run {
        Photos.take(context)?.let { photo = it }
    }

    /** Returns true when the document was sent. */
    suspend fun submit(): Boolean {
        var sent = false
        run {
            val bin = source
            val batch = selected
            if (bin == null || batch == null) throw WarehouseError("WAREHOUSE_INVALID_INPUT")
            val quantity = quantityInput.trim().takeIf { it.isNotEmpty() && it.all(Char::isDigit) }?.toIntOrNull()
            if (quantity == null || quantity < 1 || quantity > batch.available) throw WarehouseError("QUANTITY_INVALID")
            if (isTransfer) {
                if (needsProductScan) throw WarehouseError("BARCODE_REQUIRED")
                if (noBarcode && overrideReason.isBlank()) throw WarehouseError("REASON_REQUIRED")
                if (destinationInput.isBlank()) throw WarehouseError("BARCODE_REQUIRED")
                val destination = warehouse.bin(destinationInput)
                val proof = buildJsonObject {
                    put("source_code", bin.location.code)
                    put("scanned_barcode", scannedBarcode)
                    put("scan_override_reason", overrideReason.trim())
                    put("destination_code", destination.location.code)
                }
                val body = JsonObject(
                    proof + mapOf(
                        "kind" to JsonPrimitive("TRANSFER"),
                        "reason" to JsonPrimitive(comment.trim().ifBlank { Texts.byName("StockTransferReason") }),
                        "batch_id" to JsonPrimitive(batch.id),
                        "quantity" to JsonPrimitive(quantity),
                        "destination_id" to JsonPrimitive(destination.location.id),
                    ),
                )
                val id = warehouse.createDocument(body)
                warehouse.approveDocument(id, proof)
            } else {
                if (reasonIndex < 0) throw WarehouseError("REASON_REQUIRED")
                val label = reasonLabels()[reasonIndex]
                val text = if (comment.isBlank()) label else "$label: ${comment.trim()}"
                warehouse.createDocument(
                    buildJsonObject {
                        put("kind", "WRITEOFF")
                        put("reason", text)
                        put("reason_code", reasonCodes[reasonIndex])
                        put("batch_id", batch.id)
                        put("quantity", quantity)
                        put("photo_base64", photo)
                    },
                )
            }
            sent = true
        }
        return sent
    }
}

/** MAUI StockMovePage: 1 source bin, 2 batch, 3 quantity and details, then the red send button. */
@Composable
fun StockMoveScreen(transfer: Boolean, onBack: () -> Unit) {
    val vm: StockMoveViewModel = viewModel(key = "move-$transfer") { StockMoveViewModel(transfer) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val manual = Session.manualCodeAllowed

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.padding(start = 14.dp, top = 12.dp, end = 14.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                IconButton(R.drawable.back, stringResource(R.string.Back), onClick = onBack)
                Text(Texts.byName(if (transfer) "StockTransfer" else "StockWriteOff"), style = TextStyles.SectionTitle)
            }
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = 24.dp, top = 4.dp, end = 24.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (vm.hasError) ErrorBox(vm.errorMessage)
                // 1. Source bin
                Column(Modifier.fillMaxWidth().card(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(Texts.byName("StockSourceBin"), style = TextStyles.Field)
                    vm.source?.let {
                        Text(Texts.byName("StockBinFormat", it.location.code, it.batches.size), style = TextStyles.Body.copy(fontWeight = FontWeight.Bold))
                    }
                    PrimaryButton(Texts.byName("CountScanBin"), Modifier.fillMaxWidth()) { scope.launch { vm.scanSource(context) } }
                    if (manual) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            InputField(
                                value = vm.sourceInput,
                                onValueChange = { vm.sourceInput = it },
                                placeholder = Texts.byName("CountBinPlaceholder"),
                                imeAction = ImeAction.Go,
                                onImeAction = { scope.launch { vm.loadTyped() } },
                                modifier = Modifier.weight(1f).inputBox(),
                            )
                            SecondaryButton(stringResource(R.string.ConfirmCode)) { scope.launch { vm.loadTyped() } }
                        }
                    }
                }
                // 2. Batch
                if (vm.source != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        vm.batches.forEach { batch ->
                            val chosen = vm.selected?.id == batch.id
                            Column(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(Color.White)
                                    .border(if (chosen) 2.dp else 1.dp, if (chosen) Palette.Primary else Palette.Border, RoundedCornerShape(18.dp))
                                    .clickable { vm.select(batch) }
                                    .padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(batch.productName, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Palette.Text)
                                Text(
                                    Texts.byName("StockBatchFormat", batch.batchNumber?.takeIf { it.isNotBlank() } ?: "—", expiryText(batch.expiry), batch.available),
                                    style = TextStyles.Muted,
                                )
                            }
                        }
                    }
                }
                // 3. Quantity and details
                if (vm.selected != null) {
                    Column(Modifier.fillMaxWidth().card(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(Texts.byName("StockQuantity"), style = TextStyles.Field, modifier = Modifier.weight(1f))
                            InputField(
                                value = vm.quantityInput,
                                onValueChange = { vm.quantityInput = it },
                                keyboard = KeyboardType.Number,
                                centered = true,
                                modifier = Modifier.width(100.dp).inputBox(PaddingValues(horizontal = 8.dp, vertical = 6.dp)),
                            )
                        }
                        if (vm.needsProductScan) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                PrimaryButton(stringResource(R.string.ScanToCheck), Modifier.fillMaxWidth()) { scope.launch { vm.scanProduct(context) } }
                                if (manual) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                        InputField(vm.barcodeInput, { vm.barcodeInput = it }, Modifier.weight(1f).inputBox(), stringResource(R.string.BarcodePlaceholder))
                                        SecondaryButton(stringResource(R.string.ConfirmCode)) { scope.launch { vm.confirmBarcode() } }
                                    }
                                }
                            }
                        }
                        if (vm.scannedBarcode.isNotEmpty()) Text(stringResource(R.string.Checked), style = TextStyles.Body.copy(color = Palette.Success, fontWeight = FontWeight.Bold))
                        if (vm.noBarcode) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(stringResource(R.string.ManualCheckHint), style = TextStyles.Muted)
                                InputField(vm.overrideReason, { vm.overrideReason = it }, Modifier.fillMaxWidth().inputBox(), stringResource(R.string.ReasonPlaceholder), singleLine = false, minHeight = 60.dp, maxLength = 500)
                            }
                        }
                        if (vm.isTransfer) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(Texts.byName("StockDestinationBin"), style = TextStyles.Field)
                                SecondaryButton(Texts.byName("StockScanDestination"), Modifier.fillMaxWidth()) { scope.launch { vm.scanDestination(context) } }
                                if (manual) InputField(vm.destinationInput, { vm.destinationInput = it }, Modifier.fillMaxWidth().inputBox(), Texts.byName("CountBinPlaceholder"))
                                Text(vm.destinationInput, style = TextStyles.Body.copy(fontWeight = FontWeight.Bold))
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(Texts.byName("StockReasonType"), style = TextStyles.Field)
                                PickerBox(Texts.byName("StockReasonType"), vm.reasonLabels(), vm.reasonIndex, { vm.reasonIndex = it })
                                SecondaryButton(Texts.byName("StockTakePhoto"), Modifier.fillMaxWidth()) { scope.launch { vm.takePhoto(context) } }
                                if (vm.photo != null) Text(Texts.byName("StockPhotoAdded"), style = TextStyles.Body.copy(color = Palette.Success, fontWeight = FontWeight.Bold))
                            }
                        }
                        Text(Texts.byName("StockComment"), style = TextStyles.Field)
                        InputField(vm.comment, { vm.comment = it }, Modifier.fillMaxWidth().inputBox(), stringResource(R.string.ReasonPlaceholder), singleLine = false, minHeight = 60.dp, maxLength = 400)
                    }
                }
            }
            if (vm.selected != null) {
                Box(Modifier.fillMaxWidth().border(1.dp, Palette.Border).background(Color.White).padding(start = 24.dp, top = 14.dp, end = 24.dp, bottom = 20.dp)) {
                    PrimaryButton(Texts.byName(if (transfer) "StockTransferSubmit" else "StockWriteOffSubmit"), Modifier.fillMaxWidth(), enabled = !vm.isBusy) {
                        scope.launch {
                            if (vm.submit()) {
                                Dialogs.alert(Texts.byName("CountSubmittedTitle"), Texts.byName(if (transfer) "StockTransferDone" else "StockWriteOffDone"))
                                onBack()
                            }
                        }
                    }
                }
            }
        }
        LoadingOverlay(vm.isBusy)
    }
}
