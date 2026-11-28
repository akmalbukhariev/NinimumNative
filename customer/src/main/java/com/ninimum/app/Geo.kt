package com.ninimum.app

import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import uz.ninimum.shared.NinimumJson

/** Yandex geocoder, same requests as the MAUI app ("lon,lat" order; search limited to Shahrisabz). */
object Geo {
    /** Delivery area for now: Shahrisabz (same box as the MAUI checkout check). */
    fun inArea(lat: Double, lon: Double) = lat in 39.0..39.15 && lon in 66.75..66.95

    private suspend fun first(query: String): JsonObject? = runCatching {
        val text = NinimumApp.instance.api.http.get("https://geocode-maps.yandex.ru/v1/?apikey=${BuildConfig.YANDEX_KEY}&$query&lang=uz_UZ&format=json").bodyAsText()
        NinimumJson.parseToJsonElement(text).jsonObject["response"]!!.jsonObject["GeoObjectCollection"]!!.jsonObject["featureMember"]!!.jsonArray.firstOrNull()?.jsonObject?.get("GeoObject")?.jsonObject
    }.getOrNull()

    suspend fun address(lat: Double, lon: Double): String =
        first("geocode=$lon,$lat")?.let { it["metaDataProperty"]!!.jsonObject["GeocoderMetaData"]!!.jsonObject["text"]!!.jsonPrimitive.content }.orEmpty()

    suspend fun search(text: String): AppState.PickedAddress? {
        val q = java.net.URLEncoder.encode("${text.trim()}, Shahrisabz, Qashqadaryo, Uzbekistan", "UTF-8")
        val g = first("geocode=$q&bbox=66.7500,39.0000~66.9500,39.1500&rspn=1&results=1") ?: return null
        val (lon, lat) = g["Point"]!!.jsonObject["pos"]!!.jsonPrimitive.content.split(' ').map { it.toDouble() }
        return AppState.PickedAddress(g["metaDataProperty"]!!.jsonObject["GeocoderMetaData"]!!.jsonObject["text"]!!.jsonPrimitive.content, lat, lon)
    }
}
