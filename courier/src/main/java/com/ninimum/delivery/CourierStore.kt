package com.ninimum.delivery

import android.content.Context
import kotlinx.serialization.json.Json
import uz.ninimum.shared.delivery.DeliveryWorker

/**
 * What the phone remembers. It is the same Android settings file and the same names the MAUI courier app used
 * (com.ninimum.delivery_preferences: delivery_auth_token, delivery_logged_in, delivery_worker, delivery_language,
 * push_enabled), so a courier stays signed in and on shift when the new app is installed over the old one.
 */
class CourierStore(context: Context) {
    private val prefs = context.getSharedPreferences(context.packageName + "_preferences", Context.MODE_PRIVATE)

    var token: String
        get() = prefs.getString(TOKEN, "").orEmpty()
        set(value) = prefs.edit().putString(TOKEN, value).apply()

    var loggedIn: Boolean
        get() = prefs.getBoolean(LOGGED_IN, false)
        set(value) = prefs.edit().putBoolean(LOGGED_IN, value).apply()

    /** The courier, kept as JSON like the MAUI app ({"id":…,"workerId":…,"online":true,…}). */
    var worker: DeliveryWorker?
        get() = prefs.getString(WORKER, null)?.let { json ->
            runCatching { WorkerJson.decodeFromString(DeliveryWorker.serializer(), json) }.getOrNull()
        }
        set(value) {
            val editor = prefs.edit()
            if (value == null) editor.remove(WORKER) else editor.putString(WORKER, WorkerJson.encodeToString(DeliveryWorker.serializer(), value))
            editor.apply()
        }

    /** uz (default), ru or en. */
    var language: String
        get() = prefs.getString(LANGUAGE, "uz") ?: "uz"
        set(value) {
            // Saved at once: the screen restarts in the new language right after.
            prefs.edit().putString(LANGUAGE, value).commit()
        }

    /** Push notifications on this phone (on by default). */
    var pushEnabled: Boolean
        get() = prefs.getBoolean(PUSH, true)
        set(value) = prefs.edit().putBoolean(PUSH, value).apply()

    /** Sign-out: token, "signed in" and the courier are forgotten; language and the push switch stay. */
    fun clearSession() {
        prefs.edit().remove(TOKEN).remove(LOGGED_IN).remove(WORKER).apply()
    }

    companion object {
        const val TOKEN = "delivery_auth_token"
        const val LOGGED_IN = "delivery_logged_in"
        const val WORKER = "delivery_worker"
        const val LANGUAGE = "delivery_language"
        const val PUSH = "push_enabled"

        /** Every field is written (also false / null), like the MAUI app's System.Text.Json. */
        private val WorkerJson = Json { ignoreUnknownKeys = true; encodeDefaults = true; explicitNulls = true }

        /** Language before the screen exists (attachBaseContext). */
        fun languageOf(context: Context): String =
            context.getSharedPreferences(context.packageName + "_preferences", Context.MODE_PRIVATE)
                .getString(LANGUAGE, "uz") ?: "uz"
    }
}
