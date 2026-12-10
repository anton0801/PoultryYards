package com.yardspoul.poultryyards

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Process

/**
 * Restarts the app from scratch, as if the user had killed it and opened it again: a new process,
 * so everything (AppsFlyer, attribution, the tracker request) runs again from the start.
 *
 * It runs in a process of its own (":restart" in the manifest): from there it kills the app's
 * process, opens the app anew and then ends itself. Doing it from the app's own process
 * (`exit(0)` and `startActivity`) races: nothing runs after the exit, and an activity started just
 * before it may be lost with the process. Translucent, so nothing flashes on screen.
 */
class RestartActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pid = intent.getIntExtra(EXTRA_PID, -1)
        if (pid > 0) Process.killProcess(pid)
        startActivity(launchIntent(this))
        finish()
        Runtime.getRuntime().exit(0)
    }

    companion object {
        private const val EXTRA_PID = "pid"

        /** Process name suffix of this activity's process, as declared in the manifest. */
        const val PROCESS_SUFFIX = ":restart"

        fun restart(context: Context) {
            context.startActivity(
                Intent(context, RestartActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    .putExtra(EXTRA_PID, Process.myPid()),
            )
        }

        /** The launcher's own intent, so the app opens in its usual task, which is cleared first. */
        private fun launchIntent(context: Context): Intent {
            val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)
                ?: Intent(context, MainActivity::class.java)
            return intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        }
    }
}
