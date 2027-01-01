package com.onurbahtiyar.namazvakti

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.WindowManager
import android.widget.TextView

/** Kilit ekranının üstünde açılan alarm / gelen arama ekranı. */
class RingActivity : Activity() {
    override fun attachBaseContext(base: Context) = super.attachBaseContext(base.withReadableFont())

    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON,
            )
        }
        handle(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    private fun handle(intent: Intent) {
        if (intent.action == ACTION_ANSWER) RingService.send(this, RingService.ACTION_ANSWER)
    }

    override fun onStart() {
        super.onStart()
        RingService.onChange = ::show
        show(RingService.state)
    }

    override fun onStop() {
        RingService.onChange = null
        super.onStop()
    }

    private fun show(s: RingService.State?) {
        if (s == null) {
            finishAndRemoveTask()
            return
        }
        val at = s.event.prayerAt.turkeyTime().hhmm()
        if (s.event.kind == EventKind.WAKE) {
            setContentView(R.layout.activity_ring_wake)
            findViewById<TextView>(R.id.time).text = "İmsak $at"
            click(R.id.stop, RingService.ACTION_STOP)
            click(R.id.snooze, RingService.ACTION_SNOOZE)
            return
        }
        setContentView(R.layout.activity_ring_call)
        val ringing = s.stage == RingService.Stage.RINGING
        findViewById<TextView>(R.id.message).text = Texts.halfHourLeft(s.event.prayer)
        findViewById<TextView>(R.id.time).text = at
        findViewById<View>(R.id.calling).visibility = if (ringing) View.VISIBLE else View.GONE
        findViewById<View>(R.id.answer).visibility = if (ringing) View.VISIBLE else View.GONE
        click(R.id.answer, RingService.ACTION_ANSWER)
        click(R.id.stop, RingService.ACTION_STOP)
    }

    private fun click(id: Int, action: String) =
        findViewById<View>(id).setOnClickListener { RingService.send(this, action) }

    /**
     * Geri tuşuna yanlışlıkla basınca ekran kaybolup ses devam etmesin. Manifest'te bu ekran için
     * enableOnBackInvokedCallback kapalı olduğundan yeni sürümlerde de buraya gelinir.
     */
    @SuppressLint("GestureBackNavigation")
    @Deprecated("Deprecated in Java")
    override fun onBackPressed() = Unit

    companion object {
        const val ACTION_ANSWER = "answer"

        fun intent(ctx: Context): Intent =
            Intent(ctx, RingActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
