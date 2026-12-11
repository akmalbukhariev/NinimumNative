import SwiftUI
import PhotosUI

/**
 * MAUI DetailProductPage: header "Maxsulot tafsilotlari"; 320 picture box (#F0F9FF) with heart and dots; 86 thumbnails;
 * title, green stock line, rating card (#F7F9FB) with the comments picture "10+"; price card (Obuna bilan / Obunasiz);
 * green "Mahsulot bo’yicha savol berish"; details; description (4 lines + "To’liq ko’rish"); similar products;
 * bottom: total + quantity, red "Hoziroq sotib olish" and green "Savatchaga".
 */
struct ProductView: View {
    @EnvironmentObject var state: AppState
    @Environment(\.dismiss) private var dismiss
    let id: Int64
    @State private var product: Product?
    @State private var failed: String?
    @State private var liked = false
    @State private var qty = 1
    @State private var similar: [Product] = []
    @State private var similarLiked: [Int64: Bool] = [:]
    @State private var page = 0
    @State private var fullDescription = false
    @State private var priceScale: CGFloat = 1

    var body: some View {
        VStack(spacing: 0) {
            PageHeader(title: L.t("ProductDetails"), onBack: { dismiss() }).padding(.horizontal, 6).padding(.top, 4)
            if let p = product { content(p) }
            else if let failed { Spacer(); EmptyStateView(text: failed); Spacer() }
            else { Spacer(); ProgressView().tint(MauiColor.red); Spacer() }
        }
        .background(Color.white.ignoresSafeArea()).navigationBarHidden(true)
        .sheet(isPresented: $fullDescription) {
            ScrollView {
                VStack(alignment: .leading, spacing: 12) {
                    Text(L.t("Description")).font(MauiFont.sf(20, .medium)).foregroundColor(MauiColor.title)
                    Text(product?.description ?? "").font(MauiFont.sf(17)).foregroundColor(MauiColor.gray)
                }.padding(20)
            }
            .presentationDetents([.medium, .large])
        }
        .task(id: id) { await load() }
    }

    private func load() async {
        let r = await Shop.product(state.userId, id)
        if r.ok, let p = r.data { product = p; liked = p.liked } else { failed = r.message ?? "—" }
        similar = (await Shop.similar(state.userId, id).data?.items ?? []).filter { $0.id != id }
        for s in similar { similarLiked[s.id] = s.liked }
    }

    @ViewBuilder private func content(_ p: Product) -> some View {
        let stock = p.stockQuantity ?? 0
        let images = p.allImages
        let unit = state.hasTariff && p.tariffPriceInt > 0 ? p.tariffPriceInt : p.priceInt
        ScrollView {
            VStack(alignment: .leading, spacing: 24) {
                VStack(spacing: 12) {
                    ZStack(alignment: .topTrailing) {
                        TabView(selection: $page) {
                            ForEach(Array(images.enumerated()), id: \.offset) { i, url in
                                RemoteImage(path: url).padding(EdgeInsets(top: 20, leading: 20, bottom: 30, trailing: 20)).tag(i)
                            }
                        }
                        .tabViewStyle(.page(indexDisplayMode: .never))
                        .frame(height: 320).background(Color(hex: 0xF0F9FF)).clipShape(RoundedRectangle(cornerRadius: 14))
                        Button { Task { if let v = await state.toggleFavorite(id, liked: liked) { liked = v } } } label: {
                            MauiImage(liked ? "liked" : "ic_favorite", tint: liked ? nil : .white).frame(width: 22, height: 22)
                                .frame(width: 35, height: 35).background(Color.black.opacity(0.2)).clipShape(RoundedRectangle(cornerRadius: 16))
                        }.buttonStyle(PressStyle()).padding(6)
                    }
                    if images.count > 1 {
                        HStack(spacing: 10) {
                            ForEach(images.indices, id: \.self) { i in Capsule().fill(i == page ? MauiColor.red : Color(hex: 0xDADADA)).frame(width: i == page ? 30 : 12, height: 12) }
                        }
                        .padding(.horizontal, 10).padding(.top, 6).background(Color.white).clipShape(RoundedRectangle(cornerRadius: 10)).offset(y: -30).padding(.bottom, -30)
                        ScrollView(.horizontal, showsIndicators: false) {
                            HStack(spacing: 12) {
                                ForEach(images.indices, id: \.self) { i in
                                    let on = i == page
                                    RemoteImage(path: images[i]).padding(6).frame(width: 86, height: 86)
                                        .background(on ? Color(hex: 0xFFF1F0) : Color(hex: 0xF0F9FF)).clipShape(RoundedRectangle(cornerRadius: 8))
                                        .overlay(RoundedRectangle(cornerRadius: 8).stroke(on ? MauiColor.red : Color(hex: 0xE7E7E7), lineWidth: on ? 2 : 1))
                                        .onTapGesture { withAnimation { page = i } }
                                }
                            }
                        }
                    }
                }
                VStack(alignment: .leading, spacing: 10) {
                    Text(p.baseName).font(MauiFont.sf(18, .medium)).foregroundColor(MauiColor.title)
                    VariantButtons(product: p) { other in
                        if !state.path.isEmpty { state.path.removeLast() }
                        state.path.append(Route.product(other))
                    }
                    HStack(spacing: 5) {
                        MauiImage("ic_check_circle").frame(width: 20, height: 20)
                        Text(L.t("StockAvailable", stock)).font(MauiFont.sf(17)).foregroundColor(MauiColor.green)
                    }
                    Button { state.path.append(Route.reviews(id)) } label: {
                        HStack {
                            VStack(alignment: .leading, spacing: 2) {
                                HStack(spacing: 5) {
                                    Text(String(format: "%.1f", p.averageRating ?? 0)).font(MauiFont.sf(18, .medium)).foregroundColor(MauiColor.title)
                                    let filled = Int((p.averageRating ?? 0).rounded())
                                    HStack(spacing: 2) { ForEach(0..<5, id: \.self) { MauiImage($0 < filled ? "star" : "star_gray").frame(width: 14, height: 14) } }
                                }
                                Text(L.t("ReviewsCount", p.reviewCount ?? 0)).font(MauiFont.sf(17)).foregroundColor(MauiColor.gray)
                            }
                            Spacer()
                            ZStack { Image("ic_im_comments").resizable().scaledToFill().frame(width: 69, height: 43).clipped(); Text("10+").font(MauiFont.sf(15, .medium)).foregroundColor(.white) }
                        }
                        .padding(12).background(Color(hex: 0xF7F9FB)).clipShape(RoundedRectangle(cornerRadius: 8))
                    }.buttonStyle(PressStyle()).accessibilityIdentifier("product-reviews")
                    // Price card: with subscription (pink) | without (grey). Tap: tariffs (or the invite page in the promo period).
                    HStack(spacing: 0) {
                        priceHalf(L.t("WithSubscription"), MauiColor.red, Color(hex: 0xFFF2F3), MauiColor.red, "lightning", p.tariffPriceInt)
                        MauiColor.red.frame(width: 1)
                        priceHalf(L.t("WithoutSubscription"), MauiColor.gray, Color(hex: 0xF7F9FB), MauiColor.gray, "lightning_gray", p.priceInt)
                    }
                    .fixedSize(horizontal: false, vertical: true)
                    .clipShape(RoundedRectangle(cornerRadius: 8)).overlay(RoundedRectangle(cornerRadius: 8).stroke(MauiColor.red))
                    .scaleEffect(priceScale)
                    .accessibilityElement(children: .combine).accessibilityAddTraits(.isButton).accessibilityIdentifier("product-price")
                    .onTapGesture {
                        Haptics.click()
                        withAnimation(.easeOut(duration: 0.1)) { priceScale = 0.9 }
                        DispatchQueue.main.asyncAfter(deadline: .now() + 0.1) {
                            withAnimation(.easeOut(duration: 0.1)) { priceScale = 1 }
                            if state.requireLogin() { state.path.append(state.promoMode ? Route.invite : Route.tariffs) }
                        }
                    }
                }
                Button { state.path.append(Route.questions(id)) } label: {
                    HStack { Text(L.t("AskAboutTheProduct")).font(MauiFont.sf(17)).foregroundColor(MauiColor.green); Spacer(); MauiImage("ic_chat").frame(width: 24, height: 24) }
                        .padding(12).background(Color(hex: 0xF8FCF0)).clipShape(RoundedRectangle(cornerRadius: 8)).overlay(RoundedRectangle(cornerRadius: 8).stroke(MauiColor.green))
                }.buttonStyle(PressStyle()).accessibilityIdentifier("product-questions")
                let meta = [
                    p.ingredients.flatMap { $0.isEmpty ? nil : L.l("Tarkib: ", "Состав: ", "Ingredients: ") + $0 },
                    p.ageRange.flatMap { $0.isEmpty ? nil : L.l("Yosh: ", "Возраст: ", "Age: ") + $0 },
                    p.storageTemperature.flatMap { $0.isEmpty ? nil : L.l("Saqlash harorati: ", "Температура хранения: ", "Storage temperature: ") + $0 },
                    p.shelfLifeDays.map { L.l("Saqlash muddati (kun): ", "Срок хранения (дни): ", "Shelf life (days): ") + "\($0)" },
                ].compactMap { $0 }
                if !meta.isEmpty { Text(meta.joined(separator: "\n")).font(MauiFont.sf(14)).foregroundColor(Color(hex: 0x555555)) }
                if let d = p.description, !d.isEmpty {
                    VStack(alignment: .leading, spacing: 5) {
                        Text(L.t("Description")).font(MauiFont.sf(17, .medium)).foregroundColor(MauiColor.title)
                        Text(d).font(MauiFont.sf(17)).foregroundColor(MauiColor.gray).lineLimit(4)
                        Button { fullDescription = true } label: {
                            HStack(spacing: 5) { Text(L.t("ViewFull")).font(MauiFont.sf(16, .bold)).foregroundColor(MauiColor.red); MauiImage("ic_arrow_right_red").frame(width: 14, height: 14) }
                        }.buttonStyle(PressStyle())
                    }
                }
                if !similar.isEmpty {
                    VStack(alignment: .leading, spacing: 12) {
                        Text(L.t("SimilarProducts")).font(MauiFont.sf(22, .medium)).foregroundColor(MauiColor.title)
                        ScrollView(.horizontal, showsIndicators: false) {
                            LazyHStack(spacing: 0) {
                                ForEach(similar) { s in
                                    ProductCard(product: s, liked: similarLiked[s.id] == true,
                                                onOpen: { state.path.append(Route.product(s.id)) },
                                                onLike: { Task { if let v = await state.toggleFavorite(s.id, liked: similarLiked[s.id] == true) { similarLiked[s.id] = v } } },
                                                onAdd: { Task { if let e = await state.addToCart(s.id, quantity: 1) { state.showToast(e) } } })
                                        .frame(width: 170)
                                }
                            }
                        }
                    }
                }
            }
            .padding(.horizontal, 10).padding(.top, 17).padding(.bottom, 16)
        }
        HStack {
            Text(L.t("UZS_02854f", num(unit * qty))).font(MauiFont.sf(24, .medium)).foregroundColor(MauiColor.title).lineLimit(1).minimumScaleFactor(0.7)
            Spacer(minLength: 24)
            QuantitySelector(value: qty, max: stock, onChange: { qty = $0 },
                             onLimit: { state.showToast(L.l("Boshqa qolmadi — omborda faqat \(stock) dona qolgan.", "Больше нет — на складе осталось только \(stock) шт.", "No more left — only \(stock) in stock.")) })
        }
        .padding(.horizontal, 8).padding(.top, 5)
        HStack(spacing: 10) {
            Button { Haptics.click(); if state.requireLogin() { state.startCheckout([(p, qty)]) } } label: {
                Text(L.t("BuyNow")).font(MauiFont.sf(18, .medium)).foregroundColor(.white).lineLimit(1).minimumScaleFactor(0.8)
                    .frame(maxWidth: .infinity).frame(height: 54).background(MauiColor.red).clipShape(RoundedRectangle(cornerRadius: 8))
            }.buttonStyle(PressStyle()).disabled(stock <= 0).opacity(stock > 0 ? 1 : 0.5)
            Button { Task { if let e = await state.addToCart(id, quantity: qty) { state.showToast(e) } } } label: {
                HStack(spacing: 10) { Text(L.t("AddToCart")).font(MauiFont.sf(18, .medium)).foregroundColor(.white); MauiImage("ic_basket1").frame(width: 24, height: 24) }
                    .padding(.horizontal, 14).frame(height: 54).background(MauiColor.green).clipShape(RoundedRectangle(cornerRadius: 8))
            }.buttonStyle(PressStyle()).disabled(stock <= 0).opacity(stock > 0 ? 1 : 0.5)
        }
        .padding(.horizontal, 8).padding(.vertical, 10)
    }

    private func priceHalf(_ label: String, _ labelColor: Color, _ bg: Color, _ pill: Color, _ bolt: String, _ price: Int) -> some View {
        VStack(alignment: .leading, spacing: 6) {
            Spacer(minLength: 0)
            HStack(spacing: 6) {
                Text(label).font(MauiFont.sf(17)).foregroundColor(labelColor).lineLimit(1).minimumScaleFactor(0.7)
                HStack(spacing: 3) { MauiImage("ic_user_white").frame(width: 14, height: 14); MauiImage(bolt).frame(width: 14, height: 14) }
                    .padding(.horizontal, 5).padding(.vertical, 3).background(pill).clipShape(Capsule())
            }
            Text(L.t("UZS_02854f", num(price))).font(MauiFont.sf(24, .medium)).foregroundColor(MauiColor.title).lineLimit(1).minimumScaleFactor(0.6)
        }
        .padding(12).frame(maxWidth: .infinity, alignment: .leading).background(bg)
    }
}

/// Shared between the reviews page and the write-review page.
@MainActor final class ReviewDraft: ObservableObject {
    static let shared = ReviewDraft()
    var eligibility: ReviewEligibility?
    var productId: Int64 = 0
    var title = ""
}

/**
 * MAUI ProductReviews: header, "Xaridorlar fotosuratlari" strip (green count), pink product-name box; each review:
 * name + date, orange ★ line + green "Tasdiqlangan xarid", text, photos (90 × 120); bottom box with the eligibility text
 * and the green "Sharh qoldirish" / "Sharhni tahrirlash" button.
 */
struct ReviewsView: View {
    @EnvironmentObject var state: AppState
    let id: Int64
    @State private var list: [Review] = []
    @State private var loading = true
    @State private var eligibility: ReviewEligibility?
    @State private var title = ""
    @State private var writing = false

    var body: some View {
        PageScaffold(title: L.t("ProductReviews")) {
            VStack(spacing: 0) {
                if loading { Spacer(); ProgressView().tint(MauiColor.red); Spacer() }
                else {
                    ScrollView {
                        VStack(alignment: .leading, spacing: 16) {
                            let photos = list.flatMap { $0.images.compactMap(\.imageUrl) }
                            if !photos.isEmpty {
                                HStack { Text(L.t("CustomerPhotos")).font(MauiFont.sf(18, .medium)).foregroundColor(MauiColor.title); Spacer(); Text("\(photos.count)").font(MauiFont.sf(16, .bold)).foregroundColor(MauiColor.green) }
                                ScrollView(.horizontal, showsIndicators: false) { HStack(spacing: 8) { ForEach(photos, id: \.self) { RemoteImage(path: $0, fill: true).frame(width: 90, height: 120).clipShape(RoundedRectangle(cornerRadius: 8)) } } }
                            }
                            Text(title).font(MauiFont.sf(18, .medium)).foregroundColor(MauiColor.title).frame(maxWidth: .infinity, alignment: .leading).padding(10).background(Color(hex: 0xFFF2F3)).clipShape(RoundedRectangle(cornerRadius: 8))
                            if list.isEmpty {
                                VStack(spacing: 8) {
                                    Text(L.t("NoReviewsYet")).font(MauiFont.sf(20, .medium)).foregroundColor(MauiColor.title)
                                    Text(L.t("CustomersCanLeaveTheFirstReviewForThis")).font(MauiFont.sf(15)).foregroundColor(MauiColor.gray).multilineTextAlignment(.center)
                                }.frame(maxWidth: .infinity).padding(.vertical, 50)
                            }
                            ForEach(list) { r in
                                VStack(alignment: .leading, spacing: 8) {
                                    HStack { Text(r.customerName ?? "—").font(MauiFont.sf(18, .medium)).foregroundColor(MauiColor.title); Spacer(); Text(tashkentDate(r.createdAt)).font(MauiFont.sf(17)).foregroundColor(MauiColor.gray) }
                                    HStack(spacing: 10) {
                                        let n = r.rating ?? 0
                                        Text(String(repeating: "★", count: n) + String(repeating: "☆", count: max(0, 5 - n))).font(MauiFont.sf(18)).foregroundColor(Color(hex: 0xF78A08))
                                        if r.verifiedPurchase { Text(L.t("VerifiedPurchase")).font(MauiFont.sf(13, .medium)).foregroundColor(MauiColor.green) }
                                    }
                                    if let c = r.comment, !c.isEmpty { Text(c).font(MauiFont.sf(17)).foregroundColor(MauiColor.title) }
                                    if !r.images.isEmpty {
                                        ScrollView(.horizontal, showsIndicators: false) { HStack(spacing: 8) { ForEach(r.images.indices, id: \.self) { RemoteImage(path: r.images[$0].imageUrl, fill: true).frame(width: 90, height: 120).clipShape(RoundedRectangle(cornerRadius: 8)) } } }
                                    }
                                }
                            }
                        }
                        .padding(16)
                    }
                }
                let (text, action) = bottomText
                VStack(alignment: .leading, spacing: 10) {
                    Text(text).font(MauiFont.sf(14)).foregroundColor(Color(hex: 0x62666D))
                    if let action {
                        GreenButton(text: action) {
                            if state.requireLogin() { ReviewDraft.shared.eligibility = eligibility; ReviewDraft.shared.productId = id; ReviewDraft.shared.title = title; writing = true }
                        }
                    }
                }
                .padding(12).frame(maxWidth: .infinity, alignment: .leading).background(Color(hex: 0xF7F8FB)).clipShape(RoundedRectangle(cornerRadius: 10)).padding(12)
            }
        }
        .sheet(isPresented: $writing, onDismiss: { Task { await load() } }) { WriteReviewView().environmentObject(AppState.shared) }
        .task { await load() }
    }

    private var bottomText: (String, String?) {
        if !state.signedIn { return (L.t("SignInToLeaveAReview"), L.t("LeaveAReview")) }
        guard let e = eligibility else { return (L.t("CouldNotCheckReviewEligibility"), nil) }
        if e.existingReview != nil { return (L.t("YouAlreadyLeftAReviewForThisProduct"), L.t("EditReview")) }
        if e.canReview { return (L.t("YouPurchasedThisProductShareYourExperienceWith"), L.t("LeaveAReview")) }
        if !e.hasPurchased { return (L.t("YouNeedToHavePurchasedThisProductAt"), nil) }
        return (L.t("ReviewsCannotBeLeftAtTheMoment"), nil)
    }

    private func load() async {
        loading = list.isEmpty
        list = await Shop.reviews(id).data?.items ?? []
        title = await Shop.product(state.userId, id).data?.name ?? ""
        eligibility = state.signedIn ? await Shop.reviewEligibility(id).data : nil
        loading = false
    }
}

/// MAUI LeaveCommentPage: product box, "Yulduzcha bilan baholang", text box, product photos (up to 4), green send.
struct WriteReviewView: View {
    @EnvironmentObject var state: AppState
    @Environment(\.dismiss) private var dismiss
    @State private var rating = ReviewDraft.shared.eligibility?.existingReview?.rating ?? 5
    @State private var text = ReviewDraft.shared.eligibility?.existingReview?.comment ?? ""
    @State private var picks: [PhotosPickerItem] = []
    @State private var busy = false

    var body: some View {
        ZStack {
            VStack(spacing: 0) {
                PageHeader(title: L.t("WriteAReview"), onBack: { dismiss() }).padding(.top, 10)
                ScrollView {
                    VStack(alignment: .leading, spacing: 20) {
                        Text(ReviewDraft.shared.title).font(MauiFont.sf(18, .medium)).foregroundColor(MauiColor.title).frame(maxWidth: .infinity, alignment: .leading).padding(12).background(Color(hex: 0xFFF2F3)).clipShape(RoundedRectangle(cornerRadius: 8))
                        Text(L.t("RateWithStars")).font(MauiFont.sf(20, .medium)).foregroundColor(MauiColor.title)
                        HStack(spacing: 6) { ForEach(1...5, id: \.self) { i in Text(i <= rating ? "★" : "☆").font(.system(size: 36)).foregroundColor(Color(hex: 0xF78A08)).onTapGesture { rating = i } } }
                        Text(L.t("WriteYourReviewOfTheProduct")).font(MauiFont.sf(20, .medium)).foregroundColor(MauiColor.title)
                        ZStack(alignment: .topLeading) {
                            TextEditor(text: $text).font(MauiFont.sf(17)).scrollContentBackground(.hidden).frame(minHeight: 160)
                            if text.isEmpty { Text(L.t("WriteAReview") + " *").font(MauiFont.sf(17)).foregroundColor(Color(hex: 0xA3A5AA)).padding(.top, 8).padding(.leading, 5).allowsHitTesting(false) }
                        }
                        .padding(10).background(Color(hex: 0xF7F8FB)).clipShape(RoundedRectangle(cornerRadius: 10))
                        PhotosPicker(selection: $picks, maxSelectionCount: 4, matching: .images) {
                            HStack(spacing: 10) {
                                MauiImage("plus").frame(width: 24, height: 24)
                                Text(L.t("AddProductPhotos") + (picks.isEmpty ? "" : " (\(picks.count))")).font(MauiFont.sf(16)).foregroundColor(MauiColor.title)
                                Spacer()
                            }
                            .padding(14).overlay(RoundedRectangle(cornerRadius: 10).stroke(Color(hex: 0xDADADA)))
                        }
                    }
                    .padding(16)
                }
                GreenButton(text: L.t("Send")) { Task { await send() } }.padding(16)
            }
            MauiLoading(show: busy)
        }
        .background(Color.white.ignoresSafeArea())
    }

    private func send() async {
        let t = text.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !t.isEmpty else { state.showToast(L.t("PleaseWriteAReview")); return }
        busy = true; defer { busy = false }
        var photos: [Data] = []
        for item in picks { if let data = try? await item.loadTransferable(type: Data.self), let jpeg = Jpeg.make(data) { photos.append(jpeg) } }
        let e = ReviewDraft.shared.eligibility
        let r: ApiResult<Empty>
        if let existing = e?.existingReview, let rid = existing.id {
            r = await Shop.updateReview(id: rid, rating: rating, comment: t, keepImageIds: existing.images.compactMap(\.id), images: photos)
        } else {
            r = await Shop.addReview(productId: ReviewDraft.shared.productId, orderId: e?.orderId ?? 0, rating: rating, comment: t, images: photos)
        }
        if r.ok { state.showToast(L.t(e?.existingReview != nil ? "ReviewUpdated" : "ReviewSent")); dismiss() }
        else { state.showToast(r.message ?? L.t("CouldNotSaveTheReview")) }
    }
}

/// Picked photo → JPEG ≤ 1280 px (the MAUI app resized review photos the same way).
enum Jpeg {
    static func make(_ data: Data, max: CGFloat = 1280) -> Data? {
        guard let image = UIImage(data: data) else { return nil }
        let scale = min(1, max / Swift.max(image.size.width, image.size.height))
        let size = CGSize(width: image.size.width * scale, height: image.size.height * scale)
        let out = UIGraphicsImageRenderer(size: size).image { _ in image.draw(in: CGRect(origin: .zero, size: size)) }
        return out.jpegData(compressionQuality: 0.85)
    }
}

/**
 * MAUI ProductQuestionsPage: pink product box, "Savol va javoblar" + count; each question: name + date, green "S" circle
 * with the question, green "Ninimum javobi" box or "Javob kutilmoqda"; bottom box with the green "Savol berish".
 */
struct QuestionsView: View {
    @EnvironmentObject var state: AppState
    let id: Int64
    @State private var list: [Question] = []
    @State private var loading = true
    @State private var title = ""
    @State private var asking = false

    var body: some View {
        PageScaffold(title: L.t("ProductQuestions")) {
            VStack(spacing: 0) {
                if loading { Spacer(); ProgressView().tint(MauiColor.red); Spacer() }
                else {
                    ScrollView {
                        VStack(alignment: .leading, spacing: 18) {
                            Text(title).font(MauiFont.sf(18, .medium)).foregroundColor(MauiColor.title).frame(maxWidth: .infinity, alignment: .leading).padding(12).background(Color(hex: 0xFFF2F3)).clipShape(RoundedRectangle(cornerRadius: 8))
                            HStack { Text(L.t("QuestionsAndAnswers")).font(MauiFont.sf(19, .medium)).foregroundColor(MauiColor.title); Spacer(); Text(L.t("Questions", list.count)).font(MauiFont.sf(15)).foregroundColor(MauiColor.gray) }
                            if list.isEmpty {
                                VStack(spacing: 8) {
                                    Text(L.t("NoQuestionsYet")).font(MauiFont.sf(20, .medium)).foregroundColor(MauiColor.title)
                                    Text(L.t("YouCanAskTheFirstQuestionAboutThis")).font(MauiFont.sf(16)).foregroundColor(MauiColor.gray).multilineTextAlignment(.center)
                                }.frame(maxWidth: .infinity).padding(.top, 60)
                            }
                            ForEach(list) { q in
                                VStack(alignment: .leading, spacing: 12) {
                                    HStack { Text(q.customerName ?? "—").font(MauiFont.sf(17, .medium)).foregroundColor(MauiColor.title); Spacer(); Text(tashkentDate(q.createdAt)).font(MauiFont.sf(15)).foregroundColor(MauiColor.gray) }
                                    HStack(alignment: .top, spacing: 10) {
                                        Circle().fill(MauiColor.green).frame(width: 30, height: 30).overlay(Text("S").font(MauiFont.sf(15, .bold)).foregroundColor(.white))
                                        VStack(alignment: .leading, spacing: 2) {
                                            if q.kind?.uppercased() == "COMPLAINT" { Text(L.l("Shikoyat", "Жалоба", "Complaint")).font(MauiFont.sf(13)).foregroundColor(MauiColor.red) }
                                            Text(q.question ?? "").font(MauiFont.sf(17)).foregroundColor(MauiColor.title)
                                        }
                                    }
                                    if let a = q.answer, !a.isEmpty {
                                        VStack(alignment: .leading, spacing: 6) {
                                            HStack { Text(L.t("NinimumResponse")).font(MauiFont.sf(15, .bold)).foregroundColor(MauiColor.green); Spacer(); Text(tashkentDate(q.answeredAt)).font(MauiFont.sf(14)).foregroundColor(MauiColor.gray) }
                                            Text(a).font(MauiFont.sf(16)).foregroundColor(MauiColor.title)
                                        }
                                        .padding(12).frame(maxWidth: .infinity, alignment: .leading).background(Color(hex: 0xF8FCF0)).clipShape(RoundedRectangle(cornerRadius: 8))
                                    } else { Text(L.t("AwaitingResponse")).font(MauiFont.sf(15)).foregroundColor(MauiColor.gray) }
                                    Color(hex: 0xF0F0F0).frame(height: 1)
                                }
                            }
                        }
                        .padding(16)
                    }
                }
                VStack(alignment: .leading, spacing: 10) {
                    Text(L.t("HaveAQuestionAboutTheProduct")).font(MauiFont.sf(15)).foregroundColor(Color(hex: 0x4F535A))
                    GreenButton(text: L.t("AskAQuestion")) { if state.requireLogin() { ReviewDraft.shared.productId = id; ReviewDraft.shared.title = title; asking = true } }
                }
                .padding(14).frame(maxWidth: .infinity, alignment: .leading).background(Color(hex: 0xF7F8FB)).clipShape(RoundedRectangle(cornerRadius: 10)).padding(12)
            }
        }
        .sheet(isPresented: $asking, onDismiss: { Task { await load() } }) { AskQuestionView().environmentObject(AppState.shared) }
        .task { await load() }
    }

    private func load() async {
        list = await Shop.questions(id).data?.items ?? []
        title = await Shop.product(state.userId, id).data?.name ?? ""
        loading = false
    }
}

/// MAUI AskProductQuestionPage: product box, heading + hint, "Bu shikoyat" tick, text box (#F7F8FB, 180 high), counter, green send.
struct AskQuestionView: View {
    @EnvironmentObject var state: AppState
    @Environment(\.dismiss) private var dismiss
    @State private var text = ""
    @State private var complaint = false
    @State private var busy = false
    private let maxLength = 500

    var body: some View {
        ZStack {
            VStack(spacing: 0) {
                PageHeader(title: L.t("AskAQuestion"), onBack: { dismiss() }).padding(.top, 10)
                ScrollView {
                    VStack(alignment: .leading, spacing: 20) {
                        Text(ReviewDraft.shared.title).font(MauiFont.sf(18, .medium)).foregroundColor(MauiColor.title).frame(maxWidth: .infinity, alignment: .leading).padding(12).background(Color(hex: 0xFFF2F3)).clipShape(RoundedRectangle(cornerRadius: 8))
                        VStack(alignment: .leading, spacing: 7) {
                            Text(L.t("WriteYourQuestionAboutTheProduct")).font(MauiFont.sf(20, .medium)).foregroundColor(MauiColor.title)
                            Text(L.t("YouCanAskASpecificQuestionAboutThe")).font(MauiFont.sf(15)).foregroundColor(MauiColor.gray)
                        }
                        Button { complaint.toggle() } label: {
                            HStack(spacing: 12) { MauiImage(complaint ? "ic_check" : "ic_uncheck").frame(width: 24, height: 24); Text(L.l("Bu shikoyat", "Это жалоба", "This is a complaint")).font(MauiFont.sf(17)).foregroundColor(MauiColor.title) }
                        }.buttonStyle(PressStyle())
                        if complaint { Text(L.l("Shikoyat va javob faqat sizga va administratorga ko‘rinadi.", "Жалоба и ответ видны только вам и администратору.", "Your complaint and its answer are visible only to you and the administrator.")).font(MauiFont.sf(13)).foregroundColor(Color(hex: 0x777777)) }
                        ZStack(alignment: .topLeading) {
                            TextEditor(text: $text).font(MauiFont.sf(17)).scrollContentBackground(.hidden).frame(minHeight: 160)
                                .onChange(of: text) { v in if v.count > maxLength { text = String(v.prefix(maxLength)) } }
                            if text.isEmpty { Text(L.t("EnterYourQuestion") + " *").font(MauiFont.sf(17)).foregroundColor(Color(hex: 0xA3A5AA)).padding(.top, 8).padding(.leading, 5).allowsHitTesting(false) }
                        }
                        .padding(10).background(Color(hex: 0xF7F8FB)).clipShape(RoundedRectangle(cornerRadius: 10))
                        Text("\(text.count) / \(maxLength)").font(MauiFont.sf(14)).foregroundColor(MauiColor.gray)
                    }
                    .padding(16)
                }
                GreenButton(text: L.t("SendQuestion")) { Task { await send() } }.padding(16)
            }
            MauiLoading(show: busy)
        }
        .background(Color.white.ignoresSafeArea())
    }

    private func send() async {
        let t = text.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !t.isEmpty else { state.showToast(L.t("PleaseEnterAQuestion")); return }
        busy = true; defer { busy = false }
        let r = await Shop.askQuestion(ReviewDraft.shared.productId, kind: complaint ? "COMPLAINT" : "QUESTION", text: t)
        if r.ok { dismiss() } else { state.showToast(r.message ?? L.t("CouldNotSendTheQuestion")) }
    }
}
