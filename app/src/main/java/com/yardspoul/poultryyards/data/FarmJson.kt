package com.yardspoul.poultryyards.data

import org.json.JSONArray
import org.json.JSONObject

/**
 * Reads and writes the farm in the same JSON layout as the web version (version 1),
 * so backups move freely between the two. Validation mirrors the web rules.
 */
object FarmJson {
    private class Invalid : Exception()

    private const val MAX_SAFE = 9_007_199_254_740_991L

    fun encode(d: FarmData, indent: Int = 0): String {
        val root = JSONObject()
        root.put("version", 1)
        root.put("flocks", JSONArray(d.flocks.map {
            JSONObject().put("id", it.id).put("note", it.note).put("name", it.name)
                .put("species", it.species).put("breed", it.breed).put("count", it.count).put("date", it.date)
        }))
        root.put("entries", JSONArray(d.entries.map {
            JSONObject().put("id", it.id).put("note", it.note).put("flock", it.flock)
                .put("date", it.date).put("eggs", it.eggs).put("damaged", it.damaged)
        }))
        root.put("feeds", JSONArray(d.feeds.map {
            JSONObject().put("id", it.id).put("note", it.note).put("name", it.name).put("minimum", it.minimum)
        }))
        root.put("moves", JSONArray(d.moves.map {
            JSONObject().put("id", it.id).put("note", it.note).put("feed", it.feed)
                .put("date", it.date).put("grams", it.grams)
        }))
        root.put("tasks", JSONArray(d.tasks.map {
            JSONObject().put("id", it.id).put("note", it.note).put("name", it.name)
                .put("date", it.date).put("done", it.done)
        }))
        root.put("health", JSONArray(d.health.map {
            JSONObject().put("id", it.id).put("note", it.note).put("name", it.name)
                .put("flock", it.flock).put("type", it.type).put("date", it.date)
                .put("followUp", it.followUp).put("followDone", it.followDone)
                .put("eggHold", it.eggHold).put("meatHold", it.meatHold)
                .put("dose", it.dose).put("lot", it.lot)
                .put("birds", it.birds ?: JSONObject.NULL).put("weight", it.weight ?: JSONObject.NULL)
        }))
        root.put("incubation", JSONArray(d.incubation.map {
            JSONObject().put("id", it.id).put("note", it.note).put("species", it.species)
                .put("breed", it.breed).put("date", it.date).put("eggs", it.eggs)
                .put("expected", it.expected).put("hatched", it.hatched ?: JSONObject.NULL)
                .put("hatchDate", it.hatchDate)
        }))
        return if (indent > 0) root.toString(indent) else root.toString()
    }

    /** Parses and validates a farm; null when the text is not a valid Poultry Yard farm. */
    fun decode(text: String): FarmData? = try {
        val root = JSONObject(text)
        if (safe(root.opt("version")) != 1L) throw Invalid()
        val data = FarmData(
            flocks = records(root, "flocks", required = true) {
                Flock(it.id(), it.str("name"), it.str("species"), it.str("breed"), it.int("count"), it.str("date"), it.str("note"))
            },
            entries = records(root, "entries", required = true) {
                EggEntry(it.id(), it.str("flock"), it.str("date"), it.int("eggs"), it.int("damaged"), it.str("note"))
            },
            feeds = records(root, "feeds", required = true) {
                Feed(it.id(), it.str("name"), it.long("minimum"), it.str("note"))
            },
            moves = records(root, "moves", required = true) {
                FeedMove(it.id(), it.str("feed"), it.str("date"), it.long("grams"), it.str("note"))
            },
            tasks = records(root, "tasks", required = true) {
                CareTask(it.id(), it.str("name"), it.str("date"), it.bool("done"), it.str("note"))
            },
            health = records(root, "health", required = false) {
                HealthRecord(
                    id = it.id(), name = it.str("name"), flock = it.str("flock"), type = it.str("type"),
                    date = it.str("date"), followUp = it.str("followUp"), followDone = it.bool("followDone"),
                    eggHold = it.str("eggHold"), meatHold = it.str("meatHold"),
                    dose = it.str("dose"), lot = it.str("lot"),
                    birds = it.intOrNull("birds"), weight = it.intOrNull("weight"), note = it.str("note"),
                )
            },
            incubation = records(root, "incubation", required = false) {
                IncubationBatch(
                    id = it.id(), species = it.str("species"), breed = it.str("breed"), date = it.str("date"),
                    eggs = it.int("eggs"), expected = it.str("expected"), hatched = it.intOrNull("hatched"),
                    hatchDate = it.str("hatchDate"), note = it.str("note"),
                )
            },
        )
        if (validate(data)) data else null
    } catch (_: Exception) {
        null
    }

    private fun <T> records(root: JSONObject, key: String, required: Boolean, read: (JSONObject) -> T): List<T> {
        if (!root.has(key)) {
            if (required) throw Invalid() else return emptyList()
        }
        val array = root.opt(key) as? JSONArray ?: throw Invalid()
        return List(array.length()) { index ->
            read(array.opt(index) as? JSONObject ?: throw Invalid())
        }
    }

    private fun safe(value: Any?): Long? = when (value) {
        is Int -> value.toLong()
        is Long -> value.takeIf { it in -MAX_SAFE..MAX_SAFE }
        is Number -> {
            val v = value.toDouble()
            if (v.isFinite() && v == Math.floor(v) && kotlin.math.abs(v) <= MAX_SAFE) v.toLong() else null
        }
        else -> null
    }

    private fun JSONObject.id(): String = str("id")
    private fun JSONObject.str(key: String): String = opt(key) as? String ?: throw Invalid()
    private fun JSONObject.bool(key: String): Boolean = opt(key) as? Boolean ?: throw Invalid()
    private fun JSONObject.long(key: String): Long = safe(opt(key)) ?: throw Invalid()
    private fun JSONObject.int(key: String): Int {
        val v = long(key)
        if (v !in Int.MIN_VALUE..Int.MAX_VALUE) throw Invalid()
        return v.toInt()
    }
    private fun JSONObject.intOrNull(key: String): Int? {
        if (!has(key)) throw Invalid()
        if (isNull(key)) return null
        return int(key)
    }

    private fun str(v: String, max: Int = 120) = v.length <= max
    private fun named(v: String, max: Int = 120) = str(v, max) && v.isNotBlank()
    private fun num(v: Long, min: Long = 0, max: Long = 999_999) = v in min..max
    private fun laterDate(value: String, base: String) = value.isEmpty() || (Dates.isValid(value) && value >= base)

    private fun <T> common(rows: List<T>, id: (T) -> String, note: (T) -> String): Boolean =
        rows.all { named(id(it), 100) && str(note(it), 1500) } && rows.map(id).toSet().size == rows.size

    /** The same rules the web version applies before every save and restore. */
    fun validate(d: FarmData): Boolean {
        if (!common(d.flocks, { it.id }, { it.note })) return false
        if (!common(d.entries, { it.id }, { it.note })) return false
        if (!common(d.feeds, { it.id }, { it.note })) return false
        if (!common(d.moves, { it.id }, { it.note })) return false
        if (!common(d.tasks, { it.id }, { it.note })) return false
        if (!common(d.health, { it.id }, { it.note })) return false
        if (!common(d.incubation, { it.id }, { it.note })) return false
        val feedIds = d.feeds.map { it.id }.toSet()
        val flockIds = d.flocks.map { it.id }.toSet()
        return d.flocks.all {
            named(it.name) && Catalog.species(it.species) != null && named(it.breed) &&
                num(it.count.toLong()) && (it.date.isEmpty() || Dates.isValid(it.date))
        } && d.entries.all {
            it.flock in flockIds && Dates.isValid(it.date) && num(it.eggs.toLong()) &&
                num(it.damaged.toLong(), 0, it.eggs.toLong())
        } && d.feeds.all {
            named(it.name) && num(it.minimum, 0, 999_999_999) && d.balance(it.id) >= 0
        } && d.moves.all {
            it.feed in feedIds && Dates.isValid(it.date) && num(it.grams, -999_999_999, 999_999_999) && it.grams != 0L
        } && d.tasks.all {
            named(it.name) && Dates.isValid(it.date)
        } && d.health.all { validHealth(it, flockIds) } &&
            d.incubation.all { validBatch(it) }
    }

    private fun validHealth(r: HealthRecord, flockIds: Set<String>): Boolean {
        val type = Catalog.healthType(r.type) ?: return false
        return r.flock in flockIds && named(r.name) && Dates.isValid(r.date) &&
            laterDate(r.followUp, r.date) && (r.followUp.isNotEmpty() || !r.followDone) &&
            laterDate(r.eggHold, r.date) && laterDate(r.meatHold, r.date) &&
            str(r.lot) && str(r.dose) &&
            (type.product || (r.lot.isEmpty() && r.dose.isEmpty() && r.eggHold.isEmpty() && r.meatHold.isEmpty())) &&
            (r.birds == null || num(r.birds.toLong(), 1)) &&
            (if (r.type == "weight") r.weight != null && num(r.weight.toLong(), 1) else r.weight == null)
    }

    private fun validBatch(r: IncubationBatch): Boolean =
        named(r.breed) && Catalog.incubationWindow(r.species, r.breed, r.date) != null &&
            num(r.eggs.toLong(), 1) && laterDate(r.expected, r.date) &&
            (if (r.hatched == null) r.hatchDate.isEmpty()
            else num(r.hatched.toLong(), 0, r.eggs.toLong()) && Dates.isValid(r.hatchDate) && r.hatchDate >= r.date)
}
