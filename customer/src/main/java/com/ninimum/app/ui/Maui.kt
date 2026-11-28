package com.ninimum.app.ui

import android.annotation.SuppressLint
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.ninimum.app.R
import kotlinx.coroutines.delay

/*
 * Exact copies of the MAUI customer app building blocks (the Components folder), so every screen looks like before:
 * InputView, CustomActionButton, PageHeaderView, LoadingView, SmsCodePopup, SelectionPopupView.
 */

/** MAUI fonts: OpenSans is the default label font, SF Pro for inputs, buttons and titles. */
object MauiFont {
    val SfRegular = FontFamily(Font(R.font.sf_regular))
    val SfMedium = FontFamily(Font(R.font.sf_medium))
    val SfBold = FontFamily(Font(R.font.sf_bold))
    val OpenSans = FontFamily(Font(R.font.opensans_regular))
    val OpenSansSemi = FontFamily(Font(R.font.opensans_semibold))
}

/** MAUI colours (Resources/Styles/Colors.xaml and the hex values used on the pages). */
object MauiColor {
    val Red = Color(0xFFFD473C)          // PrimaryColor
    val RedButton = Color(0xFFFF4B4B)    // start / onboarding buttons
    val Green = Color(0xFF7CB518)        // "Ro‘yxatdan o‘tish" button
    val Title = Color(0xFF22292F)
    val Gray = Color(0xFF96979B)
    val InputBg = Color(0xFFECECEF)
    val InputText = Color(0xFF26313B)
    val Placeholder = Color(0xFF9B9BA1)
    val OtpBox = Color(0xFFF7F8FB)
    val Line = Color(0xFFD9D9D9)
}

/** A MAUI image by its file name ("ic_phone.png" → R.drawable.ic_phone). */
@SuppressLint("DiscouragedApi")
@Composable
fun img(name: String): Int {
    val ctx = LocalContext.current
    val key = name.substringBeforeLast('.').lowercase().replace('-', '_')
    return remember(key) { ctx.resources.getIdentifier(key, "drawable", ctx.packageName) }
}

@Composable
fun MauiImage(name: String, modifier: Modifier = Modifier, scale: ContentScale = ContentScale.Fit, colorFilter: androidx.compose.ui.graphics.ColorFilter? = null) {
    val id = img(name)
    if (id != 0) Image(painterResource(id), null, modifier, contentScale = scale, colorFilter = colorFilter)
}

/** MAUI InputView: 60 dp pill (#ECECEF, radius 30), padding 20, title shown only while empty and unfocused, SF 17. */
@Composable
fun MauiInput(
    value: String, onChange: (String) -> Unit, title: String? = null, placeholder: String? = null, required: Boolean = false,
    leftIcon: String? = null, password: Boolean = false, keyboard: KeyboardType = KeyboardType.Text, readOnly: Boolean = false,
    middleImage: String? = null, rightIcon: String? = null, onTap: (() -> Unit)? = null, onRightIcon: (() -> Unit)? = null, modifier: Modifier = Modifier,
    leftIconSize: Dp = 28.dp, rightIconSize: Dp = 24.dp, onSearch: (() -> Unit)? = null, focusRequester: FocusRequester? = null,
) {
    var focused by remember { mutableStateOf(false) }
    var shown by remember { mutableStateOf(false) }
    val titleText = title?.let { if (required) "$it *" else it }
    val holder = placeholder?.let { if (required) "$it *" else it }
    val style = TextStyle(fontFamily = MauiFont.SfRegular, fontSize = 17.sp, color = MauiColor.InputText)
    Row(modifier.fillMaxWidth().height(60.dp).clip(RoundedCornerShape(30.dp)).background(MauiColor.InputBg)
        .then(if (onTap != null) Modifier.clickable(onClick = onTap) else Modifier).padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
        if (leftIcon != null) { MauiImage(leftIcon, Modifier.size(leftIconSize)); Spacer(Modifier.width(12.dp)) }
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            if (titleText != null && value.isEmpty() && !focused) Text(titleText, style = style.copy(color = MauiColor.Placeholder))
            if (middleImage != null) { MauiImage(middleImage, Modifier.size(width = 20.dp, height = 14.dp)); Spacer(Modifier.width(2.dp)) }
            if (readOnly) Text(value, style = style, modifier = Modifier.weight(1f))
            else Box(Modifier.weight(1f)) {
                if (value.isEmpty() && holder != null && titleText == null) Text(holder, style = style.copy(color = MauiColor.Placeholder))
                BasicTextField(value, onChange, singleLine = true, textStyle = style, cursorBrush = SolidColor(MauiColor.Red),
                    keyboardOptions = KeyboardOptions(keyboardType = if (password) KeyboardType.Password else keyboard, imeAction = if (onSearch != null) androidx.compose.ui.text.input.ImeAction.Search else androidx.compose.ui.text.input.ImeAction.Default),
                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = { onSearch?.invoke() }),
                    visualTransformation = if (password && !shown) PasswordVisualTransformation() else VisualTransformation.None,
                    modifier = Modifier.fillMaxWidth().then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier).onFocusChanged { focused = it.isFocused })
            }
        }
        val right = if (password) (if (shown) "ic_eye_off.png" else "ic_eye_on.png") else rightIcon
        if (right != null) { Spacer(Modifier.width(12.dp)); MauiImage(right, Modifier.size(rightIconSize).clickable { if (password) shown = !shown else onRightIcon?.invoke() }) }
    }
}

/** MAUI CustomActionButton: 62 dp, radius 40, SF 18, optional 24 dp image to the right of the text. */
@Composable
fun MauiButton(text: String, onClick: () -> Unit, color: Color = MauiColor.Red, textColor: Color = Color.White, image: String? = null, enabled: Boolean = true, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().height(62.dp).clip(RoundedCornerShape(40.dp)).background(color).alpha(if (enabled) 1f else 0.6f)
        .clickable(enabled = enabled, onClick = onClick), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        Text(text, color = textColor, fontFamily = MauiFont.SfRegular, fontSize = 18.sp)
        if (image != null) { Spacer(Modifier.width(12.dp)); MauiImage(image, Modifier.size(24.dp)) }
    }
}

/** MAUI PageHeaderView: back arrow (left_back.png 20 dp), centred title SF Medium 24 #22292F, optional right image. */
@Composable
fun PageHeader(title: String, onBack: (() -> Unit)? = null, rightImage: String? = null, onRight: (() -> Unit)? = null, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().heightIn(min = 40.dp)) {
        if (onBack != null) Box(Modifier.align(Alignment.CenterStart).padding(start = 5.dp).size(35.dp).clickable(onClick = onBack), contentAlignment = Alignment.Center) { MauiImage("left_back.png", Modifier.size(20.dp)) }
        Text(title, Modifier.align(Alignment.Center).padding(horizontal = 44.dp), color = MauiColor.Title, fontFamily = MauiFont.SfMedium, fontSize = 24.sp, letterSpacing = 0.24.sp, textAlign = TextAlign.Center, maxLines = 1)
        if (rightImage != null) Box(Modifier.align(Alignment.CenterEnd).padding(end = 5.dp).size(35.dp).clickable { onRight?.invoke() }, contentAlignment = Alignment.Center) { MauiImage(rightImage, Modifier.size(20.dp)) }
    }
}

/** MAUI LoadingView: black overlay at 50 % with the red activity indicator (scale 1.5). */
@Composable
fun BoxScope.MauiLoading(show: Boolean) {
    if (show) Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.5f)).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}, contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = MauiColor.Red, strokeWidth = 4.dp, modifier = Modifier.size(54.dp))
    }
}

/** MAUI popup background: light veil (#14000000); the card sits in the centre. */
@Composable
fun MauiPopup(onDismiss: () -> Unit, width: Dp = 320.dp, corner: Dp = 30.dp, content: @Composable () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Color(0x14000000)).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss), contentAlignment = Alignment.Center) {
            Box(Modifier.width(width).shadow(22.dp, RoundedCornerShape(corner)).clip(RoundedCornerShape(corner)).background(Color.White)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}) { content() }
        }
    }
}

/** MAUI SelectionPopupView: rows of 72 dp (image 28×18, SF 17 text, 1 dp #D9D9D9 lines), radius 28. */
@Composable
fun SelectionPopup(items: List<Pair<String, String?>>, onPick: (Int) -> Unit, onDismiss: () -> Unit, maxHeight: Dp = 620.dp) {
    MauiPopup(onDismiss, corner = 28.dp) {
        Column(Modifier.heightIn(max = maxHeight).verticalScroll(rememberScrollState())) {
            items.forEachIndexed { i, (text, image) ->
                Row(Modifier.fillMaxWidth().height(72.dp).clickable { onPick(i) }.padding(horizontal = 22.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (image != null) { MauiImage(image, Modifier.size(width = 28.dp, height = 18.dp)); Spacer(Modifier.width(14.dp)) }
                    Text(text, fontFamily = MauiFont.SfRegular, fontSize = 17.sp, color = MauiColor.InputText)
                }
                if (i < items.lastIndex) Box(Modifier.fillMaxWidth().height(1.dp).background(MauiColor.Line))
            }
        }
    }
}

/**
 * MAUI SmsCodePopup: 320 wide, radius 30, ✕ top right, text SF 17, 0:45 countdown that turns into a red "Qayta yuborish",
 * four #F7F8FB boxes (60 high, radius 4, digits 32) with a red cursor, and the red "Tasdiqlash" button.
 */
@Composable
fun SmsCodePopup(onConfirm: (String) -> Unit, onResend: () -> Unit, onDismiss: () -> Unit, error: String? = null) {
    var code by remember { mutableStateOf("") }
    var seconds by remember { mutableIntStateOf(45) }
    var round by remember { mutableIntStateOf(0) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(round) { seconds = 45; while (seconds > 0) { delay(1000); seconds-- }; code = "" }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    MauiPopup(onDismiss) {
        Box(Modifier.padding(start = 18.dp, top = 22.dp, end = 18.dp, bottom = 18.dp)) {
            Text("✕", Modifier.align(Alignment.TopEnd).padding(end = 0.dp).clickable(onClick = onDismiss), fontSize = 22.sp, color = MauiColor.Gray)
            Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(stringResource(R.string.AVerificationCodeWasSentToYourPhone).replace("\\n", "\n"), Modifier.width(260.dp), color = MauiColor.Title, fontFamily = MauiFont.SfRegular, fontSize = 17.sp, letterSpacing = 0.17.sp, textAlign = TextAlign.Center, lineHeight = 20.sp)
                    if (seconds > 0) Text("%d:%02d".format(seconds / 60, seconds % 60), color = MauiColor.Gray, fontSize = 17.sp, modifier = Modifier.alpha(0.6f))
                    else Text(stringResource(R.string.Resend), color = MauiColor.Red, fontSize = 17.sp, modifier = Modifier.clickable { onResend(); round++ })
                }
                // Hidden field takes the digits; the four boxes show them.
                Box {
                    BasicTextField(code, { code = it.filter(Char::isDigit).take(4); if (code.length == 4) onConfirm(code) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.size(1.dp).alpha(0.01f).focusRequester(focus))
                    Row(Modifier.padding(horizontal = 12.dp).clickable { runCatching { focus.requestFocus() } }, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        repeat(4) { i ->
                            Box(Modifier.weight(1f).height(60.dp).clip(RoundedCornerShape(4.dp)).background(MauiColor.OtpBox), contentAlignment = Alignment.Center) {
                                val d = code.getOrNull(i)
                                if (d != null) Text("$d", color = MauiColor.Title, fontSize = 32.sp, letterSpacing = 0.64.sp)
                                else if (i == code.length) Box(Modifier.width(1.5.dp).height(36.dp).background(MauiColor.Red))
                            }
                        }
                    }
                }
                if (error != null) Text(error, color = MauiColor.Red, fontFamily = MauiFont.SfRegular, fontSize = 15.sp, textAlign = TextAlign.Center)
                MauiButton(stringResource(R.string.Confirm), { onConfirm(code) })
            }
        }
    }
}

/** MAUI CustomCartView (black 85 %, 76×60, "+" and the basket) and CustomLikedView (black 40 %, 60×60, heart 40): shown 0.5 s. */
@Composable
fun BoxScope.FlashBox() {
    val flash by com.ninimum.app.AppState.flash.collectAsState()
    var visible by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(flash) { val f = flash ?: return@LaunchedEffect; visible = f.first; delay(800); visible = null }
    when (visible) {
        "cart" -> Row(Modifier.align(Alignment.Center).size(76.dp, 60.dp).clip(RoundedCornerShape(8.dp)).background(Color.Black.copy(alpha = 0.85f)), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Text("+", color = Color.White, fontSize = 32.sp, fontFamily = MauiFont.SfBold); Spacer(Modifier.width(3.dp)); MauiImage("ic_basket1.png", Modifier.size(30.dp))
        }
        "liked", "unliked" -> Box(Modifier.align(Alignment.Center).size(60.dp).clip(RoundedCornerShape(5.dp)).background(Color.Black.copy(alpha = 0.4f)), contentAlignment = Alignment.Center) {
            MauiImage(if (visible == "liked") "liked.png" else "unliked.png", Modifier.size(40.dp))
        }
    }
}


/** MAUI CustomRadioButtonView: 24 ring (2 dp), 12 dot in the selected colour, text 17 with 14 spacing. */
@Composable
fun MauiRadio(text: String, selected: Boolean, onClick: () -> Unit, selectedColor: Color = Color(0xFF21C940)) {
    Row(Modifier.clickable(onClick = onClick).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(24.dp).clip(RoundedCornerShape(12.dp)).border(2.dp, if (selected) selectedColor else MauiColor.Gray, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
            if (selected) Box(Modifier.size(12.dp).clip(RoundedCornerShape(6.dp)).background(selectedColor))
        }
        Spacer(Modifier.width(14.dp)); Text(text, fontSize = 17.sp, color = MauiColor.Title, fontFamily = MauiFont.SfRegular)
    }
}

/** MAUI QuestionPopupView: dark veil, white card (310, radius 30), grey "?" circle, question, grey "Ha" and red "Yo‘q" buttons. */
@Composable
fun MauiQuestion(question: String, yes: String, no: String, onYes: () -> Unit, onNo: () -> Unit) {
    Dialog(onDismissRequest = onNo, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Color(0x66000000)), contentAlignment = Alignment.Center) {
            Column(Modifier.width(310.dp).clip(RoundedCornerShape(30.dp)).background(Color(0xF2FFFFFF)).padding(10.dp), verticalArrangement = Arrangement.spacedBy(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Column(Modifier.padding(start = 20.dp, top = 10.dp, end = 20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.size(140.dp), contentAlignment = Alignment.Center) {
                        Box(Modifier.size(100.dp).border(2.5.dp, MauiColor.Gray, RoundedCornerShape(50.dp)), contentAlignment = Alignment.Center) { Text("?", fontSize = 58.sp, color = MauiColor.Gray) }
                    }
                    Text(question, Modifier.width(260.dp), fontSize = 17.sp, color = MauiColor.Title, textAlign = TextAlign.Center)
                }
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(40.dp)).background(Color(0xFFDADADA)).clickable(onClick = onYes), contentAlignment = Alignment.Center) { Text(yes, color = MauiColor.Title, fontSize = 18.sp) }
                    Box(Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(40.dp)).background(MauiColor.Red).clickable(onClick = onNo), contentAlignment = Alignment.Center) { Text(no, color = Color.White, fontSize = 18.sp) }
                }
            }
        }
    }
}

/** "+998 70 034 73 17" from any stored form of the number. */
fun prettyPhone(raw: String?): String {
    val d = raw.orEmpty().filter(Char::isDigit)
    return if (d.length == 12) "+${d.substring(0, 3)} ${d.substring(3, 5)} ${d.substring(5, 8)} ${d.substring(8, 10)} ${d.substring(10)}" else raw.orEmpty()
}

/** MAUI AppVibrationService: Click 50 ms, Like 80 ms, Success 120 ms. */
object Haptics {
    fun click() = buzz(50); fun like() = buzz(80); fun success() = buzz(120)
    private fun buzz(ms: Long) {
        runCatching {
            val ctx = com.ninimum.app.NinimumApp.instance
            val v = if (android.os.Build.VERSION.SDK_INT >= 31) (ctx.getSystemService(android.content.Context.VIBRATOR_MANAGER_SERVICE) as android.os.VibratorManager).defaultVibrator
                else @Suppress("DEPRECATION") (ctx.getSystemService(android.content.Context.VIBRATOR_SERVICE) as android.os.Vibrator)
            if (android.os.Build.VERSION.SDK_INT >= 26) v.vibrate(android.os.VibrationEffect.createOneShot(ms, android.os.VibrationEffect.DEFAULT_AMPLITUDE)) else @Suppress("DEPRECATION") v.vibrate(ms)
        }
    }
}
