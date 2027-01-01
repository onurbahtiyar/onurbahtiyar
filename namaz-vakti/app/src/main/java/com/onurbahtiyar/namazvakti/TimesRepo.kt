package com.onurbahtiyar.namazvakti

import org.json.JSONArray
import org.json.JSONObject
import java.time.Duration
import java.time.LocalDate
import java.util.TreeMap
import kotlin.math.abs

/**
 * Vakitlerin tek kaynağı. İndirilmiş Diyanet vakti varsa onu, yoksa hesabı verir.
 * Hesap, son bilinen Diyanet gününe göre düzeltilir; böylece ilçe farkı da korunur.
 */
class TimesRepo(private val prefs: Prefs) {
    private val city: City = prefs.city81 ?: error("konum seçilmemiş")
    private val official: TreeMap<LocalDate, DayTimes> = decode(prefs.timesJson)

    fun day(date: LocalDate): DayTimes {
        official[date]?.let { return it }
        val raw = Calculator.calculate(city.lat, city.lon, date)
        val ref = official.lowerEntry(date)?.value ?: return raw
        val refRaw = Calculator.calculate(city.lat, city.lon, ref.date)
        val fixed = DayTimes(
            date,
            raw.minutes.indices.map { raw.minutes[it] + ref.minutes[it] - refRaw.minutes[it] },
        )
        return if (fixed.isOrdered()) fixed else raw
    }

    fun isOfficial(date: LocalDate): Boolean = date in official

    /** Ağ gerektirir; arka plan iş parçacığında çağrılmalıdır. */
    fun refresh(force: Boolean = false) {
        val id = prefs.districtId ?: return
        val age = System.currentTimeMillis() - prefs.timesFetchedAt
        if (!force && age in 0 until REFRESH_EVERY.toMillis()) return
        val fresh = DiyanetApi.times(id).filter(::isPlausible)
        check(fresh.isNotEmpty()) { "geçerli vakit gelmedi" }
        fresh.associateByTo(official) { it.date }
        official.headMap(LocalDate.now(TURKEY).minusDays(KEEP_DAYS)).clear()
        prefs.timesJson = encode(official.values)
        prefs.timesFetchedAt = System.currentTimeMillis()
    }

    /** Bozuk ya da başka bir yere ait veri alarmı yanlış saatte çaldırmasın. */
    fun isPlausible(d: DayTimes): Boolean {
        if (!d.isOrdered()) return false
        val calc = Calculator.calculate(city.lat, city.lon, d.date)
        return d.minutes.indices.all { abs(d.minutes[it] - calc.minutes[it]) <= MAX_DIFF_MINUTES }
    }

    companion object {
        private val REFRESH_EVERY: Duration = Duration.ofDays(3)
        private const val KEEP_DAYS = 40L

        /** İl merkezi ile en uzak ilçe arasındaki farktan geniş, bir saatlik kaymadan dar. */
        private const val MAX_DIFF_MINUTES = 25

        fun encode(days: Collection<DayTimes>): String {
            val o = JSONObject()
            days.forEach { o.put(it.date.toString(), JSONArray(it.minutes)) }
            return o.toString()
        }

        fun decode(json: String): TreeMap<LocalDate, DayTimes> {
            val out = TreeMap<LocalDate, DayTimes>()
            if (json.isEmpty()) return out
            val o = JSONObject(json)
            for (k in o.keys()) {
                val a = o.getJSONArray(k)
                val date = LocalDate.parse(k)
                out[date] = DayTimes(date, List(a.length()) { a.getInt(it) })
            }
            return out
        }
    }
}
