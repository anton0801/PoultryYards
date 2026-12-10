package com.yardspoul.poultryyards.data

data class Species(val id: String, val name: String, val breeds: List<String>)

data class HealthType(val id: String, val name: String, val product: Boolean = false)

object Catalog {
    val species = listOf(
        Species(
            "hen", "Chickens", listOf(
                "Leghorn", "Rhode Island Red", "Plymouth Rock", "Sussex", "Orpington", "Silkie",
                "Australorp", "Marans", "Russian White", "Kuchinskaya Jubilee", "Araucana", "Wyandotte",
            )
        ),
        Species("duck", "Ducks", listOf("Pekin", "Muscovy", "Indian Runner", "Khaki Campbell", "Cayuga", "Rouen")),
        Species("goose", "Geese", listOf("Embden", "Toulouse", "Pomeranian", "Chinese", "African", "Sebastopol")),
        Species("turkey", "Turkeys", listOf("Bronze", "White Holland", "Narragansett", "Bourbon Red")),
        Species("quail", "Quail", listOf("Japanese", "Pharaoh", "English White", "Texas White", "Estonian")),
        Species("guinea", "Guinea fowl", listOf("Pearl", "White", "Lavender")),
    )

    val healthTypes = listOf(
        HealthType("vaccine", "Vaccination", product = true),
        HealthType("medicine", "Medication", product = true),
        HealthType("parasite", "Parasite treatment", product = true),
        HealthType("supplement", "Supplement", product = true),
        HealthType("observation", "Observation"),
        HealthType("weight", "Weighing"),
    )

    fun species(id: String?): Species? = species.find { it.id == id }
    fun healthType(id: String?): HealthType? = healthTypes.find { it.id == id }

    // Planning ranges from the Mississippi State University Extension hatchery management guide.
    private val incubationDays = mapOf(
        "hen" to (21 to 21), "duck" to (28 to 28), "goose" to (28 to 34),
        "turkey" to (28 to 28), "quail" to (17 to 17), "guinea" to (28 to 28),
    )

    /** First and last expected hatch day for eggs of [bird]/[breed] set on [laid]. */
    fun incubationWindow(bird: String, breed: String, laid: String): Pair<String, String>? {
        if (!Dates.isValid(laid)) return null
        val days = incubationDays[bird] ?: return null
        val range = if (bird == "duck" && breed.trim().lowercase() == "muscovy") 35 to 37 else days
        val first = Dates.addDays(laid, range.first)
        val last = Dates.addDays(laid, range.second)
        return if (Dates.isValid(first) && Dates.isValid(last)) first to last else null
    }
}

data class Flock(
    val id: String,
    val name: String,
    val species: String,
    val breed: String,
    val count: Int,
    val date: String,
    val note: String,
)

data class EggEntry(
    val id: String,
    val flock: String,
    val date: String,
    val eggs: Int,
    val damaged: Int,
    val note: String,
)

/** A feed type. [minimum] is the low-stock threshold in grams. */
data class Feed(
    val id: String,
    val name: String,
    val minimum: Long,
    val note: String,
)

/** Stock added (positive grams) or used (negative grams). */
data class FeedMove(
    val id: String,
    val feed: String,
    val date: String,
    val grams: Long,
    val note: String,
)

data class CareTask(
    val id: String,
    val name: String,
    val date: String,
    val done: Boolean,
    val note: String,
)

data class HealthRecord(
    val id: String,
    val name: String,
    val flock: String,
    val type: String,
    val date: String,
    val followUp: String,
    val followDone: Boolean,
    val eggHold: String,
    val meatHold: String,
    val dose: String,
    val lot: String,
    val birds: Int?,
    val weight: Int?,
    val note: String,
)

data class IncubationBatch(
    val id: String,
    val species: String,
    val breed: String,
    val date: String,
    val eggs: Int,
    val expected: String,
    val hatched: Int?,
    val hatchDate: String,
    val note: String,
)

data class FarmData(
    val flocks: List<Flock> = emptyList(),
    val entries: List<EggEntry> = emptyList(),
    val feeds: List<Feed> = emptyList(),
    val moves: List<FeedMove> = emptyList(),
    val tasks: List<CareTask> = emptyList(),
    val health: List<HealthRecord> = emptyList(),
    val incubation: List<IncubationBatch> = emptyList(),
) {
    fun balance(feed: String): Long = moves.sumOf { if (it.feed == feed) it.grams else 0L }
}

enum class Kind { Flocks, Entries, Feeds, Moves, Tasks, Health, Incubation }
