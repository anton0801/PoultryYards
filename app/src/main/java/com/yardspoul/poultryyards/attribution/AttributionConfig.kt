package com.yardspoul.poultryyards.attribution

object AttributionConfig {
    /**
     * AppsFlyer dashboard → App settings → Dev key. The dev key is per AppsFlyer ACCOUNT, so if the
     * new PoultryYards app sits in the same account as the reference app it is this same value; if
     * it is a different account, replace it with that account's dev key. Without it the SDK is not
     * started.
     */
    const val APPSFLYER_DEV_KEY = "9kbLHWecWGRNvAN9jdEt3G"

    /** The tracker; its campaign links are `TRACKER_URL{sub2}?sub1=…`. */
    const val TRACKER_URL = "https://policyapp.art/"

    /**
     * The link opened in the in-app browser for organic installs (no campaign of their own).
     * Blank means organic installs show the app instead; fill it in to open a page for them.
     */
    const val ORGANIC_WEB_URL = "https://policyapp.art/7nq1HxQL"

    /**
     * First part of the agreed naming `xm_sub2_sub3_sub4_sub5_sub6_sub7`. Campaign names that
     * start with anything else are not in that format, so no subs are taken from them.
     */
    const val NAMING_PREFIX = "xm"

    /**
     * AppsFlyer can attribute an install a little late, so an organic answer from the SDK is asked
     * again from AppsFlyer's server after this delay; a non-organic answer then wins.
     */
    const val ORGANIC_RECHECK_DELAY_MILLIS = 5_000L

    /**
     * How long [Attribution.await] (and so the splash screen) waits for conversion data before
     * going on without it. Covers the SDK's answer, the recheck delay and the recheck request.
     */
    const val TIMEOUT_MILLIS = 20_000L

    /**
     * How long the splash, once attribution is in, waits for the tracker's answer before going on
     * without it. The request itself is not cut short: it still finishes in the background.
     */
    const val TRACKER_TIMEOUT_MILLIS = 15_000L
}
