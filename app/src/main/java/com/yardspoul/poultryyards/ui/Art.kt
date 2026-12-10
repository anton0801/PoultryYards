package com.yardspoul.poultryyards.ui

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp
import com.yardspoul.poultryyards.R
import com.yardspoul.poultryyards.data.Catalog

/** Painted 3D-style icons used in tiles, the dock and buttons. */
enum class ArtIcon(@param:DrawableRes val res: Int, val tile: Color) {
    Barn(R.drawable.icon_barn, Color(0xFFF7DFB2)),
    Birds(R.drawable.icon_birds, Color(0xFFF1DFC3)),
    Egg(R.drawable.icon_egg, Color(0xFFFFEBBB)),
    Feed(R.drawable.icon_feed, Color(0xFFE7EAD5)),
    Calendar(R.drawable.icon_calendar, Color(0xFFF9DED3)),
    Backup(R.drawable.icon_backup, Color(0xFFF7DFB2)),
}

object Art {
    private val hens = intArrayOf(
        R.drawable.art_hen_1, R.drawable.art_hen_2, R.drawable.art_hen_3, R.drawable.art_hen_4,
        R.drawable.art_hen_5, R.drawable.art_hen_6, R.drawable.art_hen_7, R.drawable.art_hen_8,
        R.drawable.art_hen_9, R.drawable.art_hen_10, R.drawable.art_hen_11, R.drawable.art_hen_12,
    )

    /** Illustration for a species; chickens have one per listed breed. */
    @DrawableRes
    fun photo(speciesId: String, breed: String? = null): Int {
        if (speciesId == "hen") {
            val position = Catalog.species("hen")?.breeds?.indexOf(breed) ?: -1
            if (position in hens.indices) return hens[position]
        }
        return when (speciesId) {
            "duck" -> R.drawable.art_duck
            "goose" -> R.drawable.art_goose
            "turkey" -> R.drawable.art_turkey
            "quail" -> R.drawable.art_quail
            "guinea" -> R.drawable.art_guinea
            else -> R.drawable.art_hen
        }
    }
}

/** The thin line icons of the web version, rebuilt from the same SVG paths. */
object LineIcons {
    private fun icon(name: String, vararg paths: String): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            for (d in paths) {
                addPath(
                    pathData = addPathNodes(d),
                    fill = null,
                    stroke = SolidColor(Color.Black),
                    strokeLineWidth = 1.65f,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                )
            }
        }.build()

    val Egg = icon("egg", "M20 14a8 8 0 1 1-16 0c0-4.5 4.5-11 8-11s8 6.5 8 11Z")
    val Calendar = icon(
        "calendar",
        "M6 5h12a3 3 0 0 1 3 3v10a3 3 0 0 1-3 3H6a3 3 0 0 1-3-3V8a3 3 0 0 1 3-3Z",
        "M7 3v4m10-4v4M3 10h18m-13 5 2 2 4-4",
    )
    val Plus = icon("plus", "M12 5v14M5 12h14")
    val Chevron = icon("chevron", "m9 6 6 6-6 6")
    val ChevronDown = icon("chevron-down", "m6 9 6 6 6-6")
    val Close = icon("close", "m6 6 12 12M18 6 6 18")
    val Edit = icon("edit", "m14 5 5 5M4 20l5-1L21 7l-4-4L5 15z")
    val Check = icon("check", "m5 12 4 4 10-10")
}
