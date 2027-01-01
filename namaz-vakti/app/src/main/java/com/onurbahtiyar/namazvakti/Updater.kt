package com.onurbahtiyar.namazvakti

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import android.util.Log
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.time.Duration
import java.time.Instant

data class Release(val versionCode: Int, val apk: String, val sha256: String)

/**
 * GitHub'daki yayını denetler, yenisi varsa indirip kurar. Android 12 ve üstünde kurulum
 * kimseye sormadan tamamlanır; öncesinde "Yeni sürüm hazır" bildirimi çıkar.
 * Başka anahtarla imzalanmış bir APK'yı Android zaten reddeder.
 */
object Updater {
    /**
     * Ağ gerektirir; arka planda çağrılmalıdır. Sonuç [Prefs.updateStatus] içine yazılır.
     * Kurulum uygulamayı kapattığı için, düğmeye basılmadıkça ekran açıkken yapılmaz.
     */
    @Synchronized
    fun run(ctx: Context, requestedByUser: Boolean) {
        val prefs = Prefs(ctx)
        try {
            val r = parse(Http.text(BuildConfig.RELEASE_BASE + "version.json"))
            prefs.updateStatus = when {
                r.versionCode <= BuildConfig.VERSION_CODE -> "Uygulama güncel"
                !ctx.packageManager.canRequestPackageInstalls() -> "Yeni sürüm var, kurulum izni gerekli"
                isBusy(ctx) -> "Yeni sürüm vakitten sonra kurulacak"
                App.onScreen && !requestedByUser -> "Yeni sürüm var, birazdan kurulacak"
                else -> {
                    val apk = download(ctx, r)
                    // Kurulum sonucu InstallReceiver'a düşer; onun yazdığının üstüne yazma.
                    prefs.updateStatus = "Yeni sürüm kuruluyor"
                    install(ctx, apk)
                    return
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "güncelleme denetlenemedi", e)
            prefs.updateStatus = "Güncelleme denetlenemedi"
        }
    }

    fun parse(json: String): Release {
        val o = JSONObject(json)
        val apk = o.getString("apk")
        require(APK_NAME.matches(apk)) { "beklenmeyen dosya adı: $apk" }
        return Release(o.getInt("versionCode"), apk, o.getString("sha256").lowercase())
    }

    /** Alarm çalarken ya da çalmak üzereyken kurulum yapılmaz. */
    private fun isBusy(ctx: Context): Boolean {
        if (RingService.state != null) return true
        val prefs = Prefs(ctx)
        if (prefs.city81 == null) return false
        val now = Instant.now()
        val repo = TimesRepo(prefs)
        return EventKind.entries.any { kind ->
            val e = Schedule.next(kind, now, prefs.alarmSettings, repo::day)
            e != null && Duration.between(now, e.at) < Duration.ofMinutes(5)
        }
    }

    private fun download(ctx: Context, r: Release): File {
        val dir = File(ctx.cacheDir, "update").apply { mkdirs() }
        val file = File(dir, r.apk)
        if (file.exists() && sha256(file) == r.sha256) return file
        dir.listFiles()?.forEach(File::delete)
        Http.open(BuildConfig.RELEASE_BASE + r.apk) { input -> file.outputStream().use(input::copyTo) }
        if (sha256(file) != r.sha256) {
            file.delete()
            throw IOException("indirilen dosya bozuk")
        }
        return file
    }

    private fun install(ctx: Context, apk: File) {
        val installer = ctx.packageManager.packageInstaller
        installer.mySessions.forEach { runCatching { installer.abandonSession(it.sessionId) } }
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        params.setAppPackageName(ctx.packageName)
        if (Build.VERSION.SDK_INT >= 31) {
            params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val id = installer.createSession(params)
        installer.openSession(id).use { session ->
            session.openWrite("base.apk", 0, apk.length()).use { out ->
                apk.inputStream().use { it.copyTo(out) }
                session.fsync(out)
            }
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0
            val pi = PendingIntent.getBroadcast(ctx, id, Intent(ctx, InstallReceiver::class.java), flags)
            session.commit(pi.intentSender)
        }
    }

    private fun sha256(f: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        f.inputStream().use { s ->
            val buf = ByteArray(64 * 1024)
            while (true) {
                val n = s.read(buf)
                if (n < 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    private val APK_NAME = Regex("""namaz-vakti-\d+\.apk""")
}

/** Android'in kurulum sonucunu bildirdiği yer. Başarılı kurulumda süreç zaten yeniden başlar. */
class InstallReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        when (val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, Int.MIN_VALUE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                @Suppress("DEPRECATION")
                val confirm = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT) ?: return
                confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                Log.i(TAG, "güncelleme onay istiyor")
                Prefs(ctx).updateStatus = "Yeni sürüm onay bekliyor"
                if (App.onScreen) ctx.startActivity(confirm) else Notifier.updateReady(ctx, confirm)
            }
            PackageInstaller.STATUS_SUCCESS -> Unit
            else -> {
                val msg = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
                Log.w(TAG, "güncelleme kurulamadı: $status $msg")
                Prefs(ctx).updateStatus = "Güncelleme kurulamadı ($status)"
            }
        }
    }
}
