package com.yardspoul.poultryyards.attribution

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** One GET to the tracker link. Blocking: call it off the main thread. */
internal object TrackerApi {
    private const val TIMEOUT_MILLIS = 10_000

    sealed interface Result {
        /** The tracker took the request; [location] is where it redirects, when it does. */
        data class Sent(val code: Int, val location: String?) : Result
        data class Failed(val reason: String) : Result
    }

    fun send(url: String): Result {
        val connection = URL(url).openConnection() as HttpURLConnection
        return try {
            connection.connectTimeout = TIMEOUT_MILLIS
            connection.readTimeout = TIMEOUT_MILLIS
            // The tracker counts the request when it answers; following its redirect would only
            // download whatever page it points to.
            connection.instanceFollowRedirects = false
            val code = connection.responseCode
            if (code in 200..399) {
                Result.Sent(code, connection.getHeaderField("Location"))
            } else {
                Result.Failed("HTTP $code")
            }
        } catch (e: IOException) {
            Result.Failed(e.toString())
        } finally {
            connection.disconnect()
        }
    }
}
