package com.ninimum.delivery

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import androidx.annotation.StringRes
import java.util.Locale

/**
 * Texts for code outside the screens (ViewModels, dialogs). They come from the open screen's resources,
 * so they follow the language the courier chose (uz / ru / en), like AppResource in the MAUI app.
 */
object Texts {
    private var resources: Resources? = null

    fun use(context: Context) {
        resources = context.resources
    }

    private val res: Resources get() = resources ?: CourierApp.instance.resources

    operator fun get(@StringRes id: Int, vararg args: Any): String = res.getString(id, *args)

    /** A text by its MAUI key (for example "RETURN_PHOTO_TOO_LARGE"); the key itself when there is none. */
    fun byName(name: String): String {
        val id = res.getIdentifier(name, "string", CourierApp.instance.packageName)
        return if (id == 0) name else res.getString(id)
    }

    /** A context in the chosen language (MainActivity uses it for every screen). */
    fun wrap(base: Context): Context {
        val locale = Locale(CourierStore.languageOf(base))
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        return base.createConfigurationContext(config)
    }
}

/**
 * What the courier sees for a failed request (MAUI ServerMessage): server sentences come in Uzbek already,
 * known codes are translated, technical or unknown codes become "Amalni bajarib bo‘lmadi".
 */
object ServerMessage {
    private val codeTexts = mapOf(
        "PARTIAL_RETURN_ALREADY_SAVED" to R.string.ServerCode_PARTIAL_RETURN_ALREADY_SAVED,
        "PARTIAL_RETURN_INVALID" to R.string.ServerCode_PARTIAL_RETURN_INVALID,
        "PARTIAL_RETURN_UNAVAILABLE" to R.string.ServerCode_PARTIAL_RETURN_UNAVAILABLE,
        "RETURN_PHOTO_ALREADY_SAVED" to R.string.ServerCode_RETURN_PHOTO_ALREADY_SAVED,
        "RETURN_PHOTO_INVALID" to R.string.ServerCode_RETURN_PHOTO_INVALID,
        "RETURN_PHOTO_REQUIRED" to R.string.ServerCode_RETURN_PHOTO_REQUIRED,
        "RETURN_PHOTO_TOO_LARGE" to R.string.ServerCode_RETURN_PHOTO_TOO_LARGE,
        "RETURN_REASON_REQUIRED" to R.string.ServerCode_RETURN_REASON_REQUIRED,
        "SESSION_REPLACED" to R.string.ServerCode_SESSION_REPLACED,
    )

    fun show(resultCode: String?, raw: String?): String? {
        if (resultCode == "100" || raw.isNullOrBlank()) return raw
        val text = raw.trim()
        codeTexts[text]?.let { return Texts[it] }
        if (Regex("^[A-Z0-9_]+$").matches(text) || text == "Success." || text == "Failed.") return Texts[R.string.ActionFailed]
        return raw
    }
}
