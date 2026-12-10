package com.yardspoul.poultryyards.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.yardspoul.poultryyards.ui.theme.Palette

/** Shown at launch while attribution and the tracker request are in flight. */
@Composable
fun SplashScreen() {
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Palette.Dark, Palette.Dark2))),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(26.dp),
        ) {
            Text(
                "Poultry Yard",
                color = Color(0xFFFFEDCF),
                fontSize = 30.sp,
                fontWeight = FontWeight(850),
                letterSpacing = (-0.03).em,
            )
            CircularProgressIndicator(
                color = Palette.Gold,
                strokeWidth = 3.dp,
                modifier = Modifier.size(40.dp),
            )
        }
    }
}
