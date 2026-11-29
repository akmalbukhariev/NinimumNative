package com.ninimum.warehouse.ui

import android.Manifest
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.google.zxing.BarcodeFormat
import com.journeyapps.barcodescanner.BarcodeView
import com.journeyapps.barcodescanner.DefaultDecoderFactory
import com.ninimum.warehouse.ActivityBridge
import com.ninimum.warehouse.HardwareScanner
import com.ninimum.warehouse.R
import com.ninimum.warehouse.Texts
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import uz.ninimum.shared.warehouse.WarehouseError

/** Popups code can wait for (MAUI DisplayAlert / DisplayPrompt / the modal ScanPage), shown by [DialogHost]. */
object Dialogs {
    sealed class Request
    class Alert(val title: String, val message: String, val ok: String, val answer: CompletableDeferred<Unit>) : Request()
    class Confirm(val title: String, val message: String, val accept: String, val cancel: String, val answer: CompletableDeferred<Boolean>) : Request()
    class Prompt(val title: String, val message: String, val ok: String, val cancel: String, val maxLength: Int, val answer: CompletableDeferred<String?>) : Request()
    class Scan(val answer: CompletableDeferred<String?>) : Request()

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

    suspend fun alert(title: String, message: String) {
        val answer = CompletableDeferred<Unit>()
        show(Alert(title, message, Texts[R.string.Ok], answer), answer)
    }

    suspend fun confirm(title: String, message: String, accept: String, cancel: String): Boolean {
        val answer = CompletableDeferred<Boolean>()
        return show(Confirm(title, message, accept, cancel, answer), answer)
    }

    /** A question with a text box; null when cancelled. */
    suspend fun prompt(title: String, message: String, ok: String, cancel: String, maxLength: Int): String? {
        val answer = CompletableDeferred<String?>()
        return show(Prompt(title, message, ok, cancel, maxLength, answer), answer)
    }

    /** The camera scan page; null when closed. Throws "CAMERA" when the camera is not allowed. */
    suspend fun scan(context: Context): String? {
        if (!ActivityBridge.request(context, Manifest.permission.CAMERA)) throw WarehouseError("CAMERA")
        val answer = CompletableDeferred<String?>()
        return show(Scan(answer), answer)
    }
}

@Composable
fun DialogHost() {
    when (val request = Dialogs.current) {
        is Dialogs.Alert -> AlertDialog(
            onDismissRequest = { request.answer.complete(Unit) },
            containerColor = Color.White,
            title = { Text(request.title, fontWeight = FontWeight.Bold) },
            text = { Text(request.message) },
            confirmButton = { TextButton(onClick = { request.answer.complete(Unit) }) { Text(request.ok, color = Palette.Primary) } },
        )
        is Dialogs.Confirm -> AlertDialog(
            onDismissRequest = { request.answer.complete(false) },
            containerColor = Color.White,
            title = { Text(request.title, fontWeight = FontWeight.Bold) },
            text = { Text(request.message) },
            confirmButton = { TextButton(onClick = { request.answer.complete(true) }) { Text(request.accept, color = Palette.Primary) } },
            dismissButton = { TextButton(onClick = { request.answer.complete(false) }) { Text(request.cancel, color = Palette.Muted) } },
        )
        is Dialogs.Prompt -> PromptDialog(request)
        is Dialogs.Scan -> ScanPage(request)
        null -> Unit
    }
}

@Composable
private fun PromptDialog(request: Dialogs.Prompt) {
    var text by remember(request) { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = { request.answer.complete(null) },
        containerColor = Color.White,
        title = { Text(request.title, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(request.message)
                OutlinedTextField(value = text, onValueChange = { text = it.take(request.maxLength) }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = { TextButton(onClick = { request.answer.complete(text) }) { Text(request.ok, color = Palette.Primary) } },
        dismissButton = { TextButton(onClick = { request.answer.complete(null) }) { Text(request.cancel, color = Palette.Muted) } },
    )
}

/**
 * MAUI ScanPage: title, hint, the camera in a rounded box, "Chiroq" (torch) and "Bekor qilish".
 * The PDA scan button works here too.
 */
@Composable
private fun ScanPage(request: Dialogs.Scan) {
    var torch by remember(request) { mutableStateOf(false) }
    var reader by remember(request) { mutableStateOf<BarcodeView?>(null) }
    DisposableEffect(request) {
        val stopListening = HardwareScanner.listen { request.answer.complete(it) }
        onDispose {
            stopListening()
            reader?.setTorch(false)
            reader?.pause()
        }
    }
    Dialog(onDismissRequest = { request.answer.complete(null) }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.fillMaxSize().background(Color.White).systemBarsPadding().padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Text(Texts[R.string.ScanTitle], style = TextStyles.SectionTitle)
            Text(Texts[R.string.ScanHint], style = TextStyles.Muted)
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 240.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Palette.Surface)
                    .border(1.dp, Palette.Border, RoundedCornerShape(20.dp)),
            ) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { context ->
                        BarcodeView(context).apply {
                            decoderFactory = DefaultDecoderFactory(BarcodeFormat.entries)
                            decodeSingle { result -> result.text?.takeIf { it.isNotBlank() }?.let { request.answer.complete(it) } }
                            resume()
                            reader = this
                        }
                    },
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SecondaryButton(Texts[if (torch) R.string.TorchOff else R.string.Torch], Modifier.fillMaxWidth()) {
                    torch = !torch
                    reader?.setTorch(torch)
                }
                LinkButton(Texts[R.string.Cancel], Modifier.fillMaxWidth()) { request.answer.complete(null) }
            }
            ScanCatcher()
        }
    }
}
