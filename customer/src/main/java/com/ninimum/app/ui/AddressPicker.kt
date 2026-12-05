package com.ninimum.app.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.maps.android.compose.CameraMoveStartedReason
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.rememberCameraPositionState
import com.ninimum.app.AppState
import com.ninimum.app.Geo
import com.ninimum.app.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

private val Shahrisabz = LatLng(39.0578, 66.8342)
private val AreaBounds = LatLngBounds(LatLng(39.0, 66.75), LatLng(39.15, 66.95))

/**
 * MAUI AddressPage, same behaviour:
 * - map mode (start, after a map move, "Xarita", the keyboard's done key, "Mening joylashuvim"): short white panel with the
 *   address field and red "Saqlash" (and the "no delivery here" note when the pin is outside Shahrisabz);
 * - search mode (tap the field, or drag the panel up): the panel rises to 620 and shows "Xarita", the hint and
 *   "Mening joylashuvim"; "Saqlash" is hidden. "Xarita" / done finds the typed address, moves the map there and goes back to map mode.
 * Moving the map lifts the pin, clears the text, and 0.7 s after the map stops drops the pin and asks Yandex for the address.
 * The map stays inside Shahrisabz. "Saqlash" asks "Is this the correct delivery address?" before returning.
 * The opening page puts its current address in [AppState.addressStart].
 */
@SuppressLint("MissingPermission")
@Composable
fun AddressPickerScreen() {
    val nav = LocalNav.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    val density = LocalDensity.current
    val start = remember { AppState.addressStart.also { AppState.addressStart = null } }
    val startInArea = start != null && Geo.inArea(start.latitude, start.longitude)
    val camera = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(if (startInArea) LatLng(start!!.latitude, start.longitude) else Shahrisabz, if (startInArea) 15f else 13.5f)
    }
    var searchMode by remember { mutableStateOf(false) }
    var text by remember { mutableStateOf(if (startInArea) start!!.address else "") }
    var pending by remember { mutableStateOf(false) }
    var pinUp by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var ready by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    var alert by remember { mutableStateOf<Pair<String, String>?>(null) }
    var dragExtra by remember { mutableFloatStateOf(0f) }
    val fieldFocus = remember { FocusRequester() }
    val center = camera.position.target
    val inArea = Geo.inArea(center.latitude, center.longitude)

    fun setText(value: String) { text = value; pending = false }
    fun hideKeyboard() = focus.clearFocus()
    suspend fun refreshAddress(at: LatLng) {
        val a = Geo.address(at.latitude, at.longitude)
        val now = camera.position.target
        if (now.latitude == at.latitude && now.longitude == at.longitude && !pending) setText(a)
    }
    suspend fun moveTo(at: LatLng, zoom: Float) { camera.move(CameraUpdateFactory.newLatLngZoom(at, zoom)) }

    /** Finds the typed text (only when it was typed); true when the map could move there. */
    suspend fun searchTyped(): Boolean {
        if (!pending) return true
        val q = text.trim()
        if (q.isEmpty()) return false
        busy = true
        val r = Geo.search(q)
        busy = false
        if (r == null || !Geo.inArea(r.latitude, r.longitude)) {
            alert = ctx.getString(R.string.AddressNotFound) to ctx.getString(R.string.EnterADistrictStreetHouseOrLandmarkIn); return false
        }
        moveTo(LatLng(r.latitude, r.longitude), 15f)
        setText(r.address)
        return true
    }
    /** "Xarita" and the keyboard's done key. */
    fun searchThenMap() = scope.launch { hideKeyboard(); searchMode = !searchTyped() }

    fun goToMyLocation() = scope.launch {
        busy = true
        val loc = runCatching { LocationServices.getFusedLocationProviderClient(ctx).getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null).await() }.getOrNull()
        busy = false
        when {
            loc == null -> alert = ctx.getString(R.string.Location) to ctx.getString(R.string.CouldNotDetermineYourCurrentLocation)
            !Geo.inArea(loc.latitude, loc.longitude) -> alert = ctx.getString(R.string.QashqadaryoRegion) to ctx.getString(R.string.ForNowAnAddressCanOnlyBeSelected)
            else -> { val at = LatLng(loc.latitude, loc.longitude); moveTo(at, 15f); setText(""); refreshAddress(at); searchMode = false }
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) goToMyLocation() else alert = ctx.getString(R.string.LocationPermission) to ctx.getString(R.string.LocationPermissionMessage)
    }
    fun myLocation() {
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) goToMyLocation()
        else permission.launch(Manifest.permission.ACCESS_FINE_LOCATION)
    }

    // Saved coordinates first (1 km), then the saved address text, else Shahrisabz (3 km).
    LaunchedEffect(Unit) {
        when {
            startInArea -> if (start!!.address.isBlank()) refreshAddress(camera.position.target)
            start != null && start.address.isNotBlank() -> Geo.search(start.address)?.takeIf { Geo.inArea(it.latitude, it.longitude) }
                ?.let { moveTo(LatLng(it.latitude, it.longitude), 15f); setText(it.address) } ?: refreshAddress(Shahrisabz)
            else -> refreshAddress(Shahrisabz)
        }
        ready = true
    }
    // The person moves the map: pin up and text cleared; 0.7 s after it stops: pin down, address, map mode.
    LaunchedEffect(camera.isMoving) {
        if (camera.isMoving) {
            if (camera.cameraMoveStartedReason == CameraMoveStartedReason.GESTURE) { pinUp = true; setText("") }
        } else if (pinUp) {
            delay(700)
            pinUp = false
            refreshAddress(camera.position.target)
            hideKeyboard(); searchMode = false
        }
    }

    val pinLift by animateDpAsState(if (pinUp) (-10).dp else 0.dp, tween(100), label = "pin")
    Column(Modifier.fillMaxSize().background(Color.White).statusBarsPadding()) {
        PageHeader(stringResource(R.string.DeliveryAddress), onBack = { nav.popBackStack() }, modifier = Modifier.height(50.dp))
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val mapModeHeight = if (inArea || !ready) 220.dp else 300.dp
            val target = if (searchMode) 620.dp else mapModeHeight
            val animated by animateDpAsState(target, tween(180), label = "panel")
            val dragged = with(density) { dragExtra.toDp() }
            val panelHeight = (animated + dragged).coerceIn(mapModeHeight, minOf(620.dp, maxHeight))

            GoogleMap(Modifier.fillMaxSize(), cameraPositionState = camera,
                properties = MapProperties(isMyLocationEnabled = ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED,
                    latLngBoundsForCameraTarget = AreaBounds, minZoomPreference = 12f),
                uiSettings = MapUiSettings(zoomControlsEnabled = false, myLocationButtonEnabled = false))
            Box(Modifier.align(Alignment.TopCenter).padding(top = 14.dp).clip(RoundedCornerShape(16.dp)).background(Color(0xEEFFFFFF)).border(1.dp, Color(0xFFE7E7E7), RoundedCornerShape(16.dp)).padding(horizontal = 12.dp, vertical = 7.dp)) {
                Text("Qashqadaryo • Shahrisabz", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = MauiColor.Title)
            }
            // Centre pin: red 44 circle with a white 14 dot and a 3×24 stick, its tip on the map centre; lifts while the map moves.
            Box(Modifier.align(Alignment.Center).offset(y = (-29).dp + pinLift), contentAlignment = Alignment.TopCenter) {
                Box(Modifier.padding(top = 34.dp).width(3.dp).height(24.dp).background(MauiColor.Red))
                Box(Modifier.size(44.dp).clip(CircleShape).background(MauiColor.Red), contentAlignment = Alignment.Center) { Box(Modifier.size(14.dp).clip(CircleShape).background(Color.White)) }
            }
            if (!searchMode) Box(Modifier.align(Alignment.BottomEnd).padding(end = 20.dp, bottom = panelHeight + 20.dp).size(58.dp).shadow(6.dp, CircleShape).clip(CircleShape).background(Color.White)
                .clickable { Haptics.click(); myLocation() }, contentAlignment = Alignment.Center) {
                Text("➤", Modifier.rotate(-45f), fontSize = 30.sp, color = MauiColor.Title)
            }
            // White panel; drag it up for search mode, down for the map (MAUI switches at 450).
            Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(panelHeight)
                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).background(Color.White)
                .draggable(rememberDraggableState { d -> dragExtra -= d }, Orientation.Vertical, onDragStopped = {
                    val h = panelHeight
                    dragExtra = 0f
                    if (h > 450.dp) searchMode = true else { hideKeyboard(); searchMode = false }
                })
                .navigationBarsPadding().padding(start = 24.dp, top = 12.dp, end = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(Modifier.align(Alignment.CenterHorizontally).width(54.dp).height(5.dp).clip(RoundedCornerShape(3.dp)).background(Color(0xFFBDBDBD)))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.weight(1f).height(56.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFFEDEDF0)).padding(horizontal = 14.dp), contentAlignment = Alignment.CenterStart) {
                        if (text.isEmpty()) Text(stringResource(R.string.WhereShouldTheOrderBeDelivered) + " *", fontSize = 17.sp, color = Color(0xFF8F8F99), maxLines = 1)
                        BasicTextField(text, { text = it; pending = true }, singleLine = true, textStyle = TextStyle(fontSize = 17.sp, color = MauiColor.Title), cursorBrush = SolidColor(MauiColor.Red),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { searchThenMap() }),
                            modifier = Modifier.fillMaxWidth().focusRequester(fieldFocus).onFocusChanged { if (it.isFocused) searchMode = true })
                    }
                    if (searchMode) Text(stringResource(R.string.Map), Modifier.width(80.dp).clickable { Haptics.click(); searchThenMap() }, fontSize = 17.sp, color = Color(0xFF111111), textAlign = TextAlign.Center)
                }
                if (searchMode) {
                    Text(stringResource(R.string.QashqadaryoDistrictStreetHouseOrNearbyLandmark), fontSize = 16.sp, color = Color(0xFF8F8F99))
                    Row(Modifier.fillMaxWidth().height(56.dp).clickable { Haptics.click(); hideKeyboard(); searchMode = false; myLocation() }, verticalAlignment = Alignment.CenterVertically) {
                        Text("➤", Modifier.width(40.dp).rotate(-45f), fontSize = 28.sp, color = MauiColor.Title)
                        Text(stringResource(R.string.MyLocation), Modifier.weight(1f), fontSize = 19.sp, color = MauiColor.Title)
                        Text("›", fontSize = 34.sp, color = Color(0xFF8F8F99))
                    }
                    Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFFE5E5E5)))
                } else {
                    if (ready && !inArea) Text(stringResource(R.string.DeliveryIsNotAvailableHereYetChooseAnother).replace("\\n", "\n"), fontSize = 16.sp, color = Color(0xFFB00000))
                    Box(Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(12.dp)).background(MauiColor.Red).clickable {
                        Haptics.click()
                        scope.launch {
                            if (pending && !searchTyped()) return@launch
                            if (!Geo.inArea(camera.position.target.latitude, camera.position.target.longitude) || text.isBlank())
                                alert = ctx.getString(R.string.Address) to ctx.getString(R.string.PleaseSelectADeliveryAddress)
                            else confirm = true
                        }
                    }, contentAlignment = Alignment.Center) { Text(stringResource(R.string.Save), fontSize = 17.sp, color = Color.White) }
                }
                Spacer(Modifier.height(8.dp))
            }
            MauiLoading(busy)
        }
    }
    if (confirm) AlertDialog(onDismissRequest = { confirm = false }, containerColor = Color.White,
        title = { Text(stringResource(R.string.ConfirmAddress), fontWeight = FontWeight.Bold) },
        text = { Text(stringResource(R.string.IsThisTheCorrectDeliveryAddress)) },
        confirmButton = { TextButton(onClick = {
            confirm = false
            val t = camera.position.target
            AppState.pickedAddress.value = AppState.PickedAddress(text, t.latitude, t.longitude)
            nav.popBackStack()
        }) { Text(stringResource(R.string.Yes), color = MauiColor.Red) } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text(stringResource(R.string.No), color = MauiColor.Gray) } })
    alert?.let { (title, message) ->
        AlertDialog(onDismissRequest = { alert = null }, containerColor = Color.White,
            title = { Text(title, fontWeight = FontWeight.Bold) }, text = { Text(message) },
            confirmButton = { TextButton(onClick = { alert = null }) { Text(stringResource(R.string.Ok), color = MauiColor.Red) } })
    }
}
