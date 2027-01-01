package com.onurbahtiyar.namazvakti

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Person
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build

object Notifier {
    const val ID_RING = 1
    private const val ID_PRAYER = 2
    private const val ID_UPDATE = 3

    private const val CH_RING = "calan"
    private const val CH_PRAYER = "vakit"
    private const val CH_UPDATE = "guncelleme"

    fun createChannels(ctx: Context) {
        val ring = NotificationChannel(CH_RING, "Alarm ve arama", NotificationManager.IMPORTANCE_HIGH).apply {
            // Sesi ve titreşimi RingService çalar.
            setSound(null, null)
            enableVibration(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        val prayer = NotificationChannel(CH_PRAYER, "Namaz vakti girdi", NotificationManager.IMPORTANCE_HIGH).apply {
            setSound(
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT).build(),
            )
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 600, 300, 600)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        val update = NotificationChannel(CH_UPDATE, "Güncelleme", NotificationManager.IMPORTANCE_LOW)
        manager(ctx).createNotificationChannels(listOf(ring, prayer, update))
    }

    fun entered(ctx: Context, e: Event) =
        prayerNote(ctx, Texts.entered(e.prayer), "Saat ${e.prayerAt.turkeyTime().hhmm()}")

    /** Arama ekranı açılamadığında ya da cevapsız kaldığında. */
    fun reminder(ctx: Context, e: Event) =
        prayerNote(ctx, Texts.halfHourLeft(e.prayer), "Vakit ${e.prayerAt.turkeyTime().hhmm()}")

    fun missedWake(ctx: Context, e: Event) =
        prayerNote(ctx, "Sabah namazı", "Alarm çaldı. İmsak ${e.prayerAt.turkeyTime().hhmm()}")

    private fun prayerNote(ctx: Context, title: String, text: String) {
        val n = Notification.Builder(ctx, CH_PRAYER)
            .setSmallIcon(R.drawable.ic_moon)
            .setContentTitle(title)
            .setContentText(text)
            .setCategory(Notification.CATEGORY_REMINDER)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setContentIntent(activity(ctx, 20, Intent(ctx, MainActivity::class.java)))
            .setAutoCancel(true)
            .build()
        manager(ctx).notify(ID_PRAYER, n)
    }

    fun ringing(ctx: Context, e: Event): Notification {
        val screen = activity(ctx, 21, RingActivity.intent(ctx))
        val stop = service(ctx, 22, RingService.ACTION_STOP)
        val b = Notification.Builder(ctx, CH_RING)
            .setSmallIcon(R.drawable.ic_moon)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setContentIntent(screen)
            .setFullScreenIntent(screen, true)
        if (Build.VERSION.SDK_INT >= 31) {
            b.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
        }
        if (e.kind == EventKind.WAKE) {
            return b.setCategory(Notification.CATEGORY_ALARM)
                .setContentTitle("Sabah namazı")
                .setContentText("İmsak ${e.prayerAt.turkeyTime().hhmm()}")
                .addAction(action(ctx, "KAPAT", stop))
                .addAction(action(ctx, "10 DAKİKA ERTELE", service(ctx, 23, RingService.ACTION_SNOOZE)))
                .build()
        }
        val answer = activity(ctx, 24, RingActivity.intent(ctx).setAction(RingActivity.ACTION_ANSWER))
        b.setCategory(Notification.CATEGORY_CALL)
            .setContentTitle("Namaz Vakti arıyor")
            .setContentText(Texts.halfHourLeft(e.prayer))
        if (Build.VERSION.SDK_INT >= 31) {
            val caller = Person.Builder().setName("Namaz Vakti").setImportant(true).build()
            b.setStyle(Notification.CallStyle.forIncomingCall(caller, stop, answer))
        } else {
            b.addAction(action(ctx, "KAPAT", stop)).addAction(action(ctx, "AÇ", answer))
        }
        return b.build()
    }

    fun updateReady(ctx: Context, confirm: Intent) {
        val n = Notification.Builder(ctx, CH_UPDATE)
            .setSmallIcon(R.drawable.ic_moon)
            .setContentTitle("Yeni sürüm hazır")
            .setContentText("Güncellemek için dokunun")
            .setContentIntent(activity(ctx, 25, confirm))
            .setAutoCancel(true)
            .build()
        manager(ctx).notify(ID_UPDATE, n)
    }

    fun clearUpdate(ctx: Context) = manager(ctx).cancel(ID_UPDATE)

    private fun action(ctx: Context, title: String, pi: PendingIntent) =
        Notification.Action.Builder(Icon.createWithResource(ctx, R.drawable.ic_moon), title, pi).build()

    private fun activity(ctx: Context, code: Int, i: Intent) = PendingIntent.getActivity(
        ctx, code, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun service(ctx: Context, code: Int, action: String) = PendingIntent.getService(
        ctx, code, Intent(ctx, RingService::class.java).setAction(action),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun manager(ctx: Context) = ctx.getSystemService(NotificationManager::class.java)
}
