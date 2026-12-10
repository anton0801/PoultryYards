package com.yardspoul.poultryyards.attribution

import java.net.URLEncoder

enum class InstallStatus { Organic, NonOrganic, Unknown }

/**
 * This install's attribution as AppsFlyer conversion data reports it, plus the ids the tracker
 * needs. Field names differ between networks (Meta sends `adgroup`, others `af_ad`, ...), so each
 * value is taken from the first key that has one. [raw] keeps everything AppsFlyer sent.
 */
data class AttributionData(
    val status: InstallStatus,
    /** The campaign name (naming). Null for organic installs and links without one. */
    val naming: String?,
    /**
     * Subs from a naming like `xm_sub2_sub3_sub4_sub5_sub6_sub7_sub8`, keyed "sub1".."sub8".
     * sub1 is the naming prefix ("xm") and sub8 is optional; empty parts are left out, and the
     * whole map is empty when the naming is in another format.
     */
    val subs: Map<String, String>,
    val mediaSource: String?,
    val channel: String?,
    val campaignId: String?,
    val adset: String?,
    val adsetId: String?,
    val adId: String?,
    val adName: String?,
    val siteId: String?,
    val accountId: String?,
    val keyword: String?,
    val cost: String?,
    val currency: String?,
    val isFirstLaunch: Boolean,
    val appsFlyerId: String?,
    val googleAdId: String?,
    val bundle: String,
    val raw: Map<String, String>,
    /** Why conversion data is missing: the SDK's error or a timeout. Null when it arrived. */
    val error: String?,
) {
    val isOrganic: Boolean get() = status == InstallStatus.Organic

    val sub2: String? get() = subs["sub2"]

    /**
     * Query parameters of the tracker link, in the campaign's order. Every one is sent, empty when
     * there is no value. sub1 carries [fcmToken] (this device's Firebase push token), so the
     * tracker keeps it and its postbacks can name the device to push to; sub8 is in the naming
     * only when the campaign set it.
     */
    fun trackerParams(fcmToken: String? = null): Map<String, String> = buildMap {
        put("sub1", fcmToken.orEmpty())
        for (n in 3..8) put("sub$n", subs["sub$n"].orEmpty())
        put("external_id", appsFlyerId.orEmpty())
        put("google_adid", googleAdId.orEmpty())
        put("bundle", bundle)
    }

    /** `{base}{sub2}?sub1=…`: sub2 names the tracker campaign, so there is no link without it. */
    fun trackerUrl(base: String = AttributionConfig.TRACKER_URL, fcmToken: String? = null): String? {
        val campaign = sub2 ?: return null
        val query = trackerParams(fcmToken).entries.joinToString("&") { (key, value) -> "$key=${encode(value)}" }
        return base.trimEnd('/') + "/" + encode(campaign) + "?" + query
    }

    companion object {
        // Percent-encoding for both path and query: URLEncoder writes spaces as "+", which is only
        // a space in a query, so it becomes %20 (a real "+" is already %2B by then).
        private fun encode(value: String) = URLEncoder.encode(value, "UTF-8").replace("+", "%20")

        /** The naming is `sub1_sub2_…_sub8`, with sub1 the prefix ("xm"); sub8 is optional. */
        private const val FIRST_SUB = 1
        private const val LAST_SUB = 8

        /**
         * Splits `xm_a_b_c_d_e_f_g` into sub1=xm, sub2=a .. sub8=g. Parts past sub8 are dropped, so
         * a value must not contain "_" itself: everything after it would land in the next sub.
         */
        fun parseSubs(naming: String?, prefix: String = AttributionConfig.NAMING_PREFIX): Map<String, String> {
            val parts = naming?.split('_') ?: return emptyMap()
            if (!parts.first().trim().equals(prefix, ignoreCase = true)) return emptyMap()
            return parts.take(LAST_SUB - FIRST_SUB + 1)
                .mapIndexedNotNull { index, part ->
                    part.trim().takeIf { it.isNotEmpty() }?.let { "sub${index + FIRST_SUB}" to it }
                }
                .toMap()
        }

        fun from(
            raw: Map<String, String>,
            error: String?,
            appsFlyerId: String?,
            googleAdId: String?,
            bundle: String,
        ): AttributionData {
            // AppsFlyer fills missing values with "None" or "null" as often as it leaves them out.
            fun pick(vararg keys: String): String? = keys.firstNotNullOfOrNull { key ->
                raw[key]?.trim()?.takeUnless {
                    it.isEmpty() || it.equals("null", ignoreCase = true) || it.equals("none", ignoreCase = true)
                }
            }

            val naming = pick("campaign")
            return AttributionData(
                status = when (raw["af_status"]?.lowercase()) {
                    "organic" -> InstallStatus.Organic
                    "non-organic" -> InstallStatus.NonOrganic
                    else -> InstallStatus.Unknown
                },
                naming = naming,
                subs = parseSubs(naming),
                mediaSource = pick("media_source"),
                channel = pick("af_channel"),
                campaignId = pick("campaign_id", "af_c_id"),
                adset = pick("adset", "af_adset"),
                adsetId = pick("adset_id", "af_adset_id"),
                adId = pick("ad_id", "af_ad_id", "adgroup_id"),
                adName = pick("adgroup", "af_ad"),
                siteId = pick("af_siteid"),
                accountId = pick("account_id"),
                keyword = pick("af_keywords"),
                cost = pick("af_cost_value"),
                currency = pick("af_cost_currency"),
                isFirstLaunch = raw["is_first_launch"].toBoolean(),
                appsFlyerId = appsFlyerId,
                googleAdId = googleAdId,
                bundle = bundle,
                raw = raw,
                error = error,
            )
        }
    }
}
