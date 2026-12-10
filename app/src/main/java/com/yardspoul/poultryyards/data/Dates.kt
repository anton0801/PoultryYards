package com.yardspoul.poultryyards.data

import java.util.Calendar
import java.util.Locale

/**
 * Calendar dates kept as "YYYY-MM-DD" strings, as in the web version, so that
 * they sort and compare as plain text. Arithmetic uses epoch days, which works on every API level.
 */
object Dates {
    private val months = arrayOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December",
    )
    private val shape = Regex("^\\d{4}-\\d{2}-\\d{2}$")
    private const val DAY_MS = 86_400_000L

    /** Today's local date, shifted by [offset] days. */
    fun today(offset: Int = 0): String {
        val now = Calendar.getInstance()
        val base = daysFromCivil(
            now.get(Calendar.YEAR),
            now.get(Calendar.MONTH) + 1,
            now.get(Calendar.DAY_OF_MONTH),
        )
        return format(base + offset)
    }

    fun isValid(value: String?): Boolean {
        if (value == null || !shape.matches(value)) return false
        val y = value.substring(0, 4).toInt()
        val m = value.substring(5, 7).toInt()
        val d = value.substring(8, 10).toInt()
        return m in 1..12 && d in 1..daysInMonth(y, m)
    }

    fun addDays(value: String, days: Int): String = format(toEpochDay(value) + days)

    fun toEpochDay(value: String): Long =
        daysFromCivil(value.substring(0, 4).toInt(), value.substring(5, 7).toInt(), value.substring(8, 10).toInt())

    fun format(epochDay: Long): String {
        val (y, m, d) = civilFromDays(epochDay)
        return "%04d-%02d-%02d".format(Locale.US, y, m, d)
    }

    /** "6 December" or, with [long], "6 December 2026". */
    fun label(value: String, long: Boolean = false): String {
        if (!isValid(value)) return value
        val y = value.substring(0, 4).toInt()
        val m = value.substring(5, 7).toInt()
        val d = value.substring(8, 10).toInt()
        return if (long) "$d ${months[m - 1]} $y" else "$d ${months[m - 1]}"
    }

    /** Compact form for date inputs: "6 Dec 2026". */
    fun short(value: String): String {
        if (!isValid(value)) return value
        val m = value.substring(5, 7).toInt()
        return "${value.substring(8, 10).toInt()} ${months[m - 1].take(3)} ${value.take(4)}"
    }

    fun year(value: String): String = value.take(4)

    /** UTC milliseconds (as used by the Material date picker) to a date string. */
    fun fromUtcMillis(millis: Long): String = format(millis.floorDiv(DAY_MS))

    fun toUtcMillis(value: String): Long = toEpochDay(value) * DAY_MS

    private fun isLeap(y: Int) = (y % 4 == 0 && y % 100 != 0) || y % 400 == 0

    private fun daysInMonth(y: Int, m: Int) = when (m) {
        2 -> if (isLeap(y)) 29 else 28
        4, 6, 9, 11 -> 30
        else -> 31
    }

    // Howard Hinnant's civil-calendar algorithms.
    private fun daysFromCivil(year: Int, m: Int, d: Int): Long {
        val y = if (m <= 2) year - 1 else year
        val era = y.floorDiv(400)
        val yoe = y - era * 400
        val mp = (m + 9) % 12
        val doy = (153 * mp + 2) / 5 + d - 1
        val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
        return era.toLong() * 146_097 + doe - 719_468
    }

    private fun civilFromDays(days: Long): Triple<Int, Int, Int> {
        val z = days + 719_468
        val era = z.floorDiv(146_097L)
        val doe = (z - era * 146_097).toInt()
        val yoe = (doe - doe / 1460 + doe / 36_524 - doe / 146_096) / 365
        val y = yoe + era * 400
        val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
        val mp = (5 * doy + 2) / 153
        val d = doy - (153 * mp + 2) / 5 + 1
        val m = if (mp < 10) mp + 3 else mp - 9
        return Triple((if (m <= 2) y + 1 else y).toInt(), m, d)
    }
}
