package com.onurbahtiyar.namazvakti

import org.json.JSONArray
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

data class Place(val id: String, val name: String)

/** Diyanet'in ilçe vakitlerini aylık olarak sunan, anahtar gerektirmeyen servis. */
object DiyanetApi {
    private const val BASE = "https://ezanvakti.emushaf.net"
    private const val TURKEY_ID = "2"
    private val DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy")
    private val FIELDS = listOf("Imsak", "Gunes", "Ogle", "Ikindi", "Aksam", "Yatsi")

    fun districts(city: City): List<Place> {
        val cities = parsePlaces(Http.text("$BASE/sehirler/$TURKEY_ID"), "Sehir")
        val id = cities.firstOrNull { placeKey(it.name) == placeKey(city.name) }?.id
            ?: error("${city.name} listede yok")
        return centerFirst(parsePlaces(Http.text("$BASE/ilceler/$id"), "Ilce"), city)
    }

    /** Diyanet il merkezini ilin kendi adıyla listeler; "Merkez" olarak en üste alınır. */
    fun centerFirst(list: List<Place>, city: City): List<Place> {
        val (center, rest) = list.partition { placeKey(it.name) == placeKey(city.name) }
        return center.map { it.copy(name = "Merkez") } + rest.map { it.copy(name = titleCase(it.name)) }
    }

    private fun titleCase(s: String): String {
        val tr = Locale.forLanguageTag("tr-TR")
        return s.lowercase(tr).split(" ").joinToString(" ") { w -> w.replaceFirstChar { it.titlecase(tr) } }
    }

    fun times(districtId: String): List<DayTimes> =
        parseTimes(Http.text("$BASE/vakitler/$districtId"))

    fun parsePlaces(json: String, prefix: String): List<Place> {
        val a = JSONArray(json)
        return (0 until a.length()).map {
            val o = a.getJSONObject(it)
            Place(o.getString("${prefix}ID"), o.getString("${prefix}Adi"))
        }
    }

    fun parseTimes(json: String): List<DayTimes> {
        val a = JSONArray(json)
        return (0 until a.length()).map {
            val o = a.getJSONObject(it)
            DayTimes(
                LocalDate.parse(o.getString("MiladiTarihKisa"), DATE),
                FIELDS.map { f -> minutes(o.getString(f)) },
            )
        }
    }

    private fun minutes(hhmm: String): Int {
        val (h, m) = hhmm.trim().split(":").map(String::toInt)
        require(h in 0..23 && m in 0..59) { hhmm }
        return h * 60 + m
    }
}
