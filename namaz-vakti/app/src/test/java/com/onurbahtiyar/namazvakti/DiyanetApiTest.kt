package com.onurbahtiyar.namazvakti

import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
class DiyanetApiTest {
    @Test
    fun `servisin gerçek yanıt biçimi okunur`() {
        val json = """[{"HicriTarihKisa":"19.7.1448","MiladiTarihKisa":"28.12.2026","Aksam":"17:50",
            "Gunes":"08:21","Ikindi":"15:29","Imsak":"06:49","Ogle":"13:10","Yatsi":"19:16"}]"""
        val day = DiyanetApi.parseTimes(json).single()
        assertEquals(LocalDate.of(2026, 12, 28), day.date)
        assertEquals(
            listOf("06:49", "08:21", "13:10", "15:29", "17:50", "19:16"),
            Prayer.entries.map { day.time(it).hhmm() },
        )
    }

    @Test
    fun `il merkezi en üstte Merkez adıyla çıkar`() {
        val json = """[{"IlceAdi":"AKYAZI","IlceAdiEn":"AKYAZI","IlceID":"9800"},
            {"IlceAdi":"SAKARYA","IlceAdiEn":"SAKARYA","IlceID":"9807"},
            {"IlceAdi":"KIZILCAHAMAM","IlceAdiEn":"KIZILCAHAMAM","IlceID":"1"}]"""
        val list = DiyanetApi.centerFirst(DiyanetApi.parsePlaces(json, "Ilce"), CITIES.first { it.name == "Sakarya" })
        assertEquals(listOf("Merkez", "Akyazı", "Kızılcahamam"), list.map { it.name })
        assertEquals("9807", list.first().id)
    }
}
