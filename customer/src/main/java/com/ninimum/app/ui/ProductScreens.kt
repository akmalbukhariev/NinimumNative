package com.ninimum.app.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.imePadding
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ninimum.app.AppState
import com.ninimum.app.R
import kotlinx.coroutines.launch
import uz.ninimum.shared.Product
import uz.ninimum.shared.Question
import uz.ninimum.shared.Review
import uz.ninimum.shared.ReviewEligibility

/**
 * MAUI DetailProductPage: header "Maxsulot tafsilotlari"; 320 picture box (#F0F9FF) with heart and dots; 86 thumbnails;
 * title, green stock line, rating card (#F7F9FB) with the comments picture "10+"; price card (Obuna bilan / Obunasiz);
 * green "Mahsulot bo’yicha savol berish"; details; description (4 lines + "To’liq ko’rish"); similar products;
 * bottom: total + quantity, red "Hoziroq sotib olish" and green "Savatchaga".
 */
@Composable
fun ProductScreen(id: Long) {
    val nav = LocalNav.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var p by remember { mutableStateOf<Product?>(null) }
    var failed by remember { mutableStateOf<String?>(null) }
    var liked by remember { mutableStateOf(false) }
    var qty by remember { mutableStateOf(1) }
    var similar by remember { mutableStateOf<List<Product>>(emptyList()) }
    var page by remember { mutableStateOf(0) }
    var fullDescription by remember { mutableStateOf(false) }
    val failText = stringResource(R.string.CouldNotAddTheProductToTheCart)
    LaunchedEffect(id) {
        val r = AppState.shop.product(AppState.userId, id)
        if (r.ok && r.data != null) { p = r.data; liked = r.data!!.liked } else failed = r.message ?: "—"
        similar = AppState.shop.similar(AppState.userId, id).data.orEmpty().filter { it.id != id }
    }
    Box(Modifier.fillMaxSize().background(Color.White)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            PageHeader(stringResource(R.string.ProductDetails), onBack = { nav.popBackStack() })
            Spacer(Modifier.height(17.dp))
            val product = p
            if (product == null) { if (failed != null) EmptyState(failed!!) else Loading(); return@Column }
            val stock = product.stockQuantity ?: 0
            val limitText = l("Boshqa qolmadi — omborda faqat $stock dona qolgan.", "Больше нет — на складе осталось только $stock шт.", "No more left — only $stock in stock.")
            val images = product.images.sortedBy { it.sortOrder ?: 0 }.mapNotNull { it.imageUrl }.ifEmpty { listOfNotNull(product.imageUrl) }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = 10.dp, top = 8.dp, end = 10.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    val ps = rememberPagerState { images.size.coerceAtLeast(1) }
                    LaunchedEffect(page) { if (page != ps.currentPage) ps.animateScrollToPage(page) }
                    LaunchedEffect(ps.currentPage) { page = ps.currentPage }
                    Column {
                        Box(Modifier.fillMaxWidth().height(320.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFFF0F9FF))) {
                            HorizontalPager(ps, Modifier.fillMaxSize()) { i -> coil.compose.AsyncImage(imageUrl(images.getOrNull(i)), null, Modifier.fillMaxSize().padding(start = 20.dp, top = 20.dp, end = 20.dp, bottom = 30.dp), contentScale = ContentScale.Fit) }
                            Box(Modifier.align(Alignment.TopEnd).padding(top = 6.dp, end = 6.dp).size(35.dp).clip(RoundedCornerShape(16.dp)).background(Color(0x33000000)).clickable { Haptics.like(); scope.launch { toggleFavorite(id, liked)?.let { liked = it } } }, contentAlignment = Alignment.Center) {
                                MauiImage(if (liked) "liked.png" else "unliked.png", Modifier.size(22.dp))
                            }
                        }
                        if (images.size > 1) Row(Modifier.align(Alignment.CenterHorizontally).offset(y = (-18).dp).clip(RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp)).background(Color.White).padding(start = 10.dp, top = 6.dp, end = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            repeat(images.size) { i -> Box(Modifier.width(if (i == ps.currentPage) 30.dp else 12.dp).height(12.dp).clip(RoundedCornerShape(6.dp)).background(if (i == ps.currentPage) MauiColor.Red else Color(0xFFDADADA))) }
                        }
                    }
                    if (images.size > 1) LazyRow {
                        items(images.size) { i ->
                            val on = i == page
                            Box(Modifier.padding(end = 12.dp).size(86.dp).clip(RoundedCornerShape(8.dp)).background(if (on) Color(0xFFFFF1F0) else Color(0xFFF0F9FF))
                                .border(if (on) 2.dp else 1.dp, if (on) MauiColor.Red else Color(0xFFE7E7E7), RoundedCornerShape(8.dp)).clickable { page = i }.padding(6.dp)) {
                                coil.compose.AsyncImage(imageUrl(images[i]), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                            }
                        }
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(product.baseName, color = MauiColor.Title, fontSize = 18.sp, fontFamily = MauiFont.SfMedium, letterSpacing = 0.18.sp)
                    VariantButtons(product) { other -> nav.popBackStack(); nav.navigate(R_.product(other)) }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        MauiImage("ic_check_circle.png", Modifier.size(20.dp)); Spacer(Modifier.width(5.dp))
                        Text(stringResource(R.string.StockAvailable, stock), color = MauiColor.Green, fontSize = 17.sp, fontFamily = MauiFont.SfRegular)
                    }
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(Color(0xFFF7F9FB)).clickable { nav.navigate(R_.reviews(id)) }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("%.1f".format(product.averageRating ?: 0.0), color = MauiColor.Title, fontSize = 18.sp, fontFamily = MauiFont.SfMedium); Spacer(Modifier.width(5.dp))
                                val filled = Math.round(product.averageRating ?: 0.0).toInt()
                                repeat(5) { MauiImage(if (it < filled) "star.png" else "star_gray.png", Modifier.padding(end = 2.dp).size(14.dp)) }
                            }
                            Text(stringResource(R.string.ReviewsCount, product.reviewCount ?: 0), color = MauiColor.Gray, fontSize = 17.sp, fontFamily = MauiFont.SfRegular)
                        }
                        Box(contentAlignment = Alignment.Center) {
                            MauiImage("ic_im_comments.png", Modifier.size(width = 69.dp, height = 43.dp), ContentScale.Crop)
                            Text("10+", color = Color.White, fontSize = 15.sp, fontFamily = MauiFont.SfMedium)
                        }
                    }
                    // Price card: with subscription (pink) | without (grey)
                    val priceScale = remember { androidx.compose.animation.core.Animatable(1f) }
                    val ref by AppState.referral.collectAsState()
                    Row(Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Min).graphicsLayer { scaleX = priceScale.value; scaleY = priceScale.value }.clip(RoundedCornerShape(8.dp)).border(1.dp, MauiColor.Red, RoundedCornerShape(8.dp))
                        .clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) {
                            scope.launch {
                                priceScale.animateTo(0.9f, androidx.compose.animation.core.tween(100)); priceScale.animateTo(1f, androidx.compose.animation.core.tween(100))
                                if (requireLogin(nav)) nav.navigate(if (ref?.promoMode == true) R_.Invite else R_.Tariffs)
                            }
                        }) {
                        PriceHalf(stringResource(R.string.WithSubscription), MauiColor.Red, Color(0xFFFFF2F3), MauiColor.Red, "lightning.png", product.tariffPriceInt, Modifier.weight(1f))
                        Box(Modifier.width(1.dp).fillMaxHeight().background(MauiColor.Red))
                        PriceHalf(stringResource(R.string.WithoutSubscription), MauiColor.Gray, Color(0xFFF7F9FB), MauiColor.Gray, "lightning_gray.png", product.priceInt, Modifier.weight(1f))
                    }
                }
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(Color(0xFFF8FCF0)).border(1.dp, MauiColor.Green, RoundedCornerShape(8.dp)).clickable { nav.navigate(R_.questions(id)) }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.AskAboutTheProduct), Modifier.weight(1f), color = MauiColor.Green, fontSize = 17.sp, fontFamily = MauiFont.SfRegular)
                    MauiImage("ic_chat.png", Modifier.size(24.dp))
                }
                val meta = listOfNotNull(product.ingredients?.takeIf { it.isNotBlank() }?.let { l("Tarkib: ", "Состав: ", "Ingredients: ") + it },
                    product.ageRange?.takeIf { it.isNotBlank() }?.let { l("Yosh: ", "Возраст: ", "Age: ") + it },
                    product.storageTemperature?.takeIf { it.isNotBlank() }?.let { l("Saqlash harorati: ", "Температура хранения: ", "Storage temperature: ") + it },
                    product.shelfLifeDays?.let { l("Saqlash muddati (kun): ", "Срок хранения (дни): ", "Shelf life (days): ") + it })
                if (meta.isNotEmpty()) Text(meta.joinToString("\n"), color = Color(0xFF555555), fontSize = 14.sp, modifier = Modifier.padding(vertical = 12.dp))
                if (!product.description.isNullOrBlank()) Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(stringResource(R.string.Description), color = MauiColor.Title, fontSize = 17.sp, fontFamily = MauiFont.SfMedium)
                    Text(product.description!!, color = MauiColor.Gray, fontSize = 17.sp, fontFamily = MauiFont.SfRegular, maxLines = 4, overflow = TextOverflow.Ellipsis)
                    Row(Modifier.clickable { fullDescription = true }, verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.ViewFull), color = MauiColor.Red, fontSize = 16.sp, fontFamily = MauiFont.SfBold); Spacer(Modifier.width(5.dp)); MauiImage("ic_arrow_right_red.png", Modifier.size(14.dp))
                    }
                }
                if (similar.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(stringResource(R.string.SimilarProducts), color = MauiColor.Title, fontSize = 22.sp, fontFamily = MauiFont.SfMedium)
                    LazyRow(Modifier.padding(vertical = 5.dp)) {
                        items(similar, key = { it.id }) { s ->
                            var sl by remember { mutableStateOf(s.liked) }
                            ProductCard(s, sl, onOpen = { nav.navigate(R_.product(s.id)) }, onLike = { scope.launch { toggleFavorite(s.id, sl)?.let { sl = it } } }, onAdd = { scope.addToCart(s.id, 1, "", failText) }, modifier = Modifier.width(170.dp))
                        }
                    }
                }
            }
            val unit = if (AppState.hasTariff && product.tariffPriceInt > 0) product.tariffPriceInt else product.priceInt
            Spacer(Modifier.height(5.dp))
            Row(Modifier.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.UZS_02854f, num(unit * qty)), Modifier.weight(1f), color = MauiColor.Title, fontSize = 24.sp, fontFamily = MauiFont.SfMedium, maxLines = 1)
                Spacer(Modifier.width(24.dp))
                QuantitySelector(qty, stock, { qty = it }, onLimit = { toast(limitText) })
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.navigationBarsPadding().padding(horizontal = 8.dp).padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.weight(1f).height(54.dp).clip(RoundedCornerShape(8.dp)).background(MauiColor.Red).clickable(enabled = stock > 0) {
                    if (!requireLogin(nav)) return@clickable
                    // Buy now: this product only, straight to checkout (same prices as the cart).
                    val u = AppState.user.value
                    AppState.checkout = AppState.Checkout(listOf(AppState.CheckoutLine(product, qty, unit)), u?.address.orEmpty(), u?.latitude, u?.longitude, AppState.subscription.value?.subscriptionId?.takeIf { AppState.hasTariff })
                    nav.navigate(R_.Checkout)
                }.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) { Text(stringResource(R.string.BuyNow), color = Color.White, fontSize = 18.sp, fontFamily = MauiFont.SfMedium, maxLines = 1) }
                Row(Modifier.height(54.dp).clip(RoundedCornerShape(8.dp)).background(MauiColor.Green).clickable(enabled = stock > 0) { scope.addToCart(id, qty, "", failText) }.padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.AddToCart), color = Color.White, fontSize = 18.sp, fontFamily = MauiFont.SfMedium); Spacer(Modifier.width(10.dp)); MauiImage("ic_basket1.png", Modifier.size(24.dp))
                }
            }
        }
    }
    if (fullDescription && p != null) MauiPopup({ fullDescription = false }, width = 340.dp) {
        Column(Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.Description), color = MauiColor.Title, fontSize = 20.sp, fontFamily = MauiFont.SfMedium)
            Text(p!!.description.orEmpty(), color = MauiColor.Gray, fontSize = 17.sp, fontFamily = MauiFont.SfRegular)
        }
    }
}

@Composable
private fun PriceHalf(label: String, labelColor: Color, bg: Color, pill: Color, bolt: String, price: Int, modifier: Modifier) {
    Column(modifier.fillMaxHeight().background(bg).padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.Bottom)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, color = labelColor, fontSize = 17.sp, fontFamily = MauiFont.SfRegular); Spacer(Modifier.width(6.dp))
            Row(Modifier.clip(RoundedCornerShape(16.dp)).background(pill).padding(horizontal = 5.dp, vertical = 3.dp)) { MauiImage("ic_user_white.png", Modifier.size(14.dp)); Spacer(Modifier.width(3.dp)); MauiImage(bolt, Modifier.size(14.dp)) }
        }
        Text(stringResource(R.string.UZS_02854f, num(price)), color = MauiColor.Title, fontSize = 24.sp, fontFamily = MauiFont.SfMedium, letterSpacing = 0.24.sp)
    }
}

@Composable
fun Stars(value: Double, size: Int = 16) {
    Row { repeat(5) { i -> Icon(if (value >= i + 0.5) Icons.Rounded.Star else Icons.Rounded.StarBorder, null, tint = Color(0xFFFFB400), modifier = Modifier.size(size.dp)) } }
}

@Composable
private fun LinkRow(text: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, fontWeight = FontWeight.SemiBold, color = Brand.Ink, modifier = Modifier.weight(1f)); Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Brand.Gray)
    }
}

@Composable
fun ReviewItem(r: Review) {
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(r.customerName ?: "—", fontWeight = FontWeight.SemiBold, color = Brand.Ink); Spacer(Modifier.width(8.dp)); Stars((r.rating ?: 0).toDouble(), 14)
            if (r.verifiedPurchase == true) { Spacer(Modifier.width(6.dp)); Icon(Icons.Rounded.Verified, null, tint = Color(0xFF2E9E5B), modifier = Modifier.size(16.dp)) }
        }
        Text(tashkentTime(r.createdAt), color = Brand.Gray, fontSize = 12.sp)
        if (!r.comment.isNullOrBlank()) Text(r.comment!!, color = Brand.Ink, modifier = Modifier.padding(top = 4.dp))
        if (r.images.isNotEmpty()) Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) { r.images.take(4).forEach { ProductImage(it.imageUrl, Modifier.size(64.dp), 10.dp) } }
    }
}

@Composable
fun QuestionItem(q: Question) {
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Text((q.customerName ?: "—") + " · " + tashkentTime(q.createdAt), color = Brand.Gray, fontSize = 12.sp)
        Text(q.question.orEmpty(), color = Brand.Ink, fontWeight = FontWeight.Medium)
        if (!q.answer.isNullOrBlank()) Box(Modifier.padding(top = 6.dp).clip(RoundedCornerShape(10.dp)).background(Brand.Input).padding(10.dp)) {
            Text("Ninimum: " + q.answer, color = Brand.Ink, fontSize = 14.sp)
        }
    }
}

/**
 * MAUI ProductReviews: header, "Xaridorlar fotosuratlari" strip (green count), pink product-name box; each review:
 * name + date, orange ★ line + green "Tasdiqlangan xarid", text, photos (90 × 120); bottom box with the eligibility text
 * and the green "Sharh qoldirish" / "Sharhni tahrirlash" button.
 */
@Composable
fun ReviewsScreen(id: Long) {
    val nav = LocalNav.current
    val list = remember { mutableStateListOf<Review>() }
    var loading by remember { mutableStateOf(true) }
    var eligibility by remember { mutableStateOf<ReviewEligibility?>(null) }
    var title by remember { mutableStateOf("") }
    suspend fun load() {
        loading = true; list.clear(); list += AppState.shop.reviews(id, 0, 100).data.orEmpty()
        title = AppState.shop.product(AppState.userId, id).data?.baseName.orEmpty()
        eligibility = if (AppState.userId > 0) AppState.shop.reviewEligibility(id).data else null; loading = false
    }
    LaunchedEffect(id) { load() }
    val photos = list.flatMap { r -> r.images.mapNotNull { it.imageUrl } }
    Column(Modifier.fillMaxSize().background(Color.White).statusBarsPadding()) {
        PageHeader(stringResource(R.string.ProductReviews), onBack = { nav.popBackStack() })
        Box(Modifier.weight(1f)) {
            if (loading) Loading() else LazyColumn(Modifier.fillMaxSize()) {
                item {
                    Column(Modifier.padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        if (photos.isNotEmpty()) {
                            Row { Text(stringResource(R.string.CustomerPhotos), Modifier.weight(1f), color = MauiColor.Title, fontSize = 18.sp, fontFamily = MauiFont.SfMedium); Text("${photos.size}", color = MauiColor.Green, fontSize = 16.sp, fontFamily = MauiFont.SfBold) }
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { items(photos) { ProductImage(it, Modifier.size(width = 90.dp, height = 120.dp), 8.dp) } }
                        }
                        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(Color(0xFFFFF2F3)).padding(10.dp)) { Text(title, color = MauiColor.Title, fontSize = 18.sp, fontFamily = MauiFont.SfMedium) }
                    }
                }
                if (list.isEmpty()) item {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 50.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.NoReviewsYet), fontSize = 20.sp, fontFamily = MauiFont.SfMedium, color = MauiColor.Title)
                        Text(stringResource(R.string.CustomersCanLeaveTheFirstReviewForThis), fontSize = 15.sp, color = MauiColor.Gray, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    }
                }
                items(list) { r ->
                    Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row { Text(r.customerName ?: "—", Modifier.weight(1f), color = MauiColor.Title, fontSize = 18.sp, fontFamily = MauiFont.SfMedium); Text(tashkentDate(r.createdAt), color = MauiColor.Gray, fontSize = 17.sp, fontFamily = MauiFont.SfRegular) }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("★".repeat(r.rating ?: 0) + "☆".repeat(5 - (r.rating ?: 0)), color = Color(0xFFF78A08), fontSize = 18.sp)
                            if (r.verifiedPurchase == true) { Spacer(Modifier.width(10.dp)); Text(stringResource(R.string.VerifiedPurchase), color = MauiColor.Green, fontSize = 13.sp, fontFamily = MauiFont.SfMedium) }
                        }
                        if (!r.comment.isNullOrBlank()) Text(r.comment!!, color = MauiColor.Title, fontSize = 17.sp, fontFamily = MauiFont.SfRegular)
                        if (r.images.isNotEmpty()) LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { items(r.images) { ProductImage(it.imageUrl, Modifier.size(width = 90.dp, height = 120.dp), 8.dp) } }
                    }
                }
            }
        }
        val e = eligibility
        val (text, action) = when {
            AppState.userId <= 0 -> stringResource(R.string.SignInToLeaveAReview) to stringResource(R.string.LeaveAReview)
            e == null -> stringResource(R.string.CouldNotCheckReviewEligibility) to null
            e.existingReview != null -> stringResource(R.string.YouAlreadyLeftAReviewForThisProduct) to stringResource(R.string.EditReview)
            e.canReview -> stringResource(R.string.YouPurchasedThisProductShareYourExperienceWith) to stringResource(R.string.LeaveAReview)
            !e.hasPurchased -> stringResource(R.string.YouNeedToHavePurchasedThisProductAt) to null
            else -> stringResource(R.string.ReviewsCannotBeLeftAtTheMoment) to null
        }
        Column(Modifier.navigationBarsPadding().padding(12.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color(0xFFF7F8FB)).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(text, color = Color(0xFF62666D), fontSize = 14.sp)
            if (action != null) GreenButton(action) { if (requireLogin(nav)) { ReviewDraft.eligibility = e; ReviewDraft.productId = id; ReviewDraft.title = title; nav.navigate(R_.WriteReview) } }
        }
    }
}

@Composable
fun GreenButton(text: String, onClick: () -> Unit) {
    Box(Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(8.dp)).background(MauiColor.Green).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Text(text, color = Color.White, fontSize = 18.sp, fontFamily = MauiFont.SfMedium)
    }
}

object ReviewDraft { var eligibility: ReviewEligibility? = null; var productId = 0L; var title = "" }

/** MAUI LeaveCommentPage: product box, "Yulduzcha bilan baholang", text box, product photos (up to 4), green send. */
@Composable
fun WriteReviewScreen() {
    val nav = LocalNav.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val e = ReviewDraft.eligibility
    var rating by remember { mutableStateOf(e?.existingReview?.rating ?: 5) }
    var text by remember { mutableStateOf(e?.existingReview?.comment.orEmpty()) }
    val photos = remember { mutableStateListOf<Uri>() }
    var busy by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(4)) { photos.clear(); photos += it }
    Box(Modifier.fillMaxSize().background(Color.White)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            PageHeader(stringResource(R.string.WriteAReview), onBack = { nav.popBackStack() })
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(Color(0xFFFFF2F3)).padding(12.dp)) { Text(ReviewDraft.title, color = MauiColor.Title, fontSize = 18.sp, fontFamily = MauiFont.SfMedium) }
                Text(stringResource(R.string.RateWithStars), color = MauiColor.Title, fontSize = 20.sp, fontFamily = MauiFont.SfMedium)
                Row { (1..5).forEach { i -> Text(if (i <= rating) "★" else "☆", Modifier.clickable { rating = i }.padding(end = 6.dp), color = Color(0xFFF78A08), fontSize = 36.sp) } }
                Text(stringResource(R.string.WriteYourReviewOfTheProduct), color = MauiColor.Title, fontSize = 20.sp, fontFamily = MauiFont.SfMedium)
                Box(Modifier.fillMaxWidth().heightIn(min = 180.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFFF7F8FB)).padding(14.dp)) {
                    if (text.isEmpty()) Text(stringResource(R.string.WriteAReview) + " *", color = Color(0xFFA3A5AA), fontSize = 17.sp)
                    androidx.compose.foundation.text.BasicTextField(text, { text = it }, textStyle = androidx.compose.ui.text.TextStyle(fontSize = 17.sp, color = MauiColor.Title), modifier = Modifier.fillMaxWidth())
                }
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).border(1.dp, Color(0xFFDADADA), RoundedCornerShape(10.dp)).clickable { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    MauiImage("plus.png", Modifier.size(24.dp)); Spacer(Modifier.width(10.dp)); Text(stringResource(R.string.AddProductPhotos) + if (photos.isNotEmpty()) " (${photos.size})" else "", color = MauiColor.Title, fontSize = 16.sp)
                }
            }
            Box(Modifier.navigationBarsPadding().padding(16.dp)) {
                GreenButton(stringResource(R.string.Send)) {
                    if (text.isBlank()) { toast(ctx.getString(R.string.PleaseWriteAReview)); return@GreenButton }
                    busy = true
                    scope.launch {
                        val pics = photos.mapNotNull { jpeg(ctx, it) }
                        val r = if (e?.existingReview?.id != null) AppState.shop.updateReview(e.existingReview!!.id!!, rating, text.trim(), e.existingReview!!.images.mapNotNull { it.id }, pics)
                                else AppState.shop.addReview(ReviewDraft.productId, e?.orderId ?: 0, rating, text.trim(), pics)
                        busy = false
                        if (r.ok) { toast(ctx.getString(if (e?.existingReview != null) R.string.ReviewUpdated else R.string.ReviewSent)); nav.popBackStack() } else toast(r.message ?: ctx.getString(R.string.CouldNotSaveTheReview))
                    }
                }
            }
        }
        MauiLoading(busy)
    }
}

/** Picked photo → JPEG ≤ 1280 px (the MAUI app resized review photos the same way). */
fun jpeg(ctx: android.content.Context, uri: Uri, max: Int = 1280): ByteArray? = runCatching {
    val bmp = ctx.contentResolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it) }
    val scale = minOf(1f, max.toFloat() / maxOf(bmp.width, bmp.height))
    val out = if (scale < 1f) Bitmap.createScaledBitmap(bmp, (bmp.width * scale).toInt(), (bmp.height * scale).toInt(), true) else bmp
    java.io.ByteArrayOutputStream().also { out.compress(Bitmap.CompressFormat.JPEG, 85, it) }.toByteArray()
}.getOrNull()

/**
 * MAUI ProductQuestionsPage: pink product box, "Savol va javoblar" + count; each question: name + date, green "S" circle
 * with the question, green "Ninimum javobi" box or "Javob kutilmoqda"; bottom box with the green "Savol berish".
 */
@Composable
fun QuestionsScreen(id: Long) {
    val nav = LocalNav.current
    val list = remember { mutableStateListOf<Question>() }
    var loading by remember { mutableStateOf(true) }
    var title by remember { mutableStateOf("") }
    LaunchedEffect(id) { list.clear(); list += AppState.shop.questions(id, 0, 100).data.orEmpty(); title = AppState.shop.product(AppState.userId, id).data?.baseName.orEmpty(); loading = false }
    Column(Modifier.fillMaxSize().background(Color.White).statusBarsPadding()) {
        PageHeader(stringResource(R.string.ProductQuestions), onBack = { nav.popBackStack() })
        Box(Modifier.weight(1f)) {
            if (loading) Loading() else LazyColumn(Modifier.fillMaxSize()) {
                item {
                    Column(Modifier.padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(Color(0xFFFFF2F3)).padding(12.dp)) { Text(title, color = MauiColor.Title, fontSize = 18.sp, fontFamily = MauiFont.SfMedium) }
                        Row { Text(stringResource(R.string.QuestionsAndAnswers), Modifier.weight(1f), color = MauiColor.Title, fontSize = 19.sp, fontFamily = MauiFont.SfMedium); Text(stringResource(R.string.Questions, list.size), color = MauiColor.Gray, fontSize = 15.sp) }
                    }
                }
                if (list.isEmpty()) item {
                    Column(Modifier.fillMaxWidth().padding(start = 24.dp, top = 70.dp, end = 24.dp, bottom = 40.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.NoQuestionsYet), color = MauiColor.Title, fontSize = 20.sp, fontFamily = MauiFont.SfMedium)
                        Text(stringResource(R.string.YouCanAskTheFirstQuestionAboutThis), color = MauiColor.Gray, fontSize = 16.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    }
                }
                items(list) { q ->
                    Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row { Text(q.customerName ?: "—", Modifier.weight(1f), color = MauiColor.Title, fontSize = 17.sp, fontFamily = MauiFont.SfMedium); Text(tashkentDate(q.createdAt), color = MauiColor.Gray, fontSize = 15.sp) }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(30.dp).clip(CircleShape).background(MauiColor.Green), contentAlignment = Alignment.Center) { Text("S", color = Color.White, fontSize = 15.sp, fontFamily = MauiFont.SfBold) }
                            Spacer(Modifier.width(10.dp))
                            Column {
                                if (q.kind.equals("COMPLAINT", true)) Text(l("Shikoyat", "Жалоба", "Complaint"), fontSize = 13.sp, color = MauiColor.Red)
                                Text(q.question.orEmpty(), color = MauiColor.Title, fontSize = 17.sp, fontFamily = MauiFont.SfRegular)
                            }
                        }
                        if (!q.answer.isNullOrBlank()) Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(Color(0xFFF8FCF0)).padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row { Text(stringResource(R.string.NinimumResponse), Modifier.weight(1f), color = MauiColor.Green, fontSize = 15.sp, fontFamily = MauiFont.SfBold); Text(tashkentDate(q.answeredAt), color = MauiColor.Gray, fontSize = 14.sp) }
                            Text(q.answer!!, color = MauiColor.Title, fontSize = 16.sp, fontFamily = MauiFont.SfRegular)
                        } else Text(stringResource(R.string.AwaitingResponse), color = MauiColor.Gray, fontSize = 15.sp)
                        Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFFF0F0F0)))
                    }
                }
            }
        }
        Column(Modifier.navigationBarsPadding().padding(12.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color(0xFFF7F8FB)).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.HaveAQuestionAboutTheProduct), color = Color(0xFF4F535A), fontSize = 15.sp)
            GreenButton(stringResource(R.string.AskAQuestion)) { if (requireLogin(nav)) { ReviewDraft.productId = id; ReviewDraft.title = title; nav.navigate(R_.AskQuestion) } }
        }
    }
}

/** MAUI AskProductQuestionPage: product box, heading + hint, "Bu shikoyat" tick, text box (#F7F8FB, 180 high), counter, green send. */
@Composable
fun AskQuestionScreen() {
    val nav = LocalNav.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var text by remember { mutableStateOf("") }
    var complaint by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val max = 500
    Box(Modifier.fillMaxSize().background(Color.White)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
            PageHeader(stringResource(R.string.AskAQuestion), onBack = { nav.popBackStack() })
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(Color(0xFFFFF2F3)).padding(12.dp)) { Text(ReviewDraft.title, color = MauiColor.Title, fontSize = 18.sp, fontFamily = MauiFont.SfMedium) }
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text(stringResource(R.string.WriteYourQuestionAboutTheProduct), color = MauiColor.Title, fontSize = 20.sp, fontFamily = MauiFont.SfMedium)
                    Text(stringResource(R.string.YouCanAskASpecificQuestionAboutThe), color = MauiColor.Gray, fontSize = 15.sp)
                }
                CheckRow(complaint, { complaint = it }, l("Bu shikoyat", "Это жалоба", "This is a complaint"))
                if (complaint) Text(l("Shikoyat va javob faqat sizga va administratorga ko‘rinadi.", "Жалоба и ответ видны только вам и администратору.", "Your complaint and its answer are visible only to you and the administrator."), fontSize = 13.sp, color = Color(0xFF777777))
                Box(Modifier.fillMaxWidth().heightIn(min = 180.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFFF7F8FB)).padding(14.dp)) {
                    if (text.isEmpty()) Text(stringResource(R.string.EnterYourQuestion) + " *", color = Color(0xFFA3A5AA), fontSize = 17.sp)
                    androidx.compose.foundation.text.BasicTextField(text, { text = it.take(max) }, textStyle = androidx.compose.ui.text.TextStyle(fontSize = 17.sp, color = MauiColor.Title), modifier = Modifier.fillMaxWidth())
                }
                Text("${text.length} / $max", color = MauiColor.Gray, fontSize = 14.sp)
            }
            Box(Modifier.navigationBarsPadding().padding(16.dp)) {
                GreenButton(stringResource(R.string.SendQuestion)) {
                    if (text.isBlank()) { toast(ctx.getString(R.string.PleaseEnterAQuestion)); return@GreenButton }
                    busy = true
                    scope.launch {
                        val r = AppState.shop.askQuestion(ReviewDraft.productId, if (complaint) "COMPLAINT" else "QUESTION", text.trim())
                        busy = false
                        if (r.ok) nav.popBackStack() else toast(r.message ?: ctx.getString(R.string.CouldNotSendTheQuestion))
                    }
                }
            }
        }
        MauiLoading(busy)
    }
}
