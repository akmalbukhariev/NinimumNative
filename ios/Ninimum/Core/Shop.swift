import Foundation

/// Result of a sign-in attempt (SMS security of 2026-11-04): signed in, an SMS code was sent, or an error.
enum LoginResult {
    case signedIn(UserDto, String)
    case smsSent
    case failed(String, String?)
}

/// Sign-in and registration. Same rules as Android: a correct password + this phone's device key → signed in;
/// otherwise the server sends an SMS code (SMS_CODE_SENT); signing in with the code returns a new device key.
enum Auth {
    static var api: NinimumApi { .shared }

    static func login(phone: String, password: String, smsCode: String? = nil, deviceToken: String? = nil) async -> LoginResult {
        let r = await api.post("user/login", [
            "phone_number": PhoneNumbers.normalize(phone), "password": password,
            "sms_code": smsCode?.isEmpty == false ? smsCode : nil,
            "device_token": deviceToken?.isEmpty == false ? deviceToken : nil,
        ], UserDto.self, auth: false)
        if r.code == "SMS_CODE_SENT" { return .smsSent }
        let token = NinimumApi.header(r.headers, "access-token") ?? ""
        guard r.ok, let user = r.data, !token.isEmpty else { return .failed(r.code, r.message) }
        api.token = token
        return .signedIn(user, token)
    }

    /// Registration / phone-change code to a number without an account. The code stays on the server.
    static func sendCode(_ phone: String) async -> ApiResult<Empty> {
        await api.post("message/verifyPhoneNumber", ["phone_number": PhoneNumbers.normalize(phone)], auth: false)
    }
    static func checkCode(_ phone: String, _ code: String) async -> ApiResult<Empty> {
        await api.post("message/checkCode", ["phone_number": PhoneNumbers.normalize(phone), "code": code.trimmingCharacters(in: .whitespaces)], auth: false)
    }
    static func register(firstName: String, lastName: String, latitude: Double, longitude: Double, address: String,
                         phone: String, password: String, referralCode: String?, smsCode: String) async -> ApiResult<UserDto> {
        await api.post("user/register", [
            "region_id": 1, "first_name": firstName, "last_name": lastName,
            "location_latitude": latitude, "location_longitude": longitude, "address": address,
            "phone_number": PhoneNumbers.normalize(phone), "password": password,
            "referral_code": referralCode?.isEmpty == false ? referralCode : nil, "sms_code": smsCode,
        ], UserDto.self, auth: false)
    }
    static func userInfo() async -> ApiResult<UserDto> { await api.get("user/getUserInfo", UserDto.self) }
    static func logout() async { _ = await api.post("user/logout") }
}

/// Every customer server call except sign-in. Same endpoints and fields as Android (shared/Shop.kt).
enum Shop {
    static var api: NinimumApi { .shared }
    static let page = 20

    // Catalog (guests too: userId 0)
    static func categories() async -> ApiResult<ListOf<Category>> { await api.get("product/getProductCategoryList", ListOf<Category>.self, auth: false) }
    static func banners() async -> ApiResult<ListOf<Banner>> { await api.get("banner/getBannerList", ListOf<Banner>.self) }
    static func products(_ userId: Int64, categoryId: Int64?, offset: Int, pageSize: Int = page) async -> ApiResult<ListOf<Product>> {
        await api.post("product/getProductList", ["user_id": userId, "category_id": categoryId, "include_subcategories": true, "offset": offset, "pageSize": pageSize], ListOf<Product>.self)
    }
    static func search(_ userId: Int64, keyword: String, offset: Int, minPrice: Double? = nil, maxPrice: Double? = nil, sort: String = "") async -> ApiResult<ListOf<Product>> {
        await api.post("product/searchProductList", ["user_id": userId, "keyword": keyword, "minPrice": minPrice, "maxPrice": maxPrice, "sortType": sort, "offset": offset, "pageSize": page], ListOf<Product>.self)
    }
    static func product(_ userId: Int64, _ productId: Int64) async -> ApiResult<Product> {
        await api.post("product/getProductDetail", ["user_id": userId, "product_id": productId], Product.self)
    }
    static func similar(_ userId: Int64, _ productId: Int64) async -> ApiResult<ListOf<Product>> {
        await api.post("product/getSimilarProductList", ["user_id": userId, "product_id": productId, "offset": 0, "pageSize": 10], ListOf<Product>.self)
    }

    // Favorites
    static func favorites(_ userId: Int64, offset: Int) async -> ApiResult<ListOf<Product>> {
        await api.post("favorite/getFavoriteList", ["user_id": userId, "offset": offset, "pageSize": page], ListOf<Product>.self)
    }
    static func addFavorite(_ userId: Int64, _ productId: Int64) async -> ApiResult<Empty> { await api.post("favorite/addFavorite", ["user_id": userId, "product_id": productId]) }
    static func removeFavorite(_ userId: Int64, _ productId: Int64) async -> ApiResult<Empty> { await api.delete("favorite/deleteFavorite", ["user_id": userId, "product_id": productId]) }

    // Cart (adding the same product again adds to its quantity on the server)
    static func cart(_ userId: Int64) async -> ApiResult<ListOf<Product>> {
        await api.post("cart/getCartList", ["user_id": userId, "offset": 0, "pageSize": 200], ListOf<Product>.self)
    }
    static func addToCart(_ userId: Int64, _ productId: Int64, _ quantity: Int) async -> ApiResult<Empty> {
        await api.post("cart/addCart", ["user_id": userId, "product_id": productId, "quantity": quantity])
    }
    static func removeFromCart(_ userId: Int64, _ cartId: Int64) async -> ApiResult<Empty> { await api.post("cart/deleteCart", ["cart_id": cartId, "user_id": userId]) }

    // Reviews and questions
    static func reviews(_ productId: Int64, offset: Int = 0) async -> ApiResult<ListOf<Review>> {
        await api.post("review/getReviewList", ["product_id": productId, "offset": offset, "pageSize": page], ListOf<Review>.self)
    }
    static func reviewEligibility(_ productId: Int64) async -> ApiResult<ReviewEligibility> { await api.post("review/getReviewEligibility", ["product_id": productId], ReviewEligibility.self) }
    static func addReview(productId: Int64, orderId: Int64, rating: Int, comment: String, images: [Data]) async -> ApiResult<Empty> {
        let json = (try? JSONSerialization.data(withJSONObject: ["product_id": productId, "order_id": orderId, "rating": rating, "comment": comment])).flatMap { String(data: $0, encoding: .utf8) } ?? "{}"
        return await api.multipart("review/addReview", dataJson: json, images: images)
    }
    static func updateReview(id: Int64, rating: Int, comment: String, keepImageIds: [Int64], images: [Data]) async -> ApiResult<Empty> {
        let json = (try? JSONSerialization.data(withJSONObject: ["id": id, "rating": rating, "comment": comment, "keep_image_ids": keepImageIds])).flatMap { String(data: $0, encoding: .utf8) } ?? "{}"
        return await api.multipart("review/updateReview", dataJson: json, images: images)
    }
    static func questions(_ productId: Int64, offset: Int = 0) async -> ApiResult<ListOf<Question>> {
        await api.post("product-question/getQuestionList", ["product_id": productId, "offset": offset, "pageSize": page], ListOf<Question>.self)
    }
    static func askQuestion(_ productId: Int64, kind: String, text: String) async -> ApiResult<Empty> {
        await api.post("product-question/addQuestion", ["kind": kind, "product_id": productId, "question": text])
    }

    // Orders
    static func quote(_ request: CreateOrderRequest) async -> ApiResult<Quote> { await api.postEncodable("order/quote", request, Quote.self) }
    static func createOrder(_ request: CreateOrderRequest) async -> ApiResult<Int64> { await api.postEncodable("order/createOrder", request, Int64.self) }
    static func paymeCheckout(_ orderId: Int64) async -> ApiResult<CheckoutUrl> { await api.post("payment/payme/createCheckoutUrl", ["order_id": orderId], CheckoutUrl.self) }
    static func paymentStatus(_ userId: Int64, _ orderId: Int64) async -> ApiResult<PaymentStatus> {
        await api.post("order/getOrderPaymentStatus", ["orderId": orderId, "userId": userId], PaymentStatus.self)
    }
    static func orders(_ userId: Int64) async -> ApiResult<ListOf<OrderSummary>> { await api.post("order/getOrderList", ["userId": userId], ListOf<OrderSummary>.self) }
    static func orderItems(_ userId: Int64, _ orderId: Int64) async -> ApiResult<ListOf<OrderItem>> {
        await api.post("order/getOrderDetail", ["orderId": orderId, "userId": userId], ListOf<OrderItem>.self)
    }
    static func orderProcess(_ userId: Int64, _ orderId: Int64) async -> ApiResult<OrderSummary> {
        await api.post("order/getOrderProcess", ["orderId": orderId, "userId": userId], OrderSummary.self)
    }
    static func cancelOrder(_ userId: Int64, _ orderId: Int64, reason: String) async -> ApiResult<Empty> { await api.put("order/cancelOrder", ["orderId": orderId, "userId": userId, "reason": reason]) }
    static func cancelUnpaidOrder(_ userId: Int64, _ orderId: Int64, reason: String) async -> ApiResult<Empty> { await api.put("order/cancelUnpaidOrder", ["orderId": orderId, "userId": userId, "reason": reason]) }
    static func deleteOrderHistory(_ userId: Int64, _ orderId: Int64) async -> ApiResult<Empty> { await api.put("order/deleteOrderHistory", ["orderId": orderId, "userId": userId]) }
    static func deliveryReceived(_ orderId: Int64, taxi: Bool) async -> ApiResult<Empty> { await api.post(taxi ? "order/taxi/received" : "order/delivery/received", ["orderId": orderId]) }
    static func deliveryProblem(_ orderId: Int64, taxi: Bool, reason: String) async -> ApiResult<Empty> {
        await api.post(taxi ? "order/taxi/problem" : "order/delivery/problem", ["orderId": orderId, "reason": reason])
    }

    // Tariffs and promo
    static func tariffs() async -> ApiResult<ListOf<Tariff>> { await api.get("tariff/getTariffList", ListOf<Tariff>.self) }
    static func subscriptionList(_ userId: Int64) async -> ApiResult<ListOf<Subscription>> { await api.post("subscription/getSubscriptionList", ["userId": userId], ListOf<Subscription>.self) }
    static func activeSubscription(_ userId: Int64) async -> ApiResult<Subscription> { await api.post("subscription/getActiveSubscription", ["userId": userId], Subscription.self) }
    static func tariffCheckout(_ userId: Int64, _ tariffId: Int64) async -> ApiResult<TariffCheckout> {
        await api.post("subscription/payme/createCheckoutUrl", ["userId": userId, "tariffId": tariffId], TariffCheckout.self)
    }
    static func tariffPaymentStatus(_ userId: Int64, _ subscriptionId: Int64) async -> ApiResult<TariffPaymentStatus> {
        await api.post("subscription/getPaymentStatus", ["userId": userId, "subscriptionId": subscriptionId], TariffPaymentStatus.self)
    }
    static func cancelSubscription(_ userId: Int64, _ subscriptionId: Int64) async -> ApiResult<Empty> {
        await api.put("subscription/cancelSubscription", ["userId": userId, "subscriptionId": subscriptionId])
    }
    static func referralSettings() async -> ApiResult<Referral> { await api.get("referral/settings", Referral.self, auth: false) }
    static func referral() async -> ApiResult<Referral> { await api.get("referral/me", Referral.self) }

    // Account
    static func changePassword(_ userId: Int64, current: String, new: String) async -> ApiResult<Empty> {
        await api.put("user/changePassword", ["userId": userId, "currentPassword": current, "newPassword": new])
    }
    static func changePhone(_ userId: Int64, phone: String, smsCode: String) async -> ApiResult<Empty> {
        await api.put("user/changePhoneNumber", ["userId": userId, "phoneNumber": PhoneNumbers.normalize(phone), "smsCode": smsCode])
    }
    static func sendTemporaryPassword(_ phone: String) async -> ApiResult<Empty> {
        await api.post("message/sendTemporaryPassword", ["phone_number": PhoneNumbers.normalize(phone)], auth: false)
    }
    static func deleteAccount(_ userId: Int64, reasons: String?) async -> ApiResult<Empty> { await api.delete("user/deleteAccount", ["userId": userId, "reasons": reasons]) }
    static func appConfig() async -> ApiResult<AppConfig> { await api.get("appConfig/getAppConfig", AppConfig.self, auth: false) }
}
