package com.yardspoul.poultryyards.attribution

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** One POST of the install event to the Supabase edge function. Blocking: call it off the main thread. */
internal object EventApi {
    private const val TIMEOUT_MILLIS = 10_000

    /** True when the function accepted the event (2xx). */
    fun send(url: String, anonKey: String, jsonBody: String): Boolean {
        val connection = URL(url).openConnection() as HttpURLConnection
        return try {
            connection.connectTimeout = TIMEOUT_MILLIS
            connection.readTimeout = TIMEOUT_MILLIS
            connection.requestMethod = "POST"
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json")
            connection.setRequestProperty("apikey", anonKey)
            connection.setRequestProperty("Authorization", "Bearer $anonKey")
            connection.outputStream.use { it.write(jsonBody.toByteArray(Charsets.UTF_8)) }
            connection.responseCode in 200..299
        } catch (e: IOException) {
            false
        } finally {
            connection.disconnect()
        }
    }
}
