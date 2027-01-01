package com.onurbahtiyar.namazvakti

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.provider.Settings
import android.util.Log
import java.time.Duration

/** Sabah alarmını ve "yarım saat kaldı" aramasını çalan servis. Ekranı [RingActivity] gösterir. */
class RingService : Service() {
    enum class Stage { RINGING, SPEAKING }

    data class State(val event: Event, val round: Int, val stage: Stage)

    private val main = Handler(Looper.getMainLooper())
    private val volume by lazy { AlarmVolume(this) }
    private var player: MediaPlayer? = null
    private var speaker: Speaker? = null
    private var focus: AudioFocusRequest? = null
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_RING -> eventFrom(intent)?.let { start(it, intent.getIntExtra(EXTRA_ROUND, 0)) }
            ACTION_ANSWER -> answer()
            ACTION_SNOOZE -> snooze(SNOOZE, 0)
            ACTION_STOP -> finish()
        }
        if (state == null) stopSelf()
        return START_NOT_STICKY
    }

    private fun start(event: Event, round: Int) {
        // Zaten çalıyorsa (ör. deneme sırasında) yenisi öncekinin yerini alır.
        silence()
        val type = if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0
        val note = Notifier.ringing(this, event)
        if (Build.VERSION.SDK_INT >= 29) startForeground(Notifier.ID_RING, note, type)
        else startForeground(Notifier.ID_RING, note)

        wakeLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "namazvakti:calan")
            .apply { acquire(WAKE_TIMEOUT.toMillis() + 60_000) }
        publish(State(event, round, Stage.RINGING))

        if (event.kind == EventKind.WAKE) {
            volume.raise(0.8f)
            play(AudioAttributes.USAGE_ALARM, RingtoneManager.TYPE_ALARM, fadeIn = true)
            vibrate(AudioAttributes.USAGE_ALARM)
            main.postDelayed(::onWakeTimeout, WAKE_TIMEOUT.toMillis())
        } else {
            // Açılınca beklemeden konuşabilsin diye okuma motoru şimdiden hazırlanır.
            speaker = Speaker(this)
            play(AudioAttributes.USAGE_NOTIFICATION_RINGTONE, RingtoneManager.TYPE_RINGTONE, fadeIn = false)
            if (getSystemService(AudioManager::class.java).ringerMode != AudioManager.RINGER_MODE_SILENT) {
                vibrate(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
            }
            main.postDelayed(::onCallTimeout, CALL_TIMEOUT.toMillis())
        }

        // Telefon o sırada kullanılıyorsa bildirim yalnızca üstte belirir; izin varsa tam ekran aç.
        if (Settings.canDrawOverlays(this)) startActivity(RingActivity.intent(this))
    }

    private fun answer() {
        val s = state ?: return
        if (s.event.kind != EventKind.CALL || s.stage != Stage.RINGING) return
        stopSound()
        main.removeCallbacksAndMessages(null)
        publish(s.copy(stage = Stage.SPEAKING))
        val e = s.event
        val text = "${Texts.halfHourLeft(e.prayer)}. Vakit, saat ${Texts.spoken(e.prayerAt.turkeyTime())}."
        // Konuşma takılırsa ya da Türkçe ses yoksa yazı bir süre ekranda kalır, sonra kapanır.
        main.postDelayed(::finish, SPEAK_TIMEOUT.toMillis())
        speaker?.say(text, times = 3) { spoken -> if (spoken) main.postDelayed(::finish, 3_000) }
    }

    private fun snooze(delay: Duration, round: Int) {
        val s = state ?: return
        if (s.event.kind == EventKind.WAKE) AlarmScheduler.snooze(this, s.event, delay, round)
        finish()
    }

    private fun onWakeTimeout() {
        val s = state ?: return
        if (s.round < AUTO_REPEATS) {
            snooze(AUTO_REPEAT_AFTER, s.round + 1)
        } else {
            Notifier.missedWake(this, s.event)
            finish()
        }
    }

    private fun onCallTimeout() {
        state?.let { Notifier.reminder(this, it.event) }
        finish()
    }

    private fun finish() {
        silence()
        publish(null)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun play(usage: Int, type: Int, fadeIn: Boolean) {
        val attrs = AudioAttributes.Builder()
            .setUsage(usage)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val audio = getSystemService(AudioManager::class.java)
        focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            .setAudioAttributes(attrs)
            .setOnAudioFocusChangeListener { }
            .build()
            .also(audio::requestAudioFocus)

        val own = { p: MediaPlayer ->
            p.setDataSource(this, checkNotNull(RingtoneManager.getActualDefaultRingtoneUri(this, type)))
        }
        // Kaynağa adresle ("android.resource://") değil doğrudan erişilir: yoksa kaynak küçültme
        // dosyayı kullanılmıyor sanıp içini boşaltır ve yayın sürümünde ses çıkmaz.
        val bundled = { p: MediaPlayer -> resources.openRawResourceFd(R.raw.alarm).use(p::setDataSource) }
        // Telefonun kendi sesi yoksa ya da okunamıyorsa (silinmiş dosya, kilitli açılış) uygulamadaki ses çalar.
        for (source in listOf(own, bundled)) {
            val p = MediaPlayer()
            try {
                p.setAudioAttributes(attrs)
                source(p)
                p.isLooping = true
                p.prepare()
                p.start()
                player = p
                if (fadeIn) fade(p, 0)
                return
            } catch (e: Exception) {
                Log.w(TAG, "ses çalınamadı", e)
                p.release()
            }
        }
    }

    private fun fade(p: MediaPlayer, step: Int) {
        if (player !== p) return
        val v = (0.2f + step * 0.08f).coerceAtMost(1f)
        p.setVolume(v, v)
        if (v < 1f) main.postDelayed({ fade(p, step + 1) }, 2_000)
    }

    @Suppress("DEPRECATION")
    private fun vibrate(usage: Int) {
        val effect = VibrationEffect.createWaveform(longArrayOf(0, 800, 800), 0)
        getSystemService(Vibrator::class.java)
            .vibrate(effect, AudioAttributes.Builder().setUsage(usage).build())
    }

    private fun stopSound() {
        player?.release()
        player = null
        getSystemService(Vibrator::class.java).cancel()
    }

    private fun silence() {
        main.removeCallbacksAndMessages(null)
        stopSound()
        speaker?.close()
        speaker = null
        volume.restore()
        focus?.let { getSystemService(AudioManager::class.java).abandonAudioFocusRequest(it) }
        focus = null
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
    }

    override fun onDestroy() {
        silence()
        publish(null)
        super.onDestroy()
    }

    companion object {
        const val ACTION_RING = "ring"
        const val ACTION_ANSWER = "answer"
        const val ACTION_SNOOZE = "snooze"
        const val ACTION_STOP = "stop"

        private val WAKE_TIMEOUT: Duration = Duration.ofMinutes(10)
        private val CALL_TIMEOUT: Duration = Duration.ofSeconds(45)
        private val SPEAK_TIMEOUT: Duration = Duration.ofSeconds(40)
        private val SNOOZE: Duration = Duration.ofMinutes(10)

        /** Kimse kapatmazsa alarm kısa aralarla iki kez daha çalar. */
        private const val AUTO_REPEATS = 2
        private val AUTO_REPEAT_AFTER: Duration = Duration.ofMinutes(5)

        /** Şu an çalan olay; yalnızca ana iş parçacığında okunur ve yazılır. */
        var state: State? = null
            private set
        var onChange: ((State?) -> Unit)? = null

        private fun publish(s: State?) {
            state = s
            onChange?.invoke(s)
        }

        fun ring(ctx: Context, event: Event, round: Int) {
            val mode = ctx.getSystemService(AudioManager::class.java).mode
            val inCall = mode == AudioManager.MODE_IN_CALL || mode == AudioManager.MODE_IN_COMMUNICATION
            if (event.kind == EventKind.CALL && inCall) {
                // Gerçek bir telefon görüşmesini bölme.
                Notifier.reminder(ctx, event)
                return
            }
            val i = event.toIntent(ctx, RingService::class.java).setAction(ACTION_RING).putExtra(EXTRA_ROUND, round)
            try {
                ctx.startForegroundService(i)
            } catch (e: IllegalStateException) {
                Log.e(TAG, "servis başlatılamadı", e)
                if (event.kind == EventKind.WAKE) Notifier.missedWake(ctx, event) else Notifier.reminder(ctx, event)
            }
        }

        fun send(ctx: Context, action: String) {
            if (state != null) ctx.startService(Intent(ctx, RingService::class.java).setAction(action))
        }
    }
}
