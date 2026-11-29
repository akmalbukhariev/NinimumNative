package com.ninimum.delivery.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.ninimum.delivery.R
import com.ninimum.delivery.Texts
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import uz.ninimum.shared.delivery.DeliveryProduct
import uz.ninimum.shared.delivery.ReturnQuantity

/**
 * Popups that code can wait for, like the MAUI DisplayAlert / DisplayActionSheet / modal page:
 * `if (!Dialogs.confirm(...)) return`. Shown one at a time by [DialogHost].
 */
object Dialogs {
    sealed class Request
    class Alert(val title: String, val message: String, val ok: String, val answer: CompletableDeferred<Unit>) : Request()
    class Confirm(val title: String, val message: String, val accept: String, val cancel: String, val answer: CompletableDeferred<Boolean>) : Request()
    class Sheet(val title: String, val cancel: String, val options: List<String>, val answer: CompletableDeferred<String?>) : Request()
    class PartialReturn(val products: List<DeliveryProduct>, val answer: CompletableDeferred<List<ReturnQuantity>?>) : Request()

    internal var current by mutableStateOf<Request?>(null)
    private val oneAtATime = Mutex()

    private suspend fun <T> show(request: Request, answer: CompletableDeferred<T>): T = oneAtATime.withLock {
        current = request
        try {
            answer.await()
        } finally {
            current = null
        }
    }

    /** One message with "Tushunarli". */
    suspend fun alert(title: String, message: String) {
        val answer = CompletableDeferred<Unit>()
        show(Alert(title, message, Texts[R.string.OK], answer), answer)
    }

    /** A question with two buttons; true for [accept]. */
    suspend fun confirm(title: String, message: String, accept: String, cancel: String): Boolean {
        val answer = CompletableDeferred<Boolean>()
        return show(Confirm(title, message, accept, cancel, answer), answer)
    }

    /** A list to choose from; null when closed with [cancel]. */
    suspend fun actionSheet(title: String, cancel: String, options: List<String>): String? {
        val answer = CompletableDeferred<String?>()
        return show(Sheet(title, cancel, options, answer), answer)
    }

    /** "Qisman qaytarish": returned pieces per product; null when closed. */
    suspend fun partialReturn(products: List<DeliveryProduct>): List<ReturnQuantity>? {
        val answer = CompletableDeferred<List<ReturnQuantity>?>()
        return show(PartialReturn(products, answer), answer)
    }
}

/** Draws the popup that is waiting, if any. Placed once over the whole app. */
@Composable
fun DialogHost() {
    when (val request = Dialogs.current) {
        is Dialogs.Alert -> AlertDialog(
            onDismissRequest = { request.answer.complete(Unit) },
            containerColor = Color.White,
            title = { Text(request.title, fontWeight = FontWeight.Bold) },
            text = { Text(request.message) },
            confirmButton = {
                TextButton(onClick = { request.answer.complete(Unit) }) { Text(request.ok, color = Palette.Primary) }
            },
        )
        is Dialogs.Confirm -> AlertDialog(
            onDismissRequest = { request.answer.complete(false) },
            containerColor = Color.White,
            title = { Text(request.title, fontWeight = FontWeight.Bold) },
            text = { Text(request.message) },
            confirmButton = {
                TextButton(onClick = { request.answer.complete(true) }) { Text(request.accept, color = Palette.Primary) }
            },
            dismissButton = {
                TextButton(onClick = { request.answer.complete(false) }) { Text(request.cancel, color = Palette.Muted) }
            },
        )
        is Dialogs.Sheet -> AlertDialog(
            onDismissRequest = { request.answer.complete(null) },
            containerColor = Color.White,
            title = { Text(request.title, fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    request.options.forEach { option ->
                        Text(
                            option,
                            fontSize = 16.sp,
                            color = Palette.Text,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { request.answer.complete(option) }
                                .padding(vertical = 14.dp),
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { request.answer.complete(null) }) { Text(request.cancel, color = Palette.Muted) }
            },
        )
        is Dialogs.PartialReturn -> PartialReturnPage(request)
        null -> Unit
    }
}

/**
 * MAUI PartialReturnPage (a full-screen page): each product with how many were brought, a number box for the
 * returned pieces, "Davom etish" and "Yopish". At least one piece must come back, and not all of them.
 */
@Composable
private fun PartialReturnPage(request: Dialogs.PartialReturn) {
    // One line per product (the same product may appear in several lines of the order).
    val groups = remember(request) {
        request.products.groupBy { it.productId }.map { (id, lines) -> Triple(id, lines.first().productName, lines.sumOf { it.quantity }) }
    }
    val inputs = remember(request) { mutableStateListOf(*Array(groups.size) { "0" }) }
    var error by remember(request) { mutableStateOf(false) }

    Dialog(onDismissRequest = { request.answer.complete(null) }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier
                .fillMaxSize()
                .background(Color.White)
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Text(Texts.byName("PartialReturnTitle"), fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Palette.DefaultText)
            Text(Texts.byName("PartialReturnHint"), fontSize = BodySize, color = Palette.DefaultText)
            groups.forEachIndexed { i, (_, name, maximum) ->
                Text("$name · $maximum", fontSize = BodySize, fontWeight = FontWeight.Bold, color = Palette.DefaultText)
                Text(Texts.byName("PartialReturnQuantity"), fontSize = BodySize, color = Palette.DefaultText)
                OutlinedTextField(
                    value = inputs[i],
                    onValueChange = { inputs[i] = it.filter(Char::isDigit) },
                    placeholder = { Text("0") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            PrimaryButton(Texts.byName("PartialReturnContinue"), Modifier.fillMaxWidth()) {
                val chosen = mutableListOf<ReturnQuantity>()
                var valid = true
                groups.forEachIndexed { i, (id, _, maximum) ->
                    val quantity = inputs[i].toIntOrNull()
                    if (quantity == null || quantity < 0 || quantity > maximum) valid = false
                    else if (quantity > 0) chosen += ReturnQuantity(id, quantity)
                }
                val allPieces = groups.sumOf { it.third.toLong() }
                if (!valid || chosen.isEmpty() || chosen.sumOf { it.quantity.toLong() } >= allPieces) {
                    error = true
                } else {
                    request.answer.complete(chosen)
                }
            }
            TextButton(onClick = { request.answer.complete(null) }, modifier = Modifier.fillMaxWidth()) {
                Text(Texts[R.string.Close], color = Palette.Primary)
            }
        }
    }
    if (error) {
        AlertDialog(
            onDismissRequest = { error = false },
            containerColor = Color.White,
            title = { Text(Texts[R.string.Error], fontWeight = FontWeight.Bold) },
            text = { Text(Texts.byName("PARTIAL_RETURN_INVALID")) },
            confirmButton = { TextButton(onClick = { error = false }) { Text(Texts[R.string.Close], color = Palette.Primary) } },
        )
    }
}
