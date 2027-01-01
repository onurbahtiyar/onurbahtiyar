package com.onurbahtiyar.namazvakti

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.ContextThemeWrapper
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import java.time.Duration
import java.util.Locale
import kotlin.concurrent.thread

/** Telefonu kuran kişi için: konum, izinler, uyarı seçenekleri ve deneme düğmeleri. */
class SettingsActivity : Activity() {
    private val main = Handler(Looper.getMainLooper())
    private lateinit var prefs: Prefs

    override fun attachBaseContext(base: Context) = super.attachBaseContext(base.withReadableFont())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        setContentView(R.layout.activity_settings)

        click(R.id.back) { finish() }
        click(R.id.place) { pickCity() }
        click(R.id.app_info) { openAppInfo() }
        click(R.id.wake_when) { pickWakeTime() }
        click(R.id.test_wake) { test(EventKind.WAKE) }
        click(R.id.test_call) { test(EventKind.CALL) }
        click(R.id.test_notify) { test(EventKind.ENTER) }
        click(R.id.check_update) { checkUpdate() }

        bind(R.id.wake_switch, prefs.wakeEnabled) { prefs.wakeEnabled = it }
        bind(R.id.call_switch, prefs.callEnabled) { prefs.callEnabled = it }
        bind(R.id.notify_switch, prefs.notifyEnabled) { prefs.notifyEnabled = it }

        val restrictive = setOf("xiaomi", "redmi", "poco", "huawei", "honor", "oppo", "realme", "vivo", "oneplus", "tecno", "infinix")
        if (Build.MANUFACTURER.lowercase(Locale.ROOT) in restrictive) {
            findViewById<View>(R.id.vendor_hint).visibility = View.VISIBLE
        }
        if (savedInstanceState == null && prefs.city81 == null) pickCity()
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    override fun onRequestPermissionsResult(code: Int, permissions: Array<String>, results: IntArray) = refresh()

    private fun refresh() {
        AlarmScheduler.scheduleAll(this)
        findViewById<Button>(R.id.place).text = when {
            prefs.city == null -> "Şehir seç"
            prefs.districtName == null -> prefs.city
            else -> "${prefs.city} / ${prefs.districtName}"
        }
        val wake = AlarmScheduler.nextWake(this)
        findViewById<Button>(R.id.wake_when).text =
            wakeLabel(prefs.wakeBeforeSunrise) + (wake?.let { "\nSıradaki: ${it.at.turkeyTime().hhmm()}" } ?: "")
        findViewById<TextView>(R.id.update_status).text =
            "Sürüm ${BuildConfig.VERSION_NAME}\n${prefs.updateStatus}".trim()
        drawPermissions()
    }

    private fun drawPermissions() {
        val box = findViewById<LinearLayout>(R.id.permissions)
        box.removeAllViews()
        for (p in Permission.entries) {
            val granted = p.granted(this)
            val b = Button(ContextThemeWrapper(this, R.style.BigButton), null, 0, R.style.BigButton)
            b.text = if (granted) "✓ ${p.title}" else "İZİN VER\n${p.title}"
            b.textSize = 22f
            if (!granted) {
                b.setBackgroundResource(R.drawable.btn_red)
                b.setOnClickListener { p.request(this) }
            }
            val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            lp.topMargin = (10 * resources.displayMetrics.density).toInt()
            box.addView(b, lp)
        }
    }

    private fun pickCity() = pick("İl seçin", CITIES.map { it.name }) { i ->
        val city = CITIES[i]
        savePlace(city.name, null)
        toast("İlçeler alınıyor…")
        background({ DiyanetApi.districts(city) }) { result ->
            result.onSuccess { list ->
                pick("İlçe seçin (listede yoksa Merkez)", list.map { it.name }) { j ->
                    savePlace(city.name, list[j])
                    fetchTimes()
                }
            }.onFailure {
                Log.w(TAG, "ilçeler alınamadı", it)
                AlertDialog.Builder(this)
                    .setTitle("İlçeler alınamadı")
                    .setMessage("Şimdilik ${city.name} merkezi için hesaplanan vakitler kullanılacak. İnternet gelince ili yeniden seçin.")
                    .setPositiveButton("TAMAM", null)
                    .show()
            }
        }
    }

    private fun savePlace(city: String, district: Place?) {
        prefs.city = city
        prefs.districtId = district?.id
        prefs.districtName = district?.name
        prefs.timesJson = ""
        prefs.timesFetchedAt = 0
        refresh()
    }

    private fun fetchTimes() = background({ TimesRepo(prefs).refresh(force = true) }) { result ->
        result.onSuccess { toast("Diyanet vakitleri alındı") }
            .onFailure {
                Log.w(TAG, "vakitler alınamadı", it)
                toast("Vakitler alınamadı, hesaplanan vakitler kullanılacak")
            }
        refresh()
    }

    private fun pickWakeTime() = pick("Sabah alarmı ne zaman çalsın?", WAKE_CHOICES.map(::wakeLabel)) { i ->
        prefs.wakeBeforeSunrise = WAKE_CHOICES[i]
        refresh()
    }

    private fun test(kind: EventKind) {
        AlarmScheduler.test(this, kind, Duration.ofSeconds(10))
        toast("10 saniye sonra çalacak")
    }

    private fun checkUpdate() {
        findViewById<TextView>(R.id.update_status).text = "Denetleniyor…"
        background({ Updater.run(applicationContext, requestedByUser = true) }) { refresh() }
    }

    private fun pick(title: String, items: List<String>, chosen: (Int) -> Unit) {
        AlertDialog.Builder(this)
            .setTitle(title)
            .setAdapter(ArrayAdapter(this, R.layout.row_choice, items)) { _, i -> chosen(i) }
            .show()
    }

    private fun bind(id: Int, initial: Boolean, save: (Boolean) -> Unit) {
        val s = findViewById<Switch>(id)
        s.isChecked = initial
        s.setOnCheckedChangeListener { _, on ->
            save(on)
            refresh()
        }
    }

    private fun <T> background(work: () -> T, done: (Result<T>) -> Unit) {
        thread {
            val r = runCatching(work)
            main.post { if (!isDestroyed && !isFinishing) done(r) }
        }
    }

    private fun click(id: Int, f: () -> Unit) = findViewById<View>(id).setOnClickListener { f() }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()

    companion object {
        private val WAKE_CHOICES = listOf(0, 60, 45, 30)

        fun wakeLabel(before: Int) =
            if (before == 0) "İmsak vaktinde" else "Güneş doğmadan $before dakika önce"
    }
}
