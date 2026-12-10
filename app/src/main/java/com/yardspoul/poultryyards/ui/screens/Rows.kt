package com.yardspoul.poultryyards.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yardspoul.poultryyards.FarmViewModel
import com.yardspoul.poultryyards.data.CareTask
import com.yardspoul.poultryyards.data.Catalog
import com.yardspoul.poultryyards.data.Dates
import com.yardspoul.poultryyards.data.EggEntry
import com.yardspoul.poultryyards.data.FeedMove
import com.yardspoul.poultryyards.data.Fmt
import com.yardspoul.poultryyards.data.HealthRecord
import com.yardspoul.poultryyards.ui.ArtIcon
import com.yardspoul.poultryyards.ui.BtnStyle
import com.yardspoul.poultryyards.ui.EditButton
import com.yardspoul.poultryyards.ui.FarmButton
import com.yardspoul.poultryyards.ui.Layout
import com.yardspoul.poultryyards.ui.LineIcons
import com.yardspoul.poultryyards.ui.Pill
import com.yardspoul.poultryyards.ui.Tile
import com.yardspoul.poultryyards.ui.panelSegment
import com.yardspoul.poultryyards.ui.segOf
import com.yardspoul.poultryyards.ui.theme.Palette
import com.yardspoul.poultryyards.ui.theme.Txt

/** Lays out [rows] as one card with dividers, each row a separate lazy item. */
fun <T> LazyListScope.rowsPanel(rows: List<T>, layout: Layout, row: @Composable (T) -> Unit) {
    itemsIndexed(rows) { index, item ->
        Box(
            Modifier
                .fillMaxWidth()
                .panelSegment(segOf(index, rows.size), layout.rowInset)
                .padding(horizontal = layout.rowInset),
        ) { row(item) }
    }
}

@Composable
fun RecordRow(
    layout: Layout,
    tile: ArtIcon? = null,
    alignTop: Boolean = false,
    lead: (@Composable () -> Unit)? = null,
    trailing: @Composable RowScope.() -> Unit = {},
    body: @Composable ColumnScope.() -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 12.dp),
        verticalAlignment = if (alignTop) Alignment.Top else Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (layout.narrow) 8.dp else 12.dp),
    ) {
        when {
            lead != null -> lead()
            tile != null && !layout.narrow -> Tile(tile)
        }
        Column(Modifier.weight(1f).padding(top = if (alignTop) 4.dp else 0.dp), content = body)
        trailing()
    }
}

@Composable
fun RowTitle(text: String) = Text(text, style = Txt.H3)

@Composable
fun RowSub(text: String) = Text(text, style = Txt.Small)

@Composable
fun RowNote(note: String) {
    if (note.isNotEmpty()) {
        Text(note, style = Txt.P, fontSize = 13.6.sp, lineHeight = 19.sp, modifier = Modifier.padding(top = 7.dp))
    }
}

@Composable
fun RowAmount(text: String, layout: Layout) {
    Text(text, fontSize = if (layout.narrow) 12.8.sp else 14.4.sp, fontWeight = FontWeight.Bold, color = Palette.Ink)
}

@Composable
fun CheckSquare(done: Boolean, description: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    val green = Color(0xFF48613B)
    Box(
        Modifier
            .size(44.dp)
            .clip(shape)
            .background(if (done) green else Color(0xFFFFF4DD))
            .border(1.dp, if (done) green else Color(0xFFB49472), shape)
            .clickable(role = Role.Checkbox, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            LineIcons.Check, null, Modifier.size(22.dp),
            tint = if (done) Color.White else Color(0xFF695333).copy(alpha = 0.42f),
        )
    }
}

@Composable
fun TaskRow(t: CareTask, vm: FarmViewModel, layout: Layout) {
    val today = vm.today
    val status = when {
        t.done -> "Done"
        t.date < today -> "Overdue"
        t.date == today -> "Today"
        else -> Dates.label(t.date)
    }
    RecordRow(
        layout,
        lead = { CheckSquare(t.done, if (t.done) "Reopen task" else "Mark complete") { vm.toggleTask(t.id) } },
        trailing = {
            Pill(status, warn = !t.done && t.date <= today, small = layout.narrow)
            EditButton("Edit task", { vm.taskForm(t.id) })
        },
    ) {
        RowTitle(t.name)
        RowSub(Dates.label(t.date, long = true))
        RowNote(t.note)
    }
}

@Composable
fun FollowUpRow(r: HealthRecord, vm: FarmViewModel, layout: Layout) {
    val today = vm.today
    val status = when {
        r.followUp < today -> "Overdue"
        r.followUp == today -> "Today"
        else -> Dates.label(r.followUp)
    }
    RecordRow(
        layout,
        lead = { CheckSquare(false, "Complete health follow-up") { vm.toggleFollowUp(r.id) } },
        trailing = {
            Pill(status, warn = r.followUp <= today, small = layout.narrow)
            EditButton("Edit health record", { vm.healthForm(null, r.id) })
        },
    ) {
        RowTitle(r.name)
        RowSub("${vm.flockName(r.flock)} · ${Dates.label(r.followUp, long = true)}")
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EggRow(r: EggEntry, vm: FarmViewModel, layout: Layout) {
    val hold = vm.eggHolds(r.date, r.flock)[r.flock]
    RecordRow(
        layout,
        tile = ArtIcon.Egg,
        trailing = {
            RowAmount("${Fmt.int(r.eggs)} eggs", layout)
            EditButton("Edit egg record", { vm.eggForm(r.id) })
        },
    ) {
        RowTitle(vm.flockName(r.flock))
        RowSub(Dates.label(r.date, long = true) + if (r.damaged > 0) " · Damaged ${Fmt.int(r.damaged)}" else "")
        if (hold != null) {
            FlowRow(Modifier.padding(top = 7.dp)) { Pill("Egg hold through ${Dates.label(hold, long = true)}", warn = true) }
        }
        RowNote(r.note)
    }
}

@Composable
fun FeedMoveRow(r: FeedMove, vm: FarmViewModel, layout: Layout) {
    val adds = r.grams > 0
    RecordRow(
        layout,
        tile = ArtIcon.Feed,
        trailing = {
            RowAmount("${if (adds) "+" else "−"}${Fmt.kg(kotlin.math.abs(r.grams))} kg", layout)
            EditButton("Edit stock entry", { vm.moveForm(r.id, adds) })
        },
    ) {
        RowTitle(vm.db.feeds.find { it.id == r.feed }?.name ?: "Feed")
        RowSub("${if (adds) "Add stock" else "Use stock"} · ${Dates.label(r.date, long = true)}")
        RowNote(r.note)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HealthRow(r: HealthRecord, vm: FarmViewModel, layout: Layout) {
    val type = Catalog.healthType(r.type)
    val today = vm.today
    val tags = buildList {
        r.weight?.let { add("Average ${Fmt.int(it)} g" to false) }
        r.birds?.let { add("Birds recorded · ${Fmt.int(it)}" to false) }
        if (r.lot.isNotEmpty()) add("Lot · ${r.lot}" to false)
        if (r.dose.isNotEmpty()) add("Dose recorded · ${r.dose}" to false)
        if (r.eggHold.isNotEmpty()) add("Egg hold through ${Dates.label(r.eggHold, long = true)}" to (r.eggHold >= today))
        if (r.meatHold.isNotEmpty()) add("Meat hold through ${Dates.label(r.meatHold, long = true)}" to (r.meatHold >= today))
    }
    RecordRow(
        layout,
        tile = ArtIcon.Calendar,
        alignTop = true,
        trailing = { EditButton("Edit health record", { vm.healthForm(null, r.id) }) },
    ) {
        RowTitle(r.name)
        RowSub("${type?.name ?: "Record"} · ${vm.flockName(r.flock)} · ${Dates.label(r.date, long = true)}")
        if (tags.isNotEmpty()) {
            FlowRow(
                Modifier.padding(top = 7.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                for ((label, warn) in tags) Pill(label, warn)
            }
        }
        RowNote(r.note)
        if (r.followUp.isNotEmpty()) {
            FlowRow(
                Modifier.padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Text(
                    "${if (r.followDone) "Follow-up completed" else "Follow-up due"} · ${Dates.label(r.followUp, long = true)}",
                    style = Txt.P, fontSize = 13.4.sp,
                    modifier = Modifier.align(Alignment.CenterVertically),
                )
                FarmButton(
                    if (r.followDone) "Reopen" else "Mark done",
                    { vm.toggleFollowUp(r.id) },
                    style = BtnStyle.Secondary,
                    icon = if (r.followDone) null else LineIcons.Check,
                )
            }
        }
    }
}
