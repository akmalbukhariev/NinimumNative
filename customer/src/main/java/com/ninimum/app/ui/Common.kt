package com.ninimum.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.ninimum.app.Language
import uz.ninimum.shared.Product

/** Inline text in the app language, like the MAUI L(uz, ru, en) helper (for texts the old resx files don't have). */
@Composable
fun l(uz: String, ru: String, en: String): String = when (Language.get(LocalContext.current)) { "ru" -> ru; "en" -> en; else -> uz }

/** 12000 → "12 000 so‘m" (Uzbek money format of the MAUI app). */
fun money(value: Number?, unit: String = "so‘m"): String = "%,d".format(java.util.Locale.US, (value ?: 0).toLong()).replace(',', ' ') + " " + unit
fun num(value: Number?): String = "%,d".format(java.util.Locale.US, (value ?: 0).toLong()).replace(',', ' ')

/** Server image links are absolute; a relative path gets the Ninimum host. */
fun imageUrl(path: String?): String? = when {
    path.isNullOrBlank() -> null
    path.startsWith("http") -> path
    path.startsWith("/") -> "https://ninimum.uz$path"
    else -> "https://ninimum.uz/uploads/$path"
}

/** "2026-11-29T10:15:00" or epoch ms → "29.11.2026 15:15" (Tashkent). */
fun tashkentTime(value: String?): String {
    if (value.isNullOrBlank()) return "—"
    val zone = java.time.ZoneId.of("Asia/Tashkent")
    val fmt = java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")
    return runCatching { java.time.Instant.ofEpochMilli(value.toLong()).atZone(zone).format(fmt) }
        .recoverCatching { java.time.OffsetDateTime.parse(value).atZoneSameInstant(zone).format(fmt) }
        .recoverCatching { java.time.LocalDateTime.parse(value.replace(' ', 'T').take(19)).format(fmt) }
        .getOrDefault(value)
}

@Composable
fun TopBar(title: String, onBack: (() -> Unit)? = null, actions: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().background(Color.White).statusBarsPadding().height(56.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, null, tint = Brand.Ink) } else Spacer(Modifier.width(12.dp))
        Text(title, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Brand.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        actions()
    }
}

@Composable
fun Loading(modifier: Modifier = Modifier.fillMaxSize()) {
    Box(modifier, contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Brand.Red, strokeWidth = 3.dp) }
}

@Composable
fun EmptyState(text: String, actionText: String? = null, onAction: (() -> Unit)? = null, modifier: Modifier = Modifier.fillMaxSize()) {
    Column(modifier.padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text(text, color = Brand.Gray, textAlign = TextAlign.Center, fontSize = 15.sp)
        if (actionText != null && onAction != null) { Spacer(Modifier.height(12.dp)); TextButton(onClick = onAction) { Text(actionText, color = Brand.Red, fontWeight = FontWeight.SemiBold) } }
    }
}

@Composable
fun RedButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier.fillMaxWidth(), enabled: Boolean = true, busy: Boolean = false, height: Dp = 52.dp) {
    Button(onClick = onClick, enabled = enabled && !busy, modifier = modifier.height(height), shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Brand.Red), contentPadding = PaddingValues(horizontal = 16.dp)) {
        if (busy) CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
        else Text(text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
fun ProductImage(url: String?, modifier: Modifier, corner: Dp = 14.dp) {
    Box(modifier.clip(RoundedCornerShape(corner)).background(Color(0xFFF4F4F6)), contentAlignment = Alignment.Center) {
        AsyncImage(model = imageUrl(url), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
    }
}

/** Price block: normal price, and the tariff price in green when it is lower (as on the MAUI cards). */
@Composable
fun PriceBlock(price: Int, tariffPrice: Int, big: Boolean = false) {
    val hasTariff = tariffPrice in 1 until price
    Column {
        Text(money(price), fontSize = if (big) 22.sp else 16.sp, fontWeight = FontWeight.Bold, color = Brand.Ink)
        if (hasTariff) Text(l("Tarif bilan: ", "С тарифом: ", "With a plan: ") + money(tariffPrice), fontSize = if (big) 14.sp else 12.sp, color = Color(0xFF2E9E5B), fontWeight = FontWeight.SemiBold)
    }
}

/**
 * MAUI MainProductCardView (main page, search, favourites, similar): white cell with a 0.5 #E0E0E0 border, 160 picture
 * with the 35 dark heart button, green-user price, red tariff pill (user + lightning), 2-line title, 14 stars,
 * pink "Savatcha" button.
 */
@Composable
fun ProductCard(p: Product, liked: Boolean, onOpen: () -> Unit, onLike: () -> Unit, onAdd: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.background(Color.White).border(0.5.dp, Color(0xFFE0E0E0)).padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.fillMaxWidth().height(160.dp).clip(RoundedCornerShape(20.dp)).background(Color.White).clickable(onClick = onOpen)) {
            AsyncImage(model = imageUrl(p.firstImage), contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
            Box(Modifier.align(Alignment.TopEnd).padding(top = 6.dp, end = 6.dp).size(35.dp).clip(RoundedCornerShape(16.dp)).background(Color(0x33000000)).clickable { Haptics.like(); onLike() }, contentAlignment = Alignment.Center) {
                MauiImage(if (liked) "liked.png" else "unliked.png", Modifier.size(22.dp))
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.padding(start = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                MauiImage("user_green.png", Modifier.size(16.dp)); Spacer(Modifier.width(4.dp))
                Text(num(p.priceInt), fontSize = 12.sp, fontFamily = MauiFont.SfBold, color = Color(0xFFFF5A52))
            }
            Row(Modifier.clip(RoundedCornerShape(14.dp)).background(Color(0xFFFF5A52)).padding(5.dp), verticalAlignment = Alignment.CenterVertically) {
                MauiImage("user_white.png", Modifier.size(16.dp)); Spacer(Modifier.width(3.dp)); MauiImage("lightning.png", Modifier.size(14.dp)); Spacer(Modifier.width(3.dp))
                Text(num(p.tariffPriceInt), color = Color.White, fontSize = 13.sp, fontFamily = MauiFont.SfBold)
            }
        }
        Text(p.name.orEmpty(), color = Color(0xFF222222), fontSize = 14.sp, fontFamily = MauiFont.SfRegular, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.clickable(onClick = onOpen))
        Row(Modifier.clickable(onClick = onOpen), verticalAlignment = Alignment.CenterVertically) {
            val stars = Math.round(p.averageRating ?: 0.0).toInt()
            repeat(5) { MauiImage(if (it < stars) "star.png" else "star_gray.png", Modifier.padding(end = 2.dp).size(14.dp)) }
            Spacer(Modifier.width(2.dp)); Text("(${p.reviewCount ?: 0})", color = Color(0xFF9C9C9C), fontSize = 13.sp, fontFamily = MauiFont.SfRegular)
        }
        if ((p.stockQuantity ?: 0) > 0) Row(Modifier.fillMaxWidth().height(36.dp).clip(RoundedCornerShape(18.dp)).background(Color(0xFFF8ECEC)).clickable { Haptics.like(); onAdd() }, horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            MauiImage("ic_basket.png", Modifier.size(20.dp), colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(MauiColor.Red)); Spacer(Modifier.width(5.dp))
            Text(androidx.compose.ui.res.stringResource(com.ninimum.app.R.string.Cart), color = MauiColor.Red, fontSize = 15.sp, fontFamily = MauiFont.SfMedium)
        }
    }
}

/** MAUI QuantitySelectorView: #F6F7F9 pill (radius 16), white 40 × 40 − / + boxes (border #D7D7D7), grey number 20; capped at the stock. */
@Composable
fun QuantitySelector(value: Int, max: Int, onChange: (Int) -> Unit, onLimit: () -> Unit = {}) {
    Row(Modifier.clip(RoundedCornerShape(16.dp)).background(Color(0xFFF6F7F9)).padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
        StepBox(plus = false) { if (value > 1) onChange(value - 1) }
        Text("$value", color = Color(0xFF96979B), fontSize = 20.sp, textAlign = TextAlign.Center, modifier = Modifier.width(44.dp))
        StepBox(plus = true) { if (max <= 0 || value < max) onChange(value + 1) else onLimit() }
    }
}

@Composable
private fun StepBox(plus: Boolean, onClick: () -> Unit) {
    Box(Modifier.size(40.dp).clip(RoundedCornerShape(11.dp)).background(Color.White).border(1.5.dp, Color(0xFFD7D7D7), RoundedCornerShape(11.dp)).clickable { Haptics.like(); onClick() }, contentAlignment = Alignment.Center) {
        Box(Modifier.width(22.dp).height(2.dp).clip(RoundedCornerShape(1.dp)).background(Color(0xFF96979B)))
        if (plus) Box(Modifier.width(2.dp).height(22.dp).clip(RoundedCornerShape(1.dp)).background(Color(0xFF96979B)))
    }
}

@Composable
fun StrikePrice(value: Int) = Text(money(value), color = Brand.Gray, fontSize = 13.sp, textDecoration = TextDecoration.LineThrough)

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) = Text(text, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Brand.Ink, modifier = modifier)

/** Plain labelled field for the account forms (MAUI InputView look). */
@Composable
fun Field(value: String, onChange: (String) -> Unit, label: String, type: androidx.compose.ui.text.input.KeyboardType = androidx.compose.ui.text.input.KeyboardType.Text, placeholder: String? = null, hidden: Boolean = false) =
    MauiInput(value, onChange, title = label, keyboard = type, password = hidden)
