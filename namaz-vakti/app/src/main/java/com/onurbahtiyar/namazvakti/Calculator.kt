package com.onurbahtiyar.namazvakti

import com.batoulapps.adhan.CalculationMethod
import com.batoulapps.adhan.Coordinates
import com.batoulapps.adhan.PrayerTimes
import com.batoulapps.adhan.data.DateComponents
import java.time.LocalDate
import java.util.Date

/** İnternet yokken kullanılan, Diyanet yöntemine (18°/17° ve temkin süreleri) göre hesap. */
object Calculator {
    fun calculate(lat: Double, lon: Double, date: LocalDate): DayTimes {
        val params = CalculationMethod.OTHER.parameters.apply {
            fajrAngle = 18.0
            ishaAngle = 17.0
            adjustments.sunrise = -7
            adjustments.dhuhr = 5
            adjustments.asr = 4
            adjustments.maghrib = 7
        }
        val t = PrayerTimes(
            Coordinates(lat, lon),
            DateComponents(date.year, date.monthValue, date.dayOfMonth),
            params,
        )
        return DayTimes(
            date,
            listOf(t.fajr, t.sunrise, t.dhuhr, t.asr, t.maghrib, t.isha).map(::minuteOfDay),
        )
    }

    private fun minuteOfDay(d: Date): Int {
        val t = d.toInstant().turkeyTime()
        return t.hour * 60 + t.minute
    }
}
