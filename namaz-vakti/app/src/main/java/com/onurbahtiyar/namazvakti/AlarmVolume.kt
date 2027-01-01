package com.onurbahtiyar.namazvakti

import android.content.Context
import android.media.AudioManager

/** Alarm sesi kısıksa çalarken yükseltir, bitince eski düzeyine döndürür. */
class AlarmVolume(ctx: Context) {
    private val audio = ctx.getSystemService(AudioManager::class.java)
    private var previous: Int? = null

    fun raise(fraction: Float) {
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_ALARM)
        val wanted = Math.round(max * fraction)
        val current = audio.getStreamVolume(AudioManager.STREAM_ALARM)
        if (current >= wanted) return
        try {
            audio.setStreamVolume(AudioManager.STREAM_ALARM, wanted, 0)
            if (previous == null) previous = current
        } catch (e: SecurityException) {
            // Rahatsız Etmeyin kipi ses değişikliğine izin vermiyor; mevcut düzeyle devam.
        }
    }

    fun restore() {
        val p = previous ?: return
        previous = null
        try {
            audio.setStreamVolume(AudioManager.STREAM_ALARM, p, 0)
        } catch (e: SecurityException) {
            // Yukarıdakiyle aynı.
        }
    }
}
