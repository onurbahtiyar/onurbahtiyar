package com.onurbahtiyar.namazvakti

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime

class ScheduleTest {
    private fun hm(s: String) = s.split(":").let { it[0].toInt() * 60 + it[1].toInt() }
    private val base = listOf("06:50", "08:22", "13:13", "15:32", "17:54", "19:20").map(::hm)
    private val times = { d: LocalDate -> DayTimes(d, base) }
    private fun at(s: String): Instant = LocalDateTime.parse(s).atZone(TURKEY).toInstant()

    @Test
    fun `gün içinde doğru sırayla uyarır`() {
        val got = Schedule.eventsOf(times(LocalDate.parse("2027-01-01")), AlarmSettings())
            .map { "${it.kind} ${it.prayer} ${it.at.turkeyTime().hhmm()}" }
        assertEquals(
            listOf(
                "WAKE FAJR 06:50",
                "CALL DHUHR 12:43", "ENTER DHUHR 13:13",
                "CALL ASR 15:02", "ENTER ASR 15:32",
                "CALL MAGHRIB 17:24", "ENTER MAGHRIB 17:54",
                "CALL ISHA 18:50", "ENTER ISHA 19:20",
            ),
            got,
        )
    }

    @Test
    fun `sabah için yarım saat araması yoktur`() {
        for (wake in listOf(true, false)) {
            val events = Schedule.eventsOf(times(LocalDate.parse("2027-01-01")), AlarmSettings(wake = wake))
            assertTrue(events.none { it.kind == EventKind.CALL && it.prayer == Prayer.FAJR })
        }
    }

    @Test
    fun `sabah alarmı kapalıysa sabah vakti bildirimle haber verilir`() {
        val s = AlarmSettings(wake = false)
        assertNull(Schedule.next(EventKind.WAKE, at("2027-01-01T00:00"), s, times))
        val e = Schedule.next(EventKind.ENTER, at("2027-01-01T00:00"), s, times)!!
        assertEquals(Prayer.FAJR, e.prayer)
    }

    @Test
    fun `yatsıdan sonra yarının olaylarına geçer`() {
        val now = at("2027-01-01T23:30")
        assertEquals(at("2027-01-02T06:50"), Schedule.next(EventKind.WAKE, now, AlarmSettings(), times)!!.at)
        assertEquals(at("2027-01-02T12:43"), Schedule.next(EventKind.CALL, now, AlarmSettings(), times)!!.at)
        assertEquals(Prayer.FAJR to at("2027-01-02T06:50"), Schedule.nextPrayer(now, times))
    }

    @Test
    fun `tam vakit anında aynı olay yeniden kurulmaz`() {
        val now = at("2027-01-01T13:13")
        assertEquals(Prayer.ASR, Schedule.next(EventKind.ENTER, now, AlarmSettings(), times)!!.prayer)
    }

    @Test
    fun `güneşe göre alarm imsaktan erkene düşmez`() {
        val day = times(LocalDate.parse("2027-01-01"))
        assertEquals(hm("07:22"), Schedule.wakeMinute(day, 60))
        assertEquals(hm("06:50"), Schedule.wakeMinute(day, 120))
    }
}
