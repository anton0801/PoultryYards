package com.yardspoul.poultryyards.ui.theme

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/** Colours from the web version's stylesheet. */
object Palette {
    val Ink = Color(0xFF382518)
    val Mute = Color(0xFF745943)
    val Dark = Color(0xFF302016)
    val Dark2 = Color(0xFF492C18)
    val Paper = Color(0xFFFAF3E6)
    val Panel = Color(0xFFFFFAF1)
    val Line = Color(0xFFE9D9BF)
    val Orange = Color(0xFF9B3E16)
    val Soft = Color(0xFFF9E5BC)
    val Gold = Color(0xFFFFD461)
    val Green = Color(0xFF3E5736)
    val PanelShadow = Color(0x65E9D9BD)
    val InputBorder = Color(0xFFC9AD8B)
    val InputBg = Color(0xFFFFFDF8)
    val ArtBg = Color(0xFFFAEDCC)
    val Error = Color(0xFF9D2C20)
    val TextButton = Color(0xFF8A3918)
}

object Txt {
    val Body = TextStyle(fontSize = 16.sp, lineHeight = 1.45.em, color = Palette.Ink)
    val P = TextStyle(fontSize = 16.sp, lineHeight = 1.45.em, color = Palette.Mute)
    val Small = TextStyle(fontSize = 12.8.sp, lineHeight = 1.35.em, color = Palette.Mute)
    val H1 = TextStyle(
        fontSize = 34.sp, fontWeight = FontWeight(850), letterSpacing = (-0.05).em,
        lineHeight = 1.12.em, color = Palette.Ink,
    )
    val Hero = TextStyle(
        fontSize = 40.sp, fontWeight = FontWeight(900), letterSpacing = (-0.045).em, lineHeight = 1.0.em,
        color = Color(0xFFFFF4DF), shadow = Shadow(Color(0xFF281608), Offset(0f, 6f), 26f),
    )
    val H2 = TextStyle(
        fontSize = 19.sp, fontWeight = FontWeight(810), letterSpacing = (-0.03).em,
        lineHeight = 1.15.em, color = Palette.Ink,
    )
    val H3 = TextStyle(fontSize = 16.sp, fontWeight = FontWeight(780), lineHeight = 1.24.em, color = Palette.Ink)
    val Label = TextStyle(fontSize = 14.sp, fontWeight = FontWeight(740), lineHeight = 1.3.em, color = Palette.Ink)
    val Button = TextStyle(fontSize = 14.4.sp, fontWeight = FontWeight(760), lineHeight = 1.18.em)
}

private val FarmColors = lightColorScheme(
    primary = Palette.Orange,
    onPrimary = Color.White,
    primaryContainer = Palette.Soft,
    onPrimaryContainer = Palette.Ink,
    secondary = Color(0xFF663715),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFF1D6),
    onSecondaryContainer = Color(0xFF663715),
    tertiary = Palette.Green,
    onTertiary = Color.White,
    background = Palette.Paper,
    onBackground = Palette.Ink,
    surface = Palette.Panel,
    onSurface = Palette.Ink,
    surfaceVariant = Color(0xFFEFE3CD),
    onSurfaceVariant = Palette.Mute,
    surfaceContainerLowest = Palette.Panel,
    surfaceContainerLow = Palette.Panel,
    surfaceContainer = Palette.Panel,
    surfaceContainerHigh = Palette.Panel,
    surfaceContainerHighest = Color(0xFFF7EEDD),
    outline = Palette.InputBorder,
    outlineVariant = Palette.Line,
    error = Palette.Error,
)

@Composable
fun PoultryYardsTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = FarmColors) {
        CompositionLocalProvider(LocalTextStyle provides Txt.Body, content = content)
    }
}
