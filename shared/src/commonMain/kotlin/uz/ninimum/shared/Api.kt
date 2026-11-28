package uz.ninimum.shared

import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.delete
import io.ktor.client.request.forms.formData
import io.ktor.client.request.forms.submitFormWithBinaryData
import io.ktor.client.request.get
import io.ktor.client.request.put
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import io.ktor.util.reflect.typeInfo
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** The Ninimum server every app talks to (same as the MAUI apps: https://ninimum.uz). */
object ApiConfig {
    const val BASE_URL = "https://ninimum.uz/ninimum/api/v1/"
    const val SUCCESS = "100"
}

/** Every answer has the same envelope: resultCode ("100" = OK), resultMsg (already in Uzbek), resultData. */
data class ApiResult<T>(val code: String, val message: String?, val data: T?) {
    val ok get() = code == ApiConfig.SUCCESS
}

/** Error code the app uses when the server can't be reached (no internet, timeout). */
const val NETWORK_ERROR = "NETWORK_ERROR"

val NinimumJson = Json { ignoreUnknownKeys = true; isLenient = true; explicitNulls = false; coerceInputValues = true }

/**
 * Thin client for the Ninimum REST API. The engine comes from the platform (OkHttp on Android, Darwin on iOS later).
 * The signed-in token is sent as "Authorization: Bearer …", like the MAUI app.
 */
class NinimumApi(engineClient: HttpClient) {
    @Volatile var token: String = ""

    val http: HttpClient = engineClient.config {
        install(ContentNegotiation) { json(NinimumJson) }
        install(HttpTimeout) { requestTimeoutMillis = 30_000; connectTimeoutMillis = 15_000 }
        defaultRequest { url(ApiConfig.BASE_URL) }
        expectSuccess = false
    }

    /** Body type is kept (reified) so kotlinx.serialization can write it. */
    suspend inline fun <reified B, T> post(path: String, body: B, serializer: KSerializer<T>?, auth: Boolean = true): ApiResult<T> =
        call(serializer) { http.post(path) { contentType(ContentType.Application.Json); bearer(this, auth); setBody(body, typeInfo<B>()) } }

    suspend inline fun <reified B, T> put(path: String, body: B, serializer: KSerializer<T>?, auth: Boolean = true): ApiResult<T> =
        call(serializer) { http.put(path) { contentType(ContentType.Application.Json); bearer(this, auth); setBody(body, typeInfo<B>()) } }

    suspend inline fun <reified B, T> delete(path: String, body: B, serializer: KSerializer<T>?, auth: Boolean = true): ApiResult<T> =
        call(serializer) { http.delete(path) { contentType(ContentType.Application.Json); bearer(this, auth); setBody(body, typeInfo<B>()) } }

    suspend fun <T> get(path: String, serializer: KSerializer<T>?, auth: Boolean = true): ApiResult<T> =
        call(serializer) { http.get(path) { bearer(this, auth) } }

    /** Multipart like the MAUI app: a "data" part with the JSON fields and JPEG "images" parts (reviews). */
    suspend fun multipart(path: String, dataJson: String, images: List<ByteArray>): ApiResult<Unit> = call(null) {
        http.submitFormWithBinaryData(path, formData {
            append("data", dataJson)
            images.forEachIndexed { i, bytes ->
                append("images", bytes, io.ktor.http.Headers.build {
                    append(io.ktor.http.HttpHeaders.ContentType, "image/jpeg")
                    append(io.ktor.http.HttpHeaders.ContentDisposition, "filename=\"review_$i.jpg\"")
                })
            }
        }) { bearer(this) }
    }

    @PublishedApi internal fun bearer(b: io.ktor.client.request.HttpRequestBuilder, auth: Boolean = true) { if (auth && token.isNotBlank()) b.header("Authorization", "Bearer $token") }

    /** Runs a request and reads the envelope; a lost connection becomes NETWORK_ERROR instead of a crash. */
    @PublishedApi internal suspend fun <T> call(serializer: KSerializer<T>?, send: suspend () -> HttpResponse): ApiResult<T> = try {
        parse(send(), serializer).first
    } catch (e: Exception) {
        if (e is kotlinx.coroutines.CancellationException) throw e
        ApiResult(NETWORK_ERROR, null, null)
    }

    /** Envelope + the response (for headers such as access-token). */
    @PublishedApi internal suspend fun <T> parse(response: HttpResponse, serializer: KSerializer<T>?): Pair<ApiResult<T>, HttpResponse> {
        val text = response.bodyAsText()
        val root = runCatching { NinimumJson.parseToJsonElement(text).jsonObject }.getOrNull()
            ?: return ApiResult<T>(if (response.status.value == 401) "TOKEN_INVALID" else "HTTP_${response.status.value}", null, null) to response
        val code = (root["resultCode"] as? JsonElement)?.let { if (it is JsonNull) null else it.jsonPrimitive.content } ?: "HTTP_${response.status.value}"
        val message = (root["resultMsg"] as? JsonElement)?.let { if (it is JsonNull) null else it.jsonPrimitive.content }
        val dataElement = root["resultData"]
        val data = if (serializer == null || dataElement == null || dataElement is JsonNull) null
            else runCatching { NinimumJson.decodeFromJsonElement(serializer, dataElement) }.getOrNull()
        return ApiResult(code, message, data) to response
    }

    /** POST that also returns the response headers (login sends the token in "access-token"). */
    internal suspend fun <T> postWithResponse(path: String, body: LoginRequest, serializer: KSerializer<T>): Pair<ApiResult<T>, HttpResponse?> = try {
        parse(http.post(path) { contentType(ContentType.Application.Json); setBody(body, typeInfo<LoginRequest>()) }, serializer)
    } catch (e: Exception) {
        if (e is kotlinx.coroutines.CancellationException) throw e
        ApiResult<T>(NETWORK_ERROR, null, null) to null
    }

    companion object {
        /** Body for endpoints that take no fields. */
        val EMPTY = JsonObject(emptyMap())
    }
}
