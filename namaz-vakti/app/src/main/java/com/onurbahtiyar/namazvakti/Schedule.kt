package com.onurbahtiyar.namazvakti

import java.time.Duration
import java.time.Instant
import java.time.LocalDate

enum class EventKind {
    /** Sabah alarmı. */
    WAKE,

    /** Namaza yarım saat kala arama ekranı. */
    CALL,

    /** Vakit girdi bildirimi. */
    ENTER,
}

data class Event(val kind: EventKind, val prayer: Prayer, val prayerAt: Instant, val at: Instant)

data class AlarmSettings(
    val wake: Boolean = true,
    val wakeBeforeSunrise: Int = 0,
    val call: Boolean = true,
    val notify: Boolean = true,
)

object Schedule {
    val CALL_BEFORE: Duration = Duration.ofMinutes(30)

    private val DAYTIME = listOf(Prayer.DHUHR, Prayer.ASR, Prayer.MAGHRIB, Prayer.ISHA)

    /** Sabah alarmının çalacağı dakika; hiçbir zaman imsaktan önce değildir. */
    fun wakeMinute(day: DayTimes, beforeSunrise: Int): Int {
        val fajr = day.minutes[Prayer.FAJR.ordinal]
        if (beforeSunrise <= 0) return fajr
        return maxOf(fajr, day.minutes[Prayer.SUNRISE.ordinal] - beforeSunrise)
    }

    fun eventsOf(day: DayTimes, s: AlarmSettings): List<Event> = buildList {
        val fajrAt = day.instant(Prayer.FAJR)
        if (s.wake) {
            val at = day.instantOf(wakeMinute(day, s.wakeBeforeSunrise))
            add(Event(EventKind.WAKE, Prayer.FAJR, fajrAt, at))
        } else if (s.notify) {
            add(Event(EventKind.ENTER, Prayer.FAJR, fajrAt, fajrAt))
        }
        for (p in DAYTIME) {
            val at = day.instant(p)
            if (s.call) add(Event(EventKind.CALL, p, at, at - CALL_BEFORE))
            if (s.notify) add(Event(EventKind.ENTER, p, at, at))
        }
    }.sortedBy { it.at }

    fun next(kind: EventKind, after: Instant, s: AlarmSettings, times: (LocalDate) -> DayTimes): Event? {
        val today = after.atZone(TURKEY).toLocalDate()
        return (0L..2L).firstNotNullOfOrNull { d ->
            eventsOf(times(today.plusDays(d)), s).firstOrNull { it.kind == kind && it.at > after }
        }
    }

    /** Ekranda gösterilen "sıradaki namaz". */
    fun nextPrayer(after: Instant, times: (LocalDate) -> DayTimes): Pair<Prayer, Instant> {
        val today = after.atZone(TURKEY).toLocalDate()
        for (d in 0L..1L) {
            val day = times(today.plusDays(d))
            for (p in Prayer.entries) {
                if (p != Prayer.SUNRISE && day.instant(p) > after) return p to day.instant(p)
            }
        }
        error("yarının sabah namazı her zaman ileridedir")
    }
}
