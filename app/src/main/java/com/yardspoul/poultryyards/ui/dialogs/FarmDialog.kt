package com.yardspoul.poultryyards.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.yardspoul.poultryyards.ui.IconBox
import com.yardspoul.poultryyards.ui.LineIcons
import com.yardspoul.poultryyards.ui.LocalLayout
import com.yardspoul.poultryyards.ui.theme.Palette
import com.yardspoul.poultryyards.ui.theme.Txt

/** Modal sheet styled like the web `<dialog>`: sticky title bar, scrolling body. */
@Composable
fun FarmDialog(
    title: String,
    onClose: () -> Unit,
    wide: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val narrow = LocalLayout.current.narrow
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false),
    ) {
        val shape = RoundedCornerShape(23.dp)
        Column(
            Modifier
                .imePadding()
                .padding(horizontal = 14.dp, vertical = 19.dp)
                .widthIn(max = if (wide) 910.dp else 690.dp)
                .fillMaxWidth()
                .shadow(24.dp, shape, ambientColor = Color(0xFF160E09), spotColor = Color(0xFF160E09))
                .clip(shape)
                .background(Palette.Panel)
                .border(1.dp, Color(0xFFAD7544), shape),
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = if (narrow) 13.dp else 21.dp, vertical = if (narrow) 10.dp else 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(title, style = Txt.H2, modifier = Modifier.weight(1f))
                IconBox(LineIcons.Close, "Close", onClose)
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(Palette.Line))
            Column(
                Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(if (narrow) 14.dp else 21.dp),
                content = content,
            )
        }
    }
}

@Composable
fun DialogText(text: String) {
    Text(text, style = Txt.P)
}

/** Right-aligned row of buttons at the bottom of a confirmation. */
@Composable
fun ConfirmActions(content: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(top = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
    ) { content() }
}
