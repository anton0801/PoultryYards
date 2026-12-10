package com.yardspoul.poultryyards.attribution

/**
 * Where the app reports its install so the push backend can start the lifecycle for the device.
 * These point at PoultryYards' OWN (new) Supabase project — fill them in once it exists:
 * [URL] = Project settings → Data API → Project URL, [ANON_KEY] = the project's public anon key.
 * While [URL] is blank the install report is skipped (see [Attribution.reportInstall]), so the app
 * runs fine before the backend is set up.
 */
object SupabaseConfig {
    private const val URL = "https://gjtfutruruspkfkibrcc.supabase.co"

    /** Public anon key — safe to ship in the app; the `event` function accepts it as the bearer. */
    const val ANON_KEY = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJzdXBhYmFzZSIsInJlZiI6ImdqdGZ1dHJ1cnVzcGtma2licmNjIiwicm9sZSI6ImFub24iLCJpYXQiOjE3OTY5MjAwNDksImV4cCI6MjExMjQ5NjA0OX0.D0qgtuFPE1YN1tLdr5Xj7NDkyDa2HD_ViNMFkqDJLFQ"

    /** The install-event Edge Function. */
    const val EVENT_URL = "$URL/functions/v1/event"

    /** True once the backend is configured; the install report is a no-op until then. */
    val isConfigured: Boolean get() = URL.isNotBlank() && ANON_KEY.isNotBlank()
}
