package com.yardspoul.poultryyards.attribution

import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * AppsFlyer's conversion data endpoint, the one the SDK itself asks. Used to ask again when the
 * SDK's first answer was organic. Blocking: call it off the main thread.
 */
internal object GcdApi {
    private const val BASE_URL = "https://gcdsdk.appsflyer.com/install_data/v4.0/"
    private const val TIMEOUT_MILLIS = 5_000

    sealed interface Result {
        data class Data(val raw: Map<String, String>) : Result
        data class Failed(val reason: String) : Result
    }

    fun fetch(appId: String, devKey: String, appsFlyerId: String): Result {
        val url = URL(BASE_URL + appId + "?devkey=" + encode(devKey) + "&device_id=" + encode(appsFlyerId))
        val connection = url.openConnection() as HttpURLConnection
        return try {
            connection.connectTimeout = TIMEOUT_MILLIS
            connection.readTimeout = TIMEOUT_MILLIS
            connection.setRequestProperty("Accept", "application/json")
            val code = connection.responseCode
            if (code != HttpURLConnection.HTTP_OK) {
                // 404 means AppsFlyer has no attribution for this install yet.
                Result.Failed("HTTP $code")
            } else {
                val body = connection.inputStream.bufferedReader().use { it.readText() }
                Result.Data(JSONObject(body).toStringMap())
            }
        } catch (e: IOException) {
            Result.Failed(e.toString())
        } catch (e: JSONException) {
            Result.Failed(e.toString())
        } finally {
            connection.disconnect()
        }
    }

    private fun encode(value: String) = URLEncoder.encode(value, "UTF-8")
}

/** JSON nulls are dropped, everything else is kept as its string form, like the SDK's payload. */
internal fun JSONObject.toStringMap(): Map<String, String> = keys().asSequence()
    .mapNotNull { key -> opt(key)?.takeUnless { it == JSONObject.NULL }?.let { key to it.toString() } }
    .toMap()
