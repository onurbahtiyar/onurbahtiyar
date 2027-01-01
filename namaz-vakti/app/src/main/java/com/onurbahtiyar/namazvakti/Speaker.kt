package com.onurbahtiyar.namazvakti

import android.content.Context
import android.media.AudioAttributes
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

/** Telefonun kendi okuma motoruyla Türkçe konuşur. Ses, alarm ses düzeyinden çıkar. */
class Speaker(ctx: Context) {
    private enum class State { STARTING, READY, UNAVAILABLE }

    private val main = Handler(Looper.getMainLooper())
    private var state = State.STARTING
    private var pending: (() -> Unit)? = null
    private var onDone: (() -> Unit)? = null
    private val volume = AlarmVolume(ctx)
    private val tts: TextToSpeech

    init {
        // Motor bağlanamazsa geri çağrı kurucu bitmeden gelebilir; bu yüzden sıraya atılır.
        tts = TextToSpeech(ctx.applicationContext) { status -> main.post { onInit(status) } }
    }

    private fun onInit(status: Int) {
        val ok = status == TextToSpeech.SUCCESS &&
            tts.setLanguage(Locale.forLanguageTag("tr-TR")) >= TextToSpeech.LANG_AVAILABLE
        if (ok) {
            tts.setSpeechRate(0.85f)
            tts.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
            tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(id: String) = Unit
                override fun onDone(id: String) = finished(id)

                @Deprecated("Deprecated in Java")
                override fun onError(id: String) = finished(id)
            })
        }
        state = if (ok) State.READY else State.UNAVAILABLE
        pending?.invoke()
        pending = null
    }

    private fun finished(id: String) {
        if (id == LAST) main.post {
            volume.restore()
            onDone?.invoke()
        }
    }

    /** [done], konuşma bitince; Türkçe ses yoksa `false` ile hemen çağrılır. */
    fun say(text: String, times: Int = 1, done: (spoken: Boolean) -> Unit = {}) {
        when (state) {
            State.STARTING -> pending = { say(text, times, done) }
            State.UNAVAILABLE -> done(false)
            State.READY -> {
                volume.raise(0.8f)
                onDone = { done(true) }
                tts.stop()
                for (i in 1..times) {
                    tts.speak(text, TextToSpeech.QUEUE_ADD, Bundle(), if (i == times) LAST else "$i")
                    if (i < times) tts.playSilentUtterance(1500, TextToSpeech.QUEUE_ADD, "ara$i")
                }
            }
        }
    }

    fun close() {
        pending = null
        onDone = null
        tts.stop()
        tts.shutdown()
        volume.restore()
    }

    private companion object {
        const val LAST = "son"
    }
}
