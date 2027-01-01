package com.onurbahtiyar.namazvakti

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CitiesTest {
    @Test
    fun `81 il vardır ve hepsi Türkiye sınırları içindedir`() {
        assertEquals(81, CITIES.map { placeKey(it.name) }.toSet().size)
        assertTrue(CITIES.all { it.lat in 35.8..42.2 && it.lon in 25.6..44.9 })
    }

    @Test
    fun `büyük küçük harf ve Türkçe karakter eşleşmeyi bozmaz`() {
        assertEquals(placeKey("Şanlıurfa"), placeKey("ŞANLIURFA"))
        assertEquals(placeKey("İstanbul"), placeKey("ISTANBUL"))
        assertEquals(placeKey("Iğdır"), placeKey("IĞDIR"))
    }
}
