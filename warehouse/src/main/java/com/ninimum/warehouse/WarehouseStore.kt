package com.ninimum.warehouse

import android.content.Context

/**
 * What the phone remembers, in the same Android settings file and under the same names as the MAUI warehouse app
 * (com.ninimum.warehouse_preferences: warehouse.worker, warehouse.workerName, warehouse.language, push_enabled).
 * The MAUI app kept its token in Android's encrypted storage, which a new app can't read, so a worker signs in
 * once after the update; the token is then kept here.
 */
class WarehouseStore(context: Context) {
    private val prefs = context.getSharedPreferences(context.packageName + "_preferences", Context.MODE_PRIVATE)

    var token: String
        get() = prefs.getString(TOKEN, "").orEmpty()
        set(value) = prefs.edit().putString(TOKEN, value).apply()

    var workerCode: String
        get() = prefs.getString(WORKER, "").orEmpty()
        set(value) = prefs.edit().putString(WORKER, value).apply()

    var workerName: String
        get() = prefs.getString(WORKER_NAME, "").orEmpty()
        set(value) = prefs.edit().putString(WORKER_NAME, value).apply()

    var language: String
        get() = prefs.getString(LANGUAGE, "uz") ?: "uz"
        set(value) {
            // Saved at once: the screen restarts in the new language right after.
            prefs.edit().putString(LANGUAGE, value).commit()
        }

    var pushEnabled: Boolean
        get() = prefs.getBoolean(PUSH, true)
        set(value) = prefs.edit().putBoolean(PUSH, value).apply()

    /** Sign-out or session ended: token and worker are forgotten. */
    fun clearSession() {
        prefs.edit().remove(TOKEN).remove(WORKER).remove(WORKER_NAME).apply()
    }

    companion object {
        const val TOKEN = "warehouse.token"
        const val WORKER = "warehouse.worker"
        const val WORKER_NAME = "warehouse.workerName"
        const val LANGUAGE = "warehouse.language"
        const val PUSH = "push_enabled"

        fun languageOf(context: Context): String =
            context.getSharedPreferences(context.packageName + "_preferences", Context.MODE_PRIVATE)
                .getString(LANGUAGE, "uz") ?: "uz"
    }
}
