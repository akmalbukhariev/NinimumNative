package com.ninimum.delivery

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import com.ninimum.delivery.ui.CourierRoot
import com.ninimum.delivery.ui.Palette

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Texts.use(this)
        ActivityBridge.attach(this)
        // Company phone set up as device owner: keep the app installed and GPS on (Courier GPS V1c).
        DeviceLock.apply(this)
        Push.createChannel(this)
        // Already signed in: no network wait at start; push address and tracking are renewed.
        if (Courier.signedIn.value || Courier.restore()) Courier.registerPush(this)
        setContent {
            MaterialTheme(colorScheme = lightColorScheme(primary = Palette.Primary)) { CourierRoot() }
        }
    }

    /** The courier's language (uz / ru / en) for every screen. */
    override fun attachBaseContext(newBase: Context) = super.attachBaseContext(Texts.wrap(newBase))
}
