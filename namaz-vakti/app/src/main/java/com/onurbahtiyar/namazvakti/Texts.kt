package com.onurbahtiyar.namazvakti

import java.time.Duration
import java.time.LocalTime

object Texts {
    fun halfHourLeft(p: Prayer) = "${p.label} namazına yarım saat kaldı"

    fun entered(p: Prayer) = "${p.label} namazı vakti girdi"

    fun remaining(d: Duration): String {
        // Yukarı yuvarla: 29 dk 40 sn kala "30 dakika" yazsın.
        val total = (d.seconds + 59) / 60
        val h = total / 60
        val m = total % 60
        return when {
            h > 0 && m > 0 -> "$h saat $m dakika kaldı"
            h > 0 -> "$h saat kaldı"
            else -> "$m dakika kaldı"
        }
    }

    /** Saati yazıyla verir; telefonun okuma motoru "13:05"i farklı okuyabiliyor. */
    fun spoken(t: LocalTime): String = when {
        t.minute == 0 -> number(t.hour)
        t.minute < 10 -> "${number(t.hour)} sıfır ${number(t.minute)}"
        else -> "${number(t.hour)} ${number(t.minute)}"
    }

    fun number(n: Int): String {
        require(n in 0..59)
        if (n == 0) return "sıfır"
        return listOf(TENS[n / 10], ONES[n % 10]).filter { it.isNotEmpty() }.joinToString(" ")
    }

    private val TENS = listOf("", "on", "yirmi", "otuz", "kırk", "elli")
    private val ONES = listOf("", "bir", "iki", "üç", "dört", "beş", "altı", "yedi", "sekiz", "dokuz")
}
