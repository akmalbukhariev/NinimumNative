package uz.ninimum.shared.delivery

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import uz.ninimum.shared.Flag

/** The signed-in courier (server: delivery-app/login, delivery-app/me). Field names as the MAUI app stores them. */
@Serializable
data class DeliveryWorker(
    val id: Long = 0,
    val workerId: String = "",
    val fullName: String = "",
    val phoneNumber: String = "",
    val status: String = "",
    val online: Flag = false,
    val vehicleType: String? = null,
    val vehicleNumber: String? = null,
)

/** The three numbers at the top of the deliveries page. */
@Serializable
data class DeliveryDashboard(
    val availableCount: Int = 0,
    val activeCount: Int = 0,
    val completedTodayCount: Int = 0,
)

@Serializable
data class DeliveryProduct(
    val productId: Long = 0,
    val productName: String = "",
    val productImageUrl: String? = null,
    val unitPrice: Double = 0.0,
    val quantity: Int = 0,
    val totalPrice: Double = 0.0,
)

@Serializable
data class PartialReturnItem(
    @SerialName("product_name") val productName: String = "",
    val quantity: Int = 0,
)

@Serializable
data class PartialReturnInfo(
    val status: String = "",
    @SerialName("refund_amount") val refundAmount: Double = 0.0,
    val items: List<PartialReturnItem> = emptyList(),
)

/** One delivery job (an order the courier can take or is carrying). */
@Serializable
data class DeliveryJob(
    val jobId: Long = 0,
    val orderId: Long = 0,
    val orderNumber: String = "",
    val customerName: String = "",
    val customerPhone: String? = null,
    val deliveryAddress: String = "",
    val locationLatitude: Double? = null,
    val locationLongitude: Double? = null,
    val jobStatus: String = "",
    val orderStatus: String = "",
    val paymentStatus: String = "",
    /** An automatic offer made to this courier (shows "Rad etish"). */
    val dispatchOffer: Flag = false,
    val totalPrice: Double = 0.0,
    val productCount: Int = 0,
    val createdAt: String? = null,
    val acceptedAt: String? = null,
    val onTheWayAt: String? = null,
    val deliveredAt: String? = null,
    val note: String? = null,
    /** "data:image/jpeg;base64,…" of the return photo, when there is one. */
    val returnPhoto: String? = null,
    val partialReturnStatus: String? = null,
    val partialReturn: PartialReturnInfo? = null,
    val products: List<DeliveryProduct> = emptyList(),
) {
    val isWaiting get() = jobStatus == "WAITING_ASSIGNMENT"
    val isAccepted get() = jobStatus == "ACCEPTED"
    val isOnTheWay get() = jobStatus == "ON_THE_WAY"
    val isActive get() = isAccepted || isOnTheWay

    /** The customer's point on the map (0,0 means "not set"). */
    val hasCoordinates: Boolean
        get() {
            val lat = locationLatitude ?: return false
            val lon = locationLongitude ?: return false
            return kotlin.math.abs(lat) > 0.000001 && kotlin.math.abs(lon) > 0.000001
        }
}

/** Returned pieces of one product (partial return). */
@Serializable
data class ReturnQuantity(val productId: Long, val quantity: Int)

/**
 * Where the phone was when the courier pressed a button (Courier GPS V1a). When there is no location,
 * [locationError] says why: PERMISSION_DENIED, GPS_OFF or TIMEOUT.
 */
data class LocationStamp(
    val latitude: Double?,
    val longitude: Double?,
    val accuracy: Double?,
    val mock: Boolean,
    val locationError: String?,
)

/** One recorded point of the background tracking (field names match the MAUI queue file courier_points.json). */
@Serializable
data class TrackPoint(
    val t: Long,
    val lat: Double,
    val lon: Double,
    val acc: Float? = null,
    val speed: Float? = null,
    val battery: Int? = null,
    val mock: Boolean = false,
)
