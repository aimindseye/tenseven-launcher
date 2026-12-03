package io.github.aimindseye.tenseven.features.calendar

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.provider.CalendarContract

/**
 * Redraws the month and agenda widgets soon after any calendar on the phone changes (an event added in another
 * app, or a sync), instead of waiting for Android's half-hourly widget update. Android runs it when the
 * calendar provider reports a change; it then asks again for the next one.
 */
class CalendarWidgetSync : JobService() {
    override fun onStartJob(params: JobParameters?): Boolean {
        CalendarMonthWidgetReceiver.refresh(this)
        CalendarAgendaWidget.refresh(this)
        watch(this)
        return false
    }

    override fun onStopJob(params: JobParameters?): Boolean = false

    companion object {
        private const val JOB_ID = 7301
        private const val DELAY_MS = 2_000L
        private const val MAX_DELAY_MS = 30_000L

        /** Both calendar widgets redraw here, one at a time and off the main thread. */
        internal val worker: java.util.concurrent.ExecutorService by lazy {
            java.util.concurrent.Executors
                .newSingleThreadExecutor()
        }

        /** Asks to be told about the next calendar change; harmless to call again while already asked. */
        fun watch(context: Context) {
            val scheduler = context.getSystemService(JobScheduler::class.java) ?: return
            val job =
                JobInfo
                    .Builder(JOB_ID, ComponentName(context, CalendarWidgetSync::class.java))
                    .addTriggerContentUri(
                        JobInfo.TriggerContentUri(CalendarContract.CONTENT_URI, JobInfo.TriggerContentUri.FLAG_NOTIFY_FOR_DESCENDANTS),
                    ).setTriggerContentUpdateDelay(DELAY_MS)
                    .setTriggerContentMaxDelay(MAX_DELAY_MS)
                    .build()
            runCatching { scheduler.schedule(job) }
        }

        /** No calendar widget is left on any Home: stop watching. */
        fun stop(context: Context) {
            context.getSystemService(JobScheduler::class.java)?.cancel(JOB_ID)
        }
    }
}
