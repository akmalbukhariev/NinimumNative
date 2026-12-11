package uz.ninimum.shared

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable


/** Accepts true/false, 1/0 and "true"/"Y": MySQL flags reach JSON in different shapes depending on the query. */
object LenientBoolean : kotlinx.serialization.KSerializer<Boolean> {
    override val descriptor = kotlinx.serialization.descriptors.PrimitiveSerialDescriptor("LenientBoolean", kotlinx.serialization.descriptors.PrimitiveKind.BOOLEAN)
    override fun serialize(encoder: kotlinx.serialization.encoding.Encoder, value: Boolean) = encoder.encodeBoolean(value)
    override fun deserialize(decoder: kotlinx.serialization.encoding.Decoder): Boolean {
        val e = (decoder as? kotlinx.serialization.json.JsonDecoder)?.decodeJsonElement() ?: return decoder.decodeBoolean()
        val t = (e as? kotlinx.serialization.json.JsonPrimitive)?.content?.lowercase() ?: return false
        return t == "true" || t == "1" || t == "y" || t == "yes"
    }
}
typealias Flag = @Serializable(with = LenientBoolean::class) Boolean

// Field names follow the server exactly (products/cart: snake_case; orders/tariffs: camelCase), as in the MAUI models.

@Serializable data class ProductImage(val id: Long? = null, @SerialName("image_url") val imageUrl: String? = null, @SerialName("sort_order") val sortOrder: Int? = null)

@Serializable
data class Product(
    val id: Long = 0,
    @SerialName("category_id") val categoryId: Long? = null,
    val name: String? = null,
    @SerialName("short_description") val shortDescription: String? = null,
    @SerialName("storage_temperature") val storageTemperature: String? = null,
    val ingredients: String? = null,
    @SerialName("age_range") val ageRange: String? = null,
    @SerialName("shelf_life_days") val shelfLifeDays: Int? = null,
    val description: String? = null,
    val sku: String? = null,
    val barcode: String? = null,
    val brand: String? = null,
    val liked: Flag = false,
    @SerialName("average_rating") val averageRating: Double? = null,
    @SerialName("review_count") val reviewCount: Int? = null,
    val price: Double? = null,
    @SerialName("subscription_price") val subscriptionPrice: Double? = null,
    @SerialName("stock_quantity") val stockQuantity: Int? = null,
    @SerialName("weight_gram") val weightGram: Double? = null,
    val images: List<ProductImage> = emptyList(),
    // Cart rows carry these too.
    @SerialName("cart_id") val cartId: Long? = null,
    val quantity: Int? = null,
    @SerialName("image_url") val imageUrl: String? = null,
    // Colour / size variants: the group, this one's name, and (product page) every variant of the group.
    @SerialName("variant_group_id") val variantGroupId: Long? = null,
    @SerialName("variant_label") val variantLabel: String? = null,
    val variants: List<Variant> = emptyList(),
) {
    /** "So'ska (Ko'k)" → "So'ska": cards and the product title show the name without the colour. */
    val baseName: String get() {
        val n = name.orEmpty().trim(); val label = variantLabel?.trim()
        return if (!label.isNullOrEmpty() && n.endsWith(" ($label)")) n.dropLast(label.length + 3).trim() else n
    }
    val firstImage: String? get() = images.minByOrNull { it.sortOrder ?: 0 }?.imageUrl ?: imageUrl
    val priceInt: Int get() = (price ?: 0.0).toInt()
    val tariffPriceInt: Int get() = (subscriptionPrice ?: 0.0).toInt()
}

@Serializable
data class Variant(
    val id: Long = 0,
    @SerialName("variant_label") val variantLabel: String? = null,
    @SerialName("stock_quantity") val stockQuantity: Int? = null,
    val price: Double? = null,
    @SerialName("subscription_price") val subscriptionPrice: Double? = null,
    @SerialName("image_url") val imageUrl: String? = null,
)

@Serializable
data class Category(
    val categoryId: Long = 0,
    val parentId: Long? = null,
    val categoryName: String? = null,
    val categoryNameUz: String? = null,
    val categoryNameRu: String? = null,
    val categoryImageUrl: String? = null,
) {
    fun name(lang: String) = when (lang) { "ru" -> categoryNameRu; "uz" -> categoryNameUz; else -> null }?.takeIf { it.isNotBlank() } ?: categoryName.orEmpty()
}

@Serializable
data class Banner(
    val id: Long? = null,
    @SerialName("product_id") val productId: Long? = null,
    val name: String? = null,
    @SerialName("short_description") val shortDescription: String? = null,
    val price: Double? = null,
    @SerialName("subscription_price") val subscriptionPrice: Double? = null,
    @SerialName("image_url") val imageUrl: String? = null,
    /** Designed picture uploaded in web admin (1240 × 340); shown full width instead of the red card. */
    @SerialName("banner_image") val bannerImage: String? = null,
)

@Serializable data class ReviewImage(val id: Long? = null, @SerialName("image_url") val imageUrl: String? = null)

@Serializable
data class Review(
    val id: Long? = null,
    @SerialName("user_id") val userId: Long? = null,
    @SerialName("order_id") val orderId: Long? = null,
    val rating: Int? = null,
    val comment: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    val images: List<ReviewImage> = emptyList(),
    @SerialName("customer_name") val customerName: String? = null,
    @SerialName("verified_purchase") val verifiedPurchase: Boolean? = null,
)

@Serializable
data class ReviewEligibility(
    @SerialName("can_review") val canReview: Flag = false,
    @SerialName("has_purchased") val hasPurchased: Flag = false,
    @SerialName("already_reviewed") val alreadyReviewed: Flag = false,
    @SerialName("order_id") val orderId: Long? = null,
    @SerialName("existing_review") val existingReview: Review? = null,
)

@Serializable
data class Question(
    val id: Long? = null,
    @SerialName("customer_name") val customerName: String? = null,
    val kind: String? = null,
    val question: String? = null,
    val answer: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("answered_at") val answeredAt: String? = null,
)

@Serializable data class OrderLine(val orderId: Long? = null, val productId: Long, val price: Int = 0, val quantity: Int)

@Serializable
data class CreateOrderRequest(
    val orderId: Long? = null,
    val userId: Long,
    val addressId: Long? = null,
    val deliveryAddress: String = "",
    val deliveryLatitude: Double? = null,
    val deliveryLongitude: Double? = null,
    val totalPrice: Int = 0,
    val quotedTotal: Int? = null,
    val tariffSubscriptionId: Long? = null,
    val deliveryMethod: String = "COURIER",
    val products: List<OrderLine>,
)

@Serializable
data class Quote(
    val subtotal: Int = 0, val discount: Int = 0, val total: Int = 0,
    @SerialName("delivery_price") val deliveryPrice: Int = 0,
    @SerialName("taxi_available") val taxiAvailable: Flag = false,
    val products: List<OrderLine> = emptyList(),
)

@Serializable
data class OrderSummary(
    val orderId: Long = 0,
    val orderNumber: String? = null,
    val status: String? = null,
    val paymentStatus: String? = null,
    val totalPrice: Double = 0.0,
    val productCount: Int = 0,
    val orderedAt: String? = null,
    val deliveredAt: String? = null,
    val partialReturnStatus: String? = null,
    val partialRefundAmount: Double? = null,
    val deliveryMethod: String? = null,
    val taxiCompany: String? = null,
    val taxiDriverName: String? = null,
    val taxiDriverPhone: String? = null,
    val taxiCarNumber: String? = null,
    val taxiFare: Double? = null,
    val deliveryConfirm: String? = null,
) {
    val isTaxi get() = deliveryMethod.equals("TAXI", true)
    val isCompleted get() = status in setOf("DELIVERED", "CANCELLED", "RETURNED")
    val canCancel get() = status == "PENDING" || status == "CONFIRMED"
    val canConfirmTaxi get() = isTaxi && status == "ON_THE_WAY"
    val canConfirmDelivery get() = !isTaxi && deliveryConfirm.equals("ASK", true)
}

@Serializable
data class OrderItem(
    val orderItemId: Long? = null, val orderId: Long? = null, val productId: Long = 0, val productName: String? = null,
    val productImageUrl: String? = null, val unitPrice: Double = 0.0, val quantity: Int = 0, val totalPrice: Double = 0.0,
)

@Serializable data class PaymentStatus(val orderId: Long? = null, val orderNumber: String? = null, val paymentStatus: String? = null, val paymentReason: Int? = null)

@Serializable data class CheckoutUrl(@SerialName("payment_url") val paymentUrl: String? = null)

@Serializable data class TariffBenefit(@SerialName("product_name") val productName: String? = null, @SerialName("discount_percent") val discountPercent: Int = 0)

@Serializable
data class Tariff(
    val tariffId: Long = 0, val tariffName: String? = null, val price: Int = 0, val durationMonth: Int = 1, val description: String? = null,
    val useProductRules: Flag = false, val freeDelivery: Flag = false, val recurringOrderDays: Int? = null,
    val productBenefits: List<TariffBenefit> = emptyList(),
)

@Serializable
data class Subscription(
    val subscriptionId: Long = 0, val tariffId: Long? = null, val tariffName: String? = null, val price: Int = 0,
    val startDate: String? = null, val endDate: String? = null, val subscriptionStatus: String? = null, val cancelled: Flag = false,
)

@Serializable data class TariffCheckout(val subscriptionId: Long = 0, val paymentUrl: String? = null)
@Serializable data class TariffPaymentStatus(val subscriptionId: Long? = null, val paymentStatus: String? = null, val subscriptionStatus: String? = null)

@Serializable
data class Referral(
    @SerialName("promo_mode") val promoMode: Flag = false,
    @SerialName("friends_needed") val friendsNeeded: Int = 0,
    val code: String? = null,
    @SerialName("friends_count") val friendsCount: Int = 0,
    val rewarded: Flag = false,
)

@Serializable data class AppConfig(val appVersion: String? = null, val forceUpdateYn: String? = null, val maintenanceYn: String? = null, val maintenanceMessage: String? = null)
