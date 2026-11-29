package com.ninimum.warehouse.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.ninimum.warehouse.R
import com.ninimum.warehouse.Session
import com.ninimum.warehouse.Texts

/** The whole app: start page, sign-in page, or the tabs and their pages; popups over everything. */
@Composable
fun WarehouseRoot() {
    val context = LocalContext.current
    val starting by Session.starting.collectAsState()
    val signedIn by Session.signedIn.collectAsState()
    LaunchedEffect(Unit) { if (Session.starting.value) Session.start(context) }
    // The server ended the session: back to the sign-in page with "Qaytadan kiring".
    LaunchedEffect(Unit) {
        Session.endedEvents.collect { Dialogs.alert(Texts[R.string.SignInAgain], Texts[R.string.SessionEnded]) }
    }
    Box(Modifier.fillMaxSize().background(Color.White).systemBarsPadding().imePadding()) {
        when {
            starting -> StartupScreen()
            signedIn -> SignedInApp()
            else -> LoginScreen()
        }
        DialogHost()
    }
}

/** MAUI StartupPage: brand, app name, spinner, "Yuklanmoqda". */
@Composable
private fun StartupScreen() {
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterVertically)) {
        PlainIcon(R.drawable.warehouse_brand, 72.dp)
        Text(stringResource(R.string.AppName), style = TextStyles.SectionTitle)
        CircularProgressIndicator(color = Palette.Primary)
        Text(stringResource(R.string.Loading), style = TextStyles.Muted)
    }
}

@Composable
private fun SignedInApp() {
    val nav = rememberNavController()
    NavHost(nav, startDestination = "tabs") {
        composable("tabs") {
            Tabs(
                openOrder = { nav.navigate("order/$it") },
                openCount = { id, bin -> nav.navigate("count/$id/${android.net.Uri.encode(bin)}") },
                openMove = { nav.navigate("move/$it") },
            )
        }
        composable("order/{id}", listOf(navArgument("id") { type = NavType.LongType })) {
            OrderDetailScreen(it.arguments!!.getLong("id"), onBack = { nav.popBackStack() })
        }
        composable("count/{id}/{bin}", listOf(navArgument("id") { type = NavType.LongType }, navArgument("bin") { type = NavType.StringType })) {
            CountDetailScreen(it.arguments!!.getLong("id"), it.arguments!!.getString("bin").orEmpty(), onBack = { nav.popBackStack() })
        }
        composable("move/{transfer}", listOf(navArgument("transfer") { type = NavType.BoolType })) {
            StockMoveScreen(it.arguments!!.getBoolean("transfer"), onBack = { nav.popBackStack() })
        }
    }
}

private class TabItem(@DrawableRes val icon: Int, val title: () -> String)

/**
 * MAUI Shell tab bar on Android: icons only; it shows at most 5, so the 4 first tabs and "⋮", which opens a panel
 * with Inventar and Profil (the "⋮" turns red while one of them is open).
 */
@Composable
private fun Tabs(openOrder: (Long) -> Unit, openCount: (Long, String) -> Unit, openMove: (Boolean) -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var moreOpen by remember { mutableStateOf(false) }
    val tabs = listOf(
        TabItem(R.drawable.queue_tab) { Texts[R.string.Queue] },
        TabItem(R.drawable.mine_tab) { Texts[R.string.MyOrders] },
        TabItem(R.drawable.history_tab) { Texts[R.string.History] },
        TabItem(R.drawable.returns_tab) { Texts.byName("Returns") },
        TabItem(R.drawable.count_tab) { Texts.byName("CountsTab") },
        TabItem(R.drawable.profile_tab) { Texts[R.string.Profile] },
    )
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f)) {
                when (tab) {
                    0 -> OrdersScreen(OrderView.Queue, openOrder)
                    1 -> OrdersScreen(OrderView.Mine, openOrder)
                    2 -> OrdersScreen(OrderView.History, openOrder)
                    3 -> OrdersScreen(OrderView.Returns, openOrder)
                    4 -> CountsScreen(openCount, openMove)
                    else -> ProfileScreen()
                }
            }
            Row(Modifier.fillMaxWidth().height(56.dp).background(Color.White), verticalAlignment = Alignment.CenterVertically) {
                (0..3).forEach { index -> TabIcon(tabs[index].icon, tabs[index].title(), index == tab) { tab = index } }
                TabIcon(R.drawable.more_tab, "More", tab >= 4) { moreOpen = true }
            }
        }
        if (moreOpen) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color(0x99000000))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { moreOpen = false },
                contentAlignment = Alignment.BottomCenter,
            ) {
                Column(Modifier.fillMaxWidth().background(Color.White).padding(vertical = 4.dp)) {
                    listOf(4, 5).forEach { index ->
                        Row(
                            Modifier.fillMaxWidth().height(52.dp).clickable { tab = index; moreOpen = false }.padding(horizontal = 20.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(24.dp),
                        ) {
                            Icon(painterResource(tabs[index].icon), null, tint = Color(0xFF555555), modifier = Modifier.size(24.dp))
                            Text(tabs[index].title(), fontSize = 16.sp, color = Palette.Text)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.TabIcon(@DrawableRes icon: Int, description: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .weight(1f)
            .height(56.dp)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(icon), description, tint = if (selected) Palette.Primary else Palette.Muted, modifier = Modifier.size(24.dp))
    }
}
