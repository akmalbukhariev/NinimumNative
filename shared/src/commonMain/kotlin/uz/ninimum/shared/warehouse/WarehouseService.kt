package uz.ninimum.shared.warehouse

import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.encodeURLQueryComponent
import io.ktor.util.reflect.typeInfo
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import uz.ninimum.shared.NinimumApi
import uz.ninimum.shared.NinimumJson

/**
 * A failed warehouse request, with the server's code (for example WAREHOUSE_ALREADY_CLAIMED),
 * "NETWORK" when the server could not be reached, or "SESSION" when the sign-in ended.
 */
class WarehouseError(val code: String) : Exception(code)

/**
 * Every warehouse request (server path warehouse-app/…), the same calls and rules as the MAUI WarehouseApi:
 * a 401, WAREHOUSE_SESSION_REPLACED or an old "not signed in" code (200/201/202/300/360) ends the session.
 */
class WarehouseService(private val api: NinimumApi) {
    /** Called once when the server ended the session; the app goes back to the sign-in page. */
    var onSessionEnded: (() -> Unit)? = null

    var token: String
        get() = api.token
        set(value) { api.token = value }

    /** GET when [body] is null, otherwise POST with the JSON body. Throws [WarehouseError] when it failed. */
    suspend fun <T> request(path: String, serializer: KSerializer<T>?, body: JsonObject? = null, authenticated: Boolean = true): T? {
        val sentWith = api.token
        val response: HttpResponse
        val text: String
        try {
            response = if (body == null) {
                api.http.get(PREFIX + path) { if (authenticated) header("Authorization", "Bearer $sentWith") }
            } else {
                api.http.post(PREFIX + path) {
                    contentType(ContentType.Application.Json)
                    if (authenticated) header("Authorization", "Bearer $sentWith")
                    setBody(body, typeInfo<JsonObject>())
                }
            }
            text = response.bodyAsText()
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            throw WarehouseError("NETWORK")
        }
        val root = runCatching { NinimumJson.parseToJsonElement(text).jsonObject }.getOrNull()
        val code = root?.get("resultCode")?.takeIf { it !is JsonNull }?.jsonPrimitive?.content.orEmpty()
        val sessionEnded = response.status.value == 401 || code == "WAREHOUSE_SESSION_REPLACED" || code in OLD_AUTH_CODES
        if (authenticated && sentWith == api.token && sessionEnded) {
            api.token = ""
            onSessionEnded?.invoke()
            throw WarehouseError("SESSION")
        }
        if (root == null) throw WarehouseError("NETWORK")
        if (response.status.value !in 200..299 || code != "100") throw WarehouseError(code)
        val data = root["resultData"]
        if (serializer == null || data == null || data is JsonNull) return null
        return try {
            NinimumJson.decodeFromJsonElement(serializer, data)
        } catch (e: Exception) {
            throw WarehouseError("NETWORK")
        }
    }

    suspend fun login(code: String, password: String): WarehouseWorker {
        val body = buildJsonObject {
            put("worker_code", code)
            put("password", password)
        }
        val worker = request("login", WarehouseWorker.serializer(), body, authenticated = false)
        if (worker == null || worker.token.isBlank()) throw WarehouseError("WAREHOUSE_LOGIN_FAILED")
        api.token = worker.token
        return worker
    }

    suspend fun me() = request("me", WarehouseWorker.serializer()) ?: throw WarehouseError("NETWORK")

    suspend fun logout() {
        runCatching { request<Unit>("logout", null, JsonObject(emptyMap())) }
        api.token = ""
    }

    suspend fun orders(view: String, page: Int) =
        request("orders?view=$view&page=$page", WarehouseOrderPage.serializer()) ?: WarehouseOrderPage()

    suspend fun order(id: Long) = request("orders/$id", WarehouseOrder.serializer()) ?: throw WarehouseError("NETWORK")

    /** claim, return-claim, check, return-check, ready, return-receive, resume, problem. */
    suspend fun action(id: Long, action: String, body: JsonObject = JsonObject(emptyMap())) =
        request("orders/$id/$action", WarehouseOrder.serializer(), body) ?: throw WarehouseError("NETWORK")

    suspend fun inventoryStatus() = request("inventory/status", InventoryStatus.serializer()) ?: InventoryStatus()

    suspend fun openCounts() =
        request("inventory/documents?kind=COUNT&status=DRAFT", CountDocumentPage.serializer()) ?: CountDocumentPage()

    suspend fun count(id: Long) = request("inventory/documents/$id", CountDetail.serializer()) ?: throw WarehouseError("NETWORK")

    /** A new count of the bin [binCode]; the bin is locked until the owner approves it. Returns the document id. */
    suspend fun startCount(binCode: String, reason: String): Long {
        val body = buildJsonObject {
            put("kind", "COUNT")
            put("source_code", binCode)
            put("reason", reason)
        }
        return request("inventory/documents", Long.serializer(), body) ?: throw WarehouseError("NETWORK")
    }

    suspend fun bin(code: String): BinInfo {
        val encoded = code.trim().encodeURLQueryComponent()
        return request("inventory/bin?code=$encoded", BinInfo.serializer()) ?: throw WarehouseError("NETWORK")
    }

    suspend fun createDocument(body: JsonObject): Long =
        request("inventory/documents", Long.serializer(), body) ?: throw WarehouseError("NETWORK")

    suspend fun approveDocument(id: Long, proof: JsonObject) {
        request<Unit>("inventory/documents/$id/approve", null, proof)
    }

    suspend fun submitCount(id: Long, counts: List<JsonElement>, varianceReason: String, overrideReason: String) {
        val body = buildJsonObject {
            put("counts", kotlinx.serialization.json.JsonArray(counts))
            put("variance_reason", varianceReason)
            put("scan_override_reason", overrideReason)
        }
        request("inventory/documents/$id/count", CountDetail.serializer(), body)
    }

    /** M14 Q-14: whether the owner requires the scanner (an older server has no rules: manual entry stays allowed). */
    suspend fun scannerRequired(): Boolean? = runCatching {
        request("rules", RulesDto.serializer())?.scannerRequired
    }.getOrNull()

    suspend fun savePushToken(pushToken: String, remove: Boolean = false) {
        val body = buildJsonObject { put("token", pushToken) }
        request<Unit>(if (remove) "push/token/remove" else "push/token", null, body)
    }

    @kotlinx.serialization.Serializable
    private data class RulesDto(@kotlinx.serialization.SerialName("scanner_required") val scannerRequired: Boolean = false)

    companion object {
        private const val PREFIX = "warehouse-app/"
        private val OLD_AUTH_CODES = setOf("200", "201", "202", "300", "360")
    }
}
