package com.yardspoul.poultryyards.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.yardspoul.poultryyards.FarmViewModel
import com.yardspoul.poultryyards.Page
import com.yardspoul.poultryyards.R
import com.yardspoul.poultryyards.data.Catalog
import com.yardspoul.poultryyards.data.Dates
import com.yardspoul.poultryyards.data.Feed
import com.yardspoul.poultryyards.data.Flock
import com.yardspoul.poultryyards.data.Fmt
import com.yardspoul.poultryyards.data.IncubationBatch
import com.yardspoul.poultryyards.ui.Art
import com.yardspoul.poultryyards.ui.ArtIcon
import com.yardspoul.poultryyards.ui.BtnStyle
import com.yardspoul.poultryyards.ui.EditButton
import com.yardspoul.poultryyards.ui.EmptyPanel
import com.yardspoul.poultryyards.ui.FarmButton
import com.yardspoul.poultryyards.ui.GridRow
import com.yardspoul.poultryyards.ui.Layout
import com.yardspoul.poultryyards.ui.LineIcons
import com.yardspoul.poultryyards.ui.PageHead
import com.yardspoul.poultryyards.ui.Pill
import com.yardspoul.poultryyards.ui.SectionHead
import com.yardspoul.poultryyards.ui.Segmented
import com.yardspoul.poultryyards.ui.SelectField
import com.yardspoul.poultryyards.ui.SpeciesCard
import com.yardspoul.poultryyards.ui.TextLink
import com.yardspoul.poultryyards.ui.Tile
import com.yardspoul.poultryyards.ui.VSpace
import com.yardspoul.poultryyards.ui.panel
import com.yardspoul.poultryyards.ui.theme.Palette
import com.yardspoul.poultryyards.ui.theme.Txt

// ---------- Shared page pieces ----------

private fun LazyListScope.gap(height: Int) = item { VSpace(height.dp) }

private fun <T> LazyListScope.grid(list: List<T>, columns: Int, gap: Int, card: @Composable (T) -> Unit) {
    val rows = list.chunked(columns)
    items(rows) { row ->
        Column {
            GridRow(row, columns, gap.dp) { card(it) }
            if (row !== rows.last()) VSpace(gap.dp)
        }
    }
}

@Composable
private fun Toolbar(layout: Layout, content: @Composable () -> Unit) {
    if (layout.narrow) {
        Column(Modifier.fillMaxWidth().padding(bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { content() }
    } else {
        Row(
            Modifier.fillMaxWidth().padding(bottom = 20.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) { content() }
    }
}

@Composable
private fun ToolbarSelect(label: String, value: String, options: List<Pair<String, String>>, all: String, onSelect: (String) -> Unit) {
    Column(Modifier.widthIn(min = 220.dp, max = 360.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(label, fontSize = 13.4.sp, fontWeight = FontWeight(710), color = Palette.Ink)
        SelectField(value, options, onSelect, placeholder = all)
    }
}

@Composable
private fun EggTabs(vm: FarmViewModel) {
    Segmented(
        listOf(Page.Entries to "Egg log", Page.Incubation to "Incubation"),
        vm.page, vm::go, Modifier.padding(bottom = 20.dp),
    )
}

@Composable
private fun CareTabs(vm: FarmViewModel) {
    Segmented(
        listOf(Page.Tasks to "Tasks", Page.Health to "Health log"),
        vm.page, vm::go, Modifier.padding(bottom = 20.dp),
    )
}

@Composable
private fun Eyebrow(text: String) {
    Text(text, fontSize = 12.8.sp, fontWeight = FontWeight(680), color = Palette.Mute, modifier = Modifier.padding(bottom = 5.dp))
}

private fun LazyListScope.speciesGrid(vm: FarmViewModel, layout: Layout) =
    grid(Catalog.species, layout.speciesColumns, 9) { s ->
        SpeciesCard(s.name, Art.photo(s.id), { vm.chooseBreed(s.id) })
    }

// ---------- Home ----------

fun LazyListScope.homePage(vm: FarmViewModel, layout: Layout) {
    item { Hero(vm, layout) }
    gap(28)
    item { SectionHead("Farm at a glance") }
    val db = vm.db
    val today = vm.today
    val active = vm.currentFlocks()
    val stats = listOf(
        Stat(
            ArtIcon.Birds, "Flocks", Fmt.int(db.flocks.sumOf { it.count.toLong() }),
            if (active.isNotEmpty()) "Active flocks · ${active.size}" else "No flocks yet", Page.Flocks,
        ),
        Stat(
            ArtIcon.Egg, "Eggs today", Fmt.int(db.entries.filter { it.date == today }.sumOf { it.eggs.toLong() }),
            "Collected today", Page.Entries,
        ),
        Stat(
            ArtIcon.Feed, "Feed on hand", "${Fmt.kg(db.feeds.sumOf { db.balance(it.id) })} kg",
            if (db.feeds.isNotEmpty()) "Feed types · ${db.feeds.size}" else "No feed in stock yet", Page.Feeds,
        ),
        Stat(
            ArtIcon.Calendar, "Care due",
            Fmt.int(vm.openTasks().count { it.date <= today } + vm.followUps().count { it.followUp <= today }),
            "Tasks and follow-ups due", Page.Tasks,
        ),
    )
    grid(stats, layout.statsColumns, if (layout.narrow) 8 else 13) { StatCard(it, vm, layout) }
    gap(28)
    item { SectionHead("Poultry species") }
    speciesGrid(vm, layout)
    gap(31)
    item { SectionHead("Upcoming care") { TextLink("View care") { vm.go(Page.Tasks) } } }
    val upcoming = (
        vm.openTasks().take(3).map { it.date to it } +
            vm.followUps().take(3).map { it.followUp to it }
        ).sortedBy { it.first }.take(3).map { it.second }
    if (upcoming.isEmpty()) {
        item {
            EmptyPanel(ArtIcon.Calendar, "No tasks yet", "Add a task and set a due date.", layout.narrow) {
                FarmButton("Add a task", { vm.taskForm(null) }, style = BtnStyle.Secondary)
            }
        }
    } else {
        rowsPanel(upcoming, layout) { record ->
            when (record) {
                is com.yardspoul.poultryyards.data.CareTask -> TaskRow(record, vm, layout)
                is com.yardspoul.poultryyards.data.HealthRecord -> FollowUpRow(record, vm, layout)
            }
        }
    }
}

private data class Stat(val icon: ArtIcon, val title: String, val value: String, val hint: String, val page: Page)

@Composable
private fun StatCard(stat: Stat, vm: FarmViewModel, layout: Layout) {
    val narrow = layout.narrow
    Row(
        Modifier
            .fillMaxSize()
            .panel()
            .clickable(role = Role.Button) { vm.go(stat.page) }
            .defaultMinSize(minHeight = if (narrow) 82.dp else 95.dp)
            .padding(horizontal = if (narrow) 9.dp else 15.dp, vertical = if (narrow) 9.dp else 15.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (narrow) 7.dp else 12.dp),
    ) {
        if (narrow) Tile(stat.icon, size = 32.dp, art = 27.dp, radius = 9.dp) else Tile(stat.icon)
        Column(Modifier.weight(1f)) {
            Text(stat.title, fontSize = if (narrow) 11.7.sp else 12.8.sp, fontWeight = FontWeight(720), color = Palette.Mute, lineHeight = 15.sp)
            Text(
                stat.value, fontSize = if (narrow) 20.8.sp else 24.8.sp, fontWeight = FontWeight.Bold,
                letterSpacing = (-0.045).em, lineHeight = 1.1.em, color = Palette.Ink,
            )
            Text(
                stat.hint, fontSize = if (narrow) 11.sp else 11.7.sp, color = Palette.Mute,
                lineHeight = 14.sp, modifier = Modifier.padding(top = 4.dp),
            )
        }
        if (!narrow) Icon(LineIcons.Chevron, null, Modifier.size(15.dp), tint = Color(0xFF955C32))
    }
}

@Composable
private fun Hero(vm: FarmViewModel, layout: Layout) {
    val hasFlocks = vm.currentFlocks().isNotEmpty()
    val shape = RoundedCornerShape(22.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 360.dp)
            .drawBehind {
                drawRoundRect(
                    Color(0x55D5A973), topLeft = Offset(0f, 6.dp.toPx()), size = size,
                    cornerRadius = CornerRadius(22.dp.toPx()),
                )
            }
            .clip(shape)
            .background(Brush.horizontalGradient(0f to Color(0xFF301B0E), 0.72f to Color(0xFF4B2B16)))
            .border(1.dp, Color(0xFF9A5A30), shape),
    ) {
        Image(
            painterResource(R.drawable.art_hero), null,
            Modifier.matchParentSize(),
            contentScale = ContentScale.Crop,
            alignment = BiasAlignment(0.66f, 0f),
        )
        Box(
            Modifier.matchParentSize().background(
                Brush.verticalGradient(
                    0.12f to Color.Transparent,
                    0.35f to Color(0x4539200C),
                    0.70f to Color(0xCE321A0C),
                    0.99f to Color(0xFA251408),
                )
            )
        )
        Column(
            Modifier
                .align(Alignment.BottomStart)
                .padding(start = if (layout.width < 340.dp) 15.dp else 22.dp, end = 22.dp, top = 19.dp, bottom = 22.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(LineIcons.Calendar, null, Modifier.size(18.dp), tint = Color(0xFFFFDB8A))
                Text(Dates.label(vm.today, long = true), color = Color(0xFFFFDB8A), fontSize = 12.6.sp, fontWeight = FontWeight(720))
            }
            VSpace(8.dp)
            Text("My poultry yard", style = Txt.Hero, fontSize = if (layout.compact) 40.sp else 64.sp)
            Text(
                if (hasFlocks) "Keep track of your flocks, egg collection, feed and daily chores."
                else "Add your first flock to start keeping farm records.",
                color = Color(0xFFFFEBCD), fontSize = 14.4.sp, lineHeight = 20.sp,
                modifier = Modifier.padding(top = 8.dp, bottom = 13.dp).widthIn(max = 320.dp),
            )
            FarmButton(
                if (hasFlocks) "Log egg collection" else "Add a flock",
                { if (hasFlocks) vm.eggForm(null) else vm.flock(null) },
                style = BtnStyle.Gold,
            )
        }
    }
}

// ---------- Flocks ----------

fun LazyListScope.flocksPage(vm: FarmViewModel, layout: Layout) {
    val db = vm.db
    item {
        PageHead("Flocks", "Group birds by breed, age or coop.", layout.narrow) {
            FarmButton("Add a flock", { vm.flock(null) })
        }
    }
    if (db.flocks.isNotEmpty()) {
        item {
            Toolbar(layout) {
                ToolbarSelect("Species", vm.flockFilter, Catalog.species.map { it.id to it.name }, "All species") {
                    vm.flockFilter = it
                }
                Segmented(listOf(false to "Active", true to "Archive"), vm.showArchive, { vm.showArchive = it })
            }
        }
    }
    val source = db.flocks.filter { if (vm.showArchive) it.count == 0 else it.count > 0 }
    val rows = if (vm.flockFilter.isEmpty()) source else source.filter { it.species == vm.flockFilter }
    if (rows.isNotEmpty()) {
        grid(rows, layout.cardColumns, if (layout.compact) 11 else 16) { FlockCard(it, vm, layout) }
        gap(25)
    } else {
        item {
            EmptyPanel(
                ArtIcon.Birds,
                if (vm.showArchive) "No archived flocks" else "No active flocks",
                "Add a flock, choose a breed and enter the number of birds.",
                layout.narrow,
            )
        }
        gap(20)
    }
    if (db.flocks.isEmpty()) {
        gap(11)
        item { SectionHead("Choose a species") }
        speciesGrid(vm, layout)
    }
}

@Composable
private fun FlockCard(f: Flock, vm: FarmViewModel, layout: Layout) {
    val s = Catalog.species(f.species) ?: return
    Column(Modifier.fillMaxSize().panel()) {
        Image(
            painterResource(Art.photo(s.id, f.breed)), null,
            Modifier.fillMaxWidth().height(if (layout.narrow) 160.dp else 185.dp).background(Palette.ArtBg),
            contentScale = ContentScale.Fit,
        )
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f)) {
                    Eyebrow("${s.name} · ${f.breed}")
                    Text(f.name, style = Txt.H2)
                }
                EditButton("Edit flock", { vm.flock(f.id) }, Modifier.padding(top = 0.dp))
            }
            Row(
                Modifier.padding(vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Pill(if (f.count > 0) "${Fmt.int(f.count)} birds" else "Archived")
                if (f.date.isNotEmpty()) {
                    Text("Added · ${Dates.label(f.date, long = true)}", fontSize = 12.8.sp, color = Palette.Mute)
                }
            }
            RowNote(f.note)
            if (f.count > 0) {
                Row(Modifier.padding(top = 15.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FarmButton("Log eggs", { vm.eggForm(f.id) }, style = BtnStyle.Secondary, icon = LineIcons.Egg)
                    FarmButton("Log health", { vm.healthForm(f.id, null) }, style = BtnStyle.Secondary)
                }
            }
        }
    }
}

// ---------- Eggs ----------

fun LazyListScope.eggsPage(vm: FarmViewModel, layout: Layout) {
    val db = vm.db
    val today = vm.today
    item {
        PageHead("Egg log", "Record eggs by flock and count any damaged eggs.", layout.narrow) {
            FarmButton("Log eggs", { vm.eggForm(null) })
        }
    }
    item { EggTabs(vm) }
    val holds = vm.eggHolds(today, vm.eggFilter)
    if (holds.isNotEmpty()) item { HoldNotice(holds, vm) }
    if (db.entries.isEmpty()) {
        item {
            if (db.flocks.isNotEmpty()) {
                EmptyPanel(ArtIcon.Egg, "No egg records yet", "Log your first collection to see daily totals.", layout.narrow)
            } else {
                EmptyPanel(ArtIcon.Egg, "No egg records yet", "Add a flock before logging eggs.", layout.narrow) {
                    FarmButton("Add a flock", { vm.flock(null) }, style = BtnStyle.Secondary)
                }
            }
        }
        return
    }
    val all = db.entries.filter { vm.eggFilter.isEmpty() || it.flock == vm.eggFilter }
    val weekStart = vm.day(-6)
    val rows = all.filter { !vm.eggWeek || (it.date >= weekStart && it.date <= today) }.sortedByDescending { it.date }
    item {
        Toolbar(layout) {
            ToolbarSelect("Flock", vm.eggFilter, db.flocks.map { it.id to it.name }, "All flocks") { vm.eggFilter = it }
            Segmented(listOf(false to "All time", true to "7 days"), vm.eggWeek, { vm.eggWeek = it })
        }
    }
    item {
        val eggs = rows.sumOf { it.eggs.toLong() }
        val damaged = rows.sumOf { it.damaged.toLong() }
        EggSummary(listOf("Collected" to eggs, "Intact" to eggs - damaged, "Damaged" to damaged), layout)
    }
    val samples = (-6..0).map { offset ->
        val day = vm.day(offset)
        val records = all.filter { it.date == day }
        Triple(day, records.sumOf { it.eggs.toLong() }, records.isNotEmpty())
    }
    if (samples.any { it.third }) item { EggChart(samples, layout) }
    item { SectionHead("Collection records") }
    if (rows.isNotEmpty()) {
        rowsPanel(rows, layout) { EggRow(it, vm, layout) }
    } else {
        item { EmptyPanel(ArtIcon.Egg, "No matching records", "Choose a different flock or date range.", layout.narrow) }
    }
}

@Composable
private fun HoldNotice(holds: Map<String, String>, vm: FarmViewModel) {
    Row(
        Modifier
            .padding(bottom = 17.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFFFFEBCE))
            .border(1.dp, Color(0xFFE6BB85), RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("Recorded egg holds", fontSize = 13.6.sp, fontWeight = FontWeight.Bold, color = Palette.Ink)
            for ((flock, hold) in holds) {
                Text(
                    "•  ${vm.flockName(flock)} · through ${Dates.label(hold, long = true)}",
                    fontSize = 13.6.sp, color = Palette.Ink, modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
        TextLink("Health log") { vm.go(Page.Health) }
    }
}

@Composable
private fun EggSummary(cells: List<Pair<String, Long>>, layout: Layout) {
    Row(Modifier.padding(bottom = 17.dp).fillMaxWidth().height(IntrinsicSize.Min).panel()) {
        cells.forEachIndexed { index, (label, value) ->
            if (index > 0) Box(Modifier.width(1.dp).fillMaxHeight().background(Palette.Line))
            Column(Modifier.weight(1f).padding(horizontal = if (layout.narrow) 7.dp else 16.dp, vertical = if (layout.narrow) 10.dp else 16.dp)) {
                Text(label, fontSize = if (layout.narrow) 11.7.sp else 12.8.sp, color = Palette.Mute)
                Text(Fmt.int(value), fontSize = 24.8.sp, fontWeight = FontWeight.Bold, color = Palette.Ink, lineHeight = 1.3.em)
            }
        }
    }
}

@Composable
private fun EggChart(samples: List<Triple<String, Long, Boolean>>, layout: Layout) {
    val max = maxOf(1L, samples.maxOf { it.second })
    Column(Modifier.padding(bottom = 22.dp).fillMaxWidth().panel().padding(18.dp)) {
        Text("Eggs collected in the last 7 days", style = Txt.H2)
        Row(
            Modifier.padding(top = 15.dp).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(if (layout.narrow) 4.dp else 12.dp),
        ) {
            for ((day, amount, recorded) in samples) {
                Column(
                    Modifier
                        .weight(1f)
                        .semantics {
                            contentDescription = "${Dates.label(day)} · ${if (recorded) Fmt.int(amount) else "no record"}"
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        if (recorded) Fmt.int(amount) else "–", fontSize = 12.3.sp, fontWeight = FontWeight(720),
                        color = Palette.Ink, maxLines = 1, textAlign = TextAlign.Center,
                    )
                    Box(
                        Modifier
                            .height(85.dp)
                            .fillMaxWidth(0.65f)
                            .widthIn(max = 30.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(Color(0xFFF5EAD6)),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        val fraction = if (recorded) maxOf(0.03f, amount.toFloat() / max) else 0f
                        if (fraction > 0f) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .fillMaxHeight(fraction)
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(Brush.verticalGradient(listOf(Color(0xFFF6BE50), Color(0xFFBD6223)))),
                            )
                        }
                    }
                    Text("${day.substring(8)}.${day.substring(5, 7)}", fontSize = 10.9.sp, color = Palette.Mute, maxLines = 1)
                }
            }
        }
    }
}

// ---------- Incubation ----------

fun LazyListScope.incubationPage(vm: FarmViewModel, layout: Layout) {
    val db = vm.db
    item {
        PageHead("Incubation", "Track eggs from setting to hatch.", layout.narrow) {
            FarmButton("Add a batch", { vm.batchForm(null) })
        }
    }
    item { EggTabs(vm) }
    if (db.incubation.isEmpty()) {
        item {
            EmptyPanel(
                ArtIcon.Egg, "No incubation batches yet",
                "Choose a species and breed, then enter the date and number of eggs set.", layout.narrow,
            )
        }
        return
    }
    val active = db.incubation.filter { it.hatched == null }.sortedBy { vm.hatchWindow(it).first }
    val complete = db.incubation.filter { it.hatched != null }.sortedByDescending { it.hatchDate }
    if (active.isNotEmpty()) {
        item { SectionHead("In progress") }
        grid(active, layout.batchColumns, 13) { BatchCard(it, vm, layout) }
    }
    if (complete.isNotEmpty()) {
        if (active.isNotEmpty()) gap(31)
        item { SectionHead("Completed batches") }
        grid(complete, layout.batchColumns, 13) { BatchCard(it, vm, layout) }
    }
}

@Composable
private fun BatchCard(batch: IncubationBatch, vm: FarmViewModel, layout: Layout) {
    val bird = Catalog.species(batch.species) ?: return
    val today = vm.today
    val (first, last) = vm.hatchWindow(batch)
    val completed = batch.hatched != null
    val status = when {
        completed -> "Result recorded"
        today < first -> "Incubating"
        today > last -> "Expected date passed"
        else -> "Hatch due"
    }
    Row(
        Modifier.fillMaxSize().panel().padding(if (layout.narrow) 9.dp else 13.dp),
        horizontalArrangement = Arrangement.spacedBy(if (layout.narrow) 9.dp else 13.dp),
    ) {
        Image(
            painterResource(Art.photo(bird.id, batch.breed)), null,
            Modifier
                .width(if (layout.narrow) 72.dp else 104.dp)
                .aspectRatio(1.2f)
                .clip(RoundedCornerShape(13.dp))
                .background(Palette.ArtBg),
            contentScale = ContentScale.Crop,
        )
        Column(Modifier.weight(1f)) {
            Row(Modifier.padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f)) {
                    Eyebrow(bird.name)
                    Text(batch.breed, style = Txt.H3)
                }
                EditButton("Edit incubation batch", { vm.batchForm(batch.id) })
            }
            Pill(status, warn = !completed && today > last)
            Column(Modifier.padding(top = 10.dp, bottom = 13.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row {
                    Fact("Eggs set", Fmt.int(batch.eggs), Modifier.weight(1f))
                    Fact("Date set", Dates.label(batch.date, long = true), Modifier.weight(1f))
                }
                Fact(if (first == last) "Expected hatch" else "Expected hatch window", hatchLabel(first, last))
                if (completed) {
                    Fact(
                        "Hatched",
                        "${Fmt.int(batch.hatched ?: 0)} of ${Fmt.int(batch.eggs)} · ${Dates.label(batch.hatchDate, long = true)}",
                    )
                }
            }
            RowNote(batch.note)
            if (batch.note.isNotEmpty()) VSpace(10.dp)
            FarmButton(
                if (completed) "Edit hatch result" else "Record hatch result",
                { vm.hatchResultForm(batch.id) },
                style = BtnStyle.Secondary,
                icon = if (completed) LineIcons.Edit else LineIcons.Check,
            )
        }
    }
}

fun hatchLabel(first: String, last: String): String =
    if (first == last) Dates.label(first, long = true)
    else "${Dates.label(first, long = Dates.year(first) != Dates.year(last))} – ${Dates.label(last, long = true)}"

@Composable
private fun Fact(title: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(title, fontSize = 12.5.sp, color = Palette.Mute)
        Text(value, fontSize = 14.7.sp, fontWeight = FontWeight(750), color = Palette.Ink, lineHeight = 19.sp)
    }
}

// ---------- Feed ----------

fun LazyListScope.feedsPage(vm: FarmViewModel, layout: Layout) {
    val db = vm.db
    item {
        PageHead("Feed inventory", "Record feed added and used. Set a low-stock threshold for each feed.", layout.narrow) {
            FarmButton("Add feed", { vm.feedForm(null) })
        }
    }
    if (db.feeds.isNotEmpty()) {
        grid(db.feeds, layout.cardColumns, if (layout.compact) 11 else 16) { FeedCard(it, vm) }
        gap(25)
    } else {
        item {
            EmptyPanel(
                ArtIcon.Feed, "No feed in stock yet",
                "Add a feed, then enter your starting balance using “Add stock”.", layout.narrow,
            )
        }
        gap(20)
    }
    item { SectionHead("Feed history") }
    val rows = db.moves.sortedByDescending { it.date }
    if (rows.isNotEmpty()) {
        rowsPanel(rows, layout) { FeedMoveRow(it, vm, layout) }
    } else {
        item {
            EmptyPanel(ArtIcon.Feed, "No stock entries yet", "Stock entries will appear here as you add or use feed.", layout.narrow)
        }
    }
}

@Composable
private fun FeedCard(f: Feed, vm: FarmViewModel) {
    val stock = vm.db.balance(f.id)
    Column(Modifier.fillMaxSize().panel().padding(16.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(bottom = 13.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Tile(ArtIcon.Feed)
            EditButton("Edit feed", { vm.feedForm(f.id) })
        }
        Text(f.name, style = Txt.H2)
        Text(
            "${Fmt.kg(stock)} kg", fontSize = 28.sp, fontWeight = FontWeight.Bold, lineHeight = 30.sp,
            color = Palette.Ink, modifier = Modifier.padding(top = 9.dp, bottom = 12.dp),
        )
        when {
            stock == 0L -> Pill("Out of stock", warn = true)
            stock <= f.minimum -> Pill("Low stock", warn = true)
            else -> Pill("In stock")
        }
        Text(
            "Low-stock threshold · ${Fmt.kg(f.minimum)} kg", style = Txt.P, fontSize = 13.4.sp,
            modifier = Modifier.padding(top = 8.dp),
        )
        RowNote(f.note)
        Row(Modifier.padding(top = 15.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FarmButton("Add stock", { vm.moveForm(f.id, true) }, style = BtnStyle.Secondary)
            FarmButton("Use stock", { vm.moveForm(f.id, false) }, style = BtnStyle.Secondary, icon = null, enabled = stock != 0L)
        }
    }
}

// ---------- Care ----------

fun LazyListScope.tasksPage(vm: FarmViewModel, layout: Layout) {
    val db = vm.db
    item {
        PageHead("Care tasks", "Set due dates for cleaning, supplies and other chores.", layout.narrow) {
            FarmButton("Add a task", { vm.taskForm(null) })
        }
    }
    item { CareTabs(vm) }
    item {
        Segmented(
            listOf(false to "To do", true to "Completed"), vm.taskDone, { vm.taskDone = it },
            Modifier.padding(bottom = 20.dp),
        )
    }
    val rows = if (vm.taskDone) db.tasks.filter { it.done }.sortedByDescending { it.date } else vm.openTasks()
    if (rows.isNotEmpty()) {
        rowsPanel(rows, layout) { TaskRow(it, vm, layout) }
    } else {
        item {
            EmptyPanel(
                ArtIcon.Calendar,
                if (vm.taskDone) "No completed tasks yet" else "Nothing scheduled yet",
                if (vm.taskDone) "Completed tasks will appear here." else "Add your first task and choose a due date.",
                layout.narrow,
            )
        }
    }
    val due = vm.followUps()
    if (due.isNotEmpty()) {
        gap(24)
        item { SectionHead("Health follow-ups") { TextLink("View log") { vm.go(Page.Health) } } }
        rowsPanel(due, layout) { FollowUpRow(it, vm, layout) }
    }
}

fun LazyListScope.healthPage(vm: FarmViewModel, layout: Layout) {
    val db = vm.db
    item {
        PageHead("Health log", "Keep a history of vaccinations, treatments and checks for each flock.", layout.narrow) {
            FarmButton("Add health record", { vm.healthForm(null, null) })
        }
    }
    item { CareTabs(vm) }
    if (db.health.isNotEmpty()) {
        item {
            Toolbar(layout) {
                ToolbarSelect("Flock", vm.healthFlock, db.flocks.map { it.id to it.name }, "All flocks") { vm.healthFlock = it }
                ToolbarSelect("Record type", vm.healthType, Catalog.healthTypes.map { it.id to it.name }, "All types") {
                    vm.healthType = it
                }
            }
        }
    }
    val rows = db.health
        .filter { (vm.healthFlock.isEmpty() || it.flock == vm.healthFlock) && (vm.healthType.isEmpty() || it.type == vm.healthType) }
        .sortedByDescending { it.date }
    when {
        rows.isNotEmpty() -> rowsPanel(rows, layout) { HealthRow(it, vm, layout) }
        db.health.isNotEmpty() -> item {
            EmptyPanel(ArtIcon.Calendar, "No matching health records", "Choose a different flock or record type.", layout.narrow)
        }
        db.flocks.isNotEmpty() -> item {
            EmptyPanel(
                ArtIcon.Calendar, "No health records yet",
                "Add your first vaccination, medication, observation or weigh-in.", layout.narrow,
            )
        }
        else -> item {
            EmptyPanel(
                ArtIcon.Calendar, "No health records yet",
                "Add a flock before recording vaccinations, treatments or observations.", layout.narrow,
            ) {
                FarmButton("Add a flock", { vm.flock(null) }, style = BtnStyle.Secondary)
            }
        }
    }
}
