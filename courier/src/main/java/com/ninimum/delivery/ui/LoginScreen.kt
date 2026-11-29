package com.ninimum.delivery.ui

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ninimum.delivery.Courier
import com.ninimum.delivery.R
import com.ninimum.delivery.Texts
import kotlinx.coroutines.launch

/** MAUI LoginViewModel: courier ID + password; wrong data, a 15-minute lock or no connection get their own message. */
class LoginViewModel : ViewModel() {
    var workerId by mutableStateOf("")
    var password by mutableStateOf("")
    var isLoading by mutableStateOf(false)
        private set

    suspend fun login(context: Context) {
        if (isLoading) return
        val id = workerId.trim()
        if (id.isBlank() || password.isBlank()) {
            Dialogs.alert(Texts[R.string.Error], Texts[R.string.LoginFailed])
            return
        }
        isLoading = true
        val result = try {
            Courier.login(context, id, password)
        } finally {
            isLoading = false
        }
        when (result) {
            Courier.LoginResult.Ok -> Unit
            Courier.LoginResult.Locked -> Dialogs.alert(Texts[R.string.Error], Texts[R.string.LoginLocked])
            Courier.LoginResult.NoConnection -> Dialogs.alert(Texts[R.string.Error], Texts[R.string.ConnectionError])
            Courier.LoginResult.Failed -> Dialogs.alert(Texts[R.string.Error], Texts[R.string.LoginFailed])
        }
    }
}

/** MAUI LoginPage: red "N" box, "Ninimum Delivery", subtitle, two grey boxes for ID and password, red "Kirish". */
@Composable
fun LoginScreen(vm: LoginViewModel = viewModel()) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    val signIn: () -> Unit = { scope.launch { vm.login(context) } }

    Box(Modifier.fillMaxSize().background(Color.White).padding(28.dp), contentAlignment = Alignment.Center) {
        Column(
            Modifier.widthIn(max = 520.dp).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.size(88.dp).filledCard(Palette.PrimarySoft, radius = 24.dp), contentAlignment = Alignment.Center) {
                Text("N", fontSize = 44.sp, fontWeight = FontWeight.Bold, color = Palette.Primary)
            }
            Text("Ninimum Delivery", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = Palette.Text, textAlign = TextAlign.Center)
            Text(stringResource(R.string.LoginSubtitle), style = TextStyles.Muted, textAlign = TextAlign.Center)
            EntryBox(
                value = vm.workerId,
                onValueChange = { vm.workerId = it },
                placeholder = stringResource(R.string.WorkerId),
                keyboard = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Next),
                actions = KeyboardActions(onNext = { focus.moveFocus(FocusDirection.Down) }),
                modifier = Modifier.padding(top = 10.dp),
            )
            EntryBox(
                value = vm.password,
                onValueChange = { vm.password = it },
                placeholder = stringResource(R.string.Password),
                keyboard = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                actions = KeyboardActions(onDone = { signIn() }),
                hidden = true,
            )
            PrimaryButton(stringResource(R.string.Login), Modifier.fillMaxWidth().padding(top = 8.dp), onClick = signIn)
        }
        LoadingOverlay(vm.isLoading)
    }
}

/** MAUI Border (padding 14,5, grey fill, thin border, radius 14) with an Entry inside. */
@Composable
private fun EntryBox(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    keyboard: KeyboardOptions,
    actions: KeyboardActions,
    modifier: Modifier = Modifier,
    hidden: Boolean = false,
) {
    Box(
        modifier
            .fillMaxWidth()
            .outlinedCard(radius = 14.dp, background = Palette.Surface)
            .padding(horizontal = 14.dp, vertical = 17.dp),
    ) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = TextStyle(fontSize = 16.sp, color = Palette.Text),
            cursorBrush = SolidColor(Palette.Primary),
            keyboardOptions = keyboard,
            keyboardActions = actions,
            visualTransformation = if (hidden) PasswordVisualTransformation() else VisualTransformation.None,
            modifier = Modifier.fillMaxWidth(),
        )
        if (value.isEmpty()) Text(placeholder, fontSize = 16.sp, color = Palette.Muted)
    }
}
