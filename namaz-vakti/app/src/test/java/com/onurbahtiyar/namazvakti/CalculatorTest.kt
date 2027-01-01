package com.onurbahtiyar.namazvakti

import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import kotlin.math.abs

class CalculatorTest {
    /** Resmî vakitler: namazvakitleri.diyanet.gov.tr (İstanbul, yıl boyu) ve il merkezleri. */
    private val official = """
            İstanbul 2027-01-15 06:50 08:20 13:18 15:44 18:06 19:31
            İstanbul 2027-02-15 06:27 07:52 13:23 16:16 18:44 20:04
            İstanbul 2027-03-15 05:45 07:10 13:18 16:37 19:17 20:36
            İstanbul 2027-04-15 04:47 06:19 13:09 16:52 19:50 21:15
            İstanbul 2027-05-15 03:54 05:40 13:05 17:01 20:21 22:00
            İstanbul 2027-06-15 03:24 05:24 13:09 17:09 20:45 22:36
            İstanbul 2027-07-15 03:43 05:37 13:15 17:13 20:43 22:28
            İstanbul 2027-08-15 04:29 06:06 13:14 17:03 20:11 21:42
            İstanbul 2027-09-15 05:10 06:37 13:05 16:35 19:22 20:43
            İstanbul 2027-10-15 05:44 07:08 12:55 16:00 18:32 19:51
            İstanbul 2027-11-15 06:16 07:44 12:54 15:29 17:53 19:16
            İstanbul 2027-12-15 06:42 08:14 13:04 15:23 17:43 19:10
            Ankara 2027-01-15 06:33 08:02 13:03 15:32 17:54 19:17
            Sakarya 2027-01-15 06:44 08:14 13:12 15:39 18:01 19:26
            İzmir 2027-01-15 06:54 08:21 13:26 15:59 18:21 19:42
            Erzurum 2027-01-15 05:59 07:28 12:29 14:58 17:20 18:43
            Van 2027-01-15 05:49 07:16 12:21 14:54 17:16 18:37
            Hatay 2027-01-15 06:15 07:39 12:50 15:28 17:50 19:09
            Edirne 2027-01-15 07:00 08:32 13:28 15:52 18:14 19:40
    """.trimIndent().lines()

    @Test
    fun `çevrimdışı hesap Diyanet vakitlerinden en çok iki dakika sapar`() {
        for (line in official) {
            val f = line.split(" ")
            val city = CITIES.first { it.name == f[0] }
            val got = Calculator.calculate(city.lat, city.lon, LocalDate.parse(f[1]))
            f.drop(2).forEachIndexed { i, hhmm ->
                val (h, m) = hhmm.split(":").map(String::toInt)
                val diff = got.minutes[i] - (h * 60 + m)
                assertTrue("$line, ${Prayer.entries[i].label}: $diff dk", abs(diff) <= 2)
            }
        }
    }
}
