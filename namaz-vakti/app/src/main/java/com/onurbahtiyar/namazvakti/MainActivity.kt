package com.onurbahtiyar.namazvakti

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import kotlin.concurrent.thread

class MainActivity : Activity() {
    private val main = Handler(Looper.getMainLooper())
    private lateinit var prefs: Prefs
    private var repo: TimesRepo? = null
    private var speaker: Speaker? = null
    private var onScreen = false

    override fun attachBaseContext(base: Context) = super.attachBaseContext(base.withReadableFont())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        setContentView(R.layout.activity_main)
        find<View>(R.id.settings).setOnClickListener { openSettings() }
        find<View>(R.id.setup_warning).setOnClickListener { openSettings() }
        find<View>(R.id.read).setOnClickListener { readAloud() }
        find<View>(R.id.wake).setOnClickListener { toggleWake() }
        if (savedInstanceState == null && prefs.city81 == null) openSettings()
    }

    override fun onStart() {
        super.onStart()
        onScreen = true
        if (RingService.state != null) startActivity(RingActivity.intent(this))
        if (speaker == null) speaker = Speaker(this)
        reload()
        if (prefs.city81 != null) {
            SyncJob.schedule(this)
            thread {
                SyncJob.refreshTimes(applicationContext)
                main.post { if (onScreen) reload() }
            }
        }
    }

    override fun onStop() {
        onScreen = false
        main.removeCallbacksAndMessages(null)
        speaker?.close()
        speaker = null
        super.onStop()
    }

    private fun reload() {
        repo = if (prefs.city81 != null) TimesRepo(prefs) else null
        AlarmScheduler.scheduleAll(this)
        find<View>(R.id.setup_warning).visibility =
            if (Permission.criticalMissing(this)) View.VISIBLE else View.GONE
        main.removeCallbacks(tick)
        tick.run()
    }

    private val tick = object : Runnable {
        override fun run() {
            draw()
            main.postDelayed(this, 10_000)
        }
    }

    private fun draw() {
        val r = repo
        if (r == null) {
            find<TextView>(R.id.next_name).text = "Şehir seçilmedi"
            find<TextView>(R.id.next_left).text = "AYARLAR düğmesine basın"
            return
        }
        val now = Instant.now()
        val (next, at) = Schedule.nextPrayer(now, r::day)
        find<TextView>(R.id.next_name).text = next.label
        find<TextView>(R.id.next_time).text = at.turkeyTime().hhmm()
        find<TextView>(R.id.next_left).text = Texts.remaining(Duration.between(now, at))

        // Yatsıdan sonra sıradaki namaz yarınındır; liste de yarını göstersin.
        val day = r.day(at.atZone(TURKEY).toLocalDate())
        val list = find<LinearLayout>(R.id.list)
        if (list.childCount == 0) {
            repeat(Prayer.entries.size) { layoutInflater.inflate(R.layout.row_prayer, list) }
        }
        for (p in Prayer.entries) {
            val row = list.getChildAt(p.ordinal)
            val highlighted = p == next
            if (highlighted) row.setBackgroundResource(R.drawable.bg_accent) else row.setBackgroundColor(Color.TRANSPARENT)
            val color = getColor(if (highlighted) R.color.on_accent else R.color.text)
            row.findViewById<TextView>(R.id.name).apply { text = p.label; setTextColor(color) }
            row.findViewById<TextView>(R.id.time).apply { text = day.time(p).hhmm(); setTextColor(color) }
        }

        val wake = AlarmScheduler.nextWake(this)
        find<Button>(R.id.wake).text =
            if (wake != null) "Sabah alarmı AÇIK\n${wake.at.turkeyTime().hhmm()}" else "Sabah alarmı KAPALI"

        val place = listOfNotNull(prefs.city, prefs.districtName).joinToString(" / ")
        val source = if (r.isOfficial(LocalDate.now(TURKEY))) "Diyanet vakitleri" else "Hesaplanan vakitler"
        find<TextView>(R.id.source).text = "$place\n$source"
    }

    private fun readAloud() {
        val r = repo ?: return
        val now = Instant.now()
        val (p, at) = Schedule.nextPrayer(now, r::day)
        val text = "Şimdi saat ${Texts.spoken(now.turkeyTime())}. Sıradaki namaz ${p.label}. " +
            "Saat ${Texts.spoken(at.turkeyTime())}. ${Texts.remaining(Duration.between(now, at))}."
        speaker?.say(text) { spoken -> if (!spoken && !isDestroyed) offerVoice() }
    }

    private fun offerVoice() {
        AlertDialog.Builder(this)
            .setTitle("Türkçe ses yok")
            .setMessage("Telefona Türkçe konuşma sesi kurulmalı.")
            .setPositiveButton("KUR") { _, _ ->
                runCatching { startActivity(Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA)) }
            }
            .setNegativeButton("KAPAT", null)
            .show()
    }

    private fun toggleWake() {
        if (!prefs.wakeEnabled) return setWake(true)
        AlertDialog.Builder(this)
            .setTitle("Sabah alarmı kapansın mı?")
            .setPositiveButton("EVET, KAPAT") { _, _ -> setWake(false) }
            .setNegativeButton("HAYIR", null)
            .show()
    }

    private fun setWake(on: Boolean) {
        prefs.wakeEnabled = on
        if (!on) AlarmScheduler.cancelSnooze(this)
        reload()
    }

    private fun openSettings() = startActivity(Intent(this, SettingsActivity::class.java))

    private fun <T : View> find(id: Int): T = findViewById(id)
}
