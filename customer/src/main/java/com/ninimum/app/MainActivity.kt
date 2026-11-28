package com.ninimum.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.ninimum.app.ui.AppNav
import com.ninimum.app.ui.NinimumTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Push.channel(this)
        readPush(intent)
        setContent { NinimumTheme { AppNav() } }
    }
    // A tapped order push (data "order_id") opens Buyurtmalar with that order.
    override fun onNewIntent(intent: android.content.Intent) { super.onNewIntent(intent); readPush(intent) }
    private fun readPush(intent: android.content.Intent?) { intent?.getStringExtra("order_id")?.toLongOrNull()?.let { Push.openOrder.value = it } }
    // The chosen app language (uz / ru / en) applies to every screen.
    override fun attachBaseContext(newBase: android.content.Context) = super.attachBaseContext(Language.wrap(newBase))
}
