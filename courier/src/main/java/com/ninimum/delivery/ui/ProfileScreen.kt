package com.ninimum.delivery.ui

import android.app.Activity
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ninimum.delivery.Courier
import com.ninimum.delivery.CourierApp
import com.ninimum.delivery.Push
import com.ninimum.delivery.R
import com.ninimum.delivery.Texts
import com.ninimum.delivery.tracking.ShiftTracking
import kotlinx.coroutines.launch

/** MAUI ProfileViewModel: courier card, "Ishga tayyor", notifications, language and sign-out. */
class ProfileViewModel : ViewModel() {
    var isLoading by mutableStateOf(false)
        private set
    var pushOn by mutableStateOf(Push.enabled)
        private set

    suspend fun load(context: Context) = Courier.refreshWorker(context)

    /** "Ishga tayyor": the server first; then the GPS tracking follows it. */
    suspend fun setOnline(context: Context, online: Boolean) {
        val current = Courier.worker.value ?: return
        if (isLoading || current.online == online) return
        isLoading = true
        try {
            if (CourierApp.instance.delivery.setOnline(online).ok) {
                Courier.setOnline(online)
                ShiftTracking.sync(context, online)
            }
        } finally {
            isLoading = false
        }
    }

    suspend fun setPush(context: Context, on: Boolean) {
        pushOn = on
        Push.setEnabled(context, on)
    }

    suspend fun logout(context: Context) {
        val confirmed = Dialogs.confirm(
            Texts[R.string.LogoutConfirmTitle],
            Texts[R.string.LogoutConfirmMessage],
            Texts[R.string.Logout],
            Texts[R.string.Close],
        )
        if (confirmed) Courier.logout(context)
    }
}

/** The red switch of the MAUI app: red thumb on a light-red track when on, grey when off. */
@Composable
private fun RedSwitch(checked: Boolean, onChange: (Boolean) -> Unit) {
    Switch(
        checked = checked,
        onCheckedChange = onChange,
        colors = SwitchDefaults.colors(
            checkedThumbColor = Color(0xFFFF443B),
            checkedTrackColor = Color(0x80FF443B),
            checkedBorderColor = Color.Transparent,
            uncheckedThumbColor = Color(0xFFECECEC),
            uncheckedTrackColor = Color(0xFFBDBDBD),
            uncheckedBorderColor = Color.Transparent,
        ),
    )
}

/** MAUI ProfilePage. */
@Composable
fun ProfileScreen(vm: ProfileViewModel = viewModel()) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val worker by Courier.worker.collectAsState()
    LaunchedEffect(Unit) { vm.load(context) }

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 22.dp, top = 24.dp, end = 22.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Text(stringResource(R.string.Profile), style = TextStyles.PageTitle)
            Column(Modifier.fillMaxWidth().outlinedCard().padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(worker?.fullName.orEmpty(), fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Palette.DefaultText)
                Text(stringResource(R.string.WorkerIdLine, worker?.workerId.orEmpty()), fontWeight = FontWeight.Bold, color = Palette.Primary, fontSize = 14.sp)
                Text(worker?.phoneNumber.orEmpty(), style = TextStyles.Muted)
                Text(worker?.vehicleNumber.orEmpty(), style = TextStyles.Muted)
            }
            SwitchCard(stringResource(R.string.Availability), stringResource(R.string.Online), worker?.online == true) {
                scope.launch { vm.setOnline(context, it) }
            }
            SwitchCard(Texts.byName("PushTitle"), Texts.byName("PushHint"), vm.pushOn) {
                scope.launch { vm.setPush(context, it) }
            }
            Text(stringResource(R.string.Language), style = TextStyles.SectionTitle)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("uz" to "O‘zbekcha", "ru" to "Русский", "en" to "English").forEach { (code, name) ->
                    SecondaryButton(name, Modifier.weight(1f)) {
                        CourierApp.instance.store.language = code
                        (context as? Activity)?.recreate()
                    }
                }
            }
            PrimaryButton(stringResource(R.string.Logout), Modifier.fillMaxWidth().padding(top = 18.dp)) {
                scope.launch { vm.logout(context) }
            }
        }
        LoadingOverlay(vm.isLoading)
    }
}

@Composable
private fun SwitchCard(title: String, hint: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().filledCard(Palette.Surface).padding(18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Palette.DefaultText)
            Text(hint, style = TextStyles.Muted)
        }
        RedSwitch(checked, onChange)
    }
}
