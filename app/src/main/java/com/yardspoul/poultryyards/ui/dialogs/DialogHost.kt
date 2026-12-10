package com.yardspoul.poultryyards.ui.dialogs

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yardspoul.poultryyards.DialogState
import com.yardspoul.poultryyards.FarmViewModel
import com.yardspoul.poultryyards.FlockDraft
import com.yardspoul.poultryyards.data.Catalog
import com.yardspoul.poultryyards.data.Dates
import com.yardspoul.poultryyards.data.Fmt
import com.yardspoul.poultryyards.data.Kind
import com.yardspoul.poultryyards.ui.Art
import com.yardspoul.poultryyards.ui.ArtIcon
import com.yardspoul.poultryyards.ui.BtnStyle
import com.yardspoul.poultryyards.ui.DateField
import com.yardspoul.poultryyards.ui.FarmButton
import com.yardspoul.poultryyards.ui.Field
import com.yardspoul.poultryyards.ui.FieldSet
import com.yardspoul.poultryyards.ui.FormActions
import com.yardspoul.poultryyards.ui.FormError
import com.yardspoul.poultryyards.ui.FormGrid
import com.yardspoul.poultryyards.ui.GridRow
import com.yardspoul.poultryyards.ui.LineIcons
import com.yardspoul.poultryyards.ui.LocalLayout
import com.yardspoul.poultryyards.ui.Notice
import com.yardspoul.poultryyards.ui.NotesField
import com.yardspoul.poultryyards.ui.NumberInput
import com.yardspoul.poultryyards.ui.SelectField
import com.yardspoul.poultryyards.ui.SpeciesCard
import com.yardspoul.poultryyards.ui.TextInput
import com.yardspoul.poultryyards.ui.VSpace
import com.yardspoul.poultryyards.ui.panel
import com.yardspoul.poultryyards.ui.parseKg
import com.yardspoul.poultryyards.ui.parseWhole
import com.yardspoul.poultryyards.ui.screens.hatchLabel
import com.yardspoul.poultryyards.ui.theme.Palette
import com.yardspoul.poultryyards.ui.theme.Txt

@Composable
fun DialogHost(vm: FarmViewModel, onSaveBackup: () -> Unit, onOpenBackup: () -> Unit) {
    val state = vm.dialog ?: return
    key(vm.dialogSeq) {
        when (state) {
            DialogState.ChooseSpecies -> ChooseSpeciesDialog(vm)
            is DialogState.ChooseBreed -> ChooseBreedDialog(vm, state)
            is DialogState.FlockForm -> FlockFormDialog(vm, state)
            is DialogState.AddFlockFirst -> AddFlockFirstDialog(vm, state.message)
            is DialogState.EggForm -> EggFormDialog(vm, state.id)
            is DialogState.FeedForm -> FeedFormDialog(vm, state.id)
            is DialogState.MoveForm -> MoveFormDialog(vm, state.id, state.incoming)
            is DialogState.TaskForm -> TaskFormDialog(vm, state.id)
            is DialogState.HealthForm -> HealthFormDialog(vm, state.flockId, state.recordId)
            is DialogState.BatchForm -> BatchFormDialog(vm, state.id)
            is DialogState.HatchResult -> HatchResultDialog(vm, state.id)
            DialogState.Backup -> BackupDialog(vm, onSaveBackup, onOpenBackup)
            is DialogState.RestoreConfirm -> RestoreDialog(vm, state)
            is DialogState.DeleteConfirm -> DeleteDialog(vm, state)
        }
    }
}

private const val CUSTOM_BREED = "__custom__"

// ---------- Species and breeds ----------

@Composable
private fun ChooseSpeciesDialog(vm: FarmViewModel) {
    val layout = LocalLayout.current
    FarmDialog("Choose a poultry species", vm::closeDialog) {
        val columns = if (layout.narrow) 2 else 3
        val rows = Catalog.species.chunked(columns)
        rows.forEachIndexed { index, row ->
            GridRow(row, columns, if (layout.narrow) 8.dp else 13.dp) { s ->
                SpeciesCard(s.name, Art.photo(s.id), { vm.chooseBreed(s.id) })
            }
            if (index < rows.lastIndex) VSpace(if (layout.narrow) 8.dp else 13.dp)
        }
    }
}

@Composable
private fun ChooseBreedDialog(vm: FarmViewModel, state: DialogState.ChooseBreed) {
    val layout = LocalLayout.current
    val s = state.species
    val gallery = s.id == "hen"
    FarmDialog("Choose a breed · ${s.name}", vm::closeDialog, wide = gallery) {
        Row(
            Modifier.fillMaxWidth().padding(bottom = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            if (state.draft.breed.isNotEmpty()) {
                FarmButton("Back to flock", { vm.backToFlock(state) }, style = BtnStyle.Secondary, icon = null)
            } else {
                FarmButton("Change species", { vm.flock(null) }, style = BtnStyle.Secondary, icon = null)
            }
            FarmButton("Custom breed", { vm.pickBreed(state, null) }, style = BtnStyle.Secondary)
        }
        if (gallery) {
            val columns = if (layout.narrow) 2 else if (layout.compact) 3 else 4
            val gap = if (layout.narrow) 8.dp else 13.dp
            val rows = s.breeds.withIndex().toList().chunked(columns)
            rows.forEachIndexed { index, row ->
                GridRow(row, columns, gap) { (i, breed) ->
                    SpeciesCard(breed, Art.photo(s.id, breed), { vm.pickBreed(state, i) }, selected = breed == state.draft.breed)
                }
                if (index < rows.lastIndex) VSpace(gap)
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Column(Modifier.weight(1f)) {
                    Image(
                        painterResource(Art.photo(s.id)), null,
                        Modifier.fillMaxWidth().aspectRatio(1.2f).clip(RoundedCornerShape(15.dp)),
                        contentScale = ContentScale.Crop,
                    )
                    Text("Species illustration", style = Txt.P, fontSize = 13.3.sp, modifier = Modifier.padding(vertical = 6.dp))
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    s.breeds.forEachIndexed { i, breed ->
                        val selected = breed == state.draft.breed
                        Text(
                            breed,
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(
                                    if (selected) Modifier.border(2.dp, Palette.Orange, RoundedCornerShape(18.dp)).padding(3.dp)
                                    else Modifier
                                )
                                .panel(16.dp)
                                .clickable(role = Role.Button) { vm.pickBreed(state, i) }
                                .padding(12.dp),
                            fontSize = 14.2.sp,
                            fontWeight = FontWeight(770),
                            color = Palette.Ink,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AddFlockFirstDialog(vm: FarmViewModel, message: String) {
    FarmDialog("Add a flock first", vm::closeDialog) {
        DialogText(message)
        VSpace(16.dp)
        FarmButton("Choose a species", { vm.flock(null) })
    }
}

// ---------- Flock ----------

@Composable
private fun FlockFormDialog(vm: FarmViewModel, state: DialogState.FlockForm) {
    val s = state.species
    val draft = state.draft
    val editing = draft.id != null
    val custom = state.breed == null || state.breed !in s.breeds
    var breedText by rememberSaveable { mutableStateOf(state.breed ?: draft.breed) }
    var name by rememberSaveable { mutableStateOf(draft.name) }
    var count by rememberSaveable { mutableStateOf(draft.count) }
    var date by rememberSaveable { mutableStateOf(draft.date) }
    var note by rememberSaveable { mutableStateOf(draft.note) }
    var error by rememberSaveable { mutableStateOf("") }
    val breed = if (custom) breedText else state.breed.orEmpty()
    val shownBreed = state.breed ?: draft.breed.ifEmpty { "Custom breed" }

    FarmDialog(if (editing) "Edit flock" else "New flock", vm::closeDialog) {
        Row(
            Modifier
                .padding(bottom = 17.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(13.dp))
                .background(Color(0xFFFFF2D6))
                .padding(end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Image(
                painterResource(Art.photo(s.id, state.breed ?: draft.breed)), null,
                Modifier.width(if (LocalLayout.current.width < 340.dp) 59.dp else 88.dp).height(75.dp),
                contentScale = ContentScale.Crop,
            )
            Column(Modifier.weight(1f)) {
                Text(s.name, style = Txt.Small)
                Text(shownBreed, style = Txt.H3)
            }
            FarmButton(
                "Change breed",
                { vm.changeBreed(s, FlockDraft(draft.id, name, count, date, note, breed)) },
                style = BtnStyle.Secondary, icon = null,
            )
        }
        if (custom) Field("Breed") { TextInput(breedText, { breedText = it }) }
        Field("Flock name", hint = "A short name based on the coop or age works well.") { TextInput(name, { name = it }) }
        FormGrid(
            { m ->
                Field("Number of birds", m, hint = if (editing) "Set to 0 to archive this flock." else "") {
                    NumberInput(count, { count = it })
                }
            },
            { m -> Field("Date added", m) { DateField(date, { date = it }, optional = true) } },
        )
        NotesField(note) { note = it }
        FormError(error)
        FormActions(
            onSave = {
                val min = if (editing) 0L else 1L
                val birds = parseWhole(count, min, 999_999)
                error = when {
                    custom && breedText.isBlank() -> "Enter a breed."
                    name.isBlank() -> "Enter a flock name."
                    birds == null -> "Enter the number of birds (${min}–999,999)."
                    else -> vm.saveFlock(draft.id, s.id, breed, name, birds.toInt(), date, note) ?: ""
                }
            },
            onDelete = draft.id?.let { id -> { error = vm.askDelete(Kind.Flocks, id) ?: "" } },
        )
    }
}

// ---------- Eggs ----------

@Composable
private fun EggFormDialog(vm: FarmViewModel, id: String?) {
    val today = vm.today
    val row = vm.db.entries.find { it.id == id }
    val candidates = vm.eggCandidates(id)
    var flock by rememberSaveable {
        mutableStateOf(
            row?.flock ?: id?.takeIf { f -> candidates.any { it.id == f } }
                ?: if (candidates.size == 1) candidates[0].id else ""
        )
    }
    var date by rememberSaveable { mutableStateOf(row?.date ?: today) }
    var eggs by rememberSaveable { mutableStateOf(row?.eggs?.toString() ?: "") }
    var damaged by rememberSaveable { mutableStateOf(row?.damaged?.toString() ?: "0") }
    var note by rememberSaveable { mutableStateOf(row?.note ?: "") }
    var error by rememberSaveable { mutableStateOf("") }

    FarmDialog(if (row != null) "Edit egg record" else "Log egg collection", vm::closeDialog) {
        Field("Flock") {
            SelectField(flock, candidates.map { it.id to it.name }, { flock = it }, placeholder = "Select a flock")
        }
        Field("Collection date") { DateField(date, { date = it }, max = today) }
        val hold = if (flock.isNotEmpty() && date.isNotEmpty()) vm.eggHolds(date, flock)[flock] else null
        if (hold != null) {
            Notice("Recorded egg hold for this flock through ${Dates.label(hold, long = true)}.", Modifier.padding(bottom = 17.dp))
        }
        FormGrid(
            { m -> Field("Total eggs", m) { NumberInput(eggs, { eggs = it }) } },
            { m -> Field("Damaged eggs", m) { NumberInput(damaged, { damaged = it }) } },
        )
        NotesField(note) { note = it }
        FormError(error)
        FormActions(
            onSave = {
                val total = parseWhole(eggs, 0, 999_999)
                val broken = parseWhole(damaged, 0, 999_999)
                error = when {
                    flock.isEmpty() -> "Select a flock."
                    total == null -> "Enter the total number of eggs (0–999,999)."
                    broken == null -> "Enter the number of damaged eggs (0–999,999)."
                    else -> vm.saveEntry(row?.id, flock, date, total.toInt(), broken.toInt(), note) ?: ""
                }
            },
            onDelete = row?.let { r -> { error = vm.askDelete(Kind.Entries, r.id) ?: "" } },
        )
    }
}

// ---------- Feed ----------

@Composable
private fun FeedFormDialog(vm: FarmViewModel, id: String?) {
    val row = vm.db.feeds.find { it.id == id }
    var name by rememberSaveable { mutableStateOf(row?.name ?: "") }
    var minimum by rememberSaveable { mutableStateOf(row?.let { Fmt.kgInput(it.minimum) } ?: "") }
    var note by rememberSaveable { mutableStateOf(row?.note ?: "") }
    var error by rememberSaveable { mutableStateOf("") }

    FarmDialog(if (row != null) "Edit feed" else "Add feed", vm::closeDialog) {
        Field("Feed name") { TextInput(name, { name = it }) }
        Field("Low-stock threshold (kg)", hint = "The inventory flags this feed when stock reaches this level.") {
            NumberInput(minimum, { minimum = it }, decimal = true)
        }
        NotesField(note) { note = it }
        FormError(error)
        FormActions(
            onSave = {
                val grams = if (minimum.isBlank()) 0L else parseKg(minimum, 0)
                error = when {
                    name.isBlank() -> "Enter a feed name."
                    grams == null -> "Enter a threshold up to 999,999 kg with no more than three decimals."
                    else -> vm.saveFeed(row?.id, name, grams, note) ?: ""
                }
            },
            onDelete = row?.let { r -> { error = vm.askDelete(Kind.Feeds, r.id) ?: "" } },
        )
    }
}

@Composable
private fun MoveFormDialog(vm: FarmViewModel, id: String, incoming: Boolean) {
    val today = vm.today
    val row = vm.db.moves.find { it.id == id }
    val feed = vm.db.feeds.find { it.id == (row?.feed ?: id) } ?: return
    var amount by rememberSaveable { mutableStateOf(row?.let { Fmt.kgInput(kotlin.math.abs(it.grams)) } ?: "") }
    var date by rememberSaveable { mutableStateOf(row?.date ?: today) }
    var note by rememberSaveable { mutableStateOf(row?.note ?: "") }
    var error by rememberSaveable { mutableStateOf("") }
    val title = when {
        row != null -> "Edit stock entry"
        incoming -> "Add stock"
        else -> "Use stock"
    }

    FarmDialog(title, vm::closeDialog) {
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = Palette.Ink)) { append(feed.name) }
                append(" · On hand ${Fmt.kg(vm.db.balance(feed.id))} kg")
            },
            style = Txt.P,
            modifier = Modifier.padding(bottom = 14.dp),
        )
        FormGrid(
            { m -> Field("Amount (kg)", m) { NumberInput(amount, { amount = it }, decimal = true) } },
            { m -> Field("Entry date", m) { DateField(date, { date = it }, max = today) } },
        )
        NotesField(note) { note = it }
        FormError(error)
        FormActions(
            onSave = {
                val grams = parseKg(amount, 1)
                error = if (grams == null) {
                    "Enter an amount of at least 0.001 kg, with no more than three decimals."
                } else {
                    vm.saveMove(row?.id, feed.id, date, if (incoming) grams else -grams, note) ?: ""
                }
            },
            onDelete = row?.let { r -> { error = vm.askDelete(Kind.Moves, r.id) ?: "" } },
        )
    }
}

// ---------- Tasks ----------

@Composable
private fun TaskFormDialog(vm: FarmViewModel, id: String?) {
    val row = vm.db.tasks.find { it.id == id }
    var name by rememberSaveable { mutableStateOf(row?.name ?: "") }
    var date by rememberSaveable { mutableStateOf(row?.date ?: vm.today) }
    var note by rememberSaveable { mutableStateOf(row?.note ?: "") }
    var error by rememberSaveable { mutableStateOf("") }

    FarmDialog(if (row != null) "Edit task" else "New task", vm::closeDialog) {
        Field("Task name") { TextInput(name, { name = it }) }
        Field("Due date") { DateField(date, { date = it }) }
        NotesField(note) { note = it }
        FormError(error)
        FormActions(
            onSave = {
                error = if (name.isBlank()) "Enter a task name." else vm.saveTask(row?.id, name, date, note) ?: ""
            },
            onDelete = row?.let { r -> { error = vm.askDelete(Kind.Tasks, r.id) ?: "" } },
        )
    }
}

// ---------- Health ----------

@Composable
private fun HealthFormDialog(vm: FarmViewModel, flockId: String?, recordId: String?) {
    val today = vm.today
    val flocks = vm.db.flocks
    val row = vm.db.health.find { it.id == recordId }
    var flock by rememberSaveable { mutableStateOf(row?.flock ?: flockId ?: if (flocks.size == 1) flocks[0].id else "") }
    var type by rememberSaveable { mutableStateOf(row?.type ?: "") }
    var name by rememberSaveable { mutableStateOf(row?.name ?: "") }
    var date by rememberSaveable { mutableStateOf(row?.date ?: today) }
    var birds by rememberSaveable { mutableStateOf(row?.birds?.toString() ?: "") }
    var weight by rememberSaveable { mutableStateOf(row?.weight?.toString() ?: "") }
    var dose by rememberSaveable { mutableStateOf(row?.dose ?: "") }
    var lot by rememberSaveable { mutableStateOf(row?.lot ?: "") }
    var eggHold by rememberSaveable { mutableStateOf(row?.eggHold ?: "") }
    var meatHold by rememberSaveable { mutableStateOf(row?.meatHold ?: "") }
    var followUp by rememberSaveable { mutableStateOf(row?.followUp ?: "") }
    var note by rememberSaveable { mutableStateOf(row?.note ?: "") }
    var error by rememberSaveable { mutableStateOf("") }
    val kind = Catalog.healthType(type)
    val product = kind?.product == true
    val weighing = kind?.id == "weight"

    FarmDialog(if (row != null) "Edit health record" else "New health record", vm::closeDialog) {
        FormGrid(
            { m ->
                Field("Flock", m) {
                    SelectField(
                        flock,
                        flocks.map { it.id to if (it.count > 0) it.name else "${it.name} (archived)" },
                        { flock = it }, placeholder = "Select a flock",
                    )
                }
            },
            { m ->
                Field("Record type", m) {
                    SelectField(type, Catalog.healthTypes.map { it.id to it.name }, { type = it }, placeholder = "Select a type")
                }
            },
        )
        Field(if (product) "Product name" else "Record title") { TextInput(name, { name = it }) }
        FormGrid(
            { m -> Field("Record date", m) { DateField(date, { date = it }, max = today) } },
            { m -> Field("Birds recorded (optional)", m) { NumberInput(birds, { birds = it }) } },
        )
        if (weighing) {
            FieldSet("Weighing") {
                Field("Average weight (g)") { NumberInput(weight, { weight = it }) }
            }
        }
        if (product) {
            FieldSet("Product details (optional)") {
                FormGrid(
                    { m -> Field("Dose given", m) { TextInput(dose, { dose = it }) } },
                    { m -> Field("Batch or lot", m) { TextInput(lot, { lot = it }) } },
                )
                Text(
                    "Enter the last day of any hold specified by the product label or your veterinarian.",
                    style = Txt.P, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(bottom = 10.dp),
                )
                FormGrid(
                    { m -> Field("Egg hold through", m) { DateField(eggHold, { eggHold = it }, optional = true) } },
                    { m -> Field("Meat hold through", m) { DateField(meatHold, { meatHold = it }, optional = true) } },
                )
            }
        }
        Field("Follow-up date (optional)", hint = "A follow-up will appear under Care tasks.") {
            DateField(followUp, { followUp = it }, optional = true)
        }
        NotesField(note) { note = it }
        FormError(error)
        FormActions(
            onSave = {
                val birdCount = if (birds.isBlank()) null else parseWhole(birds, 1, 999_999)
                val grams = if (weighing) parseWhole(weight, 1, 999_999) else null
                error = when {
                    flock.isEmpty() -> "Select a flock."
                    kind == null -> "Select a record type."
                    name.isBlank() -> if (product) "Enter a product name." else "Enter a record title."
                    birds.isNotBlank() && birdCount == null -> "Birds recorded must be a whole number from 1 to 999,999."
                    weighing && grams == null -> "Enter the average weight in grams (1–999,999)."
                    else -> vm.saveHealth(
                        id = row?.id, flock = flock, type = kind.id, name = name, date = date,
                        birds = birdCount?.toInt(), weight = grams?.toInt(),
                        dose = if (product) dose else "", lot = if (product) lot else "",
                        eggHold = if (product) eggHold else "", meatHold = if (product) meatHold else "",
                        followUp = followUp, note = note,
                    ) ?: ""
                }
            },
            onDelete = row?.let { r -> { error = vm.askDelete(Kind.Health, r.id) ?: "" } },
        )
    }
}

// ---------- Incubation ----------

@Composable
private fun BatchFormDialog(vm: FarmViewModel, id: String?) {
    val today = vm.today
    val batch = vm.db.incubation.find { it.id == id }
    val known = batch != null && Catalog.species(batch.species)?.breeds?.contains(batch.breed) == true
    var species by rememberSaveable { mutableStateOf(batch?.species ?: "") }
    var breedChoice by rememberSaveable { mutableStateOf(if (batch == null) "" else if (known) batch.breed else CUSTOM_BREED) }
    var customBreed by rememberSaveable { mutableStateOf(if (known) "" else batch?.breed ?: "") }
    var date by rememberSaveable { mutableStateOf(batch?.date ?: today) }
    var eggs by rememberSaveable { mutableStateOf(batch?.eggs?.toString() ?: "") }
    var expected by rememberSaveable { mutableStateOf(batch?.expected ?: "") }
    var note by rememberSaveable { mutableStateOf(batch?.note ?: "") }
    var error by rememberSaveable { mutableStateOf("") }
    val bird = Catalog.species(species)
    val custom = breedChoice == CUSTOM_BREED
    val breed = if (custom) customBreed.trim() else breedChoice

    FarmDialog(if (batch != null) "Edit incubation batch" else "New incubation batch", vm::closeDialog) {
        FormGrid(
            { m ->
                Field("Species", m) {
                    SelectField(species, Catalog.species.map { it.id to it.name }, {
                        species = it
                        breedChoice = ""
                    }, placeholder = "Choose a species")
                }
            },
            { m ->
                Field("Breed", m) {
                    SelectField(
                        breedChoice,
                        (bird?.breeds?.map { it to it } ?: emptyList()) + if (bird != null) listOf(CUSTOM_BREED to "Custom breed") else emptyList(),
                        { breedChoice = it },
                        placeholder = "Choose a breed",
                        enabled = bird != null,
                    )
                }
            },
        )
        if (custom) Field("Custom breed") { TextInput(customBreed, { customBreed = it }) }
        if (bird != null) {
            Row(
                Modifier
                    .padding(bottom = 13.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(13.dp))
                    .background(Color(0xFFFFF2D6)),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(13.dp),
            ) {
                Image(
                    painterResource(Art.photo(bird.id, breed)), null,
                    Modifier.width(88.dp).aspectRatio(1.2f),
                    contentScale = ContentScale.Crop,
                )
                Column(Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(bird.name, style = Txt.Small)
                    Text(breed.ifEmpty { "Choose a breed" }, style = Txt.H3)
                }
            }
        }
        FormGrid(
            { m -> Field("Date set", m) { DateField(date, { date = it }, max = today) } },
            { m -> Field("Eggs set", m) { NumberInput(eggs, { eggs = it }) } },
        )
        val estimate = if (bird != null && breed.isNotEmpty()) Catalog.incubationWindow(bird.id, breed, date) else null
        if (estimate != null) {
            Notice("Estimated hatch · ${hatchLabel(estimate.first, estimate.second)}", Modifier.padding(bottom = 17.dp))
        }
        Field(
            "Expected hatch date (optional override)",
            hint = "Leave this blank to use the estimate for the selected bird.",
        ) { DateField(expected, { expected = it }, optional = true) }
        NotesField(note) { note = it }
        FormError(error)
        FormActions(
            onSave = {
                val count = parseWhole(eggs, 1, 999_999)
                error = when {
                    bird == null -> "Choose a species."
                    breed.isEmpty() -> "Choose or enter a breed."
                    count == null -> "Enter the number of eggs set (1–999,999)."
                    else -> vm.saveBatch(batch?.id, bird.id, breed, date, count.toInt(), expected, note) ?: ""
                }
            },
            onDelete = batch?.let { b -> { error = vm.askDelete(Kind.Incubation, b.id) ?: "" } },
        )
    }
}

@Composable
private fun HatchResultDialog(vm: FarmViewModel, id: String) {
    val today = vm.today
    val batch = vm.db.incubation.find { it.id == id } ?: return
    var hatchDate by rememberSaveable { mutableStateOf(batch.hatchDate.ifEmpty { today }) }
    var hatched by rememberSaveable { mutableStateOf(batch.hatched?.toString() ?: "") }
    var error by rememberSaveable { mutableStateOf("") }

    FarmDialog(if (batch.hatched == null) "Record hatch result" else "Edit hatch result", vm::closeDialog) {
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = Palette.Ink)) { append(batch.breed) }
                append(" · ${Fmt.int(batch.eggs)} eggs set · ${Dates.label(batch.date, long = true)}")
            },
            style = Txt.P,
            modifier = Modifier.padding(bottom = 14.dp),
        )
        FormGrid(
            { m -> Field("Hatch or closeout date", m) { DateField(hatchDate, { hatchDate = it }, max = today) } },
            { m -> Field("Chicks hatched", m, hint = "Enter 0 if none hatched.") { NumberInput(hatched, { hatched = it }) } },
        )
        FormError(error)
        FormActions(onSave = {
            val count = parseWhole(hatched, 0, batch.eggs.toLong())
            error = if (count == null) {
                "Enter the number hatched (0–${Fmt.int(batch.eggs)})."
            } else {
                vm.saveHatchResult(batch.id, hatchDate, count.toInt()) ?: ""
            }
        })
    }
}

// ---------- Backup, restore, delete ----------

@Composable
private fun BackupDialog(vm: FarmViewModel, onSave: () -> Unit, onOpen: () -> Unit) {
    FarmDialog("Backup", vm::closeDialog) {
        DialogText(
            "Records are stored on this device. Save a backup file to move your farm to another device " +
                "or to recover it after reinstalling the app."
        )
        FarmButton("Save backup", onSave, Modifier.padding(top = 14.dp, bottom = 20.dp), art = ArtIcon.Backup)
        Field("Restore from a backup", hint = "Restoring a backup replaces current records.") {
            FarmButton("Choose backup file", onOpen, style = BtnStyle.Secondary, icon = null)
        }
        FormError(vm.backupError)
    }
}

@Composable
private fun RestoreDialog(vm: FarmViewModel, state: DialogState.RestoreConfirm) {
    FarmDialog("Restore your farm?", vm::closeDialog) {
        DialogText("This backup will replace all farm records on this device.")
        ConfirmActions {
            FarmButton("Cancel", vm::backup, style = BtnStyle.Secondary, icon = null)
            FarmButton("Restore", { vm.restore(state.farm) }, icon = LineIcons.Check)
        }
    }
}

@Composable
private fun DeleteDialog(vm: FarmViewModel, state: DialogState.DeleteConfirm) {
    FarmDialog("Delete this record?", vm::closeDialog) {
        DialogText("This will remove the record from your farm.")
        ConfirmActions {
            FarmButton("Cancel", vm::closeDialog, style = BtnStyle.Secondary, icon = null)
            FarmButton("Delete", { vm.confirmDelete(state.kind, state.id) }, style = BtnStyle.Danger, icon = null)
        }
    }
}
