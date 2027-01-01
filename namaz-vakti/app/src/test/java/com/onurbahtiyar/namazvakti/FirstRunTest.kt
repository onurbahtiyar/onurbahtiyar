package com.onurbahtiyar.namazvakti

import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowAlertDialog

@RunWith(RobolectricTestRunner::class)
class FirstRunTest {
    @Test
    fun `ekran yeniden oluşturulsa da şehir listesi açık kalır`() {
        val settings = Robolectric.buildActivity(SettingsActivity::class.java).setup()
        val first = ShadowAlertDialog.getLatestAlertDialog()
        assertTrue(first.isShowing)
        settings.recreate()
        val second = ShadowAlertDialog.getLatestAlertDialog()
        assertNotSame(first, second)
        assertTrue(second.isShowing)
    }
}
