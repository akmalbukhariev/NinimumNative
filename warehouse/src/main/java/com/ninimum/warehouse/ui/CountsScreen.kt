package com.ninimum.warehouse.ui

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ninimum.warehouse.R
import com.ninimum.warehouse.Session
import com.ninimum.warehouse.Texts
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import uz.ninimum.shared.warehouse.CountDocument
import uz.ninimum.shared.warehouse.CountLine
import uz.ninimum.shared.warehouse.WarehouseError
import java.text.SimpleDateFormat
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** "dd.MM.yyyy" from epoch milliseconds or a date text; "—" otherwise (MAUI CountLine.ExpiryText). */
fun expiryText(value: JsonElement?): String {
    val primitive = value as? JsonPrimitive ?: return "—"
    primitive.longOrNull?.let { ms ->
        return SimpleDateFormat("dd.MM.yyyy", Locale.US).apply { timeZone = TimeZone.getDefault() }.format(Date(ms))
    }
    val text = primitive.content
    return runCatching { java.time.LocalDate.parse(text.take(10)).format(DateTimeFormatter.ofPattern("dd.MM.yyyy")) }.getOrDefault("—")
}

/** MAUI CountsViewModel: inventory switched on?, open counts, starting a new one. */
class CountsViewModel : WarehouseViewModel() {
    val counts = mutableStateListOf<CountDocument>()
    var enabled by mutableStateOf(true)
        private set
    var isRefreshing by mutableStateOf(false)
    var showCodeInput by mutableStateOf(false)
    var binInput by mutableStateOf("")

    suspend fun refresh(showErrors: Boolean = false) {
        run(showErrors) {
            enabled = warehouse.inventoryStatus().enabled
            counts.clear()
            if (enabled) counts += warehouse.openCounts().items
        }
        isRefreshing = false
    }

    /** A new count locks the bin until the owner approves it in web admin. Returns (document id, bin) to open. */
    private suspend fun start(code: String): Pair<Long, String> {
        val bin = code.trim()
        val id = warehouse.startCount(bin, Texts.byName("CountDefaultReason"))
        binInput = ""
        showCodeInput = false
        return id to bin.uppercase()
    }

    suspend fun scanBin(context: Context, open: (Long, String) -> Unit) = run {
        val code = Dialogs.scan(context)
        if (!code.isNullOrBlank()) start(code).let { (id, bin) -> open(id, bin) }
    }

    suspend fun startTyped(open: (Long, String) -> Unit) = run {
        if (binInput.isBlank()) throw WarehouseError("BARCODE_REQUIRED")
        start(binInput).let { (id, bin) -> open(id, bin) }
    }
}

/** "INV-12" card details: who started it and when (dd.MM.yyyy HH:mm, Tashkent). */
private fun details(document: CountDocument): String {
    val time = document.createdAt?.let { iso ->
        runCatching {
            OffsetDateTime.parse(if (iso.endsWith("Z") || iso.contains('+')) iso else iso + "Z")
                .atZoneSameInstant(ZoneId.systemDefault())
                .format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm"))
        }.getOrNull()
    }
    return listOfNotNull(document.createdBy?.takeIf { it.isNotBlank() }, time).joinToString(" · ")
}

/** MAUI CountsPage ("Inventar"). */
@Composable
fun CountsScreen(openCount: (Long, String) -> Unit, openMove: (Boolean) -> Unit) {
    val vm: CountsViewModel = viewModel()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        Session.refreshRules()
        if (!Session.manualCodeAllowed) vm.showCodeInput = false
        vm.refresh()
    }

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(start = 24.dp, top = 24.dp, end = 24.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Text(Texts.byName("Counts"), style = TextStyles.PageTitle, modifier = Modifier.weight(1f))
                IconButton(R.drawable.refresh, stringResource(R.string.Refresh), enabled = !vm.isBusy) { scope.launch { vm.refresh(showErrors = true) } }
            }
            Text(Texts.byName("CountsSubtitle"), style = TextStyles.Muted)
        }
        Column(Modifier.padding(start = 24.dp, end = 24.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (vm.hasError) ErrorBox(vm.errorMessage)
            if (!vm.enabled) {
                Box(Modifier.fillMaxWidth().filled(Palette.WarningSoft, 14.dp).padding(16.dp)) {
                    Text(Texts.byName("InventoryDisabled"), style = TextStyles.Body.copy(color = Palette.Warning))
                }
            }
            if (vm.enabled) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SecondaryButton(Texts.byName("StockTransfer"), Modifier.weight(1f)) { openMove(true) }
                    SecondaryButton(Texts.byName("StockWriteOff"), Modifier.weight(1f)) { openMove(false) }
                }
                Column(Modifier.fillMaxWidth().card(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(Texts.byName("CountStart"), style = TextStyles.SectionTitle)
                    Text(Texts.byName("CountStartHint"), style = TextStyles.Muted)
                    PrimaryButton(Texts.byName("CountScanBin"), Modifier.fillMaxWidth(), enabled = !vm.isBusy) {
                        scope.launch { vm.scanBin(context, openCount) }
                    }
                    if (Session.manualCodeAllowed) {
                        LinkButton(stringResource(R.string.EnterCodeInstead), Modifier.fillMaxWidth()) { vm.showCodeInput = !vm.showCodeInput }
                    }
                    if (vm.showCodeInput) {
                        InputField(
                            value = vm.binInput,
                            onValueChange = { vm.binInput = it },
                            placeholder = Texts.byName("CountBinPlaceholder"),
                            imeAction = ImeAction.Go,
                            onImeAction = { scope.launch { vm.startTyped(openCount) } },
                            modifier = Modifier.fillMaxWidth().inputBox(),
                        )
                        SecondaryButton(stringResource(R.string.ConfirmCode), Modifier.fillMaxWidth()) { scope.launch { vm.startTyped(openCount) } }
                    }
                }
            }
        }
        if (vm.enabled) {
            PullToRefreshBox(
                isRefreshing = vm.isRefreshing,
                onRefresh = { vm.isRefreshing = true; scope.launch { vm.refresh(showErrors = true) } },
                modifier = Modifier.weight(1f),
            ) {
                LazyColumn(Modifier.fillMaxSize()) {
                    item { Text(Texts.byName("CountsOpen"), style = TextStyles.SectionTitle, modifier = Modifier.padding(start = 24.dp, top = 4.dp, end = 24.dp, bottom = 12.dp)) }
                    if (vm.counts.isEmpty() && !vm.isBusy) item { Text(Texts.byName("CountsEmpty"), style = TextStyles.Muted, modifier = Modifier.padding(horizontal = 24.dp)) }
                    items(vm.counts, key = { it.id }) { document ->
                        Column(Modifier.padding(start = 24.dp, end = 24.dp, bottom = 14.dp).fillMaxWidth().card(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("INV-${document.id}", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Palette.Text, modifier = Modifier.weight(1f))
                                Box(Modifier.filled(Palette.PrimarySoft, 10.dp).padding(horizontal = 10.dp, vertical = 6.dp)) {
                                    Text(document.locationCode ?: "—", style = TextStyles.Badge.copy(color = Palette.Primary))
                                }
                            }
                            Text(details(document), style = TextStyles.Muted)
                            SecondaryButton(Texts.byName("CountOpen"), Modifier.fillMaxWidth()) { openCount(document.id, document.locationCode ?: "—") }
                        }
                    }
                }
            }
        } else {
            Box(Modifier.weight(1f))
        }
        BottomLine()
    }
}

/** One batch of a blind count: the typed quantity and the product scan. */
class CountLineInput(val line: CountLine) {
    var quantity by mutableStateOf("")
    var barcode by mutableStateOf("")
    var scanned by mutableStateOf("")
    var showCodeInput by mutableStateOf(false)
    val hasBarcode get() = !line.barcode.isNullOrBlank()
    val needsScan get() = hasBarcode && scanned.isEmpty()

    /** The server checks the code again; checking here gives instant feedback. */
    fun accept(code: String?) {
        if (code.isNullOrBlank()) return
        if (code.trim() != line.barcode?.trim()) throw WarehouseError("WAREHOUSE_BARCODE_MISMATCH")
        scanned = code.trim()
        barcode = ""
        showCodeInput = false
    }
}

/** MAUI CountDetailViewModel: blind count of one bin, sent for the owner's approval. */
class CountDetailViewModel(private val id: Long, bin: String) : WarehouseViewModel() {
    val title = "INV-$id · $bin"
    val lines = mutableStateListOf<CountLineInput>()
    var loaded by mutableStateOf(false)
        private set
    var varianceRequired by mutableStateOf(false)
        private set
    var varianceReason by mutableStateOf("")
    var overrideReason by mutableStateOf("")
    val hasNoBarcodeLines get() = lines.any { !it.hasBarcode }

    /** Loaded once: a refresh would clear the quantities the worker typed. */
    suspend fun load() {
        if (loaded) return
        run {
            val detail = warehouse.count(id)
            if (detail.status != "DRAFT") throw WarehouseError("WAREHOUSE_INVALID_STATE")
            lines.clear()
            lines += detail.payload.lines.map { CountLineInput(it) }
            loaded = true
        }
    }

    suspend fun scanLine(context: Context, line: CountLineInput) = acceptOrShow { line.accept(Dialogs.scan(context)) }

    suspend fun confirmCode(line: CountLineInput) = acceptOrShow { line.accept(line.barcode) }

    private suspend fun acceptOrShow(block: suspend () -> Unit) {
        try {
            block()
        } catch (e: WarehouseError) {
            Dialogs.alert(Texts[R.string.Attention], com.ninimum.warehouse.Messages.error(e.code))
        }
    }

    /** Returns true when the count was sent. */
    suspend fun submit(): Boolean {
        var sent = false
        run {
            val counts = lines.map { line ->
                val quantity = line.quantity.trim().takeIf { it.isNotEmpty() && it.all(Char::isDigit) }?.toIntOrNull()
                    ?: throw WarehouseError("QUANTITY_INVALID")
                if (line.needsScan) throw WarehouseError("BARCODE_REQUIRED")
                buildJsonObject {
                    put("batch_id", line.line.batchId)
                    put("quantity", quantity)
                    put("scanned_barcode", line.scanned)
                }
            }
            if (hasNoBarcodeLines && overrideReason.isBlank()) throw WarehouseError("REASON_REQUIRED")
            try {
                warehouse.submitCount(id, counts, varianceReason.trim(), overrideReason.trim())
            } catch (e: WarehouseError) {
                if (e.code == "INVENTORY_VARIANCE_REASON_REQUIRED") varianceRequired = true
                throw e
            }
            sent = true
        }
        return sent
    }
}

/** MAUI CountDetailPage. */
@Composable
fun CountDetailScreen(id: Long, bin: String, onBack: () -> Unit) {
    val vm: CountDetailViewModel = viewModel(key = "count-$id") { CountDetailViewModel(id, bin) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { vm.load() }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.padding(start = 14.dp, top = 12.dp, end = 14.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                IconButton(R.drawable.back, stringResource(R.string.Back), onClick = onBack)
                Text(vm.title, style = TextStyles.SectionTitle)
            }
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = 24.dp, top = 4.dp, end = 24.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (vm.hasError) ErrorBox(vm.errorMessage)
                if (vm.loaded) Text(Texts.byName("CountHint"), style = TextStyles.Muted)
                vm.lines.forEach { line -> CountLineCard(vm, line, context) }
                if (vm.hasNoBarcodeLines) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(Texts.byName("CountNoBarcodeReason"), style = TextStyles.Field)
                        InputField(vm.overrideReason, { vm.overrideReason = it }, Modifier.fillMaxWidth().inputBox(), stringResource(R.string.ReasonPlaceholder), singleLine = false, minHeight = 72.dp, maxLength = 500)
                    }
                }
                if (vm.varianceRequired) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(Texts.byName("CountVarianceReason"), style = TextStyles.Field.copy(color = Palette.Warning))
                        InputField(vm.varianceReason, { vm.varianceReason = it }, Modifier.fillMaxWidth().inputBox(), stringResource(R.string.ReasonPlaceholder), singleLine = false, minHeight = 84.dp, maxLength = 500)
                    }
                }
            }
            if (vm.loaded) {
                Box(Modifier.fillMaxWidth().border(1.dp, Palette.Border).background(Color.White).padding(start = 24.dp, top = 14.dp, end = 24.dp, bottom = 20.dp)) {
                    PrimaryButton(Texts.byName("CountSubmit"), Modifier.fillMaxWidth(), enabled = !vm.isBusy) {
                        scope.launch {
                            if (vm.submit()) {
                                Dialogs.alert(Texts.byName("CountSubmittedTitle"), Texts.byName("CountSubmitted"))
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

@Composable
private fun CountLineCard(vm: CountDetailViewModel, line: CountLineInput, context: Context) {
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxWidth().card(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(line.line.productName, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Palette.Text)
        Text(
            Texts.byName("CountBatchFormat", line.line.batchNumber?.takeIf { it.isNotBlank() } ?: "—", expiryText(line.line.expiry)),
            style = TextStyles.Muted,
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.CheckedQuantity), style = TextStyles.Field, modifier = Modifier.weight(1f))
            InputField(
                value = line.quantity,
                onValueChange = { line.quantity = it },
                keyboard = KeyboardType.Number,
                imeAction = ImeAction.Done,
                centered = true,
                modifier = Modifier.width(100.dp).inputBox(PaddingValues(horizontal = 8.dp, vertical = 6.dp)),
            )
        }
        if (line.needsScan) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                PrimaryButton(stringResource(R.string.ScanToCheck), Modifier.fillMaxWidth()) { scope.launch { vm.scanLine(context, line) } }
                if (Session.manualCodeAllowed) LinkButton(stringResource(R.string.EnterCodeInstead), Modifier.fillMaxWidth()) { line.showCodeInput = !line.showCodeInput }
                if (line.showCodeInput) {
                    InputField(
                        value = line.barcode,
                        onValueChange = { line.barcode = it },
                        placeholder = stringResource(R.string.BarcodePlaceholder),
                        imeAction = ImeAction.Go,
                        onImeAction = { scope.launch { vm.confirmCode(line) } },
                        modifier = Modifier.fillMaxWidth().inputBox(),
                    )
                    SecondaryButton(stringResource(R.string.ConfirmCode), Modifier.fillMaxWidth()) { scope.launch { vm.confirmCode(line) } }
                }
            }
        }
        if (line.scanned.isNotEmpty()) Text(stringResource(R.string.Checked), style = TextStyles.Body.copy(color = Palette.Success, fontWeight = FontWeight.Bold))
        if (!line.hasBarcode) Text(stringResource(R.string.NoBarcode), style = TextStyles.Muted)
    }
}
