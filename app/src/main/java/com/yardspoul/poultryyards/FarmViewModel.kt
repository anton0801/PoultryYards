package com.yardspoul.poultryyards

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.yardspoul.poultryyards.data.CareTask
import com.yardspoul.poultryyards.data.Catalog
import com.yardspoul.poultryyards.data.Dates
import com.yardspoul.poultryyards.data.EggEntry
import com.yardspoul.poultryyards.data.FarmData
import com.yardspoul.poultryyards.data.FarmJson
import com.yardspoul.poultryyards.data.FarmStore
import com.yardspoul.poultryyards.data.Feed
import com.yardspoul.poultryyards.data.FeedMove
import com.yardspoul.poultryyards.data.Flock
import com.yardspoul.poultryyards.data.HealthRecord
import com.yardspoul.poultryyards.data.IncubationBatch
import com.yardspoul.poultryyards.data.Kind
import com.yardspoul.poultryyards.data.Species
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.UUID

enum class Page { Home, Flocks, Entries, Incubation, Feeds, Tasks, Health }

/** Values typed into the flock form, kept while the user switches to the breed picker and back. */
data class FlockDraft(
    val id: String? = null,
    val name: String = "",
    val count: String = "",
    val date: String = "",
    val note: String = "",
    val breed: String = "",
)

sealed interface DialogState {
    data object ChooseSpecies : DialogState
    data class ChooseBreed(val species: Species, val draft: FlockDraft) : DialogState
    data class FlockForm(val species: Species, val breed: String?, val draft: FlockDraft) : DialogState
    data class AddFlockFirst(val message: String) : DialogState
    data class EggForm(val id: String?) : DialogState
    data class FeedForm(val id: String?) : DialogState
    data class MoveForm(val id: String, val incoming: Boolean) : DialogState
    data class TaskForm(val id: String?) : DialogState
    data class HealthForm(val flockId: String?, val recordId: String?) : DialogState
    data class BatchForm(val id: String?) : DialogState
    data class HatchResult(val id: String) : DialogState
    data object Backup : DialogState
    data class RestoreConfirm(val farm: FarmData) : DialogState
    data class DeleteConfirm(val kind: Kind, val id: String) : DialogState
}

data class ToastMessage(val text: String, val stamp: Long)

class FarmViewModel(app: Application) : AndroidViewModel(app) {
    private val store = FarmStore(app)

    var db by mutableStateOf(FarmData()); private set
    var loadError by mutableStateOf(""); private set
    var today by mutableStateOf(Dates.today()); private set
    var page by mutableStateOf(Page.Home); private set
    /** Bumped when the current page should scroll back to the top. */
    var scrollToTop by mutableIntStateOf(0); private set

    var flockFilter by mutableStateOf("")
    var showArchive by mutableStateOf(false)
    var eggFilter by mutableStateOf("")
    var eggWeek by mutableStateOf(false)
    var taskDone by mutableStateOf(false)
    var healthFlock by mutableStateOf("")
    var healthType by mutableStateOf("")

    var dialog by mutableStateOf<DialogState?>(null); private set
    /** Changes with every dialog opened, so each one starts with fresh form state. */
    var dialogSeq by mutableIntStateOf(0); private set
    var backupError by mutableStateOf(""); private set
    var toast by mutableStateOf<ToastMessage?>(null); private set

    init {
        when (val loaded = store.load()) {
            is FarmStore.Loaded.Farm -> db = loaded.data
            FarmStore.Loaded.Broken -> loadError = "Local records could not be opened. You can restore your farm from a backup."
            FarmStore.Loaded.Empty -> Unit
        }
    }

    /** Keeps "today" current; cheap to call often since unchanged values do not recompose. */
    fun refreshToday() {
        today = Dates.today()
    }

    fun day(offset: Int): String = Dates.addDays(today, offset)

    // ---- Derived data ----

    fun openTasks(): List<CareTask> = db.tasks.filter { !it.done }.sortedBy { it.date }
    fun followUps(): List<HealthRecord> =
        db.health.filter { it.followUp.isNotEmpty() && !it.followDone }.sortedBy { it.followUp }
    fun currentFlocks(): List<Flock> = db.flocks.filter { it.count > 0 }
    fun flockName(id: String): String = db.flocks.find { it.id == id }?.name ?: "Flock"

    /** Flock id -> last day of the longest egg hold covering [day]. */
    fun eggHolds(day: String, flock: String = ""): Map<String, String> {
        val holds = LinkedHashMap<String, String>()
        for (r in db.health) {
            if ((flock.isEmpty() || r.flock == flock) && r.date <= day && r.eggHold >= day &&
                r.eggHold > (holds[r.flock] ?: "")
            ) {
                holds[r.flock] = r.eggHold
            }
        }
        return holds
    }

    fun hatchWindow(batch: IncubationBatch): Pair<String, String> =
        if (batch.expected.isNotEmpty()) batch.expected to batch.expected
        else Catalog.incubationWindow(batch.species, batch.breed, batch.date) ?: (batch.date to batch.date)

    // ---- Navigation and messages ----

    fun go(target: Page) {
        page = target
        scrollToTop++
    }

    fun say(message: String) {
        toast = ToastMessage(message, System.nanoTime())
    }

    fun dismissToast(stamp: Long) {
        if (toast?.stamp == stamp) toast = null
    }

    private fun open(state: DialogState) {
        refreshToday()
        if (state != DialogState.Backup) backupError = ""
        dialog = state
        dialogSeq++
    }

    fun closeDialog() {
        dialog = null
        backupError = ""
    }

    private fun complete(message: String) {
        closeDialog()
        say(message)
    }

    private fun commit(next: FarmData): Boolean {
        if (!FarmJson.validate(next) || !store.save(next)) {
            say("Changes could not be saved. Check that device storage is available.")
            return false
        }
        db = next
        loadError = ""
        return true
    }

    // ---- Opening forms ----

    fun flock(id: String?) {
        val row = db.flocks.find { it.id == id }
        val species = row?.let { Catalog.species(it.species) }
        if (row != null && species != null) {
            open(
                DialogState.FlockForm(
                    species, row.breed,
                    FlockDraft(row.id, row.name, row.count.toString(), row.date, row.note, row.breed),
                )
            )
        } else {
            open(DialogState.ChooseSpecies)
        }
    }

    fun chooseBreed(speciesId: String) {
        val species = Catalog.species(speciesId) ?: return
        open(DialogState.ChooseBreed(species, FlockDraft()))
    }

    fun changeBreed(species: Species, draft: FlockDraft) = open(DialogState.ChooseBreed(species, draft))

    /** [index] null picks a custom breed. */
    fun pickBreed(state: DialogState.ChooseBreed, index: Int?) {
        val s = state.species
        val draft = state.draft
        if (index == null) {
            open(DialogState.FlockForm(s, null, draft.copy(breed = if (draft.breed in s.breeds) "" else draft.breed)))
        } else {
            open(DialogState.FlockForm(s, s.breeds[index], draft))
        }
    }

    fun backToFlock(state: DialogState.ChooseBreed) =
        open(DialogState.FlockForm(state.species, state.draft.breed, state.draft))

    fun eggForm(id: String?) {
        if (eggCandidates(id).isEmpty()) {
            open(DialogState.AddFlockFirst("Choose a flock when you record an egg collection."))
        } else {
            open(DialogState.EggForm(id))
        }
    }

    fun eggCandidates(id: String?): List<Flock> {
        val row = db.entries.find { it.id == id }
        return db.flocks.filter { it.count > 0 || it.id == id || it.id == row?.flock }
    }

    fun feedForm(id: String?) = open(DialogState.FeedForm(id))

    fun moveForm(id: String, incoming: Boolean) {
        val row = db.moves.find { it.id == id }
        if (db.feeds.none { it.id == (row?.feed ?: id) }) return
        open(DialogState.MoveForm(id, incoming))
    }

    fun taskForm(id: String?) = open(DialogState.TaskForm(id))

    fun healthForm(flockId: String?, recordId: String?) {
        if (db.flocks.isEmpty()) {
            open(DialogState.AddFlockFirst("Each health record belongs to a flock."))
        } else {
            open(DialogState.HealthForm(flockId, recordId))
        }
    }

    fun batchForm(id: String?) = open(DialogState.BatchForm(id))

    fun hatchResultForm(id: String) {
        if (db.incubation.any { it.id == id }) open(DialogState.HatchResult(id))
    }

    fun backup() = open(DialogState.Backup)

    // ---- Saving ----

    private fun uid() = UUID.randomUUID().toString()

    private fun <T> List<T>.upsert(id: String?, record: T, idOf: (T) -> String): List<T> {
        val index = indexOfFirst { idOf(it) == id }
        val rest = filter { idOf(it) != id }.toMutableList()
        rest.add(if (index < 0) 0 else index, record)
        return rest
    }

    /** Each save returns null on success, an error for the form, or "" when a toast already explained it. */
    fun saveFlock(id: String?, species: String, breed: String, name: String, count: Int, date: String, note: String): String? {
        if (name.isBlank()) return "Enter a name."
        if (breed.isBlank()) return "Enter a breed."
        val old = db.flocks.find { it.id == id }
        val record = Flock(old?.id ?: uid(), name.trim(), species, breed.trim(), count, date, note.trim())
        if (!commit(db.copy(flocks = db.flocks.upsert(old?.id, record) { it.id }))) return ""
        if (old == null || record.count != old.count) {
            page = Page.Flocks
            showArchive = record.count == 0
            flockFilter = ""
            if (old == null) scrollToTop++
        }
        complete("Saved")
        return null
    }

    fun saveEntry(id: String?, flock: String, date: String, eggs: Int, damaged: Int, note: String): String? {
        if (damaged > eggs) return "Damaged eggs cannot exceed the total collected."
        val old = db.entries.find { it.id == id }
        val record = EggEntry(old?.id ?: uid(), flock, date, eggs, damaged, note.trim())
        if (!commit(db.copy(entries = db.entries.upsert(old?.id, record) { it.id }))) return ""
        complete("Saved")
        return null
    }

    fun saveFeed(id: String?, name: String, minimum: Long, note: String): String? {
        if (name.isBlank()) return "Enter a name."
        val old = db.feeds.find { it.id == id }
        val record = Feed(old?.id ?: uid(), name.trim(), minimum, note.trim())
        if (!commit(db.copy(feeds = db.feeds.upsert(old?.id, record) { it.id }))) return ""
        complete("Saved")
        return null
    }

    fun saveMove(id: String?, feed: String, date: String, grams: Long, note: String): String? {
        val old = db.moves.find { it.id == id }
        val record = FeedMove(old?.id ?: uid(), feed, date, grams, note.trim())
        val next = db.copy(moves = db.moves.upsert(old?.id, record) { it.id })
        if (next.balance(feed) < 0) return "This amount exceeds the available stock."
        if (!commit(next)) return ""
        complete("Saved")
        return null
    }

    fun saveTask(id: String?, name: String, date: String, note: String): String? {
        if (name.isBlank()) return "Enter a name."
        val old = db.tasks.find { it.id == id }
        val record = CareTask(old?.id ?: uid(), name.trim(), date, old?.done ?: false, note.trim())
        if (!commit(db.copy(tasks = db.tasks.upsert(old?.id, record) { it.id }))) return ""
        complete("Saved")
        return null
    }

    fun saveHealth(
        id: String?, flock: String, type: String, name: String, date: String,
        birds: Int?, weight: Int?, dose: String, lot: String,
        eggHold: String, meatHold: String, followUp: String, note: String,
    ): String? {
        if (name.isBlank()) return "Enter a name."
        for (later in listOf(followUp, eggHold, meatHold)) {
            if (later.isNotEmpty() && later < date) return "Follow-up and hold dates must be on or after the record date."
        }
        val old = db.health.find { it.id == id }
        val record = HealthRecord(
            id = old?.id ?: uid(), name = name.trim(), flock = flock, type = type, date = date,
            followUp = followUp,
            followDone = followUp.isNotEmpty() && old?.followUp == followUp && old.followDone,
            eggHold = eggHold, meatHold = meatHold, dose = dose.trim(), lot = lot.trim(),
            birds = birds, weight = weight, note = note.trim(),
        )
        if (!commit(db.copy(health = db.health.upsert(old?.id, record) { it.id }))) return ""
        if (old == null) {
            page = Page.Health
            healthFlock = ""
            healthType = ""
            scrollToTop++
        }
        complete("Saved")
        return null
    }

    fun saveBatch(id: String?, species: String, breed: String, date: String, eggs: Int, expected: String, note: String): String? {
        if (breed.isBlank()) return "Choose or enter a breed."
        if (expected.isNotEmpty() && expected < date) return "The expected hatch must be on or after the date set."
        val old = db.incubation.find { it.id == id }
        if (old != null && old.hatchDate.isNotEmpty() && old.hatchDate < date) {
            return "The date set must be on or before the recorded hatch."
        }
        if (old?.hatched != null && old.hatched > eggs) return "The eggs set cannot be fewer than the recorded hatch count."
        val record = IncubationBatch(
            id = old?.id ?: uid(), species = species, breed = breed.trim(), date = date, eggs = eggs,
            expected = expected, hatched = old?.hatched, hatchDate = old?.hatchDate ?: "", note = note.trim(),
        )
        if (!commit(db.copy(incubation = db.incubation.upsert(old?.id, record) { it.id }))) return ""
        complete("Saved")
        return null
    }

    fun saveHatchResult(id: String, hatchDate: String, hatched: Int): String? {
        val batch = db.incubation.find { it.id == id } ?: return "This batch is no longer available."
        if (hatchDate < batch.date) return "The hatch date must be on or after the date set."
        if (hatched > batch.eggs) return "The number hatched cannot exceed the eggs set."
        val next = db.copy(incubation = db.incubation.map {
            if (it.id == id) it.copy(hatched = hatched, hatchDate = hatchDate) else it
        })
        if (!commit(next)) return ""
        complete("Hatch result saved")
        return null
    }

    fun toggleTask(id: String) {
        val old = db.tasks.find { it.id == id } ?: return
        val next = db.copy(tasks = db.tasks.map { if (it.id == id) it.copy(done = !it.done) else it })
        if (commit(next)) complete(if (old.done) "Task reopened" else "Task completed")
    }

    fun toggleFollowUp(id: String) {
        val record = db.health.find { it.id == id } ?: return
        if (record.followUp.isEmpty()) return
        val next = db.copy(health = db.health.map { if (it.id == id) it.copy(followDone = !it.followDone) else it })
        if (commit(next)) complete(if (record.followDone) "Follow-up reopened" else "Follow-up completed")
    }

    // ---- Deleting ----

    private fun without(kind: Kind, id: String): FarmData = when (kind) {
        Kind.Flocks -> db.copy(flocks = db.flocks.filter { it.id != id })
        Kind.Entries -> db.copy(entries = db.entries.filter { it.id != id })
        Kind.Feeds -> db.copy(feeds = db.feeds.filter { it.id != id })
        Kind.Moves -> db.copy(moves = db.moves.filter { it.id != id })
        Kind.Tasks -> db.copy(tasks = db.tasks.filter { it.id != id })
        Kind.Health -> db.copy(health = db.health.filter { it.id != id })
        Kind.Incubation -> db.copy(incubation = db.incubation.filter { it.id != id })
    }

    /** Returns an error to show in the form, or opens the confirmation. */
    fun askDelete(kind: Kind, id: String): String? {
        if (kind == Kind.Flocks && db.entries.any { it.flock == id }) {
            return "This flock has egg records. Set its bird count to 0 to archive it and keep the records."
        }
        if (kind == Kind.Flocks && db.health.any { it.flock == id }) {
            return "This flock has health records. Set its bird count to 0 to archive it and keep the records."
        }
        if (kind == Kind.Feeds && db.moves.any { it.feed == id }) {
            return "This feed has stock entries. Its inventory item is needed to keep that history."
        }
        if (kind == Kind.Moves && !FarmJson.validate(without(kind, id))) {
            return "Deleting this entry would leave a negative stock balance."
        }
        open(DialogState.DeleteConfirm(kind, id))
        return null
    }

    fun confirmDelete(kind: Kind, id: String) {
        if (commit(without(kind, id))) complete("Record deleted")
    }

    // ---- Backup ----

    fun backupFileName() = "poultry-yard-$today.json"

    fun writeBackup(uri: Uri) {
        val json = FarmJson.encode(db, indent = 2)
        val resolver = getApplication<Application>().contentResolver
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    resolver.openOutputStream(uri, "wt")?.use { it.write(json.toByteArray(Charsets.UTF_8)) } != null
                }.getOrDefault(false)
            }
            if (ok) {
                if (dialog == DialogState.Backup) closeDialog()
                say("Backup saved")
            } else {
                say("The backup could not be saved. Try another location.")
            }
        }
    }

    fun readBackup(uri: Uri) {
        val resolver = getApplication<Application>().contentResolver
        viewModelScope.launch {
            val farm = withContext(Dispatchers.IO) {
                runCatching {
                    resolver.openInputStream(uri)?.use { input ->
                        val out = ByteArrayOutputStream()
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            out.write(buffer, 0, read)
                            if (out.size() > MAX_BACKUP_BYTES) return@runCatching null
                        }
                        FarmJson.decode(out.toString("UTF-8"))
                    }
                }.getOrNull()
            }
            if (dialog != DialogState.Backup) return@launch
            if (farm == null) {
                backupError = "Could not read this backup. Choose a JSON file saved from Poultry Yard."
            } else {
                open(DialogState.RestoreConfirm(farm))
            }
        }
    }

    fun restore(farm: FarmData) {
        if (commit(farm)) {
            flockFilter = ""
            showArchive = false
            eggFilter = ""
            eggWeek = false
            taskDone = false
            healthFlock = ""
            healthType = ""
            complete("Farm restored")
        }
    }

    private companion object {
        const val MAX_BACKUP_BYTES = 20 * 1024 * 1024
    }
}
