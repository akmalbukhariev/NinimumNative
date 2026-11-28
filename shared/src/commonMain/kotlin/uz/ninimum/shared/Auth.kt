package uz.ninimum.shared

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class UserDto(
    val id: Long? = null,
    @SerialName("device_token") val deviceToken: String? = null,
    @SerialName("region_id") val regionId: Long? = null,
    @SerialName("first_name") val firstName: String? = null,
    @SerialName("last_name") val lastName: String? = null,
    @SerialName("phone_number") val phoneNumber: String? = null,
    @SerialName("location_latitude") val latitude: Double? = null,
    @SerialName("location_longitude") val longitude: Double? = null,
    val address: String? = null,
    val email: String? = null,
    @SerialName("profile_image_url") val profileImageUrl: String? = null,
    val status: String? = null,
)

@Serializable
data class LoginRequest(
    @SerialName("phone_number") val phoneNumber: String,
    val password: String,
    @SerialName("sms_code") val smsCode: String? = null,
    @SerialName("device_token") val deviceToken: String? = null,
)

@Serializable
data class PhoneRequest(@SerialName("phone_number") val phoneNumber: String)

@Serializable
data class CheckCodeRequest(@SerialName("phone_number") val phoneNumber: String, val code: String)

@Serializable
data class RegisterRequest(
    @SerialName("region_id") val regionId: Long? = null,
    @SerialName("first_name") val firstName: String,
    @SerialName("last_name") val lastName: String = "",
    @SerialName("location_latitude") val latitude: Double,
    @SerialName("location_longitude") val longitude: Double,
    val address: String,
    @SerialName("phone_number") val phoneNumber: String,
    val password: String,
    @SerialName("referral_code") val referralCode: String? = null,
    @SerialName("sms_code") val smsCode: String? = null,
)

/** Result of a sign-in attempt (SMS security, 2026-11-04): signed in, an SMS code was sent, or an error. */
sealed interface LoginResult {
    data class SignedIn(val user: UserDto, val token: String) : LoginResult
    data object SmsSent : LoginResult
    data class Failed(val code: String, val message: String?) : LoginResult
}

/**
 * Sign-in rules of the server: a correct password + this phone's device key → signed in; otherwise the server
 * sends an SMS code and answers SMS_CODE_SENT; signing in again with the code returns a new device key.
 */
class AuthService(private val api: NinimumApi) {
    suspend fun login(phone: String, password: String, smsCode: String? = null, deviceToken: String? = null): LoginResult {
        val (result, response) = api.postWithResponse("user/login", LoginRequest(PhoneNumbers.normalize(phone), password, smsCode, deviceToken?.ifBlank { null }), UserDto.serializer())
        if (result.code == "SMS_CODE_SENT") return LoginResult.SmsSent
        val token = response?.headers?.get("access-token").orEmpty()
        if (!result.ok || result.data == null || token.isBlank()) return LoginResult.Failed(result.code, result.message)
        api.token = token
        return LoginResult.SignedIn(result.data, token)
    }

    /** Sends a registration / phone-change code to a number without an account. The code stays on the server. */
    suspend fun sendCode(phone: String) = api.post<PhoneRequest, Unit>("message/verifyPhoneNumber", PhoneRequest(PhoneNumbers.normalize(phone)), null, auth = false)

    suspend fun checkCode(phone: String, code: String) = api.post<CheckCodeRequest, Unit>("message/checkCode", CheckCodeRequest(PhoneNumbers.normalize(phone), code.trim()), null, auth = false)

    suspend fun register(request: RegisterRequest) = api.post("user/register", request.copy(phoneNumber = PhoneNumbers.normalize(request.phoneNumber)), UserDto.serializer(), auth = false)

    suspend fun userInfo() = api.get("user/getUserInfo", UserDto.serializer())

    suspend fun logout() = api.post<kotlinx.serialization.json.JsonObject, Unit>("user/logout", NinimumApi.EMPTY, null)
}

object PhoneNumbers {
    /** Same rule as the MAUI app: 9 digits → 998XXXXXXXXX; 12 digits starting 998 stay; otherwise as typed. */
    fun normalize(value: String?): String {
        var digits = value.orEmpty().filter { it.isDigit() }
        if (digits.startsWith("00")) digits = digits.drop(2)
        return when {
            digits.length == 9 -> "998$digits"
            digits.length == 12 && digits.startsWith("998") -> digits
            else -> value.orEmpty().trim()
        }
    }
    fun isValid(value: String?) = normalize(value).let { it.length == 12 && it.startsWith("998") && it.all(Char::isDigit) }
}
