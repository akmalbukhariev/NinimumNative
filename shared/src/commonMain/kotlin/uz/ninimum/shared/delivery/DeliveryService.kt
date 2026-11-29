package uz.ninimum.shared.delivery

import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.util.reflect.typeInfo
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import uz.ninimum.shared.ApiResult
import uz.ninimum.shared.NETWORK_ERROR
import uz.ninimum.shared.NinimumApi

/**
 * Every courier request (server path delivery-app/…), the same calls as the MAUI DeliveryApiService.
 * The token goes as "Authorization: Bearer …"; buttons that change a job also send where the phone was.
 */
class DeliveryService(private val api: NinimumApi) {
    /** Called when the server says this account signed in on another phone (resultCode SESSION_REPLACED). */
    var onSessionReplaced: (() -> Unit)? = null

    var token: String
        get() = api.token
        set(value) { api.token = value }

    @Serializable private data class LoginBody(val workerId: String, val password: String)
    @Serializable private data class JobBody(val jobId: Long)
    @Serializable private data class OnlineBody(val online: Boolean)
    @Serializable private data class PushBody(val token: String)

    @Serializable
    private data class StampedBody(
        val jobId: Long? = null,
        val jobIds: List<Long>? = null,
        val status: String? = null,
        val note: String? = null,
        val photoBase64: String? = null,
        val returnItems: List<ReturnQuantity>? = null,
        val latitude: Double?,
        val longitude: Double?,
        val accuracy: Double?,
        val mock: Boolean,
        val locationError: String?,
    )

    @Serializable
    private data class LocationsBody(val points: List<UploadPoint>)

    @Serializable
    private data class UploadPoint(
        val recorded_at: Long,
        val latitude: Double,
        val longitude: Double,
        val accuracy: Float?,
        val speed: Float?,
        val battery: Int?,
        val mock: Boolean,
    )

    /** Signs in; the server sends the token in the "access-token" header. */
    suspend fun login(workerId: String, password: String): ApiResult<DeliveryWorker> {
        val (result, response) = try {
            api.parse(
                api.http.post("delivery-app/login") {
                    contentType(ContentType.Application.Json)
                    setBody(LoginBody(workerId, password), typeInfo<LoginBody>())
                },
                DeliveryWorker.serializer(),
            )
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            return ApiResult(NETWORK_ERROR, null, null)
        }
        response.headers["access-token"]?.takeIf { it.isNotBlank() }?.let { api.token = it }
        return result
    }

    suspend fun me() = guard { api.get("delivery-app/me", DeliveryWorker.serializer()) }
    suspend fun dashboard() = guard { api.get("delivery-app/dashboard", DeliveryDashboard.serializer()) }
    suspend fun available() = guard { api.get("delivery-app/available", ListSerializer(DeliveryJob.serializer())) }
    suspend fun active() = guard { api.get("delivery-app/active", ListSerializer(DeliveryJob.serializer())) }
    suspend fun history() = guard { api.get("delivery-app/history", ListSerializer(DeliveryJob.serializer())) }

    suspend fun detail(jobId: Long) = guard { api.post("delivery-app/detail", JobBody(jobId), DeliveryJob.serializer()) }

    suspend fun claim(jobId: Long, here: LocationStamp) =
        guard { api.put<StampedBody, Unit>("delivery-app/claim", stamped(here, jobId = jobId), null) }

    suspend fun decline(jobId: Long) = guard { api.put<JobBody, Unit>("delivery-app/decline", JobBody(jobId), null) }

    suspend fun claimBatch(jobIds: List<Long>, here: LocationStamp) =
        guard { api.put<StampedBody, Unit>("delivery-app/claim-batch", stamped(here, jobIds = jobIds), null) }

    suspend fun startBatch(jobIds: List<Long>, here: LocationStamp) =
        guard { api.put<StampedBody, Unit>("delivery-app/start-batch", stamped(here, jobIds = jobIds), null) }

    /** ON_THE_WAY, DELIVERED (with the door photo), FAILED or PARTIAL_RETURN (with reason, photo and pieces). */
    suspend fun updateStatus(
        jobId: Long,
        status: String,
        here: LocationStamp,
        note: String? = null,
        photoBase64: String? = null,
        returnItems: List<ReturnQuantity>? = null,
    ) = guard {
        val body = stamped(here, jobId = jobId).copy(
            status = status,
            note = note,
            photoBase64 = photoBase64,
            returnItems = returnItems,
        )
        api.put<StampedBody, Unit>("delivery-app/status", body, null)
    }

    /** "Ishga tayyor" on the profile page. */
    suspend fun setOnline(online: Boolean) = guard { api.put<OnlineBody, Unit>("delivery-app/online", OnlineBody(online), null) }

    /** This phone's push address for the signed-in courier, or removed on sign-out / when switched off. */
    suspend fun savePushToken(pushToken: String, remove: Boolean = false) = guard {
        val path = if (remove) "delivery-app/push/token/remove" else "delivery-app/push/token"
        api.post<PushBody, Unit>(path, PushBody(pushToken), null)
    }

    /** Background tracking upload (at most a few hundred points at a time). */
    suspend fun uploadLocations(points: List<TrackPoint>) = guard {
        val body = LocationsBody(
            points.map { UploadPoint(it.t, it.lat, it.lon, it.acc, it.speed, it.battery, it.mock) },
        )
        api.post<LocationsBody, Unit>("delivery-app/locations", body, null)
    }

    private fun stamped(here: LocationStamp, jobId: Long? = null, jobIds: List<Long>? = null) = StampedBody(
        jobId = jobId,
        jobIds = jobIds,
        latitude = here.latitude,
        longitude = here.longitude,
        accuracy = here.accuracy,
        mock = here.mock,
        locationError = here.locationError,
    )

    /**
     * Runs a call. A late "signed in elsewhere" answer from an older session (the token changed meanwhile)
     * is ignored, like in the MAUI app.
     */
    private suspend fun <T> guard(call: suspend () -> ApiResult<T>): ApiResult<T> {
        val sentWith = api.token
        val result = call()
        if (result.code == "SESSION_REPLACED" && sentWith.isNotBlank() && sentWith == api.token) {
            onSessionReplaced?.invoke()
        }
        return result
    }
}
