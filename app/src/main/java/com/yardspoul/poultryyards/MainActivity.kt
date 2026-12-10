package com.yardspoul.poultryyards

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.yardspoul.poultryyards.attribution.Attribution
import com.yardspoul.poultryyards.attribution.SplashViewModel
import com.yardspoul.poultryyards.ui.NoInternetScreen
import com.yardspoul.poultryyards.ui.PoultryYardApp
import com.yardspoul.poultryyards.ui.SplashScreen
import com.yardspoul.poultryyards.ui.theme.PoultryYardsTheme
import com.yardspoul.poultryyards.web.WebViewScreen
import kotlinx.coroutines.launch

/**
 * Before the farm app comes a splash while attribution and the tracker request run, then either
 * the farm (organic install, or no campaign) or the in-app browser (a web install). Offline at
 * launch shows the "no internet" screen until the app is restarted. See [SplashViewModel].
 */
class MainActivity : ComponentActivity() {
    private val farm: FarmViewModel by viewModels()
    private val splash: SplashViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Light icons over the dark header, dark icons over the light page.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        // Start AppsFlyer once the activity is in front, while still on the splash: the install is
        // counted from here, with the activity as context and a connection in hand.
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                if (splash.state.value == SplashViewModel.State.Loading) {
                    Attribution.start(this@MainActivity)
                }
            }
        }
        setContent {
            PoultryYardsTheme {
                val state by splash.state.collectAsStateWithLifecycle()
                when (val current = state) {
                    SplashViewModel.State.Loading -> SplashScreen()
                    SplashViewModel.State.NoInternet -> NoInternetScreen(onRestart = { RestartActivity.restart(this) })
                    is SplashViewModel.State.WebView -> WebViewScreen(current.url)
                    is SplashViewModel.State.Ready -> PoultryYardApp(farm)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        farm.refreshToday()
    }
}
