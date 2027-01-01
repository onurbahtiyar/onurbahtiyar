package com.onurbahtiyar.namazvakti

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.util.Log
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/** Günde iki kez, internet varken: vakitleri yenile, güncellemeyi denetle, alarmları tazele. */
class SyncJob : JobService() {
    override fun onStartJob(params: JobParameters): Boolean {
        thread {
            refreshTimes(this)
            Updater.run(this, requestedByUser = false)
            jobFinished(params, false)
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean = true

    companion object {
        private const val ID = 1

        fun schedule(ctx: Context) {
            val js = ctx.getSystemService(JobScheduler::class.java)
            if (js.getPendingJob(ID) != null) return
            js.schedule(
                JobInfo.Builder(ID, ComponentName(ctx, SyncJob::class.java))
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .setPeriodic(TimeUnit.HOURS.toMillis(12))
                    .setPersisted(true)
                    .build(),
            )
        }

        fun refreshTimes(ctx: Context) {
            val prefs = Prefs(ctx)
            if (prefs.city81 != null) {
                runCatching { TimesRepo(prefs).refresh() }.onFailure { Log.w(TAG, "vakitler alınamadı", it) }
            }
            AlarmScheduler.scheduleAll(ctx)
        }
    }
}
