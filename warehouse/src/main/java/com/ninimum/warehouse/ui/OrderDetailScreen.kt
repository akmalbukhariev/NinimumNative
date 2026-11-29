package com.ninimum.warehouse.ui

import android.content.Context
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ninimum.warehouse.HardwareScanner
import com.ninimum.warehouse.Messages
import com.ninimum.warehouse.R
import com.ninimum.warehouse.Session
import com.ninimum.warehouse.Texts
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import uz.ninimum.shared.warehouse.WarehouseError
import uz.ninimum.shared.warehouse.WarehouseOrder
import uz.ninimum.shared.warehouse.WarehouseOrderItem

/** What the worker typed or scanned on one product line (kept while the order reloads, like the MAUI row view models). */
class ItemInput {
    var barcode by mutableStateOf("")
    var reason by mutableStateOf("")
    var showCodeInput by mutableStateOf(false)

    /** TZ v13 item 11: scans after the line is complete ("5/4" in red); the server never counts them. */
    var extra by mutableIntStateOf(0)
}

/** MAUI OrderDetailViewModel: packing (or receiving a return) of one order. */
class OrderDetailViewModel(private val id: Long) : WarehouseViewModel() {
    var order by mutableStateOf<WarehouseOrder?>(null)
        private set
    val inputs = mutableStateMapOf<Long, ItemInput>()
    private val refreshing = Mutex()

    fun input(item: WarehouseOrderItem): ItemInput = inputs.getOrPut(item.id) { ItemInput() }

    val isReturn get() = order?.let { it.partialReturnStatus != null || it.orderStatus == "RETURNING" || it.orderStatus == "RETURNED" } == true
    val status get() = order?.status ?: "WAITING"
    val available get() = isReturn || order?.let { it.payment == "PAID" && it.orderStatus in setOf("CONFIRMED", "PREPARING", "READY") } == true
    private val owned get() = order?.worker == Session.workerCode.value
    val unavailable get() = order != null && !available
    val otherWorker get() = order != null && !owned && status in setOf("PICKING", "BLOCKED", "RETURN_CHECKING")
    val canStart get() = available && status in setOf("WAITING", "RETURN_WAITING")
    val canCheck get() = available && owned && status in setOf("PICKING", "RETURN_CHECKING")
    val canResume get() = available && owned && status == "BLOCKED"
    val isReady get() = available && status == "READY"
    val showActions get() = canStart || canCheck || canResume
    val canReportProblem get() = canCheck && !isReturn
    val hasNote get() = !isReturn && !order?.note.isNullOrBlank()
    val isReturnReceived get() = order?.orderStatus == "RETURNED" || order?.partialReturnStatus == "RECEIVED"
    val checkedPieces get() = order?.items?.sumOf { it.checked } ?: 0
    val requiredPieces get() = order?.items?.sumOf { it.required } ?: 0
    val progress get() = if (requiredPieces > 0) checkedPieces.toFloat() / requiredPieces else 0f
    private val allChecked get() = order?.items?.let { items -> items.isNotEmpty() && items.all { it.checked == it.required } } == true

    fun isChecked(item: WarehouseOrderItem) = item.checked == item.required
    fun canCheckMore(item: WarehouseOrderItem) = canCheck && !isChecked(item)

    suspend fun refresh(showErrors: Boolean = false) = refreshing.withLock {
        run(showErrors) { apply(warehouse.order(id)) }
    }

    suspend fun start() = run { apply(warehouse.action(id, if (isReturn) "return-claim" else "claim")) }

    suspend fun resume() = run { apply(warehouse.action(id, "resume")) }

    /** "Qadoqlandi — tayyor" (or "receive the return"): every line counted, no extra scans, then asked once. */
    suspend fun finish() = run {
        if (!canCheck) throw WarehouseError("WAREHOUSE_INVALID_STATE")
        if (!allChecked) throw WarehouseError("WAREHOUSE_INCOMPLETE")
        if (inputs.values.any { it.extra > 0 }) throw WarehouseError("WAREHOUSE_EXTRA_SCAN")
        val confirmed = if (isReturn) {
            Dialogs.confirm(Texts.byName("ReturnQuestion"), Texts.byName("ReturnConfirmation"), Texts[R.string.Ok], Texts[R.string.Cancel])
        } else {
            Dialogs.confirm(Texts[R.string.ReadyQuestion], Texts[R.string.ReadyConfirmation], Texts[R.string.YesReady], Texts[R.string.Cancel])
        }
        if (confirmed) apply(warehouse.action(id, if (isReturn) "return-receive" else "ready"))
    }

    suspend fun reportProblem() = run {
        val reason = Dialogs.prompt(Texts[R.string.Problem], Texts[R.string.ProblemPrompt], Texts[R.string.Ok], Texts[R.string.Cancel], 500)
            ?: return@run
        if (reason.isBlank()) throw WarehouseError("REASON_REQUIRED")
        apply(warehouse.action(id, "problem", buildJsonObject { put("reason", reason.trim()) }))
    }

    /** The built-in scanner: the code picks the matching line (or the only line still waiting) and counts one piece. */
    suspend fun scanned(context: Context, code: String) {
        // Scans count only after the order is started; say so instead of the "status changed" message.
        if (canStart || canResume) return run { throw WarehouseError("SCAN_START_FIRST") }
        val items = order?.items.orEmpty()
        val waiting = items.filter { !it.barcode.isNullOrBlank() && canCheckMore(it) }
        var item = waiting.firstOrNull { it.barcode!!.trim().equals(code, ignoreCase = true) }
        // A product already fully counted was scanned again: shown as over the order, nothing goes to the server.
        // Checked before the "only one line left" rule, so a 5th banana never counts as a strawberry.
        val full = if (item == null) items.firstOrNull { !it.barcode.isNullOrBlank() && isChecked(it) && it.barcode!!.trim().equals(code, ignoreCase = true) } else null
        if (full != null && canCheck) {
            input(full).extra++
            vibrate(context, 400)
            return
        }
        if (item == null && waiting.size == 1) item = waiting[0]
        if (item == null) {
            val reason = when {
                !canCheck -> "WAREHOUSE_INVALID_STATE"
                items.any { it.barcode.isNullOrBlank() && canCheckMore(it) } -> "SCAN_PRODUCT_NO_BARCODE"
                waiting.isEmpty() -> "WAREHOUSE_TOO_MANY"
                else -> "BARCODE_NOT_IN_ORDER"
            }
            return run { throw WarehouseError(reason) }
        }
        input(item).barcode = code
        check(item)
    }

    /** A scan adds one piece; a product without a barcode is confirmed in full with a reason. */
    suspend fun check(item: WarehouseOrderItem) = run {
        if (!canCheck || !canCheckMore(item)) throw WarehouseError("WAREHOUSE_INVALID_STATE")
        val line = order!!.items.first { it.id == item.id }
        val hasBarcode = !item.barcode.isNullOrBlank()
        val quantity = if (hasBarcode) line.checked + 1 else line.required
        if (quantity > line.required) throw WarehouseError("WAREHOUSE_TOO_MANY")
        val input = input(item)
        val barcode = if (hasBarcode) input.barcode.trim() else ""
        if (hasBarcode && barcode.isBlank()) throw WarehouseError("BARCODE_REQUIRED")
        if (!hasBarcode && input.reason.isBlank()) throw WarehouseError("REASON_REQUIRED")
        val body = buildJsonObject {
            put("product_id", item.id)
            put("quantity", quantity)
            put("barcode", barcode)
            put("reason", input.reason.trim())
        }
        apply(warehouse.action(id, if (isReturn) "return-check" else "check", body))
        input.barcode = ""
        input.showCodeInput = false
    }

    fun undoExtra(item: WarehouseOrderItem) {
        val input = input(item)
        if (input.extra > 0) input.extra--
    }

    /** TZ v12 B6: shelf, batch and expiry the server reserved, so the picker takes the same batch. */
    fun picks(item: WarehouseOrderItem): String = order?.picks.orEmpty()
        .filter { it.productId == item.id && it.held > 0 }
        .joinToString("\n") {
            Texts[R.string.PickLine, it.location.orEmpty(), it.batch?.takeIf { b -> b.isNotBlank() } ?: "—", it.expiry ?: "—", it.held]
        }

    private fun apply(next: WarehouseOrder) {
        order = next
    }

    fun scanInBackground(context: Context, code: String) {
        viewModelScope.launch { scanned(context, code) }
    }
}

/** MAUI product image path rules: relative upload paths get the server address. */
fun productImageUrl(path: String?): String? {
    if (path.isNullOrBlank()) return null
    val trimmed = path.trim()
    if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
        val uri = android.net.Uri.parse(trimmed)
        val host = uri.host.orEmpty()
        val local = host == "localhost" || host.startsWith("127.") || host.startsWith("192.168.") || host.startsWith("10.")
        val wrongPort = host == "ninimum.uz" && uri.port != -1 && uri.port != 443
        // Stored uploads may keep a development address or the backend's inner port.
        return if (uri.path.orEmpty().startsWith("/uploads/") && (local || wrongPort)) "https://ninimum.uz" + uri.encodedPath + (uri.encodedQuery?.let { "?$it" } ?: "") else trimmed
    }
    var relative = trimmed.trimStart('/')
    if (relative.startsWith("products/", true) || relative.startsWith("reviews/", true)) relative = "uploads/$relative"
    else if (!relative.contains('/')) relative = "uploads/products/$relative"
    return "https://ninimum.uz/$relative"
}

/** MAUI OrderDetailPage. */
@Composable
fun OrderDetailScreen(id: Long, onBack: () -> Unit) {
    val vm: OrderDetailViewModel = viewModel(key = "order-$id") { OrderDetailViewModel(id) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    // Fresh data when the page opens and when the app comes back; the PDA scan button counts while it is open.
    LaunchedEffect(lifecycle) { lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { vm.refresh() } }
    DisposableEffect(Unit) {
        val stop = HardwareScanner.listen { vm.scanInBackground(context, it) }
        onDispose { stop() }
    }
    val order = vm.order

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.padding(start = 14.dp, top = 12.dp, end = 14.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                IconButton(R.drawable.back, stringResource(R.string.Back), onClick = onBack)
                Text(stringResource(R.string.Order), style = TextStyles.SectionTitle, modifier = Modifier.weight(1f))
                IconButton(R.drawable.refresh, stringResource(R.string.Refresh), enabled = !vm.isBusy) { scope.launch { vm.refresh(showErrors = true) } }
            }
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = 24.dp, top = 4.dp, end = 24.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                if (vm.hasError) ErrorBox(vm.errorMessage)
                if (order != null) {
                    Column(Modifier.fillMaxWidth().card(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text("#%06d".format(order.id) + order.taxiMark, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Palette.Text)
                        StatusBadge(vm.status, Messages.status(vm.status))
                        Text(stringResource(R.string.ProgressFormat, vm.checkedPieces, vm.requiredPieces), style = TextStyles.Field)
                        LinearProgressIndicator(
                            progress = { vm.progress },
                            modifier = Modifier.fillMaxWidth(),
                            color = Palette.Success,
                            trackColor = Palette.Surface,
                            gapSize = 0.dp,
                            drawStopIndicator = {},
                        )
                    }
                }
                if (vm.unavailable) {
                    Box(Modifier.fillMaxWidth().filled(Palette.WarningSoft, 12.dp).padding(14.dp)) {
                        Text(stringResource(R.string.OrderUnavailable), style = TextStyles.Body.copy(color = Palette.Warning))
                    }
                }
                if (vm.otherWorker) Text(stringResource(R.string.OtherWorker), style = TextStyles.Muted)
                if (vm.hasNote) {
                    Column(Modifier.fillMaxWidth().filled(Palette.WarningSoft, 14.dp).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.Problem), style = TextStyles.Body.copy(color = Palette.Warning, fontWeight = FontWeight.Bold))
                        Text(order?.note.orEmpty(), style = TextStyles.Body.copy(color = Palette.Warning))
                        Text(stringResource(R.string.ProblemHint), style = TextStyles.Muted)
                    }
                }
                if (vm.isReturnReceived) {
                    Box(Modifier.fillMaxWidth().filled(Palette.SuccessSoft, 14.dp).padding(18.dp)) {
                        Text(Texts.byName("ReturnReceivedMessage"), style = TextStyles.Body.copy(color = Palette.Success, fontWeight = FontWeight.Bold))
                    }
                }
                if (order != null) Text(stringResource(R.string.ItemsTitle), style = TextStyles.SectionTitle)
                if (vm.isReturn && !order?.returnReason.isNullOrBlank()) Text(order?.returnReason.orEmpty(), style = TextStyles.Muted)
                if (vm.isReturn) ReturnPhoto(order?.returnPhoto)
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    order?.items?.forEach { item -> ItemCard(vm, item) }
                }
                if (vm.isReady) {
                    Box(Modifier.fillMaxWidth().filled(Palette.SuccessSoft, 14.dp).padding(18.dp)) {
                        Text(stringResource(R.string.ReadyMessage), style = TextStyles.Body.copy(color = Palette.Success, fontWeight = FontWeight.Bold))
                    }
                }
            }
            if (vm.showActions) ActionBar(vm)
        }
        ScanCatcher()
        LoadingOverlay(vm.isBusy)
    }
}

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
        if (bitmap != null) Image(bitmap, null, Modifier.fillMaxWidth().height(240.dp), contentScale = ContentScale.Fit)
    }
}

/** One product line: picture, name, state, "2/3" (red when over), extra scans, place, batches, and the check controls. */
@Composable
private fun ItemCard(vm: OrderDetailViewModel, item: WarehouseOrderItem) {
    val scope = rememberCoroutineScope()
    val input = vm.input(item)
    val hasBarcode = !item.barcode.isNullOrBlank()
    Column(Modifier.fillMaxWidth().card(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ProductImage(productImageUrl(item.imageUrl), Modifier.size(72.dp).filled(Palette.Surface, 12.dp).padding(6.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(item.name, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Palette.Text)
                Text(stringResource(if (vm.isChecked(item)) R.string.Checked else R.string.ToCheck), style = TextStyles.Muted)
            }
            Box(Modifier.filled(Palette.Surface, 10.dp).padding(horizontal = 10.dp, vertical = 8.dp)) {
                Text(
                    stringResource(R.string.ProductProgressFormat, item.checked + input.extra, item.required),
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = if (input.extra > 0) Palette.Over else Palette.Text,
                )
            }
        }
        if (input.extra > 0) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(Texts.byName("ExtraScanText", input.extra), color = Palette.Over, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                SecondaryButton(Texts.byName("UndoExtraScan"), Modifier.fillMaxWidth()) { vm.undoExtra(item) }
            }
        }
        if (!item.storageLocation.isNullOrBlank()) {
            Text(stringResource(R.string.StorageLocationLine, item.storageLocation!!), fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Palette.Text)
        }
        val picks = vm.picks(item)
        if (picks.isNotEmpty()) Text(picks, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Palette.Text)
        if (vm.canCheckMore(item)) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                BottomLine()
                if (hasBarcode) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(stringResource(R.string.QuantityHelp), style = TextStyles.Muted)
                        // The camera button stays hidden while the PDA scanner is used (as in the MAUI app).
                        if (Session.manualCodeAllowed) {
                            LinkButton(stringResource(R.string.EnterCodeInstead), Modifier.fillMaxWidth()) { input.showCodeInput = !input.showCodeInput }
                        }
                        if (input.showCodeInput) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                InputField(
                                    value = input.barcode,
                                    onValueChange = { input.barcode = it },
                                    placeholder = stringResource(R.string.BarcodePlaceholder),
                                    imeAction = ImeAction.Go,
                                    onImeAction = { scope.launch { vm.check(item) } },
                                    modifier = Modifier.fillMaxWidth().inputBox(),
                                )
                                SecondaryButton(stringResource(R.string.ConfirmCode), Modifier.fillMaxWidth()) { scope.launch { vm.check(item) } }
                            }
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(stringResource(R.string.ManualCheckHint), style = TextStyles.Muted)
                        Text(stringResource(R.string.Reason), style = TextStyles.Field)
                        InputField(
                            value = input.reason,
                            onValueChange = { input.reason = it },
                            placeholder = stringResource(R.string.ReasonPlaceholder),
                            singleLine = false,
                            minHeight = 84.dp,
                            maxLength = 500,
                            modifier = Modifier.fillMaxWidth().inputBox(),
                        )
                        SecondaryButton(stringResource(R.string.ConfirmManually), Modifier.fillMaxWidth()) { scope.launch { vm.check(item) } }
                    }
                }
            }
        }
    }
}

/** Bottom bar: start / (hint, finish, report a problem) / resume. */
@Composable
private fun ActionBar(vm: OrderDetailViewModel) {
    val scope = rememberCoroutineScope()
    Column(
        Modifier.fillMaxWidth().border(1.dp, Palette.Border).background(Color.White).padding(start = 24.dp, top = 14.dp, end = 24.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (vm.canStart) {
            PrimaryButton(if (vm.isReturn) Texts.byName("ReturnStart") else stringResource(R.string.StartPreparing), Modifier.fillMaxWidth()) {
                scope.launch { vm.start() }
            }
        }
        if (vm.canCheck) {
            Text(if (vm.isReturn) Texts.byName("ReturnHint") else stringResource(R.string.PackingHint), style = TextStyles.Muted)
            PrimaryButton(if (vm.isReturn) Texts.byName("ReturnReceive") else stringResource(R.string.PackedReady), Modifier.fillMaxWidth()) {
                scope.launch { vm.finish() }
            }
            if (vm.canReportProblem) LinkButton(stringResource(R.string.ReportProblem), Modifier.fillMaxWidth()) { scope.launch { vm.reportProblem() } }
        }
        if (vm.canResume) PrimaryButton(stringResource(R.string.Resume), Modifier.fillMaxWidth()) { scope.launch { vm.resume() } }
    }
}
