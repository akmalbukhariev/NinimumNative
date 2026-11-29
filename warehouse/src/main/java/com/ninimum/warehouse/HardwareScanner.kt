package com.ninimum.warehouse

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper

/**
 * The PDA's built-in scanner (M5). Android hands over the code as a broadcast ([ScannerReceiver]) or as typed keys
 * (MainActivity / [com.ninimum.warehouse.ui.ScanCatcher]). The open page listens; the newest listener gets the scan.
 */
object HardwareScanner {
    private val listeners = mutableListOf<(String) -> Unit>()
    private var last = ""
    private var lastAt = 0L
    private val main = Handler(Looper.getMainLooper())

    /** Listen while a page is open; call the returned function to stop. */
    fun listen(onScan: (String) -> Unit): () -> Unit {
        synchronized(listeners) { listeners += onScan }
        return { synchronized(listeners) { listeners.remove(onScan) } }
    }

    fun publish(raw: String?) {
        val code = raw.orEmpty().trim().trim('\u0000', '\r', '\n')
        if (code.isEmpty()) return
        val now = System.currentTimeMillis()
        // Some firmwares send the same scan as a broadcast and as keys.
        if (code == last && now - lastAt < 500) return
        last = code
        lastAt = now
        val handler = synchronized(listeners) { listeners.lastOrNull() } ?: return
        main.post { runCatching { handler(code) } }
    }
}

/**
 * Built-in PDA scanners in "broadcast" output mode. The action and data key differ per firmware,
 * so the common ones are all accepted; any other text extra is used as a last resort (same list as the MAUI app).
 */
class ScannerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) {
        val extras = intent?.extras ?: return
        for (key in KEYS) {
            if (!extras.containsKey(key)) continue
            @Suppress("DEPRECATION")
            when (val value = extras.get(key)) {
                is String -> { HardwareScanner.publish(value); return }
                is ByteArray -> if (value.isNotEmpty()) {
                    val length = if (extras.containsKey("length")) extras.getInt("length", value.size) else value.size
                    HardwareScanner.publish(String(value, 0, length.coerceIn(0, value.size), Charsets.UTF_8))
                    return
                }
            }
        }
        for (key in extras.keySet()) {
            @Suppress("DEPRECATION")
            val value = extras.get(key)
            if (value is String && value.isNotEmpty()) { HardwareScanner.publish(value); return }
        }
    }

    companion object {
        val ACTIONS = listOf(
            "android.intent.ACTION_DECODE_DATA", "scan.rcv.message", "urovo.rcv.message", "com.scanner.broadcast",
            "nlscan.action.SCANNER_RESULT", "com.android.server.scannerservice.broadcast", "com.sunmi.scanner.ACTION_DATA_CODE_RECEIVED",
            "com.android.serial.BARCODEPORT_RECEIVEDDATA_ACTION", "android.intent.action.SCANRESULT", "com.barcode.sendBroadcast",
            "com.xcheng.scanner.action.BARCODE_DECODING_BROADCAST", "android.scanner.broadcast", "com.ninimum.warehouse.SCAN",
        )
        private val KEYS = listOf(
            "barcode_string", "barcode", "barcodeData", "data", "scannerdata", "SCAN_BARCODE1", "value", "decode_data",
            "scan_result", "BARCODEPORT_RECEIVEDDATA_EXTRA_DATA", "EXTRA_BARCODE_DECODING_DATA", "DATA", "barocode",
        )
    }
}

/** How many of our own text fields have the focus (Compose fields are not Android EditTexts, so this is tracked by hand). */
object InputFocus {
    @Volatile
    var focusedFields = 0
}
