package com.onurbahtiyar.namazvakti

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
class TimesRepoTest {
    private val prefs = Prefs(RuntimeEnvironment.getApplication())
    private val day = LocalDate.parse("2027-01-10")
    private val istanbul = CITIES.first { it.name == "İstanbul" }
    private fun calc(d: LocalDate) = Calculator.calculate(istanbul.lat, istanbul.lon, d)
    private fun DayTimes.shifted(by: Int) = copy(minutes = minutes.map { it + by })

    @Before
    fun setUp() {
        prefs.city = istanbul.name
        prefs.timesJson = ""
    }

    @Test
    fun `indirilen gün varsa aynen kullanılır`() {
        prefs.timesJson = TimesRepo.encode(listOf(calc(day).shifted(3)))
        assertEquals(calc(day).shifted(3), TimesRepo(prefs).day(day))
        assertTrue(TimesRepo(prefs).isOfficial(day))
    }

    @Test
    fun `indirilen günler bitince hesap ilçe farkıyla sürer`() {
        prefs.timesJson = TimesRepo.encode(listOf(calc(day).shifted(3)))
        val later = day.plusDays(20)
        assertEquals(calc(later).shifted(3), TimesRepo(prefs).day(later))
    }

    @Test
    fun `hiç veri yoksa hesap kullanılır`() {
        assertEquals(calc(day), TimesRepo(prefs).day(day))
    }

    @Test
    fun `bir saat kaymış ya da sırası bozuk veri reddedilir`() {
        val repo = TimesRepo(prefs)
        assertTrue(repo.isPlausible(calc(day).shifted(5)))
        assertFalse(repo.isPlausible(calc(day).shifted(60)))
        assertFalse(repo.isPlausible(calc(day).copy(minutes = calc(day).minutes.reversed())))
    }

    @Test
    fun `hesap yılın her günü her ilde sıralı vakit verir`() {
        for (c in CITIES) for (d in 0L until 365L step 7) {
            val t = Calculator.calculate(c.lat, c.lon, LocalDate.parse("2027-01-01").plusDays(d))
            assertTrue("${c.name} $t", t.isOrdered())
        }
    }
}
