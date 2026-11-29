package com.ninimum.app.ui.payment

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ninimum.app.R
import com.ninimum.app.ui.Brand
import com.ninimum.app.ui.LocalNav
import com.ninimum.app.ui.MauiColor
import com.ninimum.app.ui.PageHeader
import com.ninimum.app.ui.R_
import com.ninimum.app.ui.resolve
import com.ninimum.app.ui.toast
import kotlinx.coroutines.launch

/**
 * Payme page (MAUI PaymentPage). The status is checked every 2 s and again when the app comes back from the
 * Payme app. "Pay in the Payme app" links (intent://, payme://) open the installed app. Leaving asks first,
 * then cancels the unpaid order.
 */
@Composable
fun PaymentScreen(kind: String, id: Long) {
    val vm: PaymentViewModel = viewModel(key = "payment-$kind-$id") { PaymentViewModel(kind, id) }
    val nav = LocalNav.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var askLeave by remember { mutableStateOf(false) }
    var pageLoading by remember { mutableStateOf(true) }

    // Counting resumes restarts the status checks when the customer comes back from the Payme app.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var resumes by remember { mutableIntStateOf(0) }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) resumes++ }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(resumes) { vm.pollWhileOpen() }

    val paidText = stringResource(R.string.PaymentWasSuccessfulYourOrderWillBePrepared)
    val tariffText = stringResource(R.string.PaymentTariffActivated)
    LaunchedEffect(vm.outcome) {
        when (vm.outcome) {
            PaymentViewModel.Outcome.Paid -> {
                toast(if (kind == "ORDER") paidText else tariffText)
                if (kind == "ORDER") {
                    nav.navigate(R_.orders(id)) { popUpTo(R_.Main) }
                } else {
                    nav.navigate(R_.MyTariff) { popUpTo(R_.Main) }
                }
            }
            PaymentViewModel.Outcome.Closed -> nav.popBackStack()
            null -> Unit
        }
    }

    BackHandler { askLeave = true }

    Column(Modifier.fillMaxSize().background(Color.White).statusBarsPadding()) {
        PageHeader(stringResource(R.string.Payment), onBack = { askLeave = true })
        Box(Modifier.weight(1f).fillMaxWidth()) {
            PaymeWebView(
                noPaymeText = stringResource(R.string.PaymentNoPaymeApp),
                onPageShown = { pageLoading = false },
                onReturnLink = { scope.launch { vm.check() } },
            )
            // MAUI: white veil with the red spinner and "To'lov sahifasi yuklanmoqda..." until Payme's page is shown.
            if (pageLoading) {
                Column(
                    Modifier.fillMaxSize().background(Color(0x80FFFFFF)),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    CircularProgressIndicator(color = MauiColor.Red, modifier = Modifier.size(44.dp))
                    Spacer(Modifier.height(12.dp))
                    Text(stringResource(R.string.LoadingPaymentPage), color = MauiColor.Title, fontSize = 16.sp)
                }
            }
        }
    }

    vm.failure?.let { message ->
        AlertDialog(
            onDismissRequest = {},
            containerColor = Color.White,
            title = { Text(stringResource(R.string.PaymentFailedTitle), fontWeight = FontWeight.Bold) },
            text = { Text(message.resolve()) },
            confirmButton = {
                TextButton(onClick = vm::failureSeen) { Text(stringResource(R.string.Ok), color = Brand.Red) }
            },
        )
    }

    if (askLeave) {
        AlertDialog(
            onDismissRequest = { askLeave = false },
            containerColor = Color.White,
            title = { Text(stringResource(R.string.PaymentNotCompleted), fontWeight = FontWeight.Bold) },
            text = { Text(stringResource(R.string.PaymentLeaveQuestion)) },
            confirmButton = {
                TextButton(onClick = {
                    askLeave = false
                    scope.launch { vm.leave(cancelReason = context.getString(R.string.PaymentPageWasClosed)) }
                }) { Text(stringResource(R.string.Yes), color = Brand.Red) }
            },
            dismissButton = {
                TextButton(onClick = { askLeave = false }) { Text(stringResource(R.string.No), color = Brand.Gray) }
            },
        )
    }
}

/** Payme's page. Web links stay inside; app links open the Payme app; our own ninimum:// link means "check now". */
@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun PaymeWebView(
    noPaymeText: String,
    onPageShown: () -> Unit,
    onReturnLink: () -> Unit,
) {
    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { c ->
            WebView(c).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView, url: String) = onPageShown()

                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                        val url = request.url.toString()
                        if (url.startsWith("http")) return false
                        if (url.startsWith("ninimum://")) {
                            onReturnLink()
                            return true
                        }
                        openPaymeApp(c, view, url, noPaymeText)
                        return true
                    }
                }
                loadUrl(PaymentLinks.url)
            }
        },
    )
}

/** Opens the installed Payme app; if it is missing, the page's own fallback link, or a short message. */
private fun openPaymeApp(context: Context, view: WebView, url: String, noPaymeText: String) {
    runCatching {
        val intent = if (url.startsWith("intent:")) {
            Intent.parseUri(url, Intent.URI_INTENT_SCHEME).apply {
                component = null
                selector = null
            }
        } else {
            Intent(Intent.ACTION_VIEW, Uri.parse(url))
        }
        try {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {
            intent.getStringExtra("browser_fallback_url")?.let { view.loadUrl(it) } ?: toast(noPaymeText)
        }
    }
}
