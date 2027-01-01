package com.onurbahtiyar.namazvakti

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** Bütün vakitler Türkiye saatidir; telefonun saat dilimi yanlış olsa da alarm doğru anda çalar. */
val TURKEY: ZoneId = ZoneId.of("Europe/Istanbul")

enum class Prayer(val label: String) {
    FAJR("Sabah"),
    SUNRISE("Güneş"),
    DHUHR("Öğle"),
    ASR("İkindi"),
    MAGHRIB("Akşam"),
    ISHA("Yatsı"),
}

/** Bir günün vakitleri: [Prayer] sırasıyla, gece yarısından itibaren dakika. */
data class DayTimes(val date: LocalDate, val minutes: List<Int>) {
    init {
        require(minutes.size == Prayer.entries.size)
    }

    fun time(p: Prayer): LocalTime = LocalTime.of(minutes[p.ordinal] / 60, minutes[p.ordinal] % 60)

    fun instant(p: Prayer): Instant = instantOf(minutes[p.ordinal])

    fun instantOf(minuteOfDay: Int): Instant =
        date.atTime(minuteOfDay / 60, minuteOfDay % 60).atZone(TURKEY).toInstant()

    fun isOrdered(): Boolean = minutes.zipWithNext().all { (a, b) -> a < b }
}

fun LocalTime.hhmm(): String = "%02d:%02d".format(hour, minute)

fun Instant.turkeyTime(): LocalTime = atZone(TURKEY).toLocalTime()
