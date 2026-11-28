package com.ninimum.app.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.rememberCameraPositionState
import com.ninimum.app.AppState
import com.ninimum.app.Geo
import com.ninimum.app.Language
import com.ninimum.app.NinimumApp
import com.ninimum.app.R
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch
import uz.ninimum.shared.LoginResult
import uz.ninimum.shared.NETWORK_ERROR
import uz.ninimum.shared.PhoneNumbers
import uz.ninimum.shared.RegisterRequest

private fun firstRun(ctx: android.content.Context) = ctx.getSharedPreferences("ninimum_settings", 0).getBoolean("IsFirstRun", true)

/** Launch (MAUI AppEntryShell): first run → Hudud/Til page; saved sign-in → automatic sign-in; otherwise the app as a guest. */
@Composable
fun StartScreen(onSignedIn: () -> Unit, onNeedLogin: () -> Unit) {
    val nav = LocalNav.current
    val ctx = LocalContext.current
    LaunchedEffect(Unit) {
        if (firstRun(ctx)) { nav.navigate(R_.FirstLaunch) { popUpTo(0) }; return@LaunchedEffect }
        val app = NinimumApp.instance
        val saved = app.session.saved()
        if (saved != null) {
            val r = app.auth.login(saved.phone, saved.password, deviceToken = saved.deviceToken)
            if (r is LoginResult.SignedIn) { app.session.signedIn(saved.phone, saved.password, r.user.deviceToken); AppState.signedIn(r.user) }
        }
        onSignedIn()   // signed in or guest: the shop opens either way (guests sign in when they need to)
    }
    Box(Modifier.fillMaxSize().background(Color.White), contentAlignment = Alignment.Center) { MauiImage("logo.png", Modifier.size(130.dp)) }
}

@Composable
private fun NinimumWordmark(size: Int = 36) {
    Text(buildAnnotatedString {
        withStyle(SpanStyle(color = MauiColor.Red)) { append("Ninimum") }
        withStyle(SpanStyle(color = MauiColor.Title)) { append(".") }
        withStyle(SpanStyle(color = MauiColor.Red)) { append("uz") }
    }, fontSize = size.sp, fontWeight = FontWeight.Black)
}

/** MAUI StartPage: logo 130, "Ninimum.uz", Hudud and Til fields, "Davom etish", version. */
@Composable
fun FirstLaunchScreen() {
    val nav = LocalNav.current
    val ctx = LocalContext.current
    var langOpen by remember { mutableStateOf(false) }
    val lang = Language.get(ctx)
    val langs = listOf(Triple("uz", "O'zbekcha", "flag_uz.png"), Triple("ru", "Русский", "flag_ru.png"), Triple("en", "English", "flag_en.png"))
    val current = langs.first { it.first == lang }
    Column(Modifier.fillMaxSize().background(Color.White).statusBarsPadding().navigationBarsPadding().padding(horizontal = 30.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.weight(1f))
        MauiImage("logo.png", Modifier.size(130.dp)); Spacer(Modifier.height(20.dp))
        Text("Ninimum.uz", fontSize = 36.sp, color = Color.Red, fontWeight = FontWeight.Black)
        Spacer(Modifier.height(30.dp))
        MauiInput("Qashqadaryo", {}, title = stringResource(R.string.Region_2bb95f), readOnly = true)
        Spacer(Modifier.height(12.dp))
        MauiInput(current.second, {}, title = stringResource(R.string.Language_802fc1), middleImage = current.third, readOnly = true, onTap = { langOpen = true })
        Spacer(Modifier.height(40.dp))
        MauiButton(stringResource(R.string.Continue), { nav.navigate(R_.Onboarding) }, color = MauiColor.RedButton, image = "right.png")
        Spacer(Modifier.weight(1f))
        Text("v. " + runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull().orEmpty(), fontFamily = MauiFont.SfRegular, fontSize = 17.sp, color = MauiColor.Gray)
        Spacer(Modifier.height(50.dp))
    }
    if (langOpen) SelectionPopup(langs.map { it.second to it.third }, onPick = { i ->
        langOpen = false
        if (langs[i].first != lang) { Language.set(ctx, langs[i].first); (ctx as? android.app.Activity)?.recreate() }
    }, onDismiss = { langOpen = false }, maxHeight = 240.dp)
}

/** MAUI OnboardingPage: 4 red gradient cards (radius 30, 450 high), custom dots, grey description, "Boshlash" on the last card. */
@Composable
fun OnboardingScreen() {
    val nav = LocalNav.current
    val ctx = LocalContext.current
    data class Slide(val title: Int, val big: String, val desc: Int, val image: String)
    val slides = listOf(
        Slide(R.string.OnboardingDiscountTitle, "15%", R.string.OnboardingDiscountDescription, "onboarding_discount.png"),
        Slide(R.string.OnboardingOfferTitle, "50%", R.string.OnboardingOfferDescription, "onboarding_offer.png"),
        Slide(R.string.OnboardingBabyTitle, stringResource(R.string.OnboardingBabyBigText), R.string.OnboardingBabyDescription, "onboarding_baby.png"),
        Slide(R.string.OnboardingOnlineTitle, stringResource(R.string.OnboardingOnlineBigText), R.string.OnboardingOnlineDescription, "onboarding_online.png"))
    val pager = rememberPagerState { slides.size }
    fun finish() { ctx.getSharedPreferences("ninimum_settings", 0).edit().putBoolean("IsFirstRun", false).apply(); nav.navigate(R_.Main) { popUpTo(0) } }
    Column(Modifier.fillMaxSize().background(Color.White).statusBarsPadding().navigationBarsPadding().padding(top = 10.dp, bottom = 24.dp)) {
        Text(stringResource(R.string.Skip), Modifier.align(Alignment.End).padding(top = 10.dp, end = 28.dp).clickable { finish() }, color = Color(0xFFB7B7BC), fontSize = 16.sp, fontFamily = MauiFont.SfRegular)
        HorizontalPager(pager, Modifier.padding(top = 28.dp).fillMaxWidth()) { i ->
            val s = slides[i]
            Box(Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(450.dp).clip(RoundedCornerShape(30.dp)).background(Brush.linearGradient(listOf(Color(0xFFFF4747), Color(0xFFFF5C56)))).padding(start = 18.dp, top = 22.dp, end = 18.dp, bottom = 18.dp)) {
                MauiImage(s.image, Modifier.align(Alignment.BottomEnd).padding(end = 20.dp).size(185.dp))
                Column(Modifier.padding(start = 10.dp, top = 10.dp)) {
                    Text(stringResource(s.title).replace("\\n", "\n"), color = Color.White, fontSize = 20.sp, fontFamily = MauiFont.SfBold)
                    Spacer(Modifier.height(10.dp))
                    Text(s.big, color = Color.White, fontSize = 52.sp, fontFamily = MauiFont.SfBold, maxLines = 1)
                }
            }
        }
        Row(Modifier.align(Alignment.CenterHorizontally).padding(top = 18.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            repeat(slides.size) { i -> Box(Modifier.height(8.dp).width(if (i == pager.currentPage) 24.dp else 8.dp).clip(RoundedCornerShape(4.dp)).background(if (i == pager.currentPage) MauiColor.Red else Color(0xFFE3E3E6))) }
        }
        Text(stringResource(slides[pager.currentPage].desc).replace("\\n", "\n"), Modifier.fillMaxWidth().padding(start = 38.dp, top = 24.dp, end = 38.dp), color = Color(0xFF9C9CA3), fontFamily = MauiFont.SfRegular, fontSize = 17.sp, textAlign = TextAlign.Center, maxLines = 3)
        if (pager.currentPage == slides.lastIndex) MauiButton(stringResource(R.string.Start), { finish() }, color = MauiColor.RedButton, image = "right.png", modifier = Modifier.padding(start = 24.dp, top = 24.dp, end = 24.dp))
    }
}

/** MAUI LoginPage: logo, "Ninimum.uz", grey text, phone and password pills, red "Paroldni unutdingizmi?", red "Kirish", green "Ro‘yxatdan o‘tish". */
@Composable
fun LoginScreen(onSignedIn: () -> Unit) {
    val app = NinimumApp.instance
    val nav = LocalNav.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var phone by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var sms by remember { mutableStateOf(false) }
    var smsError by remember { mutableStateOf<String?>(null) }
    var alert by remember { mutableStateOf<String?>(null) }
    fun fail(code: String, message: String?) = when (code) {
        "PASSWORD_IS_NOT_MATCHED" -> ctx.getString(R.string.IncorrectPassword); "USER_NOT_EXIST" -> ctx.getString(R.string.UserNotFound)
        NETWORK_ERROR -> ctx.getString(R.string.NoInternetConnection); else -> message ?: ctx.getString(R.string.AnErrorOccurred)
    }
    suspend fun finish(r: LoginResult.SignedIn) { app.session.signedIn(PhoneNumbers.normalize(phone), password, r.user.deviceToken); AppState.signedIn(r.user); onSignedIn() }
    Box(Modifier.fillMaxSize().background(Color.White)) {
        Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).statusBarsPadding().padding(start = 30.dp, top = 70.dp, end = 30.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)) {
            Column(Modifier.align(Alignment.CenterHorizontally), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(20.dp)) {
                MauiImage("logo.png", Modifier.size(130.dp)); NinimumWordmark()
            }
            Text(stringResource(R.string.AllAppFeaturesAreAvailableOnlyToRegistered).replace("\\n", "\n"), Modifier.fillMaxWidth(), textAlign = TextAlign.Center, color = MauiColor.Gray, fontFamily = MauiFont.SfRegular, fontSize = 15.sp)
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                MauiInput(phone, { phone = it }, title = stringResource(R.string.PhoneNumber), required = true, leftIcon = "ic_phone.png", keyboard = KeyboardType.Phone)
                MauiInput(password, { password = it }, title = stringResource(R.string.Password), required = true, leftIcon = "ic_lock.png", password = true)
            }
            Text(stringResource(R.string.ForgotYourPassword), Modifier.clickable { nav.navigate(R_.forgot(phone)) }, color = MauiColor.Red, fontFamily = MauiFont.SfRegular, fontSize = 17.sp)
            MauiButton(stringResource(R.string.SignIn), image = "right.png", onClick = {
                when {
                    phone.isBlank() -> alert = ctx.getString(R.string.EnterPhoneNumber)
                    password.isBlank() -> alert = ctx.getString(R.string.PleaseEnterPassword)
                    else -> { busy = true; scope.launch {
                        when (val r = app.auth.login(phone, password, deviceToken = app.session.deviceToken())) {
                            is LoginResult.SignedIn -> finish(r)
                            LoginResult.SmsSent -> { smsError = null; sms = true }
                            is LoginResult.Failed -> alert = fail(r.code, r.message)
                        }
                        busy = false
                    } }
                }
            })
            Text(stringResource(R.string.IfYouHaveNotRegisteredYet), Modifier.fillMaxWidth(), textAlign = TextAlign.Center, color = MauiColor.Gray, fontFamily = MauiFont.SfRegular, fontSize = 17.sp)
            MauiButton(stringResource(R.string.Register), { nav.navigate(R_.Authorization) }, color = MauiColor.Green)
        }
        MauiLoading(busy)
    }
    if (sms) SmsCodePopup(error = smsError, onDismiss = { sms = false },
        onConfirm = { code -> if (code.length < 4) smsError = ctx.getString(R.string.IncorrectCode) else { busy = true; scope.launch {
            when (val r = app.auth.login(phone, password, smsCode = code)) { is LoginResult.SignedIn -> { sms = false; finish(r) }; is LoginResult.Failed -> smsError = r.message ?: ctx.getString(R.string.IncorrectCode); else -> smsError = ctx.getString(R.string.IncorrectCode) }
            busy = false } } },
        onResend = { scope.launch { app.auth.login(phone, password) } })
    alert?.let { MauiAlert(stringResource(R.string.Error), it) { alert = null } }
}

/** MAUI alert: title, text, OK (DisplayAlert). */
@Composable
fun MauiAlert(title: String, text: String, onOk: () -> Unit) {
    androidx.compose.material3.AlertDialog(onDismissRequest = onOk, containerColor = Color.White, title = { Text(title, fontWeight = FontWeight.Bold) }, text = { Text(text) },
        confirmButton = { androidx.compose.material3.TextButton(onClick = onOk) { Text(stringResource(R.string.Ok), color = MauiColor.Red) } })
}

/** MAUI AuthorizationPage: phone → "Yuborish" → SMS code popup → registration page. */
@Composable
fun AuthorizationScreen() {
    val nav = LocalNav.current
    val ctx = LocalContext.current
    val app = NinimumApp.instance
    val scope = rememberCoroutineScope()
    var phone by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var sms by remember { mutableStateOf(false) }
    var smsError by remember { mutableStateOf<String?>(null) }
    var alert by remember { mutableStateOf<String?>(null) }
    Box(Modifier.fillMaxSize().background(Color.White)) {
        Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).statusBarsPadding().padding(start = 20.dp, top = 20.dp, end = 30.dp, bottom = 50.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
            PageHeader(stringResource(R.string.Authorization), onBack = { nav.popBackStack() })
            GrayText(stringResource(R.string.PleaseEnterYourPhoneNumber))
            MauiInput(phone, { phone = it }, title = stringResource(R.string.PhoneNumber), required = true, leftIcon = "ic_phone.png", keyboard = KeyboardType.Phone)
            MauiButton(stringResource(R.string.Send), image = "right.png", onClick = {
                if (!PhoneNumbers.isValid(phone)) { alert = ctx.getString(R.string.InvalidPhoneNumberExample901234567); return@MauiButton }
                busy = true; scope.launch { val r = app.auth.sendCode(phone); if (r.ok) { smsError = null; sms = true } else alert = r.message ?: ctx.getString(R.string.SMSWasNotSent); busy = false }
            })
            GrayText(stringResource(R.string.YouCanUseThePlatformWithThisPhone))
        }
        MauiLoading(busy)
    }
    if (sms) SmsCodePopup(error = smsError, onDismiss = { sms = false }, onResend = { scope.launch { app.auth.sendCode(phone) } },
        onConfirm = { code -> busy = true; scope.launch {
            val r = app.auth.checkCode(phone, code)
            if (r.ok) { sms = false; nav.navigate(R_.register(PhoneNumbers.normalize(phone), code)) } else smsError = r.message ?: ctx.getString(R.string.IncorrectCode)
            busy = false } })
    alert?.let { MauiAlert(stringResource(R.string.Error), it) { alert = null } }
}

@Composable
fun GrayText(text: String, size: Int = 17) = Text(text.replace("\\n", "\n"), Modifier.fillMaxWidth(), textAlign = TextAlign.Center, color = MauiColor.Gray, fontFamily = MauiFont.SfRegular, fontSize = size.sp, letterSpacing = (size / 100f).sp)

/** MAUI RegisterPage: Ism*, Familiya, Manzil* (map), Parol*, Parol takroriy*, promo code (promo period), agreement tick, red "Ro‘yxatdan o‘tish". */
@Composable
fun RegisterScreen(phone: String, code: String) {
    val nav = LocalNav.current
    val ctx = LocalContext.current
    val app = NinimumApp.instance
    val scope = rememberCoroutineScope()
    var first by remember { mutableStateOf("") }; var last by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }; var repeat by remember { mutableStateOf("") }
    var promo by remember { mutableStateOf("") }; var agree by remember { mutableStateOf(false) }
    var address by remember { mutableStateOf<AppState.PickedAddress?>(null) }
    var busy by remember { mutableStateOf(false) }; var alert by remember { mutableStateOf<String?>(null) }; var welcome by remember { mutableStateOf<String?>(null) }
    val ref by AppState.referral.collectAsState()
    val picked by AppState.pickedAddress.collectAsState()
    LaunchedEffect(picked) { picked?.let { address = it; AppState.pickedAddress.value = null } }
    LaunchedEffect(Unit) { AppState.referral.value = AppState.shop.referralSettings().data ?: AppState.referral.value }
    Box(Modifier.fillMaxSize().background(Color.White)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
            PageHeader(stringResource(R.string.Register), onBack = { nav.popBackStack() }, modifier = Modifier.height(50.dp))
            Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 20.dp, top = 10.dp, end = 30.dp, bottom = 50.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                GrayText(stringResource(R.string.ToUseAllFeaturesOfThisAppPlease))
                MauiInput(first, { first = it }, title = stringResource(R.string.FirstName_231ae8), required = true, leftIcon = "ic_user.png")
                MauiInput(last, { last = it }, title = stringResource(R.string.LastName_f40b4b), leftIcon = "ic_user.png")
                MauiInput(address?.address.orEmpty(), {}, title = stringResource(R.string.Address), required = true, leftIcon = "ic_location.png", readOnly = true, onTap = { nav.navigate(R_.Address) })
                MauiInput(password, { password = it }, title = stringResource(R.string.Password), required = true, leftIcon = "ic_lock.png", password = true)
                MauiInput(repeat, { repeat = it }, title = stringResource(R.string.RepeatPassword_b7aca1), required = true, leftIcon = "ic_lock.png", password = true)
                if (ref?.promoMode == true) MauiInput(promo, { promo = it.uppercase().trim() }, title = l("Promo kod (ixtiyoriy)", "Промокод (необязательно)", "Promo code (optional)"), leftIcon = "ic_user.png")
                Row(Modifier.padding(start = 20.dp).clickable { agree = !agree }, verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.width(30.dp)) { MauiImage(if (agree) "ic_check.png" else "ic_uncheck.png", Modifier.size(24.dp)) }
                    Spacer(Modifier.width(12.dp))
                    Text(stringResource(R.string.IConfirmThatAllEnteredInformationIsCorrect), color = MauiColor.Title, fontFamily = MauiFont.SfRegular, fontSize = 17.sp, letterSpacing = 0.17.sp)
                }
                MauiButton(stringResource(R.string.Register), image = "right.png", onClick = {
                    val a = address
                    alert = when {
                        first.isBlank() -> ctx.getString(R.string.FirstName_231ae8) + " *"
                        a == null -> ctx.getString(R.string.PleaseSelectYourAddress)
                        password.isBlank() -> ctx.getString(R.string.PleaseEnterPassword)
                        password.length < 6 -> ctx.getString(R.string.PasswordMustContainAtLeast6Characters)
                        repeat.isBlank() -> ctx.getString(R.string.PleaseConfirmPassword)
                        !agree -> ctx.getString(R.string.PleaseSelectTheConfirmationCheckbox)
                        password != repeat -> ctx.getString(R.string.PasswordsDoNotMatch)
                        else -> null
                    }
                    if (alert == null) { busy = true; scope.launch {
                        val r = app.auth.register(RegisterRequest(regionId = 1, firstName = first.trim(), lastName = last.trim(), latitude = a!!.latitude, longitude = a.longitude, address = a.address, phoneNumber = phone, password = password, referralCode = promo.ifBlank { null }, smsCode = code))
                        if (!r.ok) { alert = r.message ?: ctx.getString(R.string.CouldNotRegister); busy = false; return@launch }
                        app.session.signedIn(phone, password, r.data?.deviceToken)
                        val login = app.auth.login(phone, password, deviceToken = r.data?.deviceToken)
                        if (login is LoginResult.SignedIn) {
                            AppState.signedIn(login.user)
                            val sub = AppState.shop.activeSubscription(login.user.id ?: 0).data
                            if (sub != null && sub.subscriptionStatus.equals("ACTIVE", true)) welcome = "${sub.tariffName} · ${tashkentDate(sub.endDate)}" else nav.navigate(R_.Main) { popUpTo(0) }
                        } else nav.navigate(R_.Login) { popUpTo(0) }
                        busy = false
                    } }
                })
                GrayText(stringResource(R.string.EnteringAnotherPersonSInformationMayViolateThe))
            }
        }
        MauiLoading(busy)
    }
    alert?.let { MauiAlert(stringResource(R.string.Warning), it) { alert = null } }
    welcome?.let { w -> MauiAlert(l("Tabriklaymiz!", "Поздравляем!", "Congratulations!"), l("Sizga bepul tarif berildi: $w gacha.", "Вам подарен тариф: до $w.", "You got a free plan: until $w.")) { nav.navigate(R_.Main) { popUpTo(0) } } }
}

/** MAUI ForgotPasswordPage: phone from the login page (read-only), "Vaqtinchalik parol yuborish". */
@Composable
fun ForgotPasswordScreen(phone: String) {
    val nav = LocalNav.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var number by remember { mutableStateOf(phone) }
    var busy by remember { mutableStateOf(false) }; var alert by remember { mutableStateOf<Pair<String, String>?>(null) }; var sent by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize().background(Color.White)) {
        Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).statusBarsPadding().padding(start = 20.dp, top = 20.dp, end = 30.dp, bottom = 50.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
            PageHeader(stringResource(R.string.ResetPassword), onBack = { nav.popBackStack() })
            GrayText(stringResource(R.string.ANewTemporaryPasswordWillBeSentBy))
            MauiInput(number, { number = it }, title = stringResource(R.string.PhoneNumber), required = true, leftIcon = "ic_phone.png", keyboard = KeyboardType.Phone, readOnly = phone.isNotBlank())
            MauiButton(stringResource(R.string.SendTemporaryPassword), image = "right.png", onClick = {
                if (number.isBlank()) { alert = ctx.getString(R.string.Error) to ctx.getString(R.string.EnterYourPhoneNumberFirst); return@MauiButton }
                busy = true; scope.launch { val r = AppState.shop.sendTemporaryPassword(number); if (r.ok) sent = true else alert = ctx.getString(R.string.Error) to (r.message ?: ctx.getString(R.string.CouldNotSendTheTemporaryPassword)); busy = false }
            })
            GrayText(stringResource(R.string.AfterReceivingTheSMSSignInWithThis), 16)
        }
        MauiLoading(busy)
    }
    alert?.let { (t, m) -> MauiAlert(t, m) { alert = null } }
    if (sent) MauiAlert(stringResource(R.string.Information), stringResource(R.string.ATemporaryPasswordWasSentToYourPhone)) { nav.popBackStack() }
}

/**
 * MAUI AddressPage: map with the "Qashqadaryo • Shahrisabz" chip, red centre pin, round ➤ my-location button and the
 * white bottom panel (search field + "Xarita", hint, "Mening joylashuvim", red "Saqlash").
 */
@SuppressLint("MissingPermission")
@OptIn(kotlinx.coroutines.FlowPreview::class)
@Composable
fun AddressPickerScreen() {
    val nav = LocalNav.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val start = AppState.user.value?.let { u -> if (u.latitude != null && u.longitude != null && Geo.inArea(u.latitude!!, u.longitude!!)) LatLng(u.latitude!!, u.longitude!!) else null } ?: LatLng(39.0578, 66.8342)
    val camera = rememberCameraPositionState { position = CameraPosition.fromLatLngZoom(start, 16f) }
    var text by remember { mutableStateOf("") }
    var picked by remember { mutableStateOf<AppState.PickedAddress?>(null) }
    var outside by remember { mutableStateOf(false) }
    var userMoved by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        snapshotFlow { camera.isMoving to camera.position.target }.debounce(450).collect { (moving, t) ->
            if (!moving && userMoved) {
                outside = !Geo.inArea(t.latitude, t.longitude)
                if (!outside) { val a = Geo.address(t.latitude, t.longitude); if (a.isNotBlank()) { text = a; picked = AppState.PickedAddress(a, t.latitude, t.longitude) } } else picked = null
            }
        }
    }
    fun myLocation() = LocationServices.getFusedLocationProviderClient(ctx).lastLocation.addOnSuccessListener { loc ->
        if (loc != null) scope.launch { userMoved = true; camera.animate(CameraUpdateFactory.newLatLngZoom(LatLng(loc.latitude, loc.longitude), 17f)) } else toast(ctx.getString(R.string.CouldNotDetermineYourCurrentLocation))
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { if (it) myLocation() }
    fun locate() { if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) myLocation() else permission.launch(Manifest.permission.ACCESS_FINE_LOCATION) }
    fun search() = scope.launch { Geo.search(text)?.let { userMoved = true; camera.animate(CameraUpdateFactory.newLatLngZoom(LatLng(it.latitude, it.longitude), 17f)) } ?: toast(ctx.getString(R.string.AddressNotFound)) }
    LaunchedEffect(camera.isMoving) { if (camera.isMoving) userMoved = true }
    Column(Modifier.fillMaxSize().background(Color.White).statusBarsPadding()) {
        PageHeader(stringResource(R.string.DeliveryAddress), onBack = { nav.popBackStack() }, modifier = Modifier.height(50.dp))
        Box(Modifier.weight(1f)) {
            GoogleMap(Modifier.fillMaxSize(), cameraPositionState = camera, properties = MapProperties(isMyLocationEnabled = ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED),
                uiSettings = MapUiSettings(zoomControlsEnabled = false, myLocationButtonEnabled = false))
            Box(Modifier.align(Alignment.TopCenter).padding(top = 14.dp).clip(RoundedCornerShape(16.dp)).background(Color(0xEEFFFFFF)).border(1.dp, Color(0xFFE7E7E7), RoundedCornerShape(16.dp)).padding(horizontal = 12.dp, vertical = 7.dp)) {
                Text("Qashqadaryo • Shahrisabz", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = MauiColor.Title)
            }
            // Centre pin: red 44 circle with a white 14 dot and a 3×24 stick, its tip on the map centre.
            Box(Modifier.align(Alignment.Center).offset(y = (-29).dp), contentAlignment = Alignment.TopCenter) {
                Box(Modifier.padding(top = 34.dp).width(3.dp).height(24.dp).background(MauiColor.Red))
                Box(Modifier.size(44.dp).clip(CircleShape).background(MauiColor.Red), contentAlignment = Alignment.Center) { Box(Modifier.size(14.dp).clip(CircleShape).background(Color.White)) }
            }
            Box(Modifier.align(Alignment.BottomEnd).padding(end = 20.dp, bottom = 20.dp).size(58.dp).shadow(6.dp, CircleShape).clip(CircleShape).background(Color.White).clickable { locate() }, contentAlignment = Alignment.Center) {
                Text("➤", Modifier.rotate(-45f), fontSize = 30.sp, color = MauiColor.Title)
            }
        }
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).background(Color.White).navigationBarsPadding().imePadding().padding(start = 24.dp, top = 12.dp, end = 24.dp, bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.align(Alignment.CenterHorizontally).width(54.dp).height(5.dp).clip(RoundedCornerShape(3.dp)).background(Color(0xFFBDBDBD)))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.weight(1f).height(56.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFFEDEDF0)).padding(horizontal = 14.dp), contentAlignment = Alignment.CenterStart) {
                    if (text.isEmpty()) Text(stringResource(R.string.WhereShouldTheOrderBeDelivered) + " *", fontSize = 17.sp, color = Color(0xFF8F8F99))
                    BasicTextField(text, { text = it }, singleLine = true, textStyle = TextStyle(fontSize = 17.sp, color = MauiColor.Title), cursorBrush = SolidColor(MauiColor.Red),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { search() }), modifier = Modifier.fillMaxWidth())
                }
                Text(stringResource(R.string.Map), Modifier.width(80.dp).clickable { search() }, fontSize = 17.sp, color = Color(0xFF111111), textAlign = TextAlign.Center)
            }
            Text(stringResource(R.string.QashqadaryoDistrictStreetHouseOrNearbyLandmark), fontSize = 16.sp, color = Color(0xFF8F8F99))
            Row(Modifier.fillMaxWidth().height(56.dp).clickable { locate() }, verticalAlignment = Alignment.CenterVertically) {
                Text("➤", Modifier.width(40.dp).rotate(-45f), fontSize = 28.sp, color = MauiColor.Title)
                Text(stringResource(R.string.MyLocation), Modifier.weight(1f), fontSize = 19.sp, color = MauiColor.Title)
                Text("›", fontSize = 34.sp, color = Color(0xFF8F8F99))
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFFE5E5E5)))
            if (outside) Text(stringResource(R.string.DeliveryIsNotAvailableHereYetChooseAnother).replace("\\n", "\n"), fontSize = 16.sp, color = Color(0xFFB00000))
            if (picked != null && !outside) Box(Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(12.dp)).background(MauiColor.Red).clickable {
                AppState.pickedAddress.value = picked; nav.popBackStack()
            }, contentAlignment = Alignment.Center) { Text(stringResource(R.string.Save), fontSize = 17.sp, color = Color.White) }
        }
    }
}
