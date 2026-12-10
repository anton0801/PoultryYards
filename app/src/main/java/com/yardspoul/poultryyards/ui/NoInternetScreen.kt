package com.yardspoul.poultryyards.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.yardspoul.poultryyards.ui.theme.Palette
import com.yardspoul.poultryyards.ui.theme.Txt

/**
 * Shown when the device is offline at launch. The connection flow does not resume on its own
 * (see [com.yardspoul.poultryyards.attribution.SplashViewModel]); the button restarts the app so
 * the whole flow runs again.
 */
@Composable
fun NoInternetScreen(onRestart: () -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Palette.Paper)
            .padding(28.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.widthIn(max = 420.dp),
        ) {
            Text("No internet connection", style = Txt.H1, textAlign = TextAlign.Center)
            Text(
                "Check your connection and try again.",
                style = Txt.P,
                textAlign = TextAlign.Center,
            )
            Button(onClick = onRestart, modifier = Modifier.padding(top = 8.dp)) {
                Text("Try again", style = Txt.Button)
            }
        }
    }
}
