package com.onurbahtiyar.namazvakti

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import java.time.Duration
import java.time.Instant

/**
 * Her olay türünün yalnızca bir sonrakini kurar. Olay gerçekleşince, telefon açılınca,
 * saat değişince, uygulama güncellenince ve günlük eşitlemede yeniden kurulur.
 */
object AlarmScheduler {
    private const val SNOOZE = 10
    private const val TEST = 11

    fun scheduleAll(ctx: Context, after: Instant = Instant.now()) {
        val prefs = Prefs(ctx)
        val repo = if (prefs.city81 != null) TimesRepo(prefs) else null
        for (kind in EventKind.entries) {
            val event = repo?.let { Schedule.next(kind, after, prefs.alarmSettings, it::day) }
            if (event == null) cancel(ctx, kind.ordinal) else set(ctx, kind.ordinal, event)
        }
    }

    fun nextWake(ctx: Context): Event? {
        val prefs = Prefs(ctx)
        if (prefs.city81 == null) return null
        return Schedule.next(EventKind.WAKE, Instant.now(), prefs.alarmSettings, TimesRepo(prefs)::day)
    }

    fun snooze(ctx: Context, event: Event, delay: Duration, round: Int) =
        set(ctx, SNOOZE, event.copy(at = Instant.now() + delay), round)

    fun cancelSnooze(ctx: Context) = cancel(ctx, SNOOZE)

    fun test(ctx: Context, kind: EventKind, delay: Duration) {
        val at = Instant.now() + delay
        val prayer = if (kind == EventKind.WAKE) Prayer.FAJR else Prayer.DHUHR
        val prayerAt = if (kind == EventKind.CALL) at + Schedule.CALL_BEFORE else at
        set(ctx, TEST, Event(kind, prayer, prayerAt, at))
    }

    fun canBeExact(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < 31 || ctx.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

    private fun set(ctx: Context, code: Int, event: Event, round: Int = 0) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        val intent = event.toIntent(ctx, EventReceiver::class.java).putExtra(EXTRA_ROUND, round)
        val pi = PendingIntent.getBroadcast(
            ctx, code, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val at = event.at.toEpochMilli()
        when {
            !canBeExact(ctx) -> am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            event.kind == EventKind.WAKE -> {
                val show = PendingIntent.getActivity(
                    ctx, 0, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
                )
                am.setAlarmClock(AlarmManager.AlarmClockInfo(at, show), pi)
            }
            else -> am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    private fun cancel(ctx: Context, code: Int) {
        val pi = PendingIntent.getBroadcast(
            ctx, code, Intent(ctx, EventReceiver::class.java),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        ) ?: return
        ctx.getSystemService(AlarmManager::class.java).cancel(pi)
        pi.cancel()
    }
}

const val EXTRA_ROUND = "round"

fun Event.toIntent(ctx: Context, target: Class<*>): Intent = Intent(ctx, target)
    .putExtra("kind", kind.name)
    .putExtra("prayer", prayer.name)
    .putExtra("prayerAt", prayerAt.toEpochMilli())
    .putExtra("at", at.toEpochMilli())

fun eventFrom(i: Intent): Event? {
    return Event(
        EventKind.valueOf(i.getStringExtra("kind") ?: return null),
        Prayer.valueOf(i.getStringExtra("prayer") ?: return null),
        Instant.ofEpochMilli(i.getLongExtra("prayerAt", 0)),
        Instant.ofEpochMilli(i.getLongExtra("at", 0)),
    )
}
