package com.ninimum.delivery.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.ninimum.delivery.Courier
import com.ninimum.delivery.R
import com.ninimum.delivery.Texts

/** The whole app: sign-in page, or the three tabs and the job detail page; popups over everything. */
@Composable
fun CourierRoot() {
    val context = LocalContext.current
    val signedIn by Courier.signedIn.collectAsState()
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    // The server said another phone signed in: back to the sign-in page with a message.
    LaunchedEffect(Unit) {
        Courier.sessionReplacedEvents.collect { Dialogs.alert(Texts[R.string.Error], Texts[R.string.SessionReplaced]) }
    }
    // Back in the app: fresh courier data (MAUI window Resumed).
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            if (Courier.signedIn.value) Courier.refreshWorker(context)
        }
    }

    Box(Modifier.fillMaxSize().background(Color.White).systemBarsPadding().imePadding()) {
        if (signedIn) SignedInApp() else LoginScreen()
        DialogHost()
    }
}

private enum class Tab(@DrawableRes val icon: Int, val title: Int) {
    Deliveries(R.drawable.delivery_tab, R.string.Deliveries),
    History(R.drawable.history_tab, R.string.History),
    Profile(R.drawable.profile_tab, R.string.Profile),
}

@Composable
private fun SignedInApp() {
    val nav = rememberNavController()
    NavHost(nav, startDestination = "tabs") {
        composable("tabs") { Tabs(openJob = { nav.navigate("job/$it") }) }
        composable("job/{id}", listOf(navArgument("id") { type = NavType.LongType })) {
            DeliveryDetailScreen(it.arguments!!.getLong("id"), onBack = { nav.popBackStack() })
        }
    }
}

/** MAUI Shell tab bar: white, icons only (red when chosen, grey otherwise), a thin grey line above. */
@Composable
private fun Tabs(openJob: (Long) -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f)) {
            when (Tab.entries[tab]) {
                Tab.Deliveries -> DeliveriesScreen(openJob)
                Tab.History -> HistoryScreen(openJob)
                Tab.Profile -> ProfileScreen()
            }
        }
        TopLine()
        Row(Modifier.fillMaxWidth().height(56.dp).background(Color.White), verticalAlignment = Alignment.CenterVertically) {
            Tab.entries.forEachIndexed { index, item ->
                Box(
                    Modifier
                        .weight(1f)
                        .height(56.dp)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { tab = index },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painterResource(item.icon),
                        contentDescription = stringResource(item.title),
                        tint = if (index == tab) Palette.Primary else Palette.TabUnselected,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        }
    }
}
