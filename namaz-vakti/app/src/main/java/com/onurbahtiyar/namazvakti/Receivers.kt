package com.onurbahtiyar.namazvakti

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import java.time.Duration
import java.time.Instant

const val TAG = "NamazVakti"

/** Kurulan alarmların düştüğü yer. */
class EventReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val event = eventFrom(intent) ?: return
        val now = Instant.now()
        // Önce zinciri sürdür; aşağıda bir şey ters gitse de sonraki vakit kurulu kalsın.
        AlarmScheduler.scheduleAll(ctx, maxOf(now, event.at))
        if (Duration.between(event.at, now) > TOO_LATE) return

        when (event.kind) {
            EventKind.ENTER -> Notifier.entered(ctx, event)
            EventKind.WAKE, EventKind.CALL ->
                RingService.ring(ctx, event, intent.getIntExtra(EXTRA_ROUND, 0))
        }
    }

    private companion object {
        val TOO_LATE: Duration = Duration.ofMinutes(15)
    }
}

/** Telefon açılışı, saat değişikliği ve uygulama güncellemesi: alarmları yeniden kur. */
class SystemReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        Log.i(TAG, "yeniden kuruluyor: ${intent.action}")
        AlarmScheduler.scheduleAll(ctx)
        if (intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) Notifier.clearUpdate(ctx)
        if (ctx.getSystemService(android.os.UserManager::class.java).isUserUnlocked) SyncJob.schedule(ctx)
    }
}
