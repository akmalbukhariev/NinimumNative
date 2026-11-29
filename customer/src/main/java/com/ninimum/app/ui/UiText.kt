package com.ninimum.app.ui

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

/**
 * A text a ViewModel wants to show. The ViewModel does not turn it into words itself: the app language comes
 * from the screen's context (Language.wrap), so the screen resolves it with [resolve].
 */
sealed interface UiText {
    /** Text that is already final, for example a message the server sent in Uzbek. */
    data class Plain(val text: String) : UiText

    /** A string from res/values*, with its format arguments. */
    class Res(@StringRes val id: Int, vararg val args: Any) : UiText

    /** "Product name: <text>", used for stock messages about one product. */
    data class Named(val name: String, val text: UiText) : UiText

    companion object {
        /** The server's own message when it sent one, otherwise our fallback text. */
        fun serverOr(message: String?, @StringRes fallback: Int): UiText =
            if (message.isNullOrBlank()) Res(fallback) else Plain(message)
    }
}

fun UiText.resolve(context: Context): String = when (this) {
    is UiText.Plain -> text
    is UiText.Res -> context.getString(id, *args)
    is UiText.Named -> "$name: ${text.resolve(context)}"
}

@Composable
fun UiText.resolve(): String = resolve(LocalContext.current)
