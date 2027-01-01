package com.onurbahtiyar.namazvakti

import android.app.AlarmManager
import android.app.Application
import android.app.NotificationManager
import android.content.Intent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowAlarmManager
import java.time.Duration
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
class AlarmFlowTest {
    private val app: Application = RuntimeEnvironment.getApplication()
    private val alarms get() = shadowOf(app.getSystemService(AlarmManager::class.java)).scheduledAlarms
    private val notes get() = shadowOf(app.getSystemService(NotificationManager::class.java))

    @Before
    fun setUp() {
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        Prefs(app).city = "Sakarya"
    }

    private fun kinds() = alarms.map { eventFrom(shadowOf(it.operation).savedIntent)!!.kind }.toSet()

    @Test
    fun `konum seçilince üç uyarı da kurulur ve tekrar kurmak çoğaltmaz`() {
        AlarmScheduler.scheduleAll(app)
        AlarmScheduler.scheduleAll(app)
        assertEquals(EventKind.entries.toSet(), kinds())
        assertEquals(3, alarms.size)
        assertNotNull("sabah alarmı telefonun alarmı olarak kurulmalı", alarms.single { it.alarmClockInfo != null })
    }

    @Test
    fun `kapatılan uyarı iptal edilir`() {
        AlarmScheduler.scheduleAll(app)
        Prefs(app).wakeEnabled = false
        Prefs(app).callEnabled = false
        AlarmScheduler.scheduleAll(app)
        assertEquals(setOf(EventKind.ENTER), kinds())
    }

    @Test
    fun `telefon yeniden açılınca alarmlar geri gelir`() {
        SystemReceiver().onReceive(app, Intent(Intent.ACTION_LOCKED_BOOT_COMPLETED))
        assertEquals(EventKind.entries.toSet(), kinds())
    }

    @Test
    fun `vakit girince bildirim gelir ve zincir sürer`() {
        val now = Instant.now()
        EventReceiver().onReceive(app, Event(EventKind.ENTER, Prayer.ASR, now, now).toIntent(app, EventReceiver::class.java))
        val n = notes.allNotifications.single()
        assertEquals("İkindi namazı vakti girdi", shadowOf(n).contentTitle)
        assertEquals(3, alarms.size)
    }

    @Test
    fun `çok geciken olay çalmaz ama zincir sürer`() {
        val old = Instant.now() - Duration.ofHours(2)
        EventReceiver().onReceive(app, Event(EventKind.CALL, Prayer.ASR, old, old).toIntent(app, EventReceiver::class.java))
        assertNull(shadowOf(app).nextStartedService)
        assertTrue(notes.allNotifications.isEmpty())
        assertEquals(3, alarms.size)
    }

    @Test
    fun `sabah alarmı çalar, ertelenir ve on dakika sonraya kurulur`() {
        val now = Instant.now()
        val wake = Event(EventKind.WAKE, Prayer.FAJR, now, now)
        val service = Robolectric.buildService(RingService::class.java).create().get()
        service.onStartCommand(wake.toIntent(app, RingService::class.java).setAction(RingService.ACTION_RING), 0, 1)
        assertEquals(RingService.Stage.RINGING, RingService.state?.stage)
        assertNotNull(shadowOf(service).lastForegroundNotification.fullScreenIntent)

        service.onStartCommand(Intent(RingService.ACTION_SNOOZE), 0, 2)
        assertNull(RingService.state)
        val again = alarms.single()
        val minutes = Duration.between(now, Instant.ofEpochMilli(again.triggerAtMs)).toMinutes()
        assertTrue("$minutes", minutes in 9..10)
    }

    @Test
    fun `arama açılınca konuşma aşamasına geçer, kapatınca biter`() {
        val now = Instant.now()
        val call = Event(EventKind.CALL, Prayer.DHUHR, now + Schedule.CALL_BEFORE, now)
        val service = Robolectric.buildService(RingService::class.java).create().get()
        service.onStartCommand(call.toIntent(app, RingService::class.java).setAction(RingService.ACTION_RING), 0, 1)
        service.onStartCommand(Intent(RingService.ACTION_ANSWER), 0, 2)
        assertEquals(RingService.Stage.SPEAKING, RingService.state?.stage)
        service.onStartCommand(Intent(RingService.ACTION_STOP), 0, 3)
        assertNull(RingService.state)
        assertTrue(alarms.isEmpty())
    }

    @Test
    fun `yayın dosyası yalnızca beklenen adla kabul edilir`() {
        val ok = Updater.parse("""{"versionCode":105,"apk":"namaz-vakti-105.apk","sha256":"AB"}""")
        assertEquals(Release(105, "namaz-vakti-105.apk", "ab"), ok)
        val bad = runCatching { Updater.parse("""{"versionCode":105,"apk":"../kotu.apk","sha256":"ab"}""") }
        assertTrue(bad.isFailure)
    }
}
