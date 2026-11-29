package com.ninimum.warehouse.ui

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ninimum.warehouse.R
import com.ninimum.warehouse.Session
import com.ninimum.warehouse.WarehouseApp
import kotlinx.coroutines.launch
import uz.ninimum.shared.warehouse.WarehouseError

/** MAUI LoginViewModel: login (worker code) and password; the typed values survive a language change. */
class LoginViewModel : WarehouseViewModel() {
    var workerId by mutableStateOf(WarehouseApp.instance.store.workerCode)
    var password by mutableStateOf("")

    suspend fun login(context: Context) = run {
        if (workerId.isBlank() || password.isEmpty()) throw WarehouseError("LOGIN_REQUIRED")
        Session.login(context, workerId.trim(), password)
    }
}

/** MAUI LoginPage. */
@Composable
fun LoginScreen(vm: LoginViewModel = viewModel()) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val signIn: () -> Unit = { scope.launch { vm.login(context) } }
    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 28.dp, vertical = 36.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(Modifier.widthIn(max = 520.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(22.dp)) {
                Box(Modifier.size(82.dp).filled(Palette.PrimarySoft, 24.dp).align(Alignment.CenterHorizontally), contentAlignment = Alignment.Center) {
                    PlainIcon(R.drawable.warehouse_brand, 48.dp)
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.AppName), style = TextStyles.PageTitle, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                    Text(stringResource(R.string.LoginSubtitle), style = TextStyles.Muted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                }
                LanguagePicker()
                Text(stringResource(R.string.LoginTitle), style = TextStyles.SectionTitle, modifier = Modifier.padding(top = 8.dp))
                if (vm.hasError) ErrorBox(vm.errorMessage)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.WorkerId), style = TextStyles.Field)
                    Row(Modifier.fillMaxWidth().inputBox(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        PlainIcon(R.drawable.profile_tab, 22.dp)
                        InputField(vm.workerId, { vm.workerId = it }, Modifier.weight(1f), stringResource(R.string.WorkerId), imeAction = ImeAction.Next)
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.Password), style = TextStyles.Field)
                    Row(Modifier.fillMaxWidth().inputBox(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        PlainIcon(R.drawable.lock, 22.dp)
                        InputField(
                            vm.password, { vm.password = it }, Modifier.weight(1f), stringResource(R.string.Password),
                            keyboard = KeyboardType.Password, imeAction = ImeAction.Go, onImeAction = signIn, password = true,
                        )
                    }
                }
                PrimaryButton(stringResource(R.string.Login), Modifier.fillMaxWidth(), enabled = !vm.isBusy, onClick = signIn)
                Text(stringResource(R.string.LoginHint), style = TextStyles.Muted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }
        }
        LoadingOverlay(vm.isBusy)
    }
}
