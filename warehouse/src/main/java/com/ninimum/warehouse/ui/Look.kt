package com.ninimum.warehouse.ui

import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImagePainter
import coil.compose.rememberAsyncImagePainter
import com.ninimum.warehouse.HardwareScanner
import com.ninimum.warehouse.InputFocus
import com.ninimum.warehouse.R
import kotlinx.coroutines.delay

/** Colours of the MAUI warehouse app (Resources/Styles/Colors.xaml). */
object Palette {
    val Primary = Color(0xFFFF4545)
    val PrimarySoft = Color(0xFFFFF1F1)
    val Text = Color(0xFF242424)
    val Muted = Color(0xFF777D85)
    val MutedSoft = Color(0xFFF1F3F5)
    val Surface = Color(0xFFF7F8FA)
    val Border = Color(0xFFECEEF1)
    val Success = Color(0xFF238449)
    val SuccessSoft = Color(0xFFEDF8F0)
    val Warning = Color(0xFFA96213)
    val WarningSoft = Color(0xFFFFF5E8)
    val Error = Color(0xFFBD3434)
    val ErrorSoft = Color(0xFFFFF1F1)
    val Over = Color(0xFFE53935)
}

/** Styles.xaml: every label 16 dark; PageTitle 28 bold; SectionTitle 20 bold; Muted 14 grey; Field 14 bold; Badge 12 bold. */
object TextStyles {
    val Body = TextStyle(fontSize = 16.sp, color = Palette.Text)
    val PageTitle = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Palette.Text)
    val SectionTitle = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Palette.Text)
    val Muted = TextStyle(fontSize = 14.sp, color = Palette.Muted)
    val Field = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Palette.Text)
    val Badge = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold)
}

/** Styles.xaml PrimaryButton: red, white bold 16, radius 14, at least 54 high, padding 16,12. */
@Composable
fun PrimaryButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) =
    WarehouseButton(text, modifier, Palette.Primary, Color.White, enabled, onClick)

/** SecondaryButton: the same in pale red with red text. */
@Composable
fun SecondaryButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) =
    WarehouseButton(text, modifier, Palette.PrimarySoft, Palette.Primary, enabled, onClick)

@Composable
private fun WarehouseButton(text: String, modifier: Modifier, background: Color, textColor: Color, enabled: Boolean, onClick: () -> Unit) {
    Box(
        modifier
            .defaultMinSize(minHeight = 54.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (enabled) background else background.copy(alpha = 0.5f))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = textColor, fontSize = 16.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    }
}

/** TextButton: no background, red bold 14, at least 44 high. */
@Composable
fun LinkButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.defaultMinSize(minHeight = 44.dp).clickable(onClick = onClick).padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = Palette.Primary, fontSize = 14.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    }
}

/** IconButton: 44 × 44, 10 padding, the icon in its own grey. */
@Composable
fun IconButton(icon: Int, description: String, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).clickable(enabled = enabled, onClick = onClick).padding(10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Image(painterResource(icon), description, Modifier.fillMaxSize().alpha(if (enabled) 1f else 0.4f))
    }
}

/** Styles.xaml Card: white, thin border, radius 18, padding 18. */
fun Modifier.card(): Modifier = this
    .clip(RoundedCornerShape(18.dp))
    .background(Color.White)
    .border(1.dp, Palette.Border, RoundedCornerShape(18.dp))
    .padding(18.dp)

/** A filled box without a border. */
fun Modifier.filled(color: Color, radius: Dp): Modifier = this.clip(RoundedCornerShape(radius)).background(color)

/** Styles.xaml InputBorder: grey fill, radius 14, padding 14,6. */
fun Modifier.inputBox(padding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 6.dp)): Modifier = this
    .clip(RoundedCornerShape(14.dp))
    .background(Palette.Surface)
    .padding(padding)

/** Red text on pale red: the page's error message. */
@Composable
fun ErrorBox(message: String, modifier: Modifier = Modifier, extra: @Composable () -> Unit = {}) {
    Column(modifier.fillMaxWidth().filled(Palette.ErrorSoft, 12.dp).padding(14.dp)) {
        Text(message, style = TextStyles.Body.copy(color = Palette.Error))
        extra()
    }
}

/** Status badge colours: READY green, BLOCKED orange, PICKING red, the rest grey (MAUI StatusColorConverter). */
@Composable
fun StatusBadge(status: String, text: String) {
    val (background, foreground) = when (status) {
        "READY" -> Palette.SuccessSoft to Palette.Success
        "BLOCKED" -> Palette.WarningSoft to Palette.Warning
        "PICKING" -> Palette.PrimarySoft to Palette.Primary
        else -> Palette.MutedSoft to Palette.Muted
    }
    Box(Modifier.filled(background, 10.dp).padding(horizontal = 10.dp, vertical = 6.dp)) {
        Text(text, style = TextStyles.Badge.copy(color = foreground))
    }
}

/** MAUI LoadingView: a white veil over the page with the red spinner and "Iltimos, kuting". */
@Composable
fun LoadingOverlay(visible: Boolean) {
    if (!visible) return
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xCCFFFFFF))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            CircularProgressIndicator(color = Palette.Primary, modifier = Modifier.size(40.dp))
            Text(stringResource(R.string.PleaseWait), style = TextStyles.Muted)
        }
    }
}

/** The thin line at the bottom of each tab page. */
@Composable
fun BottomLine() = Box(Modifier.fillMaxWidth().height(1.dp).background(Palette.Border))

/**
 * A text field inside the grey input box. It reports its focus, so typing into it is never mistaken
 * for a scanner (keyboard-mode scanners type into whatever has the focus).
 */
@Composable
fun InputField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    keyboard: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Default,
    onImeAction: (() -> Unit)? = null,
    password: Boolean = false,
    singleLine: Boolean = true,
    minHeight: Dp = 42.dp,
    centered: Boolean = false,
    maxLength: Int = Int.MAX_VALUE,
) {
    var focused by remember { mutableStateOf(false) }
    DisposableEffect(Unit) { onDispose { if (focused) InputFocus.focusedFields-- } }
    Box(modifier.defaultMinSize(minHeight = minHeight), contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart) {
        BasicTextField(
            value = value,
            onValueChange = { onValueChange(it.take(maxLength)) },
            singleLine = singleLine,
            textStyle = TextStyles.Body.copy(textAlign = if (centered) TextAlign.Center else TextAlign.Start),
            cursorBrush = SolidColor(Palette.Primary),
            keyboardOptions = KeyboardOptions(keyboardType = keyboard, imeAction = imeAction, autoCorrectEnabled = false),
            keyboardActions = KeyboardActions(onAny = { onImeAction?.invoke() }),
            visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = if (singleLine) 0.dp else 8.dp)
                .onFocusChanged {
                    if (it.isFocused != focused) {
                        focused = it.isFocused
                        if (focused) InputFocus.focusedFields++ else InputFocus.focusedFields--
                    }
                },
        )
        if (value.isEmpty() && placeholder.isNotEmpty()) {
            Text(
                placeholder,
                style = TextStyles.Body.copy(color = Palette.Muted, textAlign = if (centered) TextAlign.Center else TextAlign.Start),
                modifier = Modifier.fillMaxWidth().padding(vertical = if (singleLine) 0.dp else 8.dp),
            )
        }
    }
}

/**
 * MAUI ScanCatcher: an invisible text field that holds the focus on scan screens. PDA scanners in keyboard mode
 * often type only into a focused field, with or without Enter; whatever lands here becomes one scan.
 * A field the worker tapped keeps the focus, and no on-screen keyboard opens.
 */
@Composable
fun ScanCatcher() {
    var field by remember { mutableStateOf<EditText?>(null) }
    AndroidView(
        modifier = Modifier.size(1.dp).alpha(0f),
        factory = { context ->
            EditText(context).apply {
                showSoftInputOnFocus = false
                inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
                isSingleLine = true
                val flush = Runnable {
                    val code = text?.toString().orEmpty().trim()
                    setText("")
                    if (code.length >= 3) HardwareScanner.publish(code)
                }
                addTextChangedListener(object : TextWatcher {
                    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                    override fun afterTextChanged(s: Editable?) {
                        removeCallbacks(flush)
                        if (!s.isNullOrEmpty()) postDelayed(flush, 200)
                    }
                })
                setOnEditorActionListener { _, actionId, _ ->
                    if (actionId == EditorInfo.IME_ACTION_DONE || actionId == EditorInfo.IME_NULL || actionId == EditorInfo.IME_ACTION_GO) {
                        removeCallbacks(flush)
                        flush.run()
                        true
                    } else {
                        false
                    }
                }
                field = this
            }
        },
    )
    // Takes the focus back every second unless the worker is typing into a real field.
    LaunchedEffect(field) {
        val catcher = field ?: return@LaunchedEffect
        while (true) {
            if (InputFocus.focusedFields == 0 && !catcher.isFocused) catcher.requestFocus()
            delay(1000)
        }
    }
}

/** Product picture with the brand mark until it loads (MAUI ProductImage). */
@Composable
fun ProductImage(url: String?, modifier: Modifier = Modifier) {
    val painter = rememberAsyncImagePainter(url)
    Box(modifier, contentAlignment = Alignment.Center) {
        if (painter.state !is AsyncImagePainter.State.Success) {
            Image(painterResource(R.drawable.warehouse_brand), null, Modifier.size(32.dp))
        }
        Image(painter, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
    }
}

/** Fills the space left in a column. */
@Composable
fun Gap(height: Dp) = Spacer(Modifier.height(height))

/** A grey icon kept in its own colours (MAUI Image without tint). */
@Composable
fun PlainIcon(icon: Int, size: Dp, tint: Color? = null) {
    Image(painterResource(icon), null, Modifier.size(size), colorFilter = tint?.let { ColorFilter.tint(it) })
}
