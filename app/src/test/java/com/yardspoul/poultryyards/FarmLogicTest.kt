package com.yardspoul.poultryyards

import com.yardspoul.poultryyards.data.Catalog
import com.yardspoul.poultryyards.data.Dates
import com.yardspoul.poultryyards.data.Fmt
import com.yardspoul.poultryyards.ui.parseKg
import com.yardspoul.poultryyards.ui.parseWhole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FarmLogicTest {
    @Test
    fun validatesCalendarDates() {
        assertTrue(Dates.isValid("2024-02-29"))
        assertFalse(Dates.isValid("2023-02-29"))
        assertFalse(Dates.isValid("2026-13-01"))
        assertFalse(Dates.isValid("2026-1-01"))
        assertFalse(Dates.isValid(""))
    }

    @Test
    fun addsDaysAcrossMonthsAndYears() {
        assertEquals("2027-01-09", Dates.addDays("2026-12-05", 35))
        assertEquals("2024-03-01", Dates.addDays("2024-02-28", 2))
        assertEquals("2026-11-29", Dates.addDays("2026-12-05", -6))
        assertEquals("2026-12-05", Dates.fromUtcMillis(Dates.toUtcMillis("2026-12-05")))
    }

    @Test
    fun formatsLabels() {
        assertEquals("5 December", Dates.label("2026-12-05"))
        assertEquals("5 December 2026", Dates.label("2026-12-05", long = true))
        assertEquals("5 Dec 2026", Dates.short("2026-12-05"))
    }

    @Test
    fun incubationWindowsMatchWebVersion() {
        assertEquals("2026-12-26" to "2026-12-26", Catalog.incubationWindow("hen", "Leghorn", "2026-12-05"))
        assertEquals("2027-01-02" to "2027-01-08", Catalog.incubationWindow("goose", "Embden", "2026-12-05"))
        assertEquals("2027-01-09" to "2027-01-11", Catalog.incubationWindow("duck", " muscovy ", "2026-12-05"))
        assertNull(Catalog.incubationWindow("emu", "Any", "2026-12-05"))
    }

    @Test
    fun parsesTypedNumbers() {
        assertEquals(14L, parseWhole("14", 1, 999_999))
        assertNull(parseWhole("0", 1, 999_999))
        assertNull(parseWhole("1.5", 0, 999_999))
        assertEquals(5_500L, parseKg("5.5", 0))
        assertEquals(1L, parseKg("0,001", 1))
        assertNull(parseKg("0.0001", 1))
        assertNull(parseKg("1000000", 0))
    }

    @Test
    fun formatsKilograms() {
        assertEquals("1,234.567", Fmt.kg(1_234_567))
        assertEquals("25", Fmt.kg(25_000))
        assertEquals("5.5", Fmt.kgInput(5_500))
    }
}
