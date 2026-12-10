package com.yardspoul.poultryyards.attribution

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.pm.ApplicationInfo
import android.util.Log
import androidx.core.content.edit
import com.appsflyer.AppsFlyerConversionListener
import com.appsflyer.AppsFlyerLib
import com.google.android.gms.ads.identifier.AdvertisingIdClient
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONException
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume

/**
 * Sets up AppsFlyer and works out this install's attribution, together with the advertising id.
 * The SDK itself is started by the activity once the device is online ([start]).
 *
 * When the SDK answers "Organic", AppsFlyer's server is asked again after
 * [AttributionConfig.ORGANIC_RECHECK_DELAY_MILLIS], since attribution can arrive late; a
 * non-organic answer then wins. The outcome is stored, so later launches have it at once and
 * keep it: the SDK alone would go on reporting the cached organic answer.
 *
 * Once that final answer is in, it is sent to the tracker ([AttributionData.trackerUrl]): once per
 * install, retried on later launches until the tracker takes it. Installs without sub2 (organic
 * ones included) have no tracker link, so nothing is sent for them. The splash waits for the
 * tracker's answer through [awaitTracker].
 *
 * When the tracker answers 200..399, the install is a "web" one: the same link is stored and
 * opened in the in-app browser on this and every later launch ([webUrl]). Everyone else gets the
 * game. The link carries this device's Firebase push token in sub1.
 */
object Attribution {
    private const val TAG = "Attribution"
    private const val PREFS = "attribution"
    private const val KEY_CONVERSION = "conversion"
    private const val KEY_TRACKER_SENT = "tracker_sent"

    /** The tracker link to open in the in-app browser; set once the tracker answered 200..399. */
    private const val KEY_WEB_URL = "web_url"

    private class Conversion(val raw: Map<String, String>, val error: String?) {
        val resolved get() = error == null
    }

    /** Wraps the id so "not read yet" (null wrapper) differs from "no id on this device" (null id). */
    private class AdId(val id: String?)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val conversion = MutableStateFlow<Conversion?>(null)
    private val adId = MutableStateFlow<AdId?>(null)

    /** The SDK's organic answer while the recheck runs, so a timeout can still return it. */
    @Volatile
    private var pending: Map<String, String>? = null
    private val resolving = AtomicBoolean(false)
    private val started = AtomicBoolean(false)
    private val installReported = AtomicBoolean(false)
    private val sdkStarted = MutableStateFlow(false)

    @Volatile
    private var sdkInitialized = false

    /** Set by [halt]: this process sends nothing more. */
    @Volatile
    private var halted = false

    /** The tracker link to open in the in-app browser, or null to show the game. */
    @Volatile
    private var webUrlCache: String? = null

    /** This launch's tracker request; null when the SDK is not started, so nothing is sent. */
    @Volatile
    private var trackerRequest: Deferred<TrackerApi.Result?>? = null
    private lateinit var app: Application
    private var debug = false

    /** Null until both the final conversion data (or its error) and the advertising id are in. */
    val data: StateFlow<AttributionData?> = combine(conversion, adId) { conversion, adId ->
        if (conversion == null || adId == null) null else build(conversion, adId)
    }.stateIn(scope, SharingStarted.Eagerly, null)

    fun init(application: Application) {
        if (::app.isInitialized) return
        app = application
        debug = application.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0

        // A link stored on an earlier launch: this install already opens the in-app browser.
        webUrlCache = prefs().getString(KEY_WEB_URL, null)

        loadStored()?.let {
            if (debug) Log.d(TAG, "stored attribution: $it")
            conversion.value = Conversion(it, null)
        }
        scope.launch { adId.value = AdId(readAdvertisingId(application)) }

        if (AttributionConfig.APPSFLYER_DEV_KEY.isBlank()) {
            Log.e(TAG, "AppsFlyer dev key is not set, the SDK is not started")
            if (conversion.value == null) conversion.value = Conversion(emptyMap(), "AppsFlyer dev key is not set")
            return
        }
        AppsFlyerLib.getInstance().apply {
            setDebugLog(debug)
            init(AttributionConfig.APPSFLYER_DEV_KEY, listener, application)
        }
        sdkInitialized = true
        trackerRequest = scope.async { reportToTracker() }
    }

    /**
     * Starts the AppsFlyer SDK. The activity calls it once the device is online, so the install is
     * reported and its conversion data asked for with a connection. Started on every launch even
     * when attribution is stored: AppsFlyer counts sessions from it. Once per process: after that
     * the SDK follows the app's foreground itself. Started from an activity, the SDK needs the
     * activity as its context, not the application.
     */
    fun start(activity: Activity) {
        if (halted || !sdkInitialized || !started.compareAndSet(false, true)) return
        AppsFlyerLib.getInstance().start(activity)
        sdkStarted.value = true
        if (debug) scope.launch { Log.d(TAG, "attribution: ${await()}") }
    }

    /**
     * Ends this process's flow: the device went offline and the app now waits to be restarted.
     * The SDK is not started from here on and the tracker request is not sent from this process
     * (the next launch sends it); a request already on its way still finishes.
     */
    fun halt() {
        halted = true
        if (debug) Log.d(TAG, "halted: no internet, the flow runs again after a restart")
    }

    /**
     * Returns once [start] has run, at once when the SDK is never started (no dev key). The
     * splash calls it before [await], so the wait for conversion data counts from the SDK's start,
     * not from a moment the app spent in the background before the activity could start it.
     */
    suspend fun awaitStarted() {
        if (!sdkInitialized) return
        sdkStarted.first { it }
    }

    /** The tracker link to open in the in-app browser, or null to show the game. */
    fun webUrl(): String? = webUrlCache

    /**
     * Reports this web install to the push backend so the lifecycle (install → register → deposit
     * reminders) can begin for the device. Keyed by the device's AppsFlyer id (external_id), so it
     * is a no-op without one; the FCM push token is sent when available and refreshed by later
     * opens. A no-op too until the Supabase backend is configured ([SupabaseConfig.isConfigured]).
     * Sent at most once per process. Call it when the in-app browser opens.
     */
    suspend fun reportInstall() {
        if (!SupabaseConfig.isConfigured) return // backend not wired up yet
        val current = data.value ?: return
        val externalId = current.appsFlyerId
        if (externalId.isNullOrBlank()) return // the AppsFlyer id is the identity; nothing to key on
        if (!installReported.compareAndSet(false, true)) return
        val token = fetchFcmToken() // best effort: the row self-heals its token on a later open
        val body = JSONObject().apply {
            put("external_id", externalId)
            if (!token.isNullOrEmpty()) put("fcm_token", token)
            put("google_adid", current.googleAdId ?: "")
            put("bundle", current.bundle)
            put("sub2", current.sub2 ?: "")
        }
        val ok = withContext(Dispatchers.IO) {
            EventApi.send(SupabaseConfig.EVENT_URL, SupabaseConfig.ANON_KEY, body.toString())
        }
        if (!ok) {
            installReported.set(false) // let a later open try again
            Log.w(TAG, "install event not accepted")
        } else if (debug) {
            Log.d(TAG, "install event sent")
        }
    }

    /**
     * This device's Firebase push token, or null when it is not available (no Firebase config, or
     * Play services cannot provide one). Blocking on a callback; call it off the main thread.
     */
    private suspend fun fetchFcmToken(): String? = try {
        suspendCancellableCoroutine { cont ->
            FirebaseMessaging.getInstance().token.addOnCompleteListener { task ->
                if (cont.isActive) cont.resume(if (task.isSuccessful) task.result else null)
            }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, "fcm token unavailable", e)
        null
    }

    /**
     * Waits for the final answer (no timeout: a timed-out guess is not sent) and sends it. The
     * answer is final, so its organic flag has already survived the recheck: an organic install
     * goes to [AttributionConfig.ORGANIC_WEB_URL], every other to its assembled campaign link.
     * Returns the tracker's answer, or null when this launch sends nothing.
     */
    private suspend fun reportToTracker(): TrackerApi.Result? {
        if (prefs().getBoolean(KEY_TRACKER_SENT, false)) return null
        // Stored attribution is final at once, but the request waits until the app is online too.
        sdkStarted.first { it }
        val final = data.filterNotNull().first { it.error == null }
        // The push token goes into the link, so the tracker sees it the first time it is contacted.
        val token = fetchFcmToken()
        val url = if (final.isOrganic) organicUrl(final, token) else final.trackerUrl(fcmToken = token)
        if (url == null) {
            if (debug) Log.d(
                TAG,
                if (final.isOrganic) "tracker: no organic url set, nothing to send"
                else "tracker: no sub2 in the naming, nothing to send",
            )
            return null
        }
        if (halted) return null // went offline: sent after the restart instead
        val result = TrackerApi.send(url)
        if (debug) Log.d(TAG, "tracker: $url -> $result")
        if (result is TrackerApi.Result.Sent) {
            // 200..399: a web install. Keep the link so this and every later launch opens it.
            webUrlCache = url
            prefs().edit {
                putBoolean(KEY_TRACKER_SENT, true)
                putString(KEY_WEB_URL, url)
            }
        } else {
            Log.w(TAG, "tracker request failed, retrying on the next launch: $result")
        }
        return result
    }

    /**
     * The organic link with the device params appended (sub1, external_id, google_adid, bundle),
     * or null when no organic link is configured. Organic installs have no campaign subs, so only
     * these device-level values are added; sub1 carries the FCM push token, as in the campaign link.
     */
    private fun organicUrl(data: AttributionData, fcmToken: String?): String? {
        val base = AttributionConfig.ORGANIC_WEB_URL.takeIf { it.isNotBlank() } ?: return null
        val params = linkedMapOf(
            "sub1" to fcmToken.orEmpty(),
            "external_id" to data.appsFlyerId.orEmpty(),
            "google_adid" to data.googleAdId.orEmpty(),
            "bundle" to data.bundle,
        )
        val query = params.entries.joinToString("&") { (key, value) ->
            "$key=${URLEncoder.encode(value, "UTF-8").replace("+", "%20")}"
        }
        val separator = if ('?' in base) '&' else '?'
        return "$base$separator$query"
    }

    /**
     * Waits for this launch's tracker request (for the splash) and returns the tracker's answer.
     * Null when this launch sends nothing (already sent on an earlier launch, no sub2, SDK not
     * started) or when the answer takes longer than [timeoutMillis]. Call it only once [await]
     * gave final data: the request waits for that. After a timeout the request still runs on,
     * so it is counted and marked as sent all the same.
     */
    internal suspend fun awaitTracker(
        timeoutMillis: Long = AttributionConfig.TRACKER_TIMEOUT_MILLIS,
    ): TrackerApi.Result? {
        val request = trackerRequest ?: return null
        return try {
            withTimeoutOrNull(timeoutMillis) { request.await() }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "tracker request crashed", e)
            null
        }
    }

    /** Waits for [data]; on timeout returns what is known so far, with [AttributionData.error] set. */
    suspend fun await(timeoutMillis: Long = AttributionConfig.TIMEOUT_MILLIS): AttributionData =
        withTimeoutOrNull(timeoutMillis) { data.filterNotNull().first() }
            ?: build(
                conversion.value
                    ?: pending?.let { Conversion(it, "Organic recheck unfinished after $timeoutMillis ms") }
                    ?: Conversion(emptyMap(), "No conversion data after $timeoutMillis ms"),
                adId.value ?: AdId(null),
            )

    private fun build(conversion: Conversion, adId: AdId) = AttributionData.from(
        raw = conversion.raw,
        error = conversion.error,
        appsFlyerId = AppsFlyerLib.getInstance().getAppsFlyerUID(app),
        googleAdId = adId.id,
        bundle = app.packageName,
    )

    private suspend fun resolve(sdkRaw: Map<String, String>) {
        if (conversion.value?.resolved == true) return // stored on an earlier launch, or done already
        if (!resolving.compareAndSet(false, true)) return
        try {
            val final = if (sdkRaw["af_status"].equals("Organic", ignoreCase = true)) {
                pending = sdkRaw
                recheck(sdkRaw) ?: sdkRaw
            } else {
                sdkRaw
            }
            store(final)
            conversion.value = Conversion(final, null)
        } finally {
            pending = null
            resolving.set(false)
        }
    }

    /** AppsFlyer's server answer when it is non-organic by now, else null. */
    private suspend fun recheck(sdkRaw: Map<String, String>): Map<String, String>? {
        if (debug) Log.d(TAG, "organic, asking again in ${AttributionConfig.ORGANIC_RECHECK_DELAY_MILLIS} ms")
        delay(AttributionConfig.ORGANIC_RECHECK_DELAY_MILLIS)
        val uid = AppsFlyerLib.getInstance().getAppsFlyerUID(app) ?: return null
        val result = GcdApi.fetch(app.packageName, AttributionConfig.APPSFLYER_DEV_KEY, uid)
        if (debug) Log.d(TAG, "recheck: $result")
        val raw = (result as? GcdApi.Result.Data)?.raw ?: return null
        if (!raw["af_status"].equals("Non-organic", ignoreCase = true)) return null
        // The server's answer has no launch flag; this is still the launch the SDK answered for.
        return raw + ("is_first_launch" to (sdkRaw["is_first_launch"] ?: "true"))
    }

    private fun prefs() = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun store(raw: Map<String, String>) = prefs().edit { putString(KEY_CONVERSION, JSONObject(raw).toString()) }

    private fun loadStored(): Map<String, String>? {
        val json = prefs().getString(KEY_CONVERSION, null) ?: return null
        return try {
            // Stored on an earlier launch, so this one is not the first.
            JSONObject(json).toStringMap() + ("is_first_launch" to "false")
        } catch (e: JSONException) {
            Log.w(TAG, "stored attribution unreadable", e)
            null
        }
    }

    private val listener = object : AppsFlyerConversionListener {
        override fun onConversionDataSuccess(payload: MutableMap<String, Any>?) {
            val raw = payload.orEmpty().mapNotNull { (key, value) -> value?.let { key to it.toString() } }.toMap()
            if (debug) Log.d(TAG, "conversion data: $raw")
            scope.launch { resolve(raw) }
        }

        override fun onConversionDataFail(error: String?) {
            Log.w(TAG, "conversion data failed: $error")
            // Keep data that is already final, and let a running recheck finish.
            if (conversion.value?.resolved == true || resolving.get()) return
            conversion.value = Conversion(emptyMap(), error ?: "Conversion data failed")
        }

        // Only for re-engagement deep links; installs come through onConversionDataSuccess.
        override fun onAppOpenAttribution(payload: MutableMap<String, String>?) = Unit

        override fun onAttributionFailure(error: String?) = Unit
    }

    /** Null when the user opted out of ad personalization or Play services can't give one. */
    private fun readAdvertisingId(context: Context): String? = try {
        val info = AdvertisingIdClient.getAdvertisingIdInfo(context)
        info.id?.takeUnless { info.isLimitAdTrackingEnabled || it.all { c -> c == '0' || c == '-' } }
    } catch (e: Exception) {
        Log.w(TAG, "advertising id unavailable", e)
        null
    }
}
