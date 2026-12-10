package com.yardspoul.poultryyards

import android.app.Application
import android.os.Build
import com.yardspoul.poultryyards.attribution.Attribution
import com.yardspoul.poultryyards.push.PushService
import java.io.File

class PoultryYardsApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        // The restart helper's process only kills and reopens the app: no SDKs there.
        if (processName().endsWith(RestartActivity.PROCESS_SUFFIX)) return
        Attribution.init(this)
        // The channel the FCM notifications use, so pushes received in the background show up.
        PushService.ensureChannel(this)
    }

    private fun processName(): String =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            getProcessName()
        } else {
            runCatching { File("/proc/self/cmdline").readText().trimEnd('\u0000') }.getOrDefault("")
        }
}
