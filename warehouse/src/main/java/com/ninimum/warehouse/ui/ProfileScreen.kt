package com.ninimum.warehouse.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ninimum.warehouse.Push
import com.ninimum.warehouse.R
import com.ninimum.warehouse.Session
import com.ninimum.warehouse.Texts
import kotlinx.coroutines.launch

/** MAUI ProfileViewModel: sign-out after a question. */
class ProfileViewModel : WarehouseViewModel() {
    var pushOn by mutableStateOf(Push.enabled)
        private set

    suspend fun setPush(context: android.content.Context, on: Boolean) {
        pushOn = on
        Push.setEnabled(context, on)
    }

    suspend fun logout() = run {
        val confirmed = Dialogs.confirm(
            Texts[R.string.SignOutQuestion],
            Texts[R.string.SignOutMessage],
            Texts[R.string.SignOut],
            Texts[R.string.Cancel],
        )
        if (confirmed) Session.logout()
    }
}

/** MAUI ProfilePage. */
@Composable
fun ProfileScreen(vm: ProfileViewModel = viewModel()) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val name by Session.workerName.collectAsState()
    val code by Session.workerCode.collectAsState()
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(22.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(stringResource(R.string.Profile), style = TextStyles.PageTitle, modifier = Modifier.weight(1f))
                    SecondaryButton(stringResource(R.string.SignOut)) { scope.launch { vm.logout() } }
                }
                Column(Modifier.fillMaxWidth().card(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Box(Modifier.size(72.dp).filled(Palette.PrimarySoft, 22.dp).align(Alignment.CenterHorizontally), contentAlignment = Alignment.Center) {
                        PlainIcon(R.drawable.warehouse_brand, 40.dp)
                    }
                    Text(name.ifBlank { code }, style = TextStyles.SectionTitle, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                    Text(stringResource(R.string.Worker), style = TextStyles.Muted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                    Box(Modifier.fillMaxWidth().height(1.dp).background(Palette.Border))
                    Row {
                        Text(stringResource(R.string.WorkerId), style = TextStyles.Muted, modifier = Modifier.weight(1f))
                        Text(code, style = TextStyles.Body.copy(fontWeight = FontWeight.Bold))
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(stringResource(R.string.Language), style = TextStyles.Field)
                    LanguagePicker()
                }
                Row(Modifier.fillMaxWidth().inputBox(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(Texts.byName("PushTitle"), style = TextStyles.Body.copy(fontWeight = FontWeight.Bold))
                        Text(Texts.byName("PushHint"), style = TextStyles.Muted)
                    }
                    RedSwitch(vm.pushOn) { scope.launch { vm.setPush(context, it) } }
                }
                Text(stringResource(R.string.ProfileHint), style = TextStyles.Muted)
                Box(Modifier.fillMaxWidth().filled(Palette.Surface, 14.dp).padding(16.dp)) {
                    Text(stringResource(R.string.SingleSessionHint), style = TextStyles.Muted)
                }
                if (vm.hasError) ErrorBox(vm.errorMessage)
            }
            BottomLine()
        }
        LoadingOverlay(vm.isBusy)
    }
}
