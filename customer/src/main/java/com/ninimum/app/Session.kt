package com.ninimum.app

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.store by preferencesDataStore("ninimum_session")

/**
 * What the phone remembers between starts, like the MAUI app: phone + password for the automatic sign-in and the
 * device key from the last SMS-confirmed sign-in (so the server doesn't ask for a code again).
 */
class Session(private val context: Context) {
    private object K {
        val phone = stringPreferencesKey("phone_number")
        val password = stringPreferencesKey("password")
        val deviceToken = stringPreferencesKey("device_token")
    }
    data class Saved(val phone: String, val password: String, val deviceToken: String)

    suspend fun saved(): Saved? = context.store.data.map { p ->
        val phone = p[K.phone].orEmpty(); val password = p[K.password].orEmpty()
        if (phone.isBlank() || password.isBlank()) null else Saved(phone, password, p[K.deviceToken].orEmpty())
    }.first()

    suspend fun deviceToken(): String = context.store.data.map { it[K.deviceToken].orEmpty() }.first()

    suspend fun signedIn(phone: String, password: String, deviceToken: String?) = context.store.edit {
        it[K.phone] = phone; it[K.password] = password
        if (!deviceToken.isNullOrBlank()) it[K.deviceToken] = deviceToken
    }

    /** Sign-out forgets the password; the device key stays so the next sign-in on this phone needs no SMS. */
    suspend fun signedOut() = context.store.edit { it.remove(K.password) }
}

/** App language (uz default, ru, en), kept in plain SharedPreferences so it can be read before the screen starts. */
object Language {
    private const val PREFS = "ninimum_settings"
    fun get(context: Context): String = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("language", "uz") ?: "uz"
    fun set(context: Context, lang: String) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("language", lang).apply()
    fun wrap(base: Context): Context {
        val locale = java.util.Locale(get(base))
        java.util.Locale.setDefault(locale)
        val config = android.content.res.Configuration(base.resources.configuration)
        config.setLocale(locale)
        return base.createConfigurationContext(config)
    }
}
