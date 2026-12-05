package com.ninimum.app.ui

import androidx.compose.foundation.layout.BoxWithConstraints
import com.ninimum.app.ui.cart.CartTab
import com.ninimum.app.ui.orders.orderStatusText
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import kotlinx.coroutines.flow.debounce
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ninimum.app.AppState
import com.ninimum.app.Language
import com.ninimum.app.R
import kotlinx.coroutines.launch
import uz.ninimum.shared.ApiResult
import uz.ninimum.shared.Banner
import uz.ninimum.shared.Category
import uz.ninimum.shared.OrderSummary
import uz.ninimum.shared.Product

// ---------------------------------------------------------------- tabs

enum class Tab { Home, Catalog, Search, Favorites, Cart, Profile }

/** 6 icon tabs like the MAUI app (Qidiruv opens the search page). Red = selected; the cart shows a count badge. */
@Composable
fun MainScreen() {
    val nav = LocalNav.current
    var tab by rememberSaveable { mutableStateOf(Tab.Home) }
    val cartCount by AppState.cartCount.collectAsState()
    val ctx = LocalContext.current
    // Android 13+: ask once for notification permission, then send the push token.
    val notifPermission = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { com.ninimum.app.Push.sync(ctx) }
    LaunchedEffect(Unit) { if (com.ninimum.app.Push.needsPermission(ctx)) notifPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS) }
    UpdateCheck()
    Column(Modifier.fillMaxSize().background(Color(0xFFF6F6F8))) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (tab) {
                Tab.Home, Tab.Search -> HomeTab(openCatalog = { tab = Tab.Catalog })
                Tab.Catalog -> CatalogTab()
                Tab.Favorites -> FavoritesTab()
                Tab.Cart -> CartTab(openHome = { tab = Tab.Home })
                Tab.Profile -> ProfileTab()
            }
        }
        // MAUI AppTabBar: 1 dp #E0E0E0 line, 56 high, 24 dp icons tinted red / grey, blue cart badge.
        Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFFE0E0E0)))
        Row(Modifier.fillMaxWidth().background(Color.White).navigationBarsPadding().height(56.dp), verticalAlignment = Alignment.CenterVertically) {
            listOf(Tab.Home to "ic_home.png", Tab.Catalog to "ic_categories", Tab.Search to "ic_serach.png", Tab.Favorites to "ic_favorite.png", Tab.Cart to "ic_basket.png", Tab.Profile to "ic_user.png").forEach { (t, icon) ->
                Box(Modifier.weight(1f).fillMaxSize().clickable {
                    Haptics.click()
                    // Guests: Sevimli, Savatcha and Profil need sign-in (MAUI: back to Home, then the login page).
                    if (t == Tab.Search) nav.navigate(R_.Search) else if (t in setOf(Tab.Favorites, Tab.Cart, Tab.Profile) && !requireLogin(nav)) tab = Tab.Home else tab = t }, contentAlignment = Alignment.Center) {
                    MauiImage(icon, Modifier.size(24.dp), colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(if (t == tab) Color.Red else Color.Gray))
                    if (t == Tab.Cart && cartCount > 0) Box(Modifier.offset(x = 14.dp, y = (-11).dp).height(18.dp).widthIn(min = 18.dp).clip(RoundedCornerShape(9.dp)).background(Color(0xFF486BFF)).padding(horizontal = 4.dp), contentAlignment = Alignment.Center) {
                        // No Android font padding, so the number sits in the middle of the circle; above 99 it shows "99+" (MAUI rule) and the circle stretches into a pill.
                        Text(if (cartCount > 99) "99+" else "$cartCount", color = Color.White, fontSize = 10.sp, fontFamily = MauiFont.SfMedium, maxLines = 1,
                            style = androidx.compose.ui.text.TextStyle(platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false),
                                lineHeight = 10.sp, lineHeightStyle = androidx.compose.ui.text.style.LineHeightStyle(androidx.compose.ui.text.style.LineHeightStyle.Alignment.Center, androidx.compose.ui.text.style.LineHeightStyle.Trim.Both)))
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- paged product grid

/** Loads 20 products at a time; the next page starts 6 items before the end (as in the MAUI lists). */
/** Lists of the main page that outlive a visit to another page (scoped to the main page's back-stack entry). */
class ShopKeep : androidx.lifecycle.ViewModel() {
    val banners = mutableStateOf<List<Banner>>(emptyList())
    val home = Pager { AppState.shop.products(AppState.userId, null, it) }
    val categories = mutableStateOf<List<Category>?>(null)
    val selectedCategory = mutableStateOf<Category?>(null)
    private val byCategory = mutableMapOf<Long?, Pager>()
    fun categoryPager(c: Category?) = byCategory.getOrPut(c?.categoryId) { Pager { off -> AppState.shop.products(AppState.userId, c?.categoryId, off) } }
}

class Pager(private val load: suspend (offset: Int) -> ApiResult<List<Product>>) {
    val items = mutableStateListOf<Product>()
    val liked = mutableStateMapOf<Long, Boolean>()
    var loading by mutableStateOf(false); private set
    var refreshing by mutableStateOf(false)
    var error by mutableStateOf<String?>(null); private set
    private var end = false
    suspend fun reset() { items.clear(); liked.clear(); end = false; error = null; more() }
    suspend fun more() {
        if (loading || end) return
        loading = true
        val r = load(items.size)
        if (r.ok) { val page = r.data.orEmpty(); page.forEach { liked[it.id] = it.liked }; items += page.filter { p -> items.none { it.id == p.id } }; if (page.size < 20) end = true }
        else error = r.message ?: "—"
        loading = false
    }
}

@Composable
fun ProductGrid(pager: Pager, header: LazyGridScope.() -> Unit = {}, empty: String, emptyView: (@Composable () -> Unit)? = null, onRefresh: (suspend () -> Unit)? = null, state: androidx.compose.foundation.lazy.grid.LazyGridState = rememberLazyGridState()) {
    val nav = LocalNav.current
    val scope = rememberCoroutineScope()
    val done = l("Savatchaga qo‘shildi", "Добавлено в корзину", "Added to the cart")
    val failed = stringResource(R.string.CouldNotAddTheProductToTheCart)
    val nearEnd by remember { derivedStateOf { val last = state.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0; last >= state.layoutInfo.totalItemsCount - 6 } }
    LaunchedEffect(nearEnd) { if (nearEnd && pager.items.isNotEmpty()) pager.more() }
    val grid = @Composable {
        LazyVerticalGrid(GridCells.Fixed(2), state = state, contentPadding = PaddingValues(start = 4.dp, top = 10.dp, end = 4.dp, bottom = 8.dp), modifier = Modifier.fillMaxSize().background(Color.White)) {
            header()
            items(pager.items, key = { it.id }) { p ->
                ProductCard(p, pager.liked[p.id] == true,
                    onOpen = { nav.navigate(R_.product(p.id)) },
                    onLike = { scope.launch { toggleFavorite(p.id, pager.liked[p.id] == true)?.let { pager.liked[p.id] = it } } },
                    onAdd = { scope.addToCart(p.id, 1, done, failed) })
            }
            if (pager.loading) item(span = { GridItemSpan(2) }) { Loading(Modifier.fillMaxWidth().height(80.dp)) }
            if (!pager.loading && pager.items.isEmpty()) item(span = { GridItemSpan(2) }) {
                if (emptyView != null && pager.error == null) emptyView() else EmptyState(pager.error ?: empty, stringResource(R.string.CatalogRetry).takeIf { pager.error != null }, { scope.launch { pager.reset() } }, Modifier.fillMaxWidth().height(260.dp))
            }
        }
    }
    if (onRefresh == null) grid()
    else PullToRefreshBox(isRefreshing = pager.refreshing, onRefresh = { Haptics.like(); scope.launch { pager.refreshing = true; onRefresh(); pager.refreshing = false } }) { grid() }
}

// ---------------------------------------------------------------- home

/**
 * MAUI MainPage: fixed header (location icon, "Hudud" / "Qashqadaryo"), then a scrolling list whose header holds the
 * search bar and the red banner carousel; products 2 per row; the search bar sticks to the top after scrolling.
 */
@Composable
fun HomeTab(openCatalog: () -> Unit) {
    val nav = LocalNav.current
    // Kept in a ViewModel of the main page, so coming back (or swiping back) shows the list at once instead of reloading it.
    val keep: ShopKeep = androidx.lifecycle.viewmodel.compose.viewModel()
    var banners by keep.banners
    val pager = keep.home
    val grid = rememberLazyGridState()
    val scope = rememberCoroutineScope()
    suspend fun load() { banners = AppState.shop.banners().data.orEmpty(); pager.reset() }
    LaunchedEffect(Unit) { if (pager.items.isEmpty() || AppState.takeDirty(AppState.Pages.Home)) load() }
    val sticky by remember { derivedStateOf { grid.firstVisibleItemIndex > 0 } }
    Column(Modifier.fillMaxSize().background(Color.White).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            MauiImage("ic_location.png", Modifier.size(28.dp))
            Column(Modifier.padding(start = 10.dp)) {
                Text(stringResource(R.string.Region), fontSize = 14.sp, fontFamily = MauiFont.SfMedium, color = MauiColor.Gray)
                Text("Qashqadaryo", fontSize = 18.sp, fontFamily = MauiFont.SfMedium, color = Color(0xFF1B2735))
            }
        }
        Box(Modifier.weight(1f).padding(top = 5.dp)) {
            ProductGrid(pager, state = grid, empty = stringResource(R.string.CatalogEmptyProducts), onRefresh = { load() }, header = {
                item(span = { GridItemSpan(2) }) {
                    Column(Modifier.padding(start = 4.dp, end = 4.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                        MauiSearchBar { nav.navigate(R_.Search) }
                        if (banners.isNotEmpty()) BannerCarousel(banners, onOpen = { b -> b.productId?.let { nav.navigate(R_.product(it)) } }) { b ->
                            // "Sotib olish": straight to checkout with this product (MAUI OnPurchaseBanner).
                            if (requireLogin(nav)) scope.launch {
                                val p = b.productId?.let { AppState.shop.product(AppState.userId, it).data } ?: return@launch
                                val u = AppState.user.value
                                val unit = if (AppState.hasTariff && p.tariffPriceInt > 0) p.tariffPriceInt else p.priceInt
                                AppState.checkout = AppState.Checkout(listOf(AppState.CheckoutLine(p, 1, unit)), u?.address.orEmpty(), u?.latitude, u?.longitude, AppState.subscription.value?.subscriptionId?.takeIf { AppState.hasTariff })
                                nav.navigate(R_.Checkout)
                            }
                        }
                    }
                }
            })
            if (sticky) Box(Modifier.fillMaxWidth().background(Color.White).padding(horizontal = 8.dp, vertical = 10.dp)) { MauiSearchBar { nav.navigate(R_.Search) } }
        }
    }
}

/** MAUI SearchBarView: #F7F9FB pill (60 high), search icon, grey "Qidirish", a divider and the filter icon. */
@Composable
fun MauiSearchBar(onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().height(60.dp).clip(RoundedCornerShape(30.dp)).background(Color(0xFFF7F9FB)).clickable(onClick = onClick).padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
        MauiImage("ic_serach.png", Modifier.padding(end = 10.dp).size(24.dp))
        Text(stringResource(R.string.Search), Modifier.weight(1f), fontSize = 17.sp, fontFamily = MauiFont.SfRegular, color = MauiColor.Gray)
        Box(Modifier.width(1.dp).height(40.dp).background(Color(0xFFD9D9D9)))
        MauiImage("ic_filter2.png", Modifier.padding(start = 10.dp).size(24.dp))
    }
}

/** MAUI AdBannerView: red gradient cards (190 high, radius 30), white title, grey "Sotib olish" pill, picture right, dots below. */
@Composable
fun BannerCarousel(banners: List<Banner>, onOpen: (Banner) -> Unit = {}, onBuy: (Banner) -> Unit) {
    val ps = rememberPagerState { banners.size }
    LaunchedEffect(banners.size) { while (banners.size > 1) { kotlinx.coroutines.delay(4000); ps.animateScrollToPage((ps.currentPage + 1) % banners.size) } }
    // Pictures from the web admin are 1240 × 340; when every banner has one, the strip keeps that shape (like iPhone and the website).
    val allPictures = banners.all { !it.bannerImage.isNullOrBlank() }
    BoxWithConstraints {
        val cardHeight = if (allPictures) (maxWidth - 4.dp) * 340f / 1240f else 190.dp
        Column {
            HorizontalPager(ps, Modifier.fillMaxWidth().height(cardHeight + 10.dp)) { i ->
                val b = banners[i]
                if (!b.bannerImage.isNullOrBlank()) {
                    coil.compose.AsyncImage(model = imageUrl(b.bannerImage), contentDescription = b.name, contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                        modifier = Modifier.padding(horizontal = 2.dp).fillMaxWidth().height(cardHeight).clip(RoundedCornerShape(if (allPictures) 16.dp else 30.dp))
                            .background(Color(0xFFF3F4F6)).clickable { Haptics.like(); onOpen(b) })
                } else Row(Modifier.padding(horizontal = 2.dp).fillMaxWidth().height(190.dp).clip(RoundedCornerShape(30.dp)).background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0xFFFF4747), Color(0xFFFF666F))))
                    .clickable { onOpen(b) }.padding(start = 24.dp, end = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(Modifier.weight(1.2f), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text(b.shortDescription ?: b.name.orEmpty(), color = Color.White, fontSize = 21.sp, fontFamily = MauiFont.SfBold, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        Box(Modifier.clip(RoundedCornerShape(26.dp)).background(Color(0xFFF2F2F2)).clickable { onBuy(b) }.padding(horizontal = 14.dp, vertical = 6.dp)) {
                            Text(stringResource(R.string.Buy), color = Color(0xFF252B33), fontSize = 17.sp, fontFamily = MauiFont.SfBold)
                        }
                    }
                    Box(Modifier.weight(0.8f), contentAlignment = Alignment.Center) {
                        coil.compose.AsyncImage(model = imageUrl(b.imageUrl), contentDescription = null, contentScale = androidx.compose.ui.layout.ContentScale.Fit, modifier = Modifier.size(width = 145.dp, height = 165.dp))
                    }
                }
            }
            Row(Modifier.align(Alignment.CenterHorizontally).offset(y = if (allPictures) 2.dp else (-23).dp).clip(RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp)).background(Color.White).padding(start = 10.dp, top = 6.dp, end = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                repeat(banners.size) { i -> Box(Modifier.width(if (i == ps.currentPage) 30.dp else 12.dp).height(12.dp).clip(RoundedCornerShape(6.dp)).background(if (i == ps.currentPage) MauiColor.Red else Color(0xFFDADADA))) }
            }
        }
    }
}

@Composable
fun Chip(text: String, onClick: () -> Unit) {
    Box(Modifier.clip(RoundedCornerShape(12.dp)).background(Color.White).clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 9.dp)) {
        Text(text, fontSize = 14.sp, color = Brand.Ink, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

/** The customer's latest paid, unfinished order (MAUI OrderProcessView). */
@Composable
fun ActiveOrderCard(o: OrderSummary, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White).clickable(onClick = onClick).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(44.dp).clip(CircleShape).background(Brand.RedSoft), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.LocalShipping, null, tint = Brand.Red) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.Order, o.orderNumber.orEmpty().trimStart('#')), fontWeight = FontWeight.SemiBold, color = Brand.Ink)
            Text(orderStatusText(o.status), color = Brand.Red, fontSize = 13.sp)
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Brand.Gray)
    }
}

// ---------------------------------------------------------------- catalog

/**
 * MAUI CategoryPage: header "Kategoriyalar"; left column (110 wide, #F3F4F6) with every category (selected = white,
 * red bold); right: selected name (20 bold), its sub-categories as 94-wide tiles, products 2 per row (picture 100,
 * name, red "12 000 so’m").
 */
@Composable
fun CatalogTab() {
    val nav = LocalNav.current
    val lang = Language.get(LocalContext.current)
    val scope = rememberCoroutineScope()
    val keep: ShopKeep = androidx.lifecycle.viewmodel.compose.viewModel()
    var all by keep.categories
    var failed by remember { mutableStateOf(false) }
    var selected by keep.selectedCategory
    val pager = remember(selected) { keep.categoryPager(selected) }
    suspend fun load() { val r = AppState.shop.categories(); failed = !r.ok; all = r.data.orEmpty().filter { it.categoryId > 0 }; if (selected == null) selected = all!!.firstOrNull() }
    LaunchedEffect(Unit) { if (all == null) load() }
    LaunchedEffect(pager) { if (selected != null && pager.items.isEmpty()) pager.reset() }
    val grid = rememberLazyGridState()
    val nearEnd by remember { derivedStateOf { (grid.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0) >= grid.layoutInfo.totalItemsCount - 4 } }
    LaunchedEffect(nearEnd) { if (nearEnd && pager.items.isNotEmpty()) pager.more() }
    Column(Modifier.fillMaxSize().background(Color.White).statusBarsPadding()) {
        PageHeader(stringResource(R.string.CatalogTitle))
        Row(Modifier.weight(1f)) {
            LazyColumn(Modifier.width(110.dp).fillMaxSize().background(Color(0xFFF3F4F6))) {
                items(all.orEmpty(), key = { it.categoryId }) { c ->
                    val on = c.categoryId == selected?.categoryId
                    Box(Modifier.fillMaxWidth().heightIn(min = 66.dp).background(if (on) Color.White else Color(0xFFF3F4F6)).clickable { selected = c }.padding(horizontal = 10.dp, vertical = 20.dp), contentAlignment = Alignment.CenterStart) {
                        Text(c.name(lang), fontSize = 14.sp, fontFamily = if (on) MauiFont.SfBold else MauiFont.SfMedium, color = if (on) MauiColor.Red else MauiColor.Title)
                    }
                }
            }
            Box(Modifier.weight(1f).fillMaxSize()) {
                LazyVerticalGrid(GridCells.Fixed(2), state = grid, verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxSize()) {
                    item(span = { GridItemSpan(2) }) {
                        Column(Modifier.padding(horizontal = 12.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            val sel = selected
                            if (sel != null) {
                                Text(sel.name(lang), fontSize = 20.sp, color = MauiColor.Title, fontFamily = MauiFont.SfBold)
                                if (!sel.categoryImageUrl.isNullOrBlank()) coil.compose.AsyncImage(imageUrl(sel.categoryImageUrl), null, Modifier.size(96.dp), contentScale = androidx.compose.ui.layout.ContentScale.Fit)
                                androidx.compose.foundation.layout.FlowRow {
                                    all.orEmpty().filter { it.parentId == sel.categoryId && it.categoryId != sel.categoryId }.forEach { ch ->
                                        Column(Modifier.width(94.dp).clickable { selected = ch }.padding(4.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            coil.compose.AsyncImage(imageUrl(ch.categoryImageUrl), null, Modifier.height(70.dp).fillMaxWidth(), contentScale = androidx.compose.ui.layout.ContentScale.Fit)
                                            Text(ch.name(lang), fontSize = 13.sp, color = MauiColor.Title, textAlign = androidx.compose.ui.text.style.TextAlign.Center, maxLines = 3)
                                        }
                                    }
                                }
                            }
                            if (failed) { Text(stringResource(R.string.CatalogLoadError), color = Color(0xFF666666), fontSize = 14.sp); MauiButton(stringResource(R.string.CatalogRetry), { scope.launch { load() } }) }
                            if (!pager.loading && pager.items.isEmpty() && selected != null) Text(stringResource(R.string.CatalogEmptyProducts), color = Color(0xFF777777), fontSize = 14.sp, modifier = Modifier.padding(vertical = 20.dp))
                        }
                    }
                    items(pager.items, key = { it.id }) { p ->
                        Column(Modifier.clickable { nav.navigate(R_.product(p.id)) }.padding(start = 8.dp, end = 8.dp, bottom = 12.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            coil.compose.AsyncImage(imageUrl(p.firstImage), null, Modifier.height(100.dp).fillMaxWidth(), contentScale = androidx.compose.ui.layout.ContentScale.Fit)
                            Text(p.name.orEmpty(), fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, color = MauiColor.Title, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                            Text(num(p.priceInt) + " so’m", fontSize = 13.sp, color = MauiColor.Red, fontFamily = MauiFont.SfBold)
                        }
                    }
                }
                if (all == null || pager.loading) androidx.compose.material3.CircularProgressIndicator(color = MauiColor.Red, modifier = Modifier.align(Alignment.Center))
            }
        }
    }
}

@Composable
fun ProductListScreen(categoryId: Long, title: String) {
    val nav = LocalNav.current
    val pager = remember { Pager { AppState.shop.products(AppState.userId, categoryId, it) } }
    LaunchedEffect(Unit) { pager.reset() }
    Column(Modifier.fillMaxSize().background(Color(0xFFF6F6F8))) {
        TopBar(title, onBack = { nav.popBackStack() })
        ProductGrid(pager, empty = stringResource(R.string.CatalogEmptyProducts), onRefresh = { pager.reset() })
    }
}

// ---------------------------------------------------------------- favorites

@Composable
fun FavoritesTab() {
    val pager = remember { Pager { AppState.shop.favorites(AppState.userId, it) } }
    LaunchedEffect(Unit) { pager.reset(); AppState.takeDirty(AppState.Pages.Favorites) }
    // MAUI FavoritePage: header without back button, 24 gap, product grid; empty: title 21 + grey hint 16.
    Column(Modifier.fillMaxSize().background(Color.White).statusBarsPadding()) {
        PageHeader(stringResource(R.string.FavoritesTitle))
        Spacer(Modifier.height(24.dp))
        ProductGrid(pager, empty = "", emptyView = {
            Column(Modifier.fillMaxWidth().padding(start = 20.dp, top = 90.dp, end = 20.dp, bottom = 20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.YourFavoritesListIsEmpty), color = MauiColor.Title, fontSize = 21.sp, fontFamily = MauiFont.SfMedium, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                Text(stringResource(R.string.SaveProductsYouLikeWithTheHeartIcon), color = MauiColor.Gray, fontSize = 16.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        }, onRefresh = { pager.reset() })
    }
}

// ---------------------------------------------------------------- search

/**
 * MAUI SearchPage: "Qidiruv" header, pill input (search icon, filter icon), recent searches as rounded chips; while typing,
 * matching history lines; results as product cards 2 per row with 10 spacing; the filter sheet (price from/to, sort, "Filtrlash").
 */
@OptIn(ExperimentalMaterial3Api::class, kotlinx.coroutines.FlowPreview::class)
@Composable
fun SearchScreen() {
    val nav = LocalNav.current
    val ctx = LocalContext.current
    val keyboard = LocalSoftwareKeyboardController.current
    val focus = remember { FocusRequester() }
    val prefs = remember { ctx.getSharedPreferences("ninimum_search", 0) }
    var history by remember { mutableStateOf(prefs.getString("history", "").orEmpty().split('\n').filter { it.isNotBlank() }) }
    var text by rememberSaveable { mutableStateOf("") }
    var query by rememberSaveable { mutableStateOf("") }
    var sort by rememberSaveable { mutableStateOf("") }
    var minPrice by rememberSaveable { mutableStateOf("") }
    var maxPrice by rememberSaveable { mutableStateOf("") }
    var filterOpen by remember { mutableStateOf(false) }
    val pager = remember(query, sort, minPrice, maxPrice) { Pager { AppState.shop.search(AppState.userId, query, it, minPrice = minPrice.toDoubleOrNull(), maxPrice = maxPrice.toDoubleOrNull(), sort = sort) } }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    LaunchedEffect(pager) { if (query.isNotBlank()) pager.reset() }
    fun save(t: String) { history = (listOf(t) + history.filter { !it.equals(t, true) }).take(10); prefs.edit().putString("history", history.joinToString("\n")).apply() }
    fun run(q: String) { val t = q.trim(); if (t.isEmpty()) return; text = t; query = t; keyboard?.hide(); save(t) }
    // Typing searches by itself after a short pause (MAUI debounce).
    LaunchedEffect(Unit) { snapshotFlow { text }.debounce(600).collect { t -> if (t.isBlank()) query = "" else if (t.trim() != query) query = t.trim() } }
    Box(Modifier.fillMaxSize().background(Color.White)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().padding(start = 10.dp, top = 20.dp, end = 10.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
            PageHeader(stringResource(R.string.SearchTitle), onBack = { nav.popBackStack() })
            MauiInput(text, { text = it }, title = stringResource(R.string.SearchForAProduct), leftIcon = "ic_serach.png", leftIconSize = 26.dp, rightIcon = "ic_filter.png", rightIconSize = 30.dp,
                onRightIcon = { filterOpen = true }, onSearch = { run(text) }, focusRequester = focus)
            when {
                text.isBlank() -> Column(Modifier.padding(horizontal = 10.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(stringResource(R.string.RecentSearches), color = MauiColor.Title, fontSize = 17.sp, fontFamily = MauiFont.SfMedium)
                    if (history.isEmpty()) Text(stringResource(R.string.NoRecentSearchesYet), color = MauiColor.Gray, fontSize = 14.sp, fontFamily = MauiFont.SfRegular)
                    else LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(history) { h -> Box(Modifier.clip(RoundedCornerShape(20.dp)).border(1.dp, Color(0xFFDADADA), RoundedCornerShape(20.dp)).clickable { run(h) }.padding(horizontal = 12.dp, vertical = 7.dp)) {
                            Text(h, color = MauiColor.Title, fontSize = 14.sp, fontFamily = MauiFont.SfRegular) } }
                    }
                }
                query.isBlank() || pager.items.isEmpty() && pager.loading.not() && query != text.trim() -> LazyColumn(Modifier.padding(horizontal = 10.dp)) {
                    items(history.filter { it.contains(text.trim(), true) }) { h ->
                        Column(Modifier.fillMaxWidth().clickable { run(h) }.padding(vertical = 8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                MauiImage("ic_serach.png", Modifier.padding(start = 10.dp).size(20.dp))
                                Text(h, Modifier.weight(1f).padding(start = 10.dp), color = MauiColor.Title, fontSize = 14.sp, fontFamily = MauiFont.SfBold)
                                Text("✕", color = MauiColor.Gray, fontSize = 16.sp, modifier = Modifier.padding(end = 10.dp).clickable { history = history - h; prefs.edit().putString("history", history.joinToString("\n")).apply() })
                            }
                            Spacer(Modifier.height(10.dp)); Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFFE5E5E5)))
                        }
                    }
                }
                else -> {
                    val scope = rememberCoroutineScope()
                    val done = ""; val failed = stringResource(R.string.CouldNotAddTheProductToTheCart)
                    LazyVerticalGrid(GridCells.Fixed(2), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(start = 10.dp, top = 10.dp, end = 10.dp, bottom = 20.dp), modifier = Modifier.fillMaxSize()) {
                        items(pager.items, key = { it.id }) { p ->
                            if (p == pager.items.last()) LaunchedEffect(pager.items.size) { pager.more() }
                            ProductCard(p, pager.liked[p.id] == true, onOpen = { save(query); nav.navigate(R_.product(p.id)) },
                                onLike = { scope.launch { toggleFavorite(p.id, pager.liked[p.id] == true)?.let { pager.liked[p.id] = it } } }, onAdd = { scope.addToCart(p.id, 1, done, failed) })
                        }
                        if (pager.loading) item(span = { GridItemSpan(2) }) { Loading(Modifier.fillMaxWidth().height(80.dp)) }
                        if (!pager.loading && pager.items.isEmpty()) item(span = { GridItemSpan(2) }) { Text(l("Hech narsa topilmadi", "Ничего не найдено", "Nothing found"), color = MauiColor.Gray, modifier = Modifier.padding(20.dp)) }
                    }
                }
            }
        }
    }
    if (filterOpen) ModalBottomSheet(onDismissRequest = { filterOpen = false }, containerColor = Color.White, shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
        dragHandle = { Box(Modifier.padding(top = 16.dp).width(40.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(Color(0xFFDADADA))) }) {
        Column(Modifier.padding(start = 14.dp, top = 16.dp, end = 14.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(stringResource(R.string.Price_c09bde), fontSize = 22.sp, color = MauiColor.Title, fontFamily = MauiFont.SfMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                listOf(Triple(minPrice, { v: String -> minPrice = v }, "64 000" to stringResource(R.string.From)), Triple(maxPrice, { v: String -> maxPrice = v }, "71 000" to stringResource(R.string.To))).forEach { (v, set, hint) ->
                    Row(Modifier.weight(1f).height(60.dp).clip(RoundedCornerShape(30.dp)).background(Color(0xFFF7F8FB)).padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) {
                            if (v.isEmpty()) Text(hint.first, color = MauiColor.Gray, fontSize = 17.sp)
                            androidx.compose.foundation.text.BasicTextField(v, { set(it.filter(Char::isDigit)) }, singleLine = true, textStyle = androidx.compose.ui.text.TextStyle(fontSize = 17.sp, color = MauiColor.Gray),
                                keyboardOptions = KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number))
                        }
                        Text(hint.second, color = MauiColor.Gray, fontSize = 13.sp)
                    }
                }
            }
            Text(stringResource(R.string.Sort), fontSize = 22.sp, color = MauiColor.Title, fontFamily = MauiFont.SfMedium)
            listOf("cheap" to R.string.LowestPriceFirst, "expensive" to R.string.HighestPriceFirst, "newest" to R.string.NewestFirst, "oldest" to R.string.OldestFirst).forEach { (k, t) ->
                MauiRadio(stringResource(t), sort == k, { sort = if (sort == k) "" else k })
            }
            MauiButton(stringResource(R.string.Filter), { filterOpen = false; if (text.isNotBlank()) run(text) }, modifier = Modifier.padding(top = 24.dp))
        }
    }
}

/**
 * Update / maintenance message from web admin → Sozlamalar → Ilova (MAUI AppAvailabilityService):
 * force_update N = nothing, O = optional ("Yangilash" / "Keyinroq", once per start), Y = required; maintenance blocks with its message.
 */
@Composable
fun UpdateCheck() {
    val ctx = LocalContext.current
    var config by remember { mutableStateOf<uz.ninimum.shared.AppConfig?>(null) }
    var dismissed by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { config = AppState.shop.appConfig().data }
    val c = config ?: return
    val installed = runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull().orEmpty()
    fun newer(a: String?, b: String): Boolean {
        val x = a.orEmpty().split('.').map { it.toIntOrNull() ?: 0 }; val y = b.split('.').map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(x.size, y.size)) { val d = x.getOrElse(i) { 0 } - y.getOrElse(i) { 0 }; if (d != 0) return d > 0 }
        return false
    }
    val store = { runCatching { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("market://details?id=${ctx.packageName}"))) }
        .onFailure { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://play.google.com/store/apps/details?id=${ctx.packageName}"))) } }
    val maintenance = c.maintenanceYn.equals("Y", true)
    val required = c.forceUpdateYn.equals("Y", true) && newer(c.appVersion, installed)
    val optional = c.forceUpdateYn.equals("O", true) && newer(c.appVersion, installed) && !dismissed
    if (maintenance || required || optional) androidx.compose.material3.AlertDialog(onDismissRequest = {}, containerColor = Color.White,
        title = { Text(if (maintenance) l("Texnik ishlar", "Технические работы", "Maintenance") else l("Yangi versiya mavjud", "Доступна новая версия", "A new version is available"), fontWeight = FontWeight.Bold) },
        text = { Text(if (maintenance) c.maintenanceMessage ?: l("Ilova vaqtincha ishlamayapti. Birozdan keyin qayta urinib ko‘ring.", "Приложение временно недоступно. Попробуйте позже.", "The app is temporarily unavailable. Please try later.")
            else l("Ninimum ilovasining ${c.appVersion} versiyasi chiqdi. Yangilaysizmi?", "Вышла версия Ninimum ${c.appVersion}. Обновить?", "Ninimum ${c.appVersion} is out. Update now?")) },
        confirmButton = { if (!maintenance) androidx.compose.material3.TextButton(onClick = { store() }) { Text(l("Yangilash", "Обновить", "Update"), color = Brand.Red) } },
        dismissButton = { if (optional) androidx.compose.material3.TextButton(onClick = { dismissed = true }) { Text(l("Keyinroq", "Позже", "Later"), color = Brand.Gray) } })
}
