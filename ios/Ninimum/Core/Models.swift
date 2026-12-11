import Foundation

// Field names follow the server exactly (products/cart: snake_case; orders/tariffs: camelCase), like Android's Models.kt.
// Every model reads leniently (see Api.swift), so one odd value never breaks a whole list.

struct UserDto: Decodable {
    var id: Int64 = 0
    var deviceToken: String?
    var firstName: String?
    var lastName: String?
    var phoneNumber: String?
    var latitude: Double?
    var longitude: Double?
    var address: String?
    var status: String?

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: AnyKey.self)
        id = c.int64("id") ?? 0
        deviceToken = c.str("device_token")
        firstName = c.str("first_name"); lastName = c.str("last_name")
        phoneNumber = c.str("phone_number")
        latitude = c.dbl("location_latitude"); longitude = c.dbl("location_longitude")
        address = c.str("address"); status = c.str("status")
    }
    var fullName: String { [firstName, lastName].compactMap { $0 }.filter { !$0.isEmpty }.joined(separator: " ") }
}

struct ProductImage: Decodable {
    var id: Int64?
    var imageUrl: String?
    var sortOrder: Int?
    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: AnyKey.self)
        id = c.int64("id"); imageUrl = c.str("image_url"); sortOrder = c.int("sort_order")
    }
}

struct Product: Decodable, Identifiable, Hashable {
    static func == (a: Product, b: Product) -> Bool { a.id == b.id && a.cartId == b.cartId }
    func hash(into h: inout Hasher) { h.combine(id); h.combine(cartId) }

    var id: Int64 = 0
    var categoryId: Int64?
    var name: String?
    var shortDescription: String?
    var storageTemperature: String?
    var ingredients: String?
    var ageRange: String?
    var shelfLifeDays: Int?
    var description: String?
    var sku: String?
    var barcode: String?
    var brand: String?
    var liked: Bool = false
    var averageRating: Double?
    var reviewCount: Int?
    var price: Double?
    var subscriptionPrice: Double?
    var stockQuantity: Int?
    var weightGram: Double?
    var images: [ProductImage] = []
    var cartId: Int64?
    var quantity: Int?
    var imageUrl: String?
    /// Colour / size variants: the group, this one's name, and (product page) every variant of the group.
    var variantGroupId: Int64?
    var variantLabel: String?
    var variants: [Variant] = []

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: AnyKey.self)
        id = c.int64("id") ?? 0
        variantGroupId = c.int64("variant_group_id"); variantLabel = c.str("variant_label"); variants = c.list("variants", Variant.self)
        categoryId = c.int64("category_id")
        name = c.str("name"); shortDescription = c.str("short_description")
        storageTemperature = c.str("storage_temperature"); ingredients = c.str("ingredients")
        ageRange = c.str("age_range"); shelfLifeDays = c.int("shelf_life_days")
        description = c.str("description"); sku = c.str("sku"); barcode = c.str("barcode"); brand = c.str("brand")
        liked = c.flag("liked")
        averageRating = c.dbl("average_rating"); reviewCount = c.int("review_count")
        price = c.dbl("price"); subscriptionPrice = c.dbl("subscription_price")
        stockQuantity = c.int("stock_quantity"); weightGram = c.dbl("weight_gram")
        images = c.list("images", ProductImage.self)
        cartId = c.int64("cart_id"); quantity = c.int("quantity"); imageUrl = c.str("image_url")
    }

    var firstImage: String? { images.sorted { ($0.sortOrder ?? 0) < ($1.sortOrder ?? 0) }.first?.imageUrl ?? imageUrl }
    var allImages: [String] { let list = images.sorted { ($0.sortOrder ?? 0) < ($1.sortOrder ?? 0) }.compactMap(\.imageUrl); return list.isEmpty ? [imageUrl].compactMap { $0 } : list }
    var priceInt: Int { Int(price ?? 0) }
    var tariffPriceInt: Int { Int(subscriptionPrice ?? 0) }
    /// "So'ska (Ko'k)" → "So'ska": cards and the product title show the name without the colour.
    var baseName: String {
        let n = (name ?? "").trimmingCharacters(in: .whitespaces)
        guard let label = variantLabel?.trimmingCharacters(in: .whitespaces), !label.isEmpty, n.hasSuffix(" (\(label))") else { return n }
        return String(n.dropLast(label.count + 3)).trimmingCharacters(in: .whitespaces)
    }
}

struct Variant: Decodable, Identifiable {
    var id: Int64 = 0
    var variantLabel: String?
    var stockQuantity: Int?
    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: AnyKey.self)
        id = c.int64("id") ?? 0; variantLabel = c.str("variant_label"); stockQuantity = c.int("stock_quantity")
    }
}

struct Category: Decodable, Identifiable, Hashable {
    var categoryId: Int64 = 0
    var parentId: Int64?
    var categoryName: String?
    var categoryNameUz: String?
    var categoryNameRu: String?
    var categoryImageUrl: String?
    var id: Int64 { categoryId }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: AnyKey.self)
        categoryId = c.int64("categoryId") ?? 0
        parentId = c.int64("parentId")
        categoryName = c.str("categoryName"); categoryNameUz = c.str("categoryNameUz"); categoryNameRu = c.str("categoryNameRu")
        categoryImageUrl = c.str("categoryImageUrl")
    }
    func name(_ lang: String) -> String {
        let local = lang == "ru" ? categoryNameRu : lang == "uz" ? categoryNameUz : nil
        if let local, !local.trimmingCharacters(in: .whitespaces).isEmpty { return local }
        return categoryName ?? ""
    }
    /// A root has no parent or is its own parent (the Milk Powder case).
    var isRoot: Bool { parentId == nil || parentId == 0 || parentId == categoryId }
}

struct Banner: Decodable, Identifiable {
    var id: Int64?
    var productId: Int64?
    var name: String?
    var shortDescription: String?
    var price: Double?
    var subscriptionPrice: Double?
    var imageUrl: String?
    var bannerImage: String?
    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: AnyKey.self)
        id = c.int64("id"); productId = c.int64("product_id"); name = c.str("name")
        shortDescription = c.str("short_description"); price = c.dbl("price"); subscriptionPrice = c.dbl("subscription_price")
        imageUrl = c.str("image_url"); bannerImage = c.str("banner_image")
    }
}

struct ReviewImage: Decodable { var id: Int64?; var imageUrl: String?
    init(from decoder: Decoder) throws { let c = try decoder.container(keyedBy: AnyKey.self); id = c.int64("id"); imageUrl = c.str("image_url") }
}

struct Review: Decodable, Identifiable {
    var id: Int64?
    var userId: Int64?
    var orderId: Int64?
    var rating: Int?
    var comment: String?
    var createdAt: String?
    var images: [ReviewImage] = []
    var customerName: String?
    var verifiedPurchase: Bool = false
    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: AnyKey.self)
        id = c.int64("id"); userId = c.int64("user_id"); orderId = c.int64("order_id"); rating = c.int("rating")
        comment = c.str("comment"); createdAt = c.str("created_at"); images = c.list("images", ReviewImage.self)
        customerName = c.str("customer_name"); verifiedPurchase = c.flag("verified_purchase")
    }
}

struct ReviewEligibility: Decodable {
    var canReview = false, hasPurchased = false, alreadyReviewed = false
    var orderId: Int64?
    var existingReview: Review?
    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: AnyKey.self)
        canReview = c.flag("can_review"); hasPurchased = c.flag("has_purchased"); alreadyReviewed = c.flag("already_reviewed")
        orderId = c.int64("order_id"); existingReview = c.obj("existing_review", Review.self)
    }
}

struct Question: Decodable, Identifiable {
    var id: Int64?
    var customerName: String?
    var kind: String?
    var question: String?
    var answer: String?
    var createdAt: String?
    var answeredAt: String?
    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: AnyKey.self)
        id = c.int64("id"); customerName = c.str("customer_name"); kind = c.str("kind"); question = c.str("question")
        answer = c.str("answer"); createdAt = c.str("created_at"); answeredAt = c.str("answered_at")
    }
}

struct OrderLine: Codable {
    var orderId: Int64?
    var productId: Int64
    var price: Int
    var quantity: Int
    init(productId: Int64, price: Int, quantity: Int) { self.productId = productId; self.price = price; self.quantity = quantity }
    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: AnyKey.self)
        orderId = c.int64("orderId"); productId = c.int64("productId") ?? 0; price = c.int("price") ?? 0; quantity = c.int("quantity") ?? 0
    }
}

struct CreateOrderRequest: Encodable {
    var orderId: Int64? = nil
    var userId: Int64
    var addressId: Int64? = nil
    var deliveryAddress: String = ""
    var deliveryLatitude: Double?
    var deliveryLongitude: Double?
    var totalPrice: Int = 0
    var quotedTotal: Int?
    var tariffSubscriptionId: Int64?
    var deliveryMethod: String = "COURIER"
    var products: [OrderLine]
}

struct Quote: Decodable {
    var subtotal = 0, discount = 0, total = 0, deliveryPrice = 0
    var products: [OrderLine] = []
    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: AnyKey.self)
        subtotal = c.int("subtotal") ?? 0; discount = c.int("discount") ?? 0; total = c.int("total") ?? 0
        deliveryPrice = c.int("delivery_price") ?? 0; products = c.list("products", OrderLine.self)
    }
}

struct OrderSummary: Decodable, Identifiable {
    var orderId: Int64 = 0
    var orderNumber: String?
    var status: String?
    var paymentStatus: String?
    var totalPrice: Double = 0
    var productCount: Int = 0
    var orderedAt: String?
    var deliveredAt: String?
    var partialReturnStatus: String?
    var partialRefundAmount: Double?
    var deliveryMethod: String?
    var taxiCompany: String?
    var taxiDriverName: String?
    var taxiDriverPhone: String?
    var taxiCarNumber: String?
    var taxiFare: Double?
    var deliveryConfirm: String?
    var id: Int64 { orderId }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: AnyKey.self)
        orderId = c.int64("orderId") ?? 0; orderNumber = c.str("orderNumber"); status = c.str("status")
        paymentStatus = c.str("paymentStatus"); totalPrice = c.dbl("totalPrice") ?? 0; productCount = c.int("productCount") ?? 0
        orderedAt = c.str("orderedAt"); deliveredAt = c.str("deliveredAt")
        partialReturnStatus = c.str("partialReturnStatus"); partialRefundAmount = c.dbl("partialRefundAmount")
        deliveryMethod = c.str("deliveryMethod"); taxiCompany = c.str("taxiCompany"); taxiDriverName = c.str("taxiDriverName")
        taxiDriverPhone = c.str("taxiDriverPhone"); taxiCarNumber = c.str("taxiCarNumber"); taxiFare = c.dbl("taxiFare")
        deliveryConfirm = c.str("deliveryConfirm")
    }
    var isTaxi: Bool { deliveryMethod?.uppercased() == "TAXI" }
    var isCompleted: Bool { ["DELIVERED", "CANCELLED", "RETURNED"].contains(status ?? "") }
    var canCancel: Bool { status == "PENDING" || status == "CONFIRMED" }
    var canConfirmTaxi: Bool { isTaxi && status == "ON_THE_WAY" }
    var canConfirmDelivery: Bool { !isTaxi && deliveryConfirm?.uppercased() == "ASK" }
    var number: String { (orderNumber ?? String(format: "%06d", orderId)).trimmingCharacters(in: CharacterSet(charactersIn: "#")) }
}

struct OrderItem: Decodable, Identifiable {
    var orderItemId: Int64?
    var orderId: Int64?
    var productId: Int64 = 0
    var productName: String?
    var productImageUrl: String?
    var unitPrice: Double = 0
    var quantity: Int = 0
    var totalPrice: Double = 0
    var id: Int64 { orderItemId ?? productId }
    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: AnyKey.self)
        orderItemId = c.int64("orderItemId"); orderId = c.int64("orderId"); productId = c.int64("productId") ?? 0
        productName = c.str("productName"); productImageUrl = c.str("productImageUrl")
        unitPrice = c.dbl("unitPrice") ?? 0; quantity = c.int("quantity") ?? 0; totalPrice = c.dbl("totalPrice") ?? 0
    }
}

struct PaymentStatus: Decodable {
    var orderId: Int64?; var orderNumber: String?; var paymentStatus: String?; var paymentReason: Int?
    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: AnyKey.self)
        orderId = c.int64("orderId"); orderNumber = c.str("orderNumber"); paymentStatus = c.str("paymentStatus"); paymentReason = c.int("paymentReason")
    }
}

struct CheckoutUrl: Decodable { var paymentUrl: String?
    init(from decoder: Decoder) throws { let c = try decoder.container(keyedBy: AnyKey.self); paymentUrl = c.str("payment_url") }
}

struct TariffBenefit: Decodable { var productName: String?; var discountPercent: Int = 0
    init(from decoder: Decoder) throws { let c = try decoder.container(keyedBy: AnyKey.self); productName = c.str("product_name"); discountPercent = c.int("discount_percent") ?? 0 }
}

struct Tariff: Decodable, Identifiable {
    var tariffId: Int64 = 0
    var tariffName: String?
    var price: Int = 0
    var durationMonth: Int = 1
    var description: String?
    var useProductRules = false, freeDelivery = false
    var recurringOrderDays: Int?
    var productBenefits: [TariffBenefit] = []
    var id: Int64 { tariffId }
    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: AnyKey.self)
        tariffId = c.int64("tariffId") ?? 0; tariffName = c.str("tariffName"); price = c.int("price") ?? 0
        durationMonth = c.int("durationMonth") ?? 1; description = c.str("description")
        useProductRules = c.flag("useProductRules"); freeDelivery = c.flag("freeDelivery"); recurringOrderDays = c.int("recurringOrderDays")
        productBenefits = c.list("productBenefits", TariffBenefit.self)
    }
}

struct Subscription: Decodable, Identifiable {
    var subscriptionId: Int64 = 0
    var tariffId: Int64?
    var tariffName: String?
    var price: Int = 0
    var startDate: String?
    var endDate: String?
    var subscriptionStatus: String?
    var cancelled = false
    var id: Int64 { subscriptionId }
    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: AnyKey.self)
        subscriptionId = c.int64("subscriptionId") ?? 0; tariffId = c.int64("tariffId"); tariffName = c.str("tariffName")
        price = c.int("price") ?? 0; startDate = c.str("startDate"); endDate = c.str("endDate")
        subscriptionStatus = c.str("subscriptionStatus"); cancelled = c.flag("cancelled")
    }
    var isActive: Bool { subscriptionStatus?.uppercased() == "ACTIVE" }
}

struct TariffCheckout: Decodable { var subscriptionId: Int64 = 0; var paymentUrl: String?
    init(from decoder: Decoder) throws { let c = try decoder.container(keyedBy: AnyKey.self); subscriptionId = c.int64("subscriptionId") ?? 0; paymentUrl = c.str("paymentUrl") }
}

struct TariffPaymentStatus: Decodable { var subscriptionId: Int64?; var paymentStatus: String?; var subscriptionStatus: String?
    init(from decoder: Decoder) throws { let c = try decoder.container(keyedBy: AnyKey.self); subscriptionId = c.int64("subscriptionId"); paymentStatus = c.str("paymentStatus"); subscriptionStatus = c.str("subscriptionStatus") }
}

struct Referral: Decodable {
    var promoMode = false
    var friendsNeeded = 0
    var code: String?
    var friendsCount = 0
    var rewarded = false
    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: AnyKey.self)
        promoMode = c.flag("promo_mode"); friendsNeeded = c.int("friends_needed") ?? 0; code = c.str("code")
        friendsCount = c.int("friends_count") ?? 0; rewarded = c.flag("rewarded")
    }
}

struct AppConfig: Decodable {
    var appVersion: String?; var forceUpdateYn: String?; var maintenanceYn: String?; var maintenanceMessage: String?
    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: AnyKey.self)
        appVersion = c.str("appVersion"); forceUpdateYn = c.str("forceUpdateYn"); maintenanceYn = c.str("maintenanceYn"); maintenanceMessage = c.str("maintenanceMessage")
    }
}
