package uz.ninimum.shared

import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp

/** Android: OkHttp engine. */
fun createApi(): NinimumApi = NinimumApi(HttpClient(OkHttp))
