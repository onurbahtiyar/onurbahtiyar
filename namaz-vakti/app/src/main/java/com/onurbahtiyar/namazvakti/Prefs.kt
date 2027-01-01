package com.onurbahtiyar.namazvakti

import android.content.Context
import android.content.SharedPreferences

/**
 * Ayarlar cihaz korumalı alanda durur: telefon gece kendiliğinden yeniden başlarsa,
 * ekran kilidi hiç açılmadan da sabah alarmı kurulabilir.
 */
class Prefs(context: Context) {
    private val sp: SharedPreferences = context.createDeviceProtectedStorageContext()
        .getSharedPreferences("namaz", Context.MODE_PRIVATE)

    var city: String?
        get() = sp.getString("city", null)
        set(v) = sp.edit().putString("city", v).apply()

    var districtId: String?
        get() = sp.getString("districtId", null)
        set(v) = sp.edit().putString("districtId", v).apply()

    var districtName: String?
        get() = sp.getString("districtName", null)
        set(v) = sp.edit().putString("districtName", v).apply()

    var wakeEnabled: Boolean
        get() = sp.getBoolean("wake", true)
        set(v) = sp.edit().putBoolean("wake", v).apply()

    /** 0: imsak vaktinde. Diğer değerler: güneş doğmadan bu kadar dakika önce. */
    var wakeBeforeSunrise: Int
        get() = sp.getInt("wakeBeforeSunrise", 0)
        set(v) = sp.edit().putInt("wakeBeforeSunrise", v).apply()

    var callEnabled: Boolean
        get() = sp.getBoolean("call", true)
        set(v) = sp.edit().putBoolean("call", v).apply()

    var notifyEnabled: Boolean
        get() = sp.getBoolean("notify", true)
        set(v) = sp.edit().putBoolean("notify", v).apply()

    /** Diyanet'ten indirilen günler (JSON). */
    var timesJson: String
        get() = sp.getString("times", "") ?: ""
        set(v) = sp.edit().putString("times", v).apply()

    var timesFetchedAt: Long
        get() = sp.getLong("timesFetchedAt", 0)
        set(v) = sp.edit().putLong("timesFetchedAt", v).apply()

    var updateStatus: String
        get() = sp.getString("updateStatus", "") ?: ""
        set(v) = sp.edit().putString("updateStatus", v).apply()

    val city81: City? get() = CITIES.find { it.name == city }

    val alarmSettings: AlarmSettings
        get() = AlarmSettings(wakeEnabled, wakeBeforeSunrise, callEnabled, notifyEnabled)
}
