package com.ninimum.warehouse

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import androidx.annotation.StringRes
import java.util.Locale

/** Texts for code outside the screens, in the language the worker chose (like AppResource in the MAUI app). */
object Texts {
    private var resources: Resources? = null

    fun use(context: Context) {
        resources = context.resources
    }

    private val res: Resources get() = resources ?: WarehouseApp.instance.resources

    operator fun get(@StringRes id: Int, vararg args: Any): String = res.getString(id, *args)

    /** A text by its MAUI key; null when there is none. */
    fun byNameOrNull(name: String): String? {
        val id = res.getIdentifier(name, "string", WarehouseApp.instance.packageName)
        return if (id == 0) null else res.getString(id)
    }

    /** A text by its MAUI key; the key itself when there is none (like CountsViewModel.Text). */
    fun byName(name: String, vararg args: Any): String {
        val id = res.getIdentifier(name, "string", WarehouseApp.instance.packageName)
        return if (id == 0) name else res.getString(id, *args)
    }

    fun locale(): Locale = Locale(WarehouseApp.instance.store.language)

    fun wrap(base: Context): Context {
        val locale = Locale(WarehouseStore.languageOf(base))
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        return base.createConfigurationContext(config)
    }
}

/** MAUI LocalizedMessages: the worker-facing name of a preparation status and of an error code. */
object Messages {
    fun status(code: String): String = when (code) {
        "PARTIAL_RETURNING" -> Texts.byNameOrNull("PartialReturnPending") ?: "Partial return"
        "PARTIAL_RETURNED" -> Texts.byNameOrNull("PartialReturnReceived") ?: "Partial return received"
        "RETURNING", "RETURN_WAITING" -> Texts.byNameOrNull("ReturnWaiting") ?: "Return"
        "RETURN_CHECKING" -> Texts.byNameOrNull("ReturnChecking") ?: "Checking return"
        "RETURNED" -> Texts.byNameOrNull("Returned") ?: "Received"
        "WAITING" -> Texts[R.string.Waiting]
        "PICKING" -> Texts[R.string.Picking]
        "BLOCKED" -> Texts[R.string.Blocked]
        "READY" -> Texts[R.string.Ready]
        else -> Texts[R.string.UnknownStatus]
    }

    fun error(code: String): String = when (code) {
        "LOGIN_LOCKED_15_MINUTES" -> Texts[R.string.LoginLocked]
        "WAREHOUSE_LOGIN_FAILED" -> Texts[R.string.LoginFailed]
        "WAREHOUSE_SESSION_REPLACED", "SESSION" -> Texts[R.string.SessionEnded]
        "WAREHOUSE_PREPARATION_DISABLED" -> Texts[R.string.PreparationDisabled]
        "WAREHOUSE_ALREADY_CLAIMED", "WAREHOUSE_NOT_OWNER" -> Texts[R.string.AlreadyClaimed]
        "WAREHOUSE_ORDER_UNAVAILABLE" -> Texts[R.string.UnavailableError]
        "WAREHOUSE_BARCODE_MISMATCH" -> Texts[R.string.BarcodeMismatch]
        "WAREHOUSE_TOO_MANY" -> Texts[R.string.TooMany]
        "WAREHOUSE_INCOMPLETE" -> Texts[R.string.Incomplete]
        "WAREHOUSE_INVALID_STATE" -> Texts[R.string.InvalidState]
        "WAREHOUSE_INVALID_INPUT" -> Texts[R.string.InvalidInput]
        "QUANTITY_INVALID" -> Texts[R.string.QuantityInvalid]
        "LOGIN_REQUIRED" -> Texts[R.string.LoginRequired]
        "REASON_REQUIRED" -> Texts[R.string.ReasonRequired]
        "BARCODE_REQUIRED" -> Texts[R.string.BarcodeRequired]
        "CAMERA" -> Texts[R.string.CameraPermission]
        "NETWORK" -> Texts[R.string.ConnectionError]
        // Newer codes (inventory counts and others) live in the text files as Error_<code>.
        else -> Texts.byNameOrNull("Error_$code") ?: Texts[R.string.ActionFailed]
    }
}
