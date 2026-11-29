package com.ninimum.warehouse

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import uz.ninimum.shared.warehouse.WarehouseWorker

/** The signed-in warehouse worker (MAUI WarehouseApi session + App start-up). */
object Session {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val app get() = WarehouseApp.instance
    private val warehouse get() = app.warehouse

    /** True while the start page checks the saved sign-in. */
    val starting = MutableStateFlow(true)
    val signedIn = MutableStateFlow(false)
    val workerCode = MutableStateFlow(app.store.workerCode)
    val workerName = MutableStateFlow(app.store.workerName)

    /** One-off: the server ended the session (signed in elsewhere, or the token is no longer valid). */
    val endedEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** M14 Q-14: the owner requires the scanner, so codes can't be typed. */
    var scannerRequired by mutableStateOf(false)
        private set
    val manualCodeAllowed: Boolean get() = !scannerRequired

    /** App start: with a saved token, the server is asked who is signed in; any failure shows the sign-in page. */
    suspend fun start(context: Context) {
        try {
            if (app.store.token.isBlank()) return
            app.api.token = app.store.token
            val worker = runCatching { warehouse.me() }.getOrNull() ?: return
            setWorker(worker)
            signedIn.value = true
            scope.launch { Push.register(context) }
        } finally {
            starting.value = false
        }
    }

    /** Throws [uz.ninimum.shared.warehouse.WarehouseError] when it failed. */
    suspend fun login(context: Context, code: String, password: String) {
        val worker = warehouse.login(code, password)
        app.store.token = worker.token
        setWorker(worker)
        signedIn.value = true
        scope.launch { Push.register(context) }
    }

    suspend fun logout() {
        Push.unregister()
        warehouse.logout()
        clear()
    }

    /** Called by the warehouse service when the server ended the session. */
    fun ended() {
        scope.launch {
            if (!signedIn.value) return@launch
            clear()
            endedEvents.emit(Unit)
        }
    }

    suspend fun refreshRules() {
        // An older backend has no rules endpoint: manual entry stays allowed.
        warehouse.scannerRequired()?.let { scannerRequired = it }
    }

    private fun setWorker(worker: WarehouseWorker) {
        app.store.workerCode = worker.code
        app.store.workerName = worker.name
        workerCode.value = worker.code
        workerName.value = worker.name
    }

    private fun clear() {
        app.api.token = ""
        app.store.clearSession()
        workerCode.value = ""
        workerName.value = ""
        signedIn.value = false
    }
}
