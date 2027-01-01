package com.onurbahtiyar.namazvakti

import android.Manifest
import android.app.Activity
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings

/**
 * Uygulamanın çalışması için telefonda verilmesi gereken izinler.
 * [critical] olanlar eksikse ana ekranda kırmızı uyarı çıkar.
 */
enum class Permission(val title: String, val critical: Boolean) {
    NOTIFICATIONS("Bildirim gönderme", true) {
        override fun granted(ctx: Context) =
            ctx.getSystemService(NotificationManager::class.java).areNotificationsEnabled()

        override fun request(a: Activity) {
            if (Build.VERSION.SDK_INT >= 33 && !askedOnce) {
                askedOnce = true
                a.requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
            } else {
                a.startActivity(
                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, a.packageName),
                )
            }
        }
    },
    EXACT_ALARM("Tam saatinde alarm", true) {
        override fun granted(ctx: Context) = AlarmScheduler.canBeExact(ctx)
        override fun request(a: Activity) {
            if (Build.VERSION.SDK_INT >= 31) a.open(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
        }
    },
    FULL_SCREEN("Kilit ekranında tam ekran açılma", true) {
        override fun granted(ctx: Context) = Build.VERSION.SDK_INT < 34 ||
            ctx.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()

        override fun request(a: Activity) {
            if (Build.VERSION.SDK_INT >= 34) a.open(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT)
        }
    },
    BATTERY("Pil kısıtlaması olmadan çalışma", true) {
        override fun granted(ctx: Context) = ctx.getSystemService(PowerManager::class.java)
            .isIgnoringBatteryOptimizations(ctx.packageName)

        override fun request(a: Activity) = a.open(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
    },
    OVERLAY("Telefon kullanılırken de tam ekran açılma", false) {
        override fun granted(ctx: Context) = Settings.canDrawOverlays(ctx)
        override fun request(a: Activity) = a.open(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)
    },
    INSTALL("Otomatik güncelleme", false) {
        override fun granted(ctx: Context) = ctx.packageManager.canRequestPackageInstalls()
        override fun request(a: Activity) = a.open(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES)
    };

    abstract fun granted(ctx: Context): Boolean
    abstract fun request(a: Activity)

    companion object {
        /** Kullanıcı reddettiyse Android pencereyi bir daha göstermez; ikinci denemede ayarlar açılır. */
        private var askedOnce = false

        fun criticalMissing(ctx: Context) = entries.any { it.critical && !it.granted(ctx) }
    }
}

private fun Activity.open(action: String) {
    val i = Intent(action, Uri.fromParts("package", packageName, null))
    try {
        startActivity(i)
    } catch (e: android.content.ActivityNotFoundException) {
        // Bazı markalarda bu sayfa yok; uygulamanın genel ayar sayfasına götür.
        openAppInfo()
    }
}

fun Activity.openAppInfo() = startActivity(
    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)),
)
