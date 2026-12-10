package com.yardspoul.poultryyards.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yardspoul.poultryyards.ui.theme.Palette
import com.yardspoul.poultryyards.ui.theme.Txt

// ---------- Panels ----------

/** A rounded card with the web version's flat bottom shadow. */
fun Modifier.panel(radius: Dp = 20.dp, color: Color = Palette.Panel): Modifier {
    val shape = RoundedCornerShape(radius)
    return this
        .drawBehind {
            val r = radius.toPx()
            drawRoundRect(Palette.PanelShadow, topLeft = Offset(0f, 4.dp.toPx()), size = size, cornerRadius = CornerRadius(r))
        }
        .clip(shape)
        .background(color)
        .border(1.dp, Palette.Line, shape)
}

enum class Seg { Single, First, Middle, Last }

fun segOf(index: Int, count: Int): Seg = when {
    count == 1 -> Seg.Single
    index == 0 -> Seg.First
    index == count - 1 -> Seg.Last
    else -> Seg.Middle
}

/**
 * One row of a "rows" panel drawn as a separate lazy item: together the segments
 * look like one card with dividers, while the list stays lazy.
 */
fun Modifier.panelSegment(seg: Seg, dividerInset: Dp, radius: Dp = 20.dp): Modifier = drawWithCache {
    val r = radius.toPx()
    val stroke = 1.dp.toPx()
    val ext = r + stroke * 2
    val opensTop = seg == Seg.Middle || seg == Seg.Last
    val opensBottom = seg == Seg.First || seg == Seg.Middle
    val top = if (opensTop) -ext else 0f
    val bottom = if (opensBottom) size.height + ext else size.height
    val body = Path().apply { addRoundRect(RoundRect(0f, top, size.width, bottom, CornerRadius(r))) }
    val edge = Path().apply {
        addRoundRect(RoundRect(stroke / 2, top + stroke / 2, size.width - stroke / 2, bottom - stroke / 2, CornerRadius(r - stroke / 2)))
    }
    val inset = dividerInset.toPx()
    onDrawBehind {
        if (!opensBottom) {
            drawRoundRect(
                Palette.PanelShadow, topLeft = Offset(0f, 4.dp.toPx()),
                size = size, cornerRadius = CornerRadius(r),
            )
        }
        clipRect(0f, 0f, size.width, size.height) {
            drawPath(body, Palette.Panel)
            drawPath(edge, Palette.Line, style = Stroke(stroke))
            if (opensTop) drawLine(Palette.Line, Offset(inset, stroke / 2), Offset(size.width - inset, stroke / 2), stroke)
        }
    }
}

// ---------- Buttons ----------

enum class BtnStyle { Primary, Gold, Secondary, Danger }

@Composable
fun FarmButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: BtnStyle = BtnStyle.Primary,
    icon: ImageVector? = LineIcons.Plus,
    art: ArtIcon? = null,
    enabled: Boolean = true,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val shape = RoundedCornerShape(12.dp)
    val (fill, text, border, shadow) = when (style) {
        BtnStyle.Primary -> listOf(Palette.Orange, Color.White, Color(0xFF843311), Color(0xFF662703))
        BtnStyle.Gold -> listOf(Color(0xFFFFC850), Palette.Dark, Color(0xFFFFE689), Color(0xFFA4511C))
        BtnStyle.Secondary -> listOf(Color(0xFFFFF1D6), Color(0xFF663715), Color(0xFFEBCF9F), Color.Transparent)
        BtnStyle.Danger -> listOf(Color(0xFFFFEDE5), Color(0xFF9A2F24), Color(0xFFEBC2B7), Color.Transparent)
    }
    val shadowDepth = when (style) {
        BtnStyle.Gold -> 3.dp
        BtnStyle.Primary -> 2.dp
        else -> 0.dp
    }
    val background = if (style == BtnStyle.Gold) {
        Modifier.background(Brush.verticalGradient(listOf(Color(0xFFFFE18C), Color(0xFFFFC850))), shape)
    } else {
        Modifier.background(fill, shape)
    }
    Row(
        modifier = modifier
            .offset(y = if (pressed && enabled) 1.dp else 0.dp)
            .alpha(if (enabled) 1f else 0.5f)
            .drawBehind {
                if (shadowDepth > 0.dp) {
                    drawRoundRect(
                        shadow, topLeft = Offset(0f, shadowDepth.toPx()), size = size,
                        cornerRadius = CornerRadius(12.dp.toPx()),
                    )
                }
            }
            .then(background)
            .border(1.dp, border, shape)
            .clip(shape)
            .clickable(interaction, indication = ripple(), enabled = enabled, role = Role.Button, onClick = onClick)
            .defaultMinSize(minHeight = 44.dp)
            .padding(if (style == BtnStyle.Gold) PaddingValues(17.dp, 12.dp) else PaddingValues(15.dp, 10.dp)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    ) {
        if (art != null) {
            Image(painterResource(art.res), null, Modifier.size(25.dp))
        } else if (icon != null) {
            Icon(icon, null, Modifier.size(18.dp), tint = text)
        }
        Text(label, style = Txt.Button, color = text, textAlign = TextAlign.Center)
    }
}

/** Square 44dp button with an icon, like the web version's edit and close buttons. */
@Composable
fun IconBox(icon: ImageVector, description: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier
            .size(44.dp)
            .clip(shape)
            .background(Color(0xFFFFF5E3))
            .border(1.dp, Palette.Line, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, Modifier.size(22.dp), tint = Palette.Mute)
    }
}

@Composable
fun EditButton(description: String, onClick: () -> Unit, modifier: Modifier = Modifier) =
    IconBox(LineIcons.Edit, description, onClick, modifier)

@Composable
fun TextLink(label: String, onClick: () -> Unit) {
    Row(
        Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .defaultMinSize(minHeight = 44.dp)
            .padding(horizontal = 4.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(label, style = Txt.Button, fontSize = 14.sp, color = Palette.TextButton)
        Icon(LineIcons.Chevron, null, Modifier.size(18.dp), tint = Palette.TextButton)
    }
}

// ---------- Small pieces ----------

@Composable
fun Pill(label: String, warn: Boolean = false, small: Boolean = false) {
    Text(
        label,
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(if (warn) Color(0xFFFEE6C6) else Color(0xFFE9EDDB))
            .padding(horizontal = if (small) 6.dp else 9.dp, vertical = 5.dp),
        color = if (warn) Color(0xFF863E17) else Color(0xFF405336),
        fontSize = if (small) 10.6.sp else 12.2.sp,
        fontWeight = FontWeight(780),
        lineHeight = if (small) 12.5.sp else 14.4.sp,
    )
}

@Composable
fun Tile(icon: ArtIcon, size: Dp = 43.dp, art: Dp = 35.dp, radius: Dp = 13.dp) {
    Box(
        Modifier.size(size).clip(RoundedCornerShape(radius)).background(icon.tile),
        contentAlignment = Alignment.Center,
    ) {
        Image(painterResource(icon.res), null, Modifier.size(art))
    }
}

@Composable
fun PageHead(title: String, subtitle: String, narrow: Boolean, action: (@Composable () -> Unit)? = null) {
    if (narrow) {
        Column(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 18.dp)) {
            Text(title, style = Txt.H1)
            Text(subtitle, style = Txt.P, fontSize = 14.7.sp, modifier = Modifier.padding(top = 10.dp))
            if (action != null) {
                Spacer(Modifier.height(13.dp))
                action()
            }
        }
    } else {
        Row(
            Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 18.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, style = Txt.H1)
                Text(subtitle, style = Txt.P, fontSize = 14.7.sp, modifier = Modifier.padding(top = 10.dp))
            }
            action?.invoke()
        }
    }
}

@Composable
fun SectionHead(title: String, action: (@Composable () -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().defaultMinSize(minHeight = 34.dp).padding(bottom = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(title, style = Txt.H2, modifier = Modifier.weight(1f, fill = false))
        action?.invoke()
    }
}

@Composable
fun EmptyPanel(icon: ArtIcon, title: String, copy: String, narrow: Boolean, action: (@Composable () -> Unit)? = null) {
    val content: @Composable RowScope.() -> Unit = {
        Tile(icon)
        Column(Modifier.weight(1f)) {
            Text(title, style = Txt.H3)
            Text(copy, style = Txt.P, fontSize = 14.5.sp, modifier = Modifier.padding(top = 5.dp))
        }
    }
    if (narrow && action != null) {
        Column(
            Modifier.fillMaxWidth().panel().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(15.dp), content = content)
            action()
        }
    } else {
        Row(
            Modifier.fillMaxWidth().panel().defaultMinSize(minHeight = 104.dp).padding(if (narrow) 14.dp else 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(15.dp),
        ) {
            content()
            action?.invoke()
        }
    }
}

@Composable
fun Notice(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFFFFEBCE))
            .border(1.dp, Color(0xFFE6BB85), RoundedCornerShape(12.dp))
            .padding(12.dp),
        fontSize = 13.6.sp,
        lineHeight = 19.sp,
        color = Palette.Ink,
    )
}

/** Segmented control; the selected option gets a raised light background. */
@Composable
fun <T> Segmented(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFFEFE3CD))
            .border(1.dp, Palette.Line, RoundedCornerShape(14.dp))
            .padding(3.dp)
            .height(IntrinsicSize.Min),
    ) {
        for ((value, label) in options) {
            val active = value == selected
            Box(
                Modifier
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(12.dp))
                    .then(if (active) Modifier.background(Palette.Panel) else Modifier)
                    .clickable(role = Role.Tab) { onSelect(value) }
                    .defaultMinSize(minHeight = 44.dp)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(label, style = Txt.Button, color = if (active) Palette.Ink else Color(0xFF694C35))
            }
        }
    }
}

/** Lays [items] out in rows of [columns] equal-width cells. */
@Composable
fun <T> GridRow(items: List<T>, columns: Int, gap: Dp, equalHeight: Boolean = true, cell: @Composable (T) -> Unit) {
    Row(
        Modifier.fillMaxWidth().then(if (equalHeight) Modifier.height(IntrinsicSize.Min) else Modifier),
        horizontalArrangement = Arrangement.spacedBy(gap),
    ) {
        for (item in items) {
            Box(Modifier.weight(1f).then(if (equalHeight) Modifier.fillMaxHeight() else Modifier)) { cell(item) }
        }
        repeat(columns - items.size) { Spacer(Modifier.weight(1f)) }
    }
}

@Composable
fun SpeciesCard(title: String, image: Int, onClick: () -> Unit, modifier: Modifier = Modifier, selected: Boolean = false) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier
            .fillMaxWidth()
            .then(if (selected) Modifier.border(2.dp, Palette.Orange, RoundedCornerShape(18.dp)).padding(3.dp) else Modifier)
            .panel(16.dp)
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        Image(
            painterResource(image), null,
            Modifier.fillMaxWidth().aspectRatio(1.2f).background(Palette.ArtBg),
            contentScale = ContentScale.Crop,
        )
        Box(
            Modifier.fillMaxWidth().defaultMinSize(minHeight = 43.dp).padding(horizontal = 5.dp, vertical = 7.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                title, fontSize = 14.2.sp, fontWeight = FontWeight(770), lineHeight = 16.sp,
                textAlign = TextAlign.Center, color = Palette.Ink,
            )
        }
    }
}

@Composable
fun VSpace(height: Dp) = Spacer(Modifier.height(height))

@Composable
fun HSpace(width: Dp) = Spacer(Modifier.width(width))
