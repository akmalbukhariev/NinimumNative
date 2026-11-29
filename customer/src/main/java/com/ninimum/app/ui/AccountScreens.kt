package com.ninimum.app.ui

import com.ninimum.app.ui.payment.PaymentLinks
import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.TextStyle
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.rememberCameraPositionState
import com.ninimum.app.AppState
import com.ninimum.app.Geo
import com.ninimum.app.Language
import com.ninimum.app.NinimumApp
import com.ninimum.app.Push
import com.ninimum.app.R
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch
import uz.ninimum.shared.LoginResult
import uz.ninimum.shared.PhoneNumbers
import uz.ninimum.shared.RegisterRequest
import uz.ninimum.shared.Tariff

// ---------------------------------------------------------------- profile

/**
 * MAUI MyProfilePage: name (24) and phone with the green "Tasdiqlangan" badge; rows with icons: Buyurtma,
 * Xabarnoma (switch), Sozlama (opens: Til with flag, telefon "...347317", parol, taklif / Mening tarifim, red delete);
 * pink "Profildan chiqish" box with the "?" question.
 */
@Composable
fun ProfileTab() {
    val nav = LocalNav.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val user by AppState.user.collectAsState()
    val ref by AppState.referral.collectAsState()
    val sub by AppState.subscription.collectAsState()
    var settingsOpen by remember { mutableStateOf(false) }
    var langOpen by remember { mutableStateOf(false) }
    var askLogout by remember { mutableStateOf(false) }
    var push by remember { mutableStateOf(ctx.getSharedPreferences("ninimum_settings", 0).getBoolean("push_enabled", true)) }
    LaunchedEffect(Unit) { AppState.refreshTariff(); NinimumApp.instance.auth.userInfo().data?.let { AppState.user.value = it } }
    val lang = Language.get(ctx)
    val langs = listOf(Triple("uz", "O'zbekcha", "flag_uz.png"), Triple("ru", "Русский", "flag_ru.png"), Triple("en", "English", "flag_en.png"))
    val menu = TextStyle(fontFamily = MauiFont.SfRegular, fontSize = 17.sp, color = MauiColor.Title)
    val green = TextStyle(fontFamily = MauiFont.SfRegular, fontSize = 15.sp, color = MauiColor.Green)
    Column(Modifier.fillMaxSize().background(Color.White).verticalScroll(rememberScrollState()).statusBarsPadding().padding(start = 20.dp, top = 70.dp, end = 20.dp, bottom = 24.dp)) {
        Text(listOfNotNull(user?.firstName, user?.lastName).joinToString(" ").ifBlank { "—" }, fontFamily = MauiFont.SfMedium, fontSize = 24.sp, color = MauiColor.Title)
        Row(Modifier.padding(top = 4.dp, bottom = 40.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(prettyPhone(user?.phoneNumber), fontFamily = MauiFont.SfRegular, fontSize = 15.sp, color = MauiColor.Title); Spacer(Modifier.width(12.dp))
            Box(Modifier.clip(RoundedCornerShape(20.dp)).background(MauiColor.Green).padding(horizontal = 12.dp, vertical = 2.dp)) { Text(stringResource(R.string.Verified), fontFamily = MauiFont.SfMedium, fontSize = 14.sp, color = Color.White) }
        }
        Column(verticalArrangement = Arrangement.spacedBy(30.dp)) {
            ProfileRow("ic_order.png", stringResource(R.string.Orders_8b489f), menu) { nav.navigate(R_.orders()) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(32.dp)) { MauiImage("ic_notification1.png", Modifier.size(24.dp)) }; Spacer(Modifier.width(10.dp))
                Text(stringResource(R.string.Notifications), Modifier.weight(1f), style = menu)
                Switch(push, { on -> push = on; ctx.getSharedPreferences("ninimum_settings", 0).edit().putBoolean("push_enabled", on).apply(); Push.sync(ctx) },
                    colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFFFF443B), checkedTrackColor = Color(0x80FF443B), uncheckedThumbColor = Color(0xFFECECEC), uncheckedTrackColor = Color(0xFFBDBDBD), uncheckedBorderColor = Color.Transparent))
            }
            Row(Modifier.clickable { Haptics.like(); settingsOpen = !settingsOpen }, verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(32.dp)) { MauiImage("ic_setting.png", Modifier.size(24.dp)) }; Spacer(Modifier.width(10.dp))
                Text(stringResource(R.string.Settings), Modifier.weight(1f), style = menu)
                Box(Modifier.width(24.dp), contentAlignment = Alignment.Center) { MauiImage(if (settingsOpen) "ic_arrow_up.png" else "ic_arrow_down.png", Modifier.size(16.dp)) }
            }
        }
        if (settingsOpen) Column(Modifier.padding(start = 64.dp, top = 24.dp), verticalArrangement = Arrangement.spacedBy(28.dp)) {
            SettingRow(stringResource(R.string.Language), menu, { MauiImage(langs.first { it.first == lang }.third, Modifier.size(width = 28.dp, height = 18.dp)) }) { langOpen = true }
            SettingRow(stringResource(R.string.ChangePhoneNumber_ec3e8b), menu, { val d = user?.phoneNumber.orEmpty().filter(Char::isDigit); Text(if (d.length >= 6) "..." + d.takeLast(6) else d, style = green) }) { nav.navigate(R_.Phone) }
            SettingRow(stringResource(R.string.ChangePassword), menu, null) { nav.navigate(R_.Password) }
            if (ref?.promoMode == true) SettingRow(l("Do‘stlarni taklif qilish", "Пригласить друзей", "Invite friends"), menu, null) { nav.navigate(R_.Invite) }
            else SettingRow(stringResource(R.string.MyTariff), menu, { Text(if (AppState.hasTariff) sub?.tariffName.orEmpty() else stringResource(R.string.NoTariff), style = green) }) { nav.navigate(R_.MyTariff) }
            Text(stringResource(R.string.DeleteAccount_fa848a), Modifier.clickable { Haptics.like(); nav.navigate(R_.Delete) }, fontFamily = MauiFont.SfRegular, fontSize = 17.sp, color = Color(0xFFEA1111))
        }
        Row(Modifier.padding(top = 30.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xFFFEF1F2)).clickable { askLogout = true }.padding(horizontal = 24.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            MauiImage("ic_logout.png", Modifier.size(24.dp)); Spacer(Modifier.width(18.dp))
            Text(stringResource(R.string.SignOut), fontFamily = MauiFont.SfRegular, fontSize = 17.sp, color = Color(0xFFEA1111))
        }
    }
    if (langOpen) SelectionPopup(langs.map { it.second to it.third }, onPick = { i -> langOpen = false; if (langs[i].first != lang) { Language.set(ctx, langs[i].first); (ctx as? android.app.Activity)?.recreate() } }, onDismiss = { langOpen = false }, maxHeight = 300.dp)
    if (askLogout) MauiQuestion(stringResource(R.string.SignOut) + "\n" + stringResource(R.string.AreYouSure), stringResource(R.string.Yes), stringResource(R.string.No),
        onYes = { askLogout = false; scope.launch { signOut(); nav.navigate(R_.Main) { popUpTo(0) } } }, onNo = { askLogout = false })
}

@Composable
private fun ProfileRow(icon: String, text: String, style: TextStyle, onClick: () -> Unit) {
    Row(Modifier.clickable { Haptics.like(); onClick() }, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(32.dp)) { MauiImage(icon, Modifier.size(24.dp)) }; Spacer(Modifier.width(10.dp))
        Text(text, Modifier.weight(1f), style = style)
        Box(Modifier.width(24.dp), contentAlignment = Alignment.Center) { MauiImage("ic_arrow_right.png", Modifier.size(16.dp)) }
    }
}

@Composable
private fun SettingRow(text: String, style: TextStyle, value: (@Composable () -> Unit)?, onClick: () -> Unit) {
    Row(Modifier.clickable { Haptics.like(); onClick() }, verticalAlignment = Alignment.CenterVertically) {
        Text(text, Modifier.weight(1f), style = style)
        value?.invoke()
        Box(Modifier.width(24.dp), contentAlignment = Alignment.Center) { MauiImage("ic_arrow_right.png", Modifier.size(16.dp)) }
    }
}

suspend fun signOut() {
    val app = NinimumApp.instance
    Push.unregister()
    app.auth.logout(); app.session.signedOut(); app.api.token = ""; AppState.signedOut()
}

@Composable
private fun Section(content: @Composable () -> Unit) {
    Column(Modifier.padding(horizontal = 12.dp, vertical = 6.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White)) { content() }
}

@Composable
private fun MenuRow(icon: ImageVector?, text: String, tint: Color = Brand.Ink, trailing: (@Composable () -> Unit)? = null, onClick: () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) { Icon(icon, null, tint = if (tint == Brand.Ink) Brand.Gray else tint); Spacer(Modifier.width(14.dp)) } else Spacer(Modifier.width(38.dp))
        Text(text, color = tint, fontSize = 16.sp, modifier = Modifier.weight(1f))
        trailing?.invoke() ?: Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Brand.Hint)
    }
}

fun tashkentDate(value: String?) = tashkentTime(value).substringBefore(' ')

@Composable
fun CheckRow(value: Boolean, onChange: (Boolean) -> Unit, text: String) {
    Row(Modifier.fillMaxWidth().clickable { onChange(!value) }, verticalAlignment = Alignment.CenterVertically) {
        Icon(if (value) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank, null, tint = if (value) Brand.Red else Brand.Gray)
        Spacer(Modifier.width(10.dp)); Text(text, color = Brand.Ink, fontSize = 14.sp)
    }
}

// ---------------------------------------------------------------- simple account pages

/** MAUI form page: page header, content (padding 20,24, spacing 24), bottom button 56 high, radius 8, green when ready else grey. */
@Composable
private fun FormPage(title: String, button: String, busy: Boolean, ready: Boolean, onSubmit: () -> Unit, content: @Composable () -> Unit) {
    val nav = LocalNav.current
    Box(Modifier.fillMaxSize().background(Color.White)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
            PageHeader(title, onBack = { nav.popBackStack() })
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 24.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) { content() }
            Box(Modifier.navigationBarsPadding().padding(start = 15.dp, end = 15.dp, bottom = 24.dp).fillMaxWidth().height(56.dp).clip(RoundedCornerShape(8.dp))
                .background(if (ready) MauiColor.Green else Color(0xFFDADADA)).clickable(enabled = ready && !busy, onClick = onSubmit), contentAlignment = Alignment.Center) {
                Text(button, color = Color.White, fontSize = 18.sp, fontFamily = MauiFont.SfMedium)
            }
        }
        MauiLoading(busy)
    }
}

@Composable
private fun ErrorText(error: String?) { if (error != null) Text(error, color = Color(0xFFEA1111), fontSize = 15.sp, fontFamily = MauiFont.SfRegular) }

/** MAUI ChangePasswordPage. */
@Composable
fun ChangePasswordScreen() {
    val nav = LocalNav.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var current by remember { mutableStateOf("") }; var new by remember { mutableStateOf("") }; var repeat by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }; var error by remember { mutableStateOf<String?>(null) }
    FormPage(stringResource(R.string.ChangePassword), stringResource(R.string.Change), busy, ready = current.isNotBlank() && new.isNotBlank() && repeat.isNotBlank(), onSubmit = {
        error = when { new.length < 6 -> ctx.getString(R.string.PasswordMustContainAtLeast6Characters); new != repeat -> ctx.getString(R.string.PasswordsDoNotMatch); else -> null }
        if (error != null) return@FormPage
        busy = true
        scope.launch {
            val r = AppState.shop.changePassword(AppState.userId, current, new)
            if (r.ok) { val app = NinimumApp.instance; app.session.saved()?.let { app.session.signedIn(it.phone, new, null) }; toast("✓"); nav.popBackStack() }
            else error = r.message ?: ctx.getString(R.string.CouldNotChangeThePassword)
            busy = false
        }
    }) {
        Text(stringResource(R.string.ToChangeYourPasswordEnterYourCurrentPassword), fontSize = 17.sp, color = MauiColor.Title, fontFamily = MauiFont.SfRegular)
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            MauiInput(current, { current = it }, placeholder = stringResource(R.string.CurrentPassword), required = true, password = true, keyboard = KeyboardType.Password)
            MauiInput(new, { new = it }, placeholder = stringResource(R.string.NewPassword), required = true, password = true, keyboard = KeyboardType.Password)
            MauiInput(repeat, { repeat = it }, placeholder = stringResource(R.string.RepeatNewPassword), required = true, password = true, keyboard = KeyboardType.Password)
        }
        ErrorText(error)
    }
}

/** MAUI ChangePhoneNumberPage: current number, warning, new number, ownership tick → SMS code popup → saved (the server checks the code). */
@Composable
fun ChangePhoneScreen() {
    val nav = LocalNav.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val user by AppState.user.collectAsState()
    var phone by remember { mutableStateOf("") }; var agree by remember { mutableStateOf(false) }; var sms by remember { mutableStateOf(false) }; var smsError by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }; var error by remember { mutableStateOf<String?>(null) }
    FormPage(stringResource(R.string.ChangePhoneNumber), stringResource(R.string.Continue), busy, ready = phone.isNotBlank() && agree, onSubmit = {
        error = null
        if (!PhoneNumbers.isValid(phone)) { error = ctx.getString(R.string.InvalidPhoneNumberExample901234567); return@FormPage }
        busy = true
        scope.launch { val r = NinimumApp.instance.auth.sendCode(phone); if (r.ok) { smsError = null; sms = true } else error = r.message ?: ctx.getString(R.string.SMSWasNotSent); busy = false }
    }) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(R.string.YourCurrentPhoneNumber), fontSize = 17.sp, color = MauiColor.Gray)
            Text(prettyPhone(user?.phoneNumber), fontSize = 17.sp, color = MauiColor.Green)
        }
        Text(stringResource(R.string.EnterYourNewPhoneNumberTheNewNumber), fontSize = 17.sp, color = MauiColor.Title)
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(Color(0xFFFFF2F3)).padding(10.dp)) { Text(stringResource(R.string.AttentionAfterVerificationYouWillNeedToSign), fontSize = 13.sp, color = Color(0xFFEA1111)) }
        MauiInput(phone, { phone = it }, title = stringResource(R.string.NewPhoneNumber), placeholder = "90 123 45 67", required = true, keyboard = KeyboardType.Phone)
        Row(Modifier.clickable { agree = !agree }, verticalAlignment = Alignment.CenterVertically) {
            MauiImage(if (agree) "ic_check.png" else "ic_uncheck.png", Modifier.size(24.dp)); Spacer(Modifier.width(12.dp))
            Text(stringResource(R.string.IConfirmThatTheEnteredPhoneNumberBelongs), fontSize = 16.sp, color = MauiColor.Title)
        }
        ErrorText(error)
    }
    if (sms) SmsCodePopup(error = smsError, onDismiss = { sms = false }, onResend = { scope.launch { NinimumApp.instance.auth.sendCode(phone) } }, onConfirm = { code ->
        busy = true
        scope.launch {
            val r = AppState.shop.changePhone(AppState.userId, phone, code.trim())
            if (r.ok) {
                sms = false
                val app = NinimumApp.instance; val n = PhoneNumbers.normalize(phone)
                app.session.saved()?.let { app.session.signedIn(n, it.password, null) }
                AppState.user.value = AppState.user.value?.copy(phoneNumber = n); toast("✓"); nav.popBackStack()
            } else smsError = r.message ?: ctx.getString(R.string.CouldNotChangeThePhoneNumber)
            busy = false
        }
    })
}

@Composable
fun LanguageScreen() {
    val nav = LocalNav.current
    val ctx = LocalContext.current
    val current = Language.get(ctx)
    Column(Modifier.fillMaxSize().background(Color.White)) {
        TopBar(stringResource(R.string.Language), onBack = { nav.popBackStack() })
        listOf("uz" to stringResource(R.string.UzbekLanguage), "ru" to stringResource(R.string.RussianLanguage), "en" to stringResource(R.string.EnglishLanguage)).forEach { (code, name) ->
            Row(Modifier.fillMaxWidth().clickable { if (code != current) { Language.set(ctx, code); (ctx as? Activity)?.recreate() } }.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                RadioButton(code == current, null, colors = RadioButtonDefaults.colors(selectedColor = Brand.Red)); Spacer(Modifier.width(10.dp)); Text(name, fontSize = 16.sp, color = Brand.Ink)
            }
        }
    }
}

/** MAUI DeleteAccountPage: intro, "Why … * (select one or more)", reason ticks, other-reason box, thanks text, red button; native confirm. */
@Composable
fun DeleteAccountScreen() {
    val nav = LocalNav.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val reasons = listOf(R.string.PricesAreTooHighForMe, R.string.TheServiceDidNotProvideTheValueI, R.string.ICouldNotFindTheProductsOrOffers, R.string.TheAppIsDifficultToUse,
        R.string.INoLongerUseTheApp, R.string.IPreferAnotherServiceOrApp, R.string.IEncounteredTechnicalIssues, R.string.OtherReason).map { ctx.getString(it) }
    val chosen = remember { mutableStateListOf<String>() }
    var other by remember { mutableStateOf("") }; var busy by remember { mutableStateOf(false) }; var confirm by remember { mutableStateOf(false) }; var error by remember { mutableStateOf<String?>(null) }
    Box(Modifier.fillMaxSize().background(Color.White)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
            PageHeader(stringResource(R.string.DeleteAccount), onBack = { nav.popBackStack() })
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = 20.dp, top = 22.dp, end = 20.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(stringResource(R.string.BeforeDeletingYourAccountWeWouldLikeTo), fontSize = 15.sp, color = Color(0xFF55585E))
                Text(androidx.compose.ui.text.buildAnnotatedString {
                    append(ctx.getString(R.string.WhyDoYouWantToDeleteYourAccount))
                    pushStyle(androidx.compose.ui.text.SpanStyle(fontFamily = MauiFont.SfBold)); append(" * "); pop()
                    append(ctx.getString(R.string.SelectOneOrMoreReasons))
                }, fontSize = 18.sp, color = MauiColor.Title, fontFamily = MauiFont.SfMedium)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    reasons.forEach { r ->
                        Row(Modifier.fillMaxWidth().clickable { if (r in chosen) chosen -= r else chosen += r }.padding(horizontal = 4.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(r in chosen, { if (it) chosen += r else chosen -= r }, colors = CheckboxDefaults.colors(checkedColor = MauiColor.Red, uncheckedColor = MauiColor.Red), modifier = Modifier.size(24.dp))
                            Spacer(Modifier.width(10.dp)); Text(r, fontSize = 16.sp, color = MauiColor.Title)
                        }
                    }
                    if (reasons.last() in chosen) Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color(0xFFF5F6F8)).padding(horizontal = 12.dp).height(48.dp), contentAlignment = Alignment.CenterStart) {
                        androidx.compose.foundation.text.BasicTextField(other, { other = it }, Modifier.fillMaxWidth(), singleLine = true, textStyle = TextStyle(fontSize = 16.sp, color = MauiColor.Title))
                        if (other.isEmpty()) Text(stringResource(R.string.BrieflyDescribeTheReason) + " *", color = MauiColor.Gray, fontSize = 16.sp)
                    }
                }
                Text(stringResource(R.string.ThankYouForYourFeedbackAfterTheAccount), fontSize = 14.sp, color = Color(0xFF777A80), modifier = Modifier.padding(top = 4.dp))
                ErrorText(error)
                Box(Modifier.padding(top = 8.dp, bottom = 20.dp).fillMaxWidth().height(52.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFFEA1111)).clickable {
                    error = when { chosen.isEmpty() -> ctx.getString(R.string.SelectAtLeastOneReasonForDeletingThe); reasons.last() in chosen && other.isBlank() -> ctx.getString(R.string.OtherReasonIsSelectedPleaseBrieflyDescribeThe); else -> null }
                    if (error == null) confirm = true
                }, contentAlignment = Alignment.Center) { Text(stringResource(R.string.DeleteAccount), color = Color.White, fontSize = 17.sp, fontFamily = MauiFont.SfMedium) }
            }
        }
        MauiLoading(busy)
    }
    if (confirm) AlertDialog(onDismissRequest = { confirm = false }, containerColor = Color.White, title = { Text(stringResource(R.string.DeleteAccount), fontWeight = FontWeight.Bold) },
        text = { Text(stringResource(R.string.AfterTheAccountIsDeletedItCannotBe)) },
        confirmButton = { TextButton(onClick = {
            confirm = false; busy = true
            scope.launch {
                val text = (chosen.filter { it != reasons.last() } + listOfNotNull(other.trim().ifBlank { null })).joinToString("; ")
                val r = AppState.shop.deleteAccount(AppState.userId, text)
                if (r.ok) { toast(ctx.getString(R.string.AccountDeleted)); val app = NinimumApp.instance; app.session.signedOut(); app.api.token = ""; AppState.signedOut(); nav.navigate(R_.Main) { popUpTo(0) } }
                else error = r.message ?: ctx.getString(R.string.CouldNotDeleteTheAccountPleaseTryAgain)
                busy = false
            }
        }) { Text(stringResource(R.string.Delete), color = MauiColor.Red) } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text(stringResource(R.string.Cancel), color = MauiColor.Gray) } })
}

// ---------------------------------------------------------------- tariffs and promo

private fun tariffColor(i: Int) = when (i) { 0 -> Color(0xFF76B900); 1 -> Color(0xFFFF8700); else -> Color(0xFFFF403B) }

/** MAUI TariffsPage: one card (292 wide, coloured 3 px border, radius 30, coloured head with the name, "Oyiga", big price, ✓ benefits, round button). Only Silver is offered (MAUI ShowOtherTariffs = false). */
@Composable
fun TariffsScreen() {
    val nav = LocalNav.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var tariffs by remember { mutableStateOf<List<Tariff>?>(null) }
    var busy by remember { mutableStateOf(false) }
    val sub by AppState.subscription.collectAsState()
    LaunchedEffect(Unit) { tariffs = AppState.shop.tariffs().data.orEmpty().filter { it.tariffName?.trim().equals("Silver", true) } }
    val pager = androidx.compose.foundation.pager.rememberPagerState { tariffs?.size ?: 0 }
    Box(Modifier.fillMaxSize().background(Color.White)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().padding(top = 10.dp).verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
            PageHeader(stringResource(R.string.Tariffs), onBack = { nav.popBackStack() })
            val list = tariffs
            if (list != null && list.isEmpty()) Text(stringResource(R.string.CouldNotLoadTariffs), color = MauiColor.Gray, fontSize = 16.sp, modifier = Modifier.padding(top = 80.dp))
            if (!list.isNullOrEmpty()) {
                androidx.compose.foundation.pager.HorizontalPager(pager, Modifier.padding(top = 24.dp).height(585.dp), contentPadding = PaddingValues(horizontal = 34.dp)) { i ->
                    val t = list[i]; val color = tariffColor(i)
                    val current = AppState.hasTariff && sub?.tariffId == t.tariffId
                    val speed = t.tariffName.orEmpty().uppercase().let { n -> when { "PLATINUM" in n -> R.string.DeliveryWithinOneHour; "GOLD" in n -> R.string.DeliveryWithinThreeHours; "SILVER" in n -> R.string.DeliveryWithinTheDay; i == 0 -> R.string.DeliveryWithinTheDay; i == 1 -> R.string.DeliveryWithinThreeHours; else -> R.string.FastDelivery } }
                    val desc = (listOfNotNull(t.description?.takeIf { it.isNotBlank() }) + (if (t.useProductRules) t.productBenefits.map { "${it.productName}: ${it.discountPercent}%" } else emptyList()) +
                        listOfNotNull(t.recurringOrderDays?.takeIf { it > 0 }?.let { l("Davriy buyurtma: har $it kunda (rozilik bilan)", "Регулярный заказ: каждые $it дней (с согласия)", "Recurring order: every $it days (with consent)") })).joinToString("\n")
                    Box(Modifier.fillMaxSize().padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
                        Column(Modifier.width(292.dp).height(570.dp).clip(RoundedCornerShape(30.dp)).border(3.dp, color, RoundedCornerShape(30.dp)).background(Color.White)) {
                            Box(Modifier.fillMaxWidth().height(95.dp).background(color), contentAlignment = Alignment.Center) { Text(t.tariffName.orEmpty(), color = Color.White, fontSize = 32.sp, fontFamily = MauiFont.SfRegular) }
                            Column(Modifier.weight(1f).padding(start = 10.dp, top = 10.dp, end = 28.dp, bottom = 24.dp)) {
                                Text(stringResource(R.string.PerMonth), color = Color(0xFF20262E), fontSize = 15.sp, fontFamily = MauiFont.SfRegular)
                                Row(verticalAlignment = Alignment.Bottom) {
                                    Text(num(t.price), color = Color(0xFF20262E), fontSize = 54.sp, fontFamily = MauiFont.SfBold); Spacer(Modifier.width(6.dp))
                                    Text(stringResource(R.string.UZS), color = Color(0xFF20262E), fontSize = 22.sp, fontFamily = MauiFont.SfBold, modifier = Modifier.padding(bottom = 8.dp))
                                }
                                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Benefit("ic_check_circle.png", if (t.freeDelivery) stringResource(R.string.FreeDelivery) else l("Standart yetkazish", "Стандартная доставка", "Standard delivery"))
                                    Benefit("ic_check_circle.png", stringResource(speed))
                                    Benefit("ic_check_circle.png", stringResource(R.string.DiscountsFromOurPartners))
                                    Benefit(if (i == 0) "ic_uncheck_circle.png" else "ic_check_circle.png", stringResource(R.string.PartnerServices))
                                    if (desc.isNotBlank()) Benefit("ic_check_circle.png", desc)
                                }
                                Box(Modifier.padding(top = 10.dp).fillMaxWidth().height(58.dp).clip(RoundedCornerShape(28.dp)).background(color).clickable(enabled = !current && !busy) {
                                    busy = true
                                    scope.launch {
                                        val r = AppState.shop.tariffCheckout(AppState.userId, t.tariffId)
                                        if (r.ok && !r.data?.paymentUrl.isNullOrBlank()) { PaymentLinks.url = r.data!!.paymentUrl!!; nav.navigate(R_.payment("TARIFF", r.data!!.subscriptionId)) }
                                        else toast(r.message ?: ctx.getString(R.string.CouldNotStartTariffPayment))
                                        busy = false
                                    }
                                }, contentAlignment = Alignment.Center) {
                                    Text(stringResource(if (current) R.string.CurrentTariff else if (AppState.hasTariff) R.string.ChangeTariff else R.string.Buy), color = Color.White, fontSize = 20.sp, fontFamily = MauiFont.SfBold)
                                }
                            }
                        }
                    }
                }
                if (list.size > 1) Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    repeat(list.size) { Box(Modifier.size(if (it == pager.currentPage) 24.dp else 8.dp, 8.dp).clip(RoundedCornerShape(4.dp)).background(if (it == pager.currentPage) Color(0xFFFF4B4B) else Color(0xFFD8D8D8))) }
                }
                Text(stringResource(R.string.OurPartnersArePharmaciesAndRetailStoresYou), color = Color(0xFF9C9CA3), fontSize = 14.sp, fontFamily = MauiFont.SfMedium, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(start = 38.dp, top = 12.dp, end = 38.dp, bottom = 24.dp))
            }
        }
        MauiLoading(tariffs == null || busy)
    }
}

@Composable
private fun Benefit(icon: String, text: String) {
    Row {
        Box(Modifier.width(32.dp).padding(top = 3.dp)) { MauiImage(icon, Modifier.size(22.dp)) }; Spacer(Modifier.width(14.dp))
        Text(text, color = Color(0xFF20262E), fontSize = 17.sp, fontFamily = MauiFont.SfRegular)
    }
}

@Composable
private fun TariffLine(label: String, value: String, valueColor: Color = MauiColor.Title) {
    Row { Text(label, fontSize = 17.sp, color = MauiColor.Gray, fontFamily = MauiFont.SfRegular); Spacer(Modifier.width(10.dp)); Text(value, fontSize = 17.sp, color = valueColor, fontFamily = MauiFont.SfMedium) }
}

/** MAUI MyTariffPage: orange-bordered box with status/plan/dates/price, change and cancel buttons; or the "no tariff" box; tariff history (opens on tap). Cancelling keeps the plan until it ends. */
@Composable
fun MyTariffScreen() {
    val nav = LocalNav.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val sub by AppState.subscription.collectAsState()
    val ref by AppState.referral.collectAsState()
    var confirm by remember { mutableStateOf(false) }
    var history by remember { mutableStateOf<List<uz.ninimum.shared.Subscription>>(emptyList()) }
    var historyOpen by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) { AppState.refreshTariff(); history = AppState.shop.subscriptionList(AppState.userId).data.orEmpty().filter { !it.startDate.isNullOrBlank() && it.subscriptionId != AppState.subscription.value?.takeIf { AppState.hasTariff }?.subscriptionId }; loading = false }
    fun remaining(end: String?): String {
        val d = runCatching { java.time.LocalDate.parse(tashkentDate(end), java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy")) }.getOrNull() ?: return ""
        val days = java.time.temporal.ChronoUnit.DAYS.between(java.time.LocalDate.now(java.time.ZoneId.of("Asia/Tashkent")), d).coerceAtLeast(0)
        return ctx.getString(R.string.DaysRemaining, days.toInt())
    }
    val price = { p: Int -> num(p) + " " + ctx.getString(R.string.UZS) }
    Box(Modifier.fillMaxSize().background(Color.White)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            PageHeader(stringResource(R.string.MyTariff), onBack = { nav.popBackStack() })
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 24.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
                val s = sub
                if (s != null && AppState.hasTariff) Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).border(1.dp, Color(0xFFF78A08), RoundedCornerShape(10.dp)).background(Color.White).padding(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    TariffLine(stringResource(R.string.Status), stringResource(R.string.Active), Color(0xFF16A34A))
                    TariffLine(stringResource(R.string.TariffPlan), s.tariffName.orEmpty())
                    TariffLine(stringResource(R.string.SubscriptionDate), tashkentDate(s.startDate))
                    TariffLine(stringResource(R.string.UntilTariffEnds), remaining(s.endDate))
                    TariffLine(stringResource(R.string.Price), price(s.price))
                    TariffLine(stringResource(R.string.TariffEndDate), tashkentDate(s.endDate))
                    if (ref?.promoMode != true) Box(Modifier.padding(top = 6.dp).fillMaxWidth().height(54.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFFFF4A3F)).clickable { nav.navigate(R_.Tariffs) }, contentAlignment = Alignment.Center) {
                        Text(stringResource(R.string.ChangeTariff), color = Color.White, fontSize = 17.sp, fontFamily = MauiFont.SfBold)
                    }
                    if (s.cancelled) Text(l("Tarif bekor qilingan. ${tashkentDate(s.endDate)} gacha amal qiladi.", "Тариф отменён. Действует до ${tashkentDate(s.endDate)}.", "Plan cancelled. Valid until ${tashkentDate(s.endDate)}."), color = Color(0xFFB45309), fontSize = 16.sp, fontFamily = MauiFont.SfMedium)
                    else Box(Modifier.fillMaxWidth().height(54.dp).clip(RoundedCornerShape(12.dp)).border(1.dp, Color(0xFFFF4A3F), RoundedCornerShape(12.dp)).background(Color.White).clickable { confirm = true }, contentAlignment = Alignment.Center) {
                        Text(stringResource(R.string.CancelTariff), color = Color(0xFFFF4A3F), fontSize = 17.sp, fontFamily = MauiFont.SfBold)
                    }
                } else if (!loading) Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color(0xFFF7F8FB)).border(1.dp, Color(0xFFDADADA), RoundedCornerShape(10.dp)).padding(18.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text(stringResource(R.string.YouDoNotHaveAnActiveTariffPlease), color = MauiColor.Title, fontSize = 17.sp, fontFamily = MauiFont.SfRegular)
                    Box(Modifier.fillMaxWidth().height(54.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFFFF4A3F)).clickable { nav.navigate(R_.Tariffs) }, contentAlignment = Alignment.Center) {
                        Text(stringResource(R.string.SubscribeToATariff_1c0091), color = Color.White, fontSize = 17.sp, fontFamily = MauiFont.SfBold)
                    }
                }
                if (history.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.clickable { historyOpen = !historyOpen }, verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.TariffHistory), fontFamily = MauiFont.SfMedium, fontSize = 15.sp, color = MauiColor.Gray); Spacer(Modifier.width(14.dp))
                        MauiImage(if (historyOpen) "ic_arrow_up.png" else "ic_arrow_down.png", Modifier.size(24.dp))
                    }
                    if (historyOpen) history.forEach { h ->
                        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color(0xFFF7F8FB)).border(1.dp, Color(0xFFDADADA), RoundedCornerShape(10.dp)).padding(10.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            TariffLine(stringResource(R.string.TariffPlan), h.tariffName.orEmpty())
                            TariffLine(stringResource(R.string.SubscriptionDate), tashkentDate(h.startDate))
                            if (!h.endDate.isNullOrBlank()) TariffLine(stringResource(R.string.SubscriptionEndDate), tashkentDate(h.endDate))
                            TariffLine(stringResource(R.string.Price), price(h.price))
                        }
                    }
                }
            }
        }
        MauiLoading(loading)
    }
    if (confirm) AlertDialog(onDismissRequest = { confirm = false }, containerColor = Color.White, title = { Text(stringResource(R.string.CancelTariff), fontWeight = FontWeight.Bold) },
        text = { Text(stringResource(R.string.CancelTariffConfirmation)) },
        confirmButton = { TextButton(onClick = { confirm = false; scope.launch { val r = AppState.shop.cancelSubscription(AppState.userId, sub!!.subscriptionId); if (r.ok) AppState.refreshTariff() else toast(r.message ?: ctx.getString(R.string.CouldNotCancelTariff)) } }) { Text(stringResource(R.string.CancelTariff), color = MauiColor.Red) } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text(stringResource(R.string.DoNotCancel), color = MauiColor.Gray) } })
}

/** MAUI InvitePage: tariff line (green), explanation, orange-bordered code box with Share / Copy, progress "n / m do‘st". */
@Composable
fun InviteScreen() {
    val nav = LocalNav.current
    val ctx = LocalContext.current
    var ref by remember { mutableStateOf<uz.ninimum.shared.Referral?>(null) }
    val sub by AppState.subscription.collectAsState()
    LaunchedEffect(Unit) { ref = AppState.shop.referral().data; AppState.refreshTariff() }
    Box(Modifier.fillMaxSize().background(Color.White)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            PageHeader(l("Do‘stlarni taklif qilish", "Пригласить друзей", "Invite friends"), onBack = { nav.popBackStack() })
            val r = ref
            if (r != null) Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 24.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                val needed = r.friendsNeeded.coerceAtLeast(1)
                if (AppState.hasTariff && sub != null) Text(l("${sub!!.tariffName} tarifingiz ${tashkentDate(sub!!.endDate)} gacha faol", "Ваш тариф ${sub!!.tariffName} активен до ${tashkentDate(sub!!.endDate)}", "Your ${sub!!.tariffName} plan is active until ${tashkentDate(sub!!.endDate)}"),
                    fontFamily = MauiFont.SfMedium, fontSize = 17.sp, color = Color(0xFF16A34A))
                Text(if (r.rewarded) l("Siz bir oylik tarifni oldingiz. Rahmat!", "Вы получили тариф на месяц. Спасибо!", "You have received your free month. Thank you!")
                    else l("Chegirma narxida xarid qilish uchun $needed ta do‘stingizni taklif qiling. Do‘stingiz ro‘yxatdan o‘tishda kodingizni kiritsa, 1 oy tarif unga bepul beriladi. $needed ta do‘st kiritgach, 1 oy tarif sizga ham bepul beriladi.",
                        "Чтобы покупать со скидкой, пригласите друзей: $needed. Друг вводит ваш код при регистрации и получает тариф на 1 месяц бесплатно. Когда код введут $needed друзей, вы тоже получите 1 месяц бесплатно.",
                        "To buy at the discount price, invite $needed friends. A friend who enters your code at registration gets 1 free month. Once $needed friends have entered it, you get 1 free month too."),
                    fontFamily = MauiFont.SfRegular, fontSize = 17.sp, color = MauiColor.Title)
                val code = r.code ?: "—"
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).border(1.dp, Color(0xFFF78A08), RoundedCornerShape(10.dp)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text(l("Sizning promo kodingiz", "Ваш промокод", "Your promo code"), fontFamily = MauiFont.SfRegular, fontSize = 17.sp, color = MauiColor.Gray)
                    Text(code, fontFamily = MauiFont.SfBold, fontSize = 30.sp, color = MauiColor.Title)
                    if (!r.code.isNullOrBlank()) {
                        val text = l("Ninimum ilovasini o‘rnating va ro‘yxatdan o‘tishda $code promo kodini kiriting: 1 oy tarif bepul!", "Установите приложение Ninimum и при регистрации введите промокод $code: тариф на 1 месяц бесплатно!", "Install the Ninimum app and enter promo code $code at registration: 1 free month!")
                        Box(Modifier.fillMaxWidth().height(54.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFFFF4A3F)).clickable { ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null)) }, contentAlignment = Alignment.Center) {
                            Text(l("Do‘stlarga yuborish", "Отправить друзьям", "Send to friends"), color = Color.White, fontSize = 17.sp, fontFamily = MauiFont.SfBold)
                        }
                        Box(Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(12.dp)).border(1.dp, Color(0xFFFF4A3F), RoundedCornerShape(12.dp)).clickable {
                            (ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(android.content.ClipData.newPlainText("code", code)); toast("✓")
                        }, contentAlignment = Alignment.Center) { Text(l("Nusxa olish", "Скопировать", "Copy"), color = Color(0xFFFF4A3F), fontSize = 16.sp, fontFamily = MauiFont.SfMedium) }
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(l("${r.friendsCount} / $needed do‘st", "Друзей: ${r.friendsCount} из $needed", "${r.friendsCount} of $needed friends"), fontFamily = MauiFont.SfMedium, fontSize = 18.sp, color = MauiColor.Title)
                    androidx.compose.material3.LinearProgressIndicator(progress = { (r.friendsCount.toFloat() / needed).coerceAtMost(1f) }, modifier = Modifier.fillMaxWidth(), color = Color(0xFF16A34A), trackColor = Color(0xFFE5E5E5))
                }
            }
        }
        MauiLoading(ref == null)
    }
}
