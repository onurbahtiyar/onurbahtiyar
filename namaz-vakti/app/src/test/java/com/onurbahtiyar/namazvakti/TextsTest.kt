package com.onurbahtiyar.namazvakti

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Duration
import java.time.LocalTime

class TextsTest {
    @Test
    fun `saatler yazıyla okunur`() {
        assertEquals("on üç on dört", Texts.spoken(LocalTime.of(13, 14)))
        assertEquals("on üç sıfır beş", Texts.spoken(LocalTime.of(13, 5)))
        assertEquals("yirmi", Texts.spoken(LocalTime.of(20, 0)))
        assertEquals("sıfır otuz", Texts.spoken(LocalTime.of(0, 30)))
    }

    @Test
    fun `kalan süre yukarı yuvarlanır`() {
        assertEquals("30 dakika kaldı", Texts.remaining(Duration.ofSeconds(29 * 60 + 20)))
        assertEquals("2 saat kaldı", Texts.remaining(Duration.ofHours(2)))
        assertEquals("1 saat 5 dakika kaldı", Texts.remaining(Duration.ofMinutes(65)))
    }
}
