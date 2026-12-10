package com.yardspoul.poultryyards.attribution

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * What the app shows before the game. Online at launch: the splash, which waits for attribution
 * and after it for the tracker's answer to the request built from it, then the game. Offline at
 * launch, or offline before the splash is done: the "no internet" screen, and that is final for
 * this process. Nothing more runs; only a restart of the app (its button, or the user killing and
 * reopening it) runs the whole flow again. Once the game is up the connection no longer matters.
 */
class SplashViewModel(application: Application) : AndroidViewModel(application) {
    sealed interface State {
        data object Loading : State
        /** Final for this process: only a restart of the app runs the flow again. */
        data object NoInternet : State
        /** The attribution the app goes on with, timeout included. */
        data class Ready(val attribution: AttributionData) : State
        /** A web install: open [url] in the in-app browser instead of the game. */
        data class WebView(val url: String) : State
    }

    private val _state = MutableStateFlow<State>(State.Loading)
    val state: StateFlow<State> = _state.asStateFlow()

    private var flow: Job? = null

    init {
        if (!Connectivity.isOnline(application)) {
            goOffline()
        } else {
            val run = viewModelScope.launch {
                // A web install known from an earlier launch opens straight away, no waiting.
                Attribution.webUrl()?.let {
                    _state.compareAndSet(State.Loading, State.WebView(it))
                    return@launch
                }
                // The activity starts AppsFlyer once it is in front; the wait counts from there.
                Attribution.awaitStarted()
                val data = Attribution.await()
                // Only final data is sent to the tracker; after a timeout there is no request to wait for.
                if (data.error == null) Attribution.awaitTracker()
                // 200..399 from the tracker (organic to its own link, the rest to the campaign one)
                // leaves a link to open; otherwise the game.
                val next = Attribution.webUrl()?.let { State.WebView(it) } ?: State.Ready(data)
                _state.compareAndSet(State.Loading, next)
            }
            flow = run
            val watch = viewModelScope.launch {
                Connectivity.changes(application).collectLatest { online ->
                    // A moment's drop (switching Wi-Fi to mobile data) is not "no internet".
                    if (!online) {
                        delay(OFFLINE_GRACE_MILLIS)
                        goOffline()
                    }
                }
            }
            run.invokeOnCompletion { watch.cancel() }
        }
    }

    private fun goOffline() {
        if (!_state.compareAndSet(State.Loading, State.NoInternet)) return
        flow?.cancel()
        Attribution.halt()
    }

    private companion object {
        const val OFFLINE_GRACE_MILLIS = 2_000L
    }
}
