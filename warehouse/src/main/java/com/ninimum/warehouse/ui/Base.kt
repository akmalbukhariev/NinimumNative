package com.ninimum.warehouse.ui

import android.app.Activity
import android.content.Context
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.ninimum.warehouse.Messages
import com.ninimum.warehouse.R
import com.ninimum.warehouse.Texts
import com.ninimum.warehouse.WarehouseApp
import uz.ninimum.shared.warehouse.WarehouseError

/**
 * MAUI ViewModelBase: one action at a time (IsBusy), the error shown on the page and, when asked, in a popup.
 * A finished session shows nothing here: the app goes back to the sign-in page with its own message.
 */
abstract class WarehouseViewModel : ViewModel() {
    protected val warehouse get() = WarehouseApp.instance.warehouse

    var isBusy by mutableStateOf(false)
        private set
    var errorMessage by mutableStateOf("")
        protected set
    val hasError: Boolean get() = errorMessage.isNotBlank()

    protected suspend fun run(showErrors: Boolean = true, action: suspend () -> Unit) {
        if (isBusy) return
        isBusy = true
        errorMessage = ""
        try {
            action()
        } catch (e: WarehouseError) {
            if (e.code != "SESSION") {
                errorMessage = Messages.error(e.code)
                if (showErrors) Dialogs.alert(Texts[R.string.Attention], errorMessage)
            }
        } finally {
            isBusy = false
        }
    }
}

/** A short buzz (new paid order, extra scan). */
fun vibrate(context: Context, ms: Long) {
    runCatching {
        context.getSystemService(Vibrator::class.java).vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
    }
}

/** Index ↔ code of the three app languages (MAUI LanguageService). */
object Languages {
    val codes = listOf("uz", "ru", "en")
    fun names() = listOf(Texts[R.string.LanguageUz], Texts[R.string.LanguageRu], Texts[R.string.LanguageEn])
    fun currentIndex() = codes.indexOf(WarehouseApp.instance.store.language).coerceAtLeast(0)

    /** Saves the language and rebuilds the screens in it. */
    fun set(context: Context, index: Int) {
        if (index == currentIndex()) return
        WarehouseApp.instance.store.language = codes[index]
        (context as? Activity)?.recreate()
    }
}

/**
 * MAUI Picker inside a grey box: shows the chosen item (or the title in grey) and opens a list to choose from.
 * [leading] is drawn before the text (for example the globe icon).
 */
@Composable
fun PickerBox(
    title: String,
    items: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    leading: (@Composable () -> Unit)? = null,
) {
    var open by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().inputBox().defaultMinSize(minHeight = 42.dp).clickable { open = true },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        leading?.invoke()
        Text(
            if (selected in items.indices) items[selected] else title,
            style = TextStyles.Body.copy(color = if (selected in items.indices) Palette.Text else Palette.Muted),
        )
    }
    if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            containerColor = Color.White,
            title = { Text(title, fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    items.forEachIndexed { index, item ->
                        Text(
                            item,
                            fontSize = 16.sp,
                            color = if (index == selected) Palette.Primary else Palette.Text,
                            modifier = Modifier.fillMaxWidth().clickable { open = false; onSelect(index) }.padding(vertical = 14.dp),
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { open = false }) { Text(stringResource(R.string.Cancel), color = Palette.Muted) } },
        )
    }
}

/** The language picker with the globe icon (sign-in and profile pages). */
@Composable
fun LanguagePicker() {
    val context = LocalContext.current
    PickerBox(
        title = stringResource(R.string.Language),
        items = Languages.names(),
        selected = Languages.currentIndex(),
        onSelect = { Languages.set(context, it) },
        leading = { PlainIcon(R.drawable.language, 22.dp) },
    )
}

/** Android switch in the warehouse red (thumb red, light red track when on). */
@Composable
fun RedSwitch(checked: Boolean, onChange: (Boolean) -> Unit) {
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
