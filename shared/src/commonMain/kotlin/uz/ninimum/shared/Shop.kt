package uz.ninimum.shared

import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Every customer-app server call except sign-in (see AuthService). Same endpoints and fields as the MAUI app. */
class ShopService(private val api: NinimumApi) {
    private fun body(vararg pairs: Pair<String, Any?>): JsonObject = buildJsonObject {
        for ((k, v) in pairs) when (v) {
            null -> {}
            is Number -> put(k, JsonPrimitive(v)); is Boolean -> put(k, JsonPrimitive(v)); is String -> put(k, JsonPrimitive(v))
            else -> put(k, JsonPrimitive(v.toString()))
        }
    }
    private val products = ListSerializer(Product.serializer())

    // Catalog
    suspend fun categories() = api.get("product/getProductCategoryList", ListSerializer(Category.serializer()), auth = false)
    suspend fun banners() = api.get("banner/getBannerList", ListSerializer(Banner.serializer()))
    suspend fun products(userId: Long, categoryId: Long?, offset: Int, pageSize: Int = 20) =
        api.post("product/getProductList", body("user_id" to userId, "category_id" to categoryId, "include_subcategories" to true, "offset" to offset, "pageSize" to pageSize), products)
    suspend fun search(userId: Long, keyword: String, offset: Int, pageSize: Int = 20, minPrice: Double? = null, maxPrice: Double? = null, sort: String = "") =
        api.post("product/searchProductList", body("user_id" to userId, "keyword" to keyword, "minPrice" to minPrice, "maxPrice" to maxPrice, "sortType" to sort, "offset" to offset, "pageSize" to pageSize), products)
    suspend fun product(userId: Long, productId: Long) = api.post("product/getProductDetail", body("user_id" to userId, "product_id" to productId), Product.serializer())
    suspend fun similar(userId: Long, productId: Long) = api.post("product/getSimilarProductList", body("user_id" to userId, "product_id" to productId, "offset" to 0, "pageSize" to 10), products)

    // Favorites
    suspend fun favorites(userId: Long, offset: Int, pageSize: Int = 20) = api.post("favorite/getFavoriteList", body("user_id" to userId, "offset" to offset, "pageSize" to pageSize), products)
    suspend fun addFavorite(userId: Long, productId: Long) = api.post<JsonObject, Unit>("favorite/addFavorite", body("user_id" to userId, "product_id" to productId), null)
    suspend fun removeFavorite(userId: Long, productId: Long) = api.delete<JsonObject, Unit>("favorite/deleteFavorite", body("user_id" to userId, "product_id" to productId), null)

    // Cart (adding the same product again adds to its quantity on the server)
    suspend fun cart(userId: Long) = api.post("cart/getCartList", body("user_id" to userId, "offset" to 0, "pageSize" to 200), products)
    suspend fun addToCart(userId: Long, productId: Long, quantity: Int) = api.post<JsonObject, Unit>("cart/addCart", body("user_id" to userId, "product_id" to productId, "quantity" to quantity), null)
    suspend fun removeFromCart(userId: Long, cartId: Long) = api.post<JsonObject, Unit>("cart/deleteCart", body("cart_id" to cartId, "user_id" to userId), null)

    // Reviews and questions
    suspend fun reviews(productId: Long, offset: Int, pageSize: Int = 20) = api.post("review/getReviewList", body("product_id" to productId, "offset" to offset, "pageSize" to pageSize), ListSerializer(Review.serializer()))
    suspend fun reviewEligibility(productId: Long) = api.post("review/getReviewEligibility", body("product_id" to productId), ReviewEligibility.serializer())
    suspend fun addReview(productId: Long, orderId: Long, rating: Int, comment: String, images: List<ByteArray>) =
        api.multipart("review/addReview", body("product_id" to productId, "order_id" to orderId, "rating" to rating, "comment" to comment).toString(), images)
    suspend fun updateReview(id: Long, rating: Int, comment: String, keepImageIds: List<Long>, images: List<ByteArray>) =
        api.multipart("review/updateReview", kotlinx.serialization.json.buildJsonObject {
            put("id", JsonPrimitive(id)); put("rating", JsonPrimitive(rating)); put("comment", JsonPrimitive(comment))
            put("keep_image_ids", kotlinx.serialization.json.JsonArray(keepImageIds.map { JsonPrimitive(it) }))
        }.toString(), images)
    suspend fun questions(productId: Long, offset: Int, pageSize: Int = 20) = api.post("product-question/getQuestionList", body("product_id" to productId, "offset" to offset, "pageSize" to pageSize), ListSerializer(Question.serializer()))
    suspend fun askQuestion(productId: Long, kind: String, text: String) = api.post<JsonObject, Unit>("product-question/addQuestion", body("kind" to kind, "product_id" to productId, "question" to text), null)

    // Orders
    suspend fun quote(request: CreateOrderRequest) = api.post("order/quote", request, Quote.serializer())
    suspend fun createOrder(request: CreateOrderRequest) = api.post("order/createOrder", request, Long.serializer())
    suspend fun paymeCheckout(orderId: Long) = api.post("payment/payme/createCheckoutUrl", body("order_id" to orderId), CheckoutUrl.serializer())
    suspend fun paymentStatus(userId: Long, orderId: Long) = api.post("order/getOrderPaymentStatus", body("orderId" to orderId, "userId" to userId), PaymentStatus.serializer())
    suspend fun orders(userId: Long) = api.post("order/getOrderList", body("userId" to userId), ListSerializer(OrderSummary.serializer()))
    suspend fun orderItems(userId: Long, orderId: Long) = api.post("order/getOrderDetail", body("orderId" to orderId, "userId" to userId), ListSerializer(OrderItem.serializer()))
    suspend fun orderProcess(userId: Long, orderId: Long) = api.post("order/getOrderProcess", body("orderId" to orderId, "userId" to userId), OrderSummary.serializer())
    suspend fun cancelOrder(userId: Long, orderId: Long, reason: String) = api.put<JsonObject, Unit>("order/cancelOrder", body("orderId" to orderId, "userId" to userId, "reason" to reason), null)
    suspend fun cancelUnpaidOrder(userId: Long, orderId: Long, reason: String) = api.put<JsonObject, Unit>("order/cancelUnpaidOrder", body("orderId" to orderId, "userId" to userId, "reason" to reason), null)
    suspend fun deleteOrderHistory(userId: Long, orderId: Long) = api.put<JsonObject, Unit>("order/deleteOrderHistory", body("orderId" to orderId, "userId" to userId), null)
    suspend fun deliveryReceived(orderId: Long, taxi: Boolean) = api.post<JsonObject, Unit>(if (taxi) "order/taxi/received" else "order/delivery/received", body("orderId" to orderId), null)
    suspend fun deliveryProblem(orderId: Long, taxi: Boolean, reason: String) = api.post<JsonObject, Unit>(if (taxi) "order/taxi/problem" else "order/delivery/problem", body("orderId" to orderId, "reason" to reason), null)

    // Tariffs and promo
    suspend fun tariffs() = api.get("tariff/getTariffList", ListSerializer(Tariff.serializer()))
    suspend fun subscriptionList(userId: Long) = api.post("subscription/getSubscriptionList", body("userId" to userId), kotlinx.serialization.builtins.ListSerializer(Subscription.serializer()))
    suspend fun activeSubscription(userId: Long) = api.post("subscription/getActiveSubscription", body("userId" to userId), Subscription.serializer())
    suspend fun tariffCheckout(userId: Long, tariffId: Long) = api.post("subscription/payme/createCheckoutUrl", body("userId" to userId, "tariffId" to tariffId), TariffCheckout.serializer())
    suspend fun tariffPaymentStatus(userId: Long, subscriptionId: Long) = api.post("subscription/getPaymentStatus", body("userId" to userId, "subscriptionId" to subscriptionId), TariffPaymentStatus.serializer())
    suspend fun cancelSubscription(userId: Long, subscriptionId: Long) = api.put<JsonObject, Unit>("subscription/cancelSubscription", body("userId" to userId, "subscriptionId" to subscriptionId), null)
    suspend fun referralSettings() = api.get("referral/settings", Referral.serializer(), auth = false)
    suspend fun referral() = api.get("referral/me", Referral.serializer())

    // Account
    suspend fun changePassword(userId: Long, current: String, new: String) = api.put<JsonObject, Unit>("user/changePassword", body("userId" to userId, "currentPassword" to current, "newPassword" to new), null)
    suspend fun changePhone(userId: Long, phone: String, smsCode: String) = api.put<JsonObject, Unit>("user/changePhoneNumber", body("userId" to userId, "phoneNumber" to PhoneNumbers.normalize(phone), "smsCode" to smsCode), null)
    suspend fun sendTemporaryPassword(phone: String) = api.post<JsonObject, Unit>("message/sendTemporaryPassword", body("phone_number" to PhoneNumbers.normalize(phone)), null, auth = false)
    suspend fun deleteAccount(userId: Long, reasons: String?) = api.delete<JsonObject, Unit>("user/deleteAccount", body("userId" to userId, "reasons" to reasons), null)
    suspend fun appConfig() = api.get("appConfig/getAppConfig", AppConfig.serializer(), auth = false)

    // Push token (Firebase), like the MAUI app
    suspend fun registerPush(token: String) = api.post<JsonObject, Unit>("push/token", body("token" to token, "platform" to "ANDROID"), null)
    suspend fun removePush(token: String) = api.post<JsonObject, Unit>("push/token/remove", body("token" to token), null)
}
