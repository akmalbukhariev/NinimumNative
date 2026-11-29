package com.ninimum.delivery

import android.content.Context
import com.ninimum.delivery.tracking.ShiftTracking
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import uz.ninimum.shared.NETWORK_ERROR
import uz.ninimum.shared.delivery.DeliveryWorker

/** The signed-in courier for the whole app (MAUI AppState). */
object Courier {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val app get() = CourierApp.instance

    val worker = MutableStateFlow<DeliveryWorker?>(null)
    val signedIn = MutableStateFlow(false)

    /** One-off messages for the screen: the account was opened on another phone. */
    val sessionReplacedEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    enum class LoginResult { Ok, Failed, Locked, NoConnection }

    /** Restores the saved session without any network request, so the app opens at once. */
    fun restore(): Boolean {
        val store = app.store
        if (!store.loggedIn || store.token.isBlank()) return false
        app.delivery.token = store.token
        worker.value = store.worker
        signedIn.value = true
        return true
    }

    suspend fun login(context: Context, workerId: String, password: String): LoginResult {
        val result = app.delivery.login(workerId, password)
        if (result.code == "253") return LoginResult.Locked
        if (result.code == NETWORK_ERROR) return LoginResult.NoConnection
        val signedInWorker = result.data
        if (!result.ok || signedInWorker == null) return LoginResult.Failed
        app.store.token = app.delivery.token
        app.store.loggedIn = true
        app.store.worker = signedInWorker
        worker.value = signedInWorker
        signedIn.value = true
        registerPush(context)
        return LoginResult.Ok
    }

    /** After sign-in and at app start: push address and, if "Ishga tayyor" was on, the GPS tracking. */
    fun registerPush(context: Context) {
        scope.launch { Push.register(context) }
        scope.launch { ShiftTracking.sync(context, worker.value?.online == true) }
    }

    fun logout(context: Context) {
        worker.value = null
        scope.launch { Push.unregister() }
        scope.launch { ShiftTracking.sync(context, false) }
        app.delivery.token = ""
        app.store.clearSession()
        signedIn.value = false
    }

    /** The server's courier (name, "Ishga tayyor"…) wins; tracking follows it (for example when an admin switched it off). */
    suspend fun refreshWorker(context: Context) {
        val result = app.delivery.me()
        val fresh = result.data
        if (result.ok && fresh != null) {
            worker.value = fresh
            app.store.worker = fresh
            ShiftTracking.sync(context, fresh.online)
        }
    }

    /** "Ishga tayyor" changed on the profile page. */
    fun setOnline(online: Boolean) {
        val current = worker.value ?: return
        val updated = current.copy(online = online)
        worker.value = updated
        app.store.worker = updated
    }

    /** The server said another phone signed in with this account. */
    fun sessionReplaced(context: Context) {
        scope.launch {
            if (!signedIn.value) return@launch
            logout(context)
            sessionReplacedEvents.emit(Unit)
        }
    }
}
