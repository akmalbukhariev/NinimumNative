package com.ninimum.warehouse

import android.content.Context
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.widget.EditText
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import com.ninimum.warehouse.ui.Palette
import com.ninimum.warehouse.ui.WarehouseRoot

class MainActivity : ComponentActivity() {
    private var scannerReceiver: ScannerReceiver? = null
    private val scanKeys = StringBuilder()
    private var lastScanKeyAt = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Texts.use(this)
        ActivityBridge.attach(this)
        Push.createChannel(this)
        setContent {
            MaterialTheme(colorScheme = lightColorScheme(primary = Palette.Primary)) { WarehouseRoot() }
        }
    }

    /** Built-in scanner, broadcast mode: listen while the app is in front. */
    override fun onResume() {
        super.onResume()
        val receiver = scannerReceiver ?: ScannerReceiver().also { scannerReceiver = it }
        val filter = IntentFilter().apply { ScannerReceiver.ACTIONS.forEach { addAction(it) } }
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
        else @Suppress("UnspecifiedRegisterReceiverFlag") registerReceiver(receiver, filter)
    }

    override fun onPause() {
        scannerReceiver?.let { runCatching { unregisterReceiver(it) } }
        super.onPause()
    }

    /**
     * Built-in scanner, keyboard mode: fast keys ending with Enter while no text field is focused form one scan.
     * With a text field focused the keys simply type into it.
     */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val typingSomewhere = currentFocus is EditText || InputFocus.focusedFields > 0
        if (!typingSomewhere && event.action == KeyEvent.ACTION_DOWN) {
            if (event.keyCode == KeyEvent.KEYCODE_ENTER || event.keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER) {
                val code = scanKeys.toString()
                scanKeys.clear()
                if (code.length >= 3) {
                    HardwareScanner.publish(code)
                    return true
                }
            } else if (event.unicodeChar > 31) {
                if (event.eventTime - lastScanKeyAt > 300) scanKeys.clear()
                lastScanKeyAt = event.eventTime
                scanKeys.append(event.unicodeChar.toChar())
                return true
            }
        }
        return super.dispatchKeyEvent(event)
    }

    /** The worker's language (uz / ru / en) for every screen. */
    override fun attachBaseContext(newBase: Context) = super.attachBaseContext(Texts.wrap(newBase))
}
