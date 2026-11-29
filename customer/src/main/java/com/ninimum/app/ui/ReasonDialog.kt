package com.ninimum.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.ninimum.app.R

/**
 * A popup that asks for a written reason. The send button works only after [minLetters] letters
 * (an order cancel reason needs 10, TZ v13 item 7; the server checks it too).
 */
@Composable
fun ReasonDialog(
    title: String,
    label: String,
    minLetters: Int,
    onDismiss: () -> Unit,
    confirmText: String? = null,
    dismissText: String? = null,
    onSend: (String) -> Unit,
) {
    var text by remember { mutableStateOf("") }
    val letters = text.count { it.isLetter() }
    val enough = letters >= minLetters
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("$label *") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (letters in 1 until minLetters) {
                    Text(stringResource(R.string.CancelReasonTooShort), color = Brand.Red, fontSize = 13.sp)
                }
            }
        },
        confirmButton = {
            TextButton(enabled = enough, onClick = { onSend(text.trim()) }) {
                Text(
                    confirmText ?: stringResource(R.string.Send),
                    color = if (enough) Brand.Red else Brand.Hint,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(dismissText ?: stringResource(R.string.Close), color = Brand.Gray) }
        },
    )
}
