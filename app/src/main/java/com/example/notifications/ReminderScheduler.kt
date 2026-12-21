package com.example.notifications

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.example.data.model.ReminderSettings
import java.util.Calendar
import java.util.concurrent.TimeUnit

object ReminderScheduler {
    private const val PERIODIC_WORK_NAME = "vadeplan_daily_payment_reminder"
    private const val WEEKLY_DIGEST_WORK_NAME = "vadeplan_weekly_sunday_digest"
    const val DEFERRED_PAYMENT_WORK_NAME = "vadeplan_deferred_payment_reminder"
    const val DEFERRED_WEEKLY_WORK_NAME = "vadeplan_deferred_weekly_digest"
    const val KEY_IS_DEFERRED_RETRY = "is_deferred_retry"
    const val KEY_IGNORE_QUIET_HOURS = "ignore_quiet_hours"

    fun scheduleDailyCheck(context: Context, settings: ReminderSettings) {
        val workManager = WorkManager.getInstance(context)
        if (!settings.enabled) {
            workManager.cancelUniqueWork(PERIODIC_WORK_NAME)
            workManager.cancelUniqueWork(DEFERRED_PAYMENT_WORK_NAME)
            return
        }

        val initialDelayMillis = computeDelayUntilNextOccurrence(
            hour = settings.reminderHour,
            minute = settings.reminderMinute,
        )

        val request = PeriodicWorkRequestBuilder<PaymentReminderWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(initialDelayMillis, TimeUnit.MILLISECONDS)
            .build()

        workManager.enqueueUniquePeriodicWork(
            PERIODIC_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request,
        )
    }

    fun scheduleWeeklyDigest(context: Context, enabled: Boolean) {
        val workManager = WorkManager.getInstance(context)
        if (!enabled) {
            workManager.cancelUniqueWork(WEEKLY_DIGEST_WORK_NAME)
            workManager.cancelUniqueWork(DEFERRED_WEEKLY_WORK_NAME)
            return
        }

        val initialDelayMillis = computeDelayUntilNextSundayEvening()
        val request = PeriodicWorkRequestBuilder<WeeklyDigestWorker>(7, TimeUnit.DAYS)
            .setInitialDelay(initialDelayMillis, TimeUnit.MILLISECONDS)
            .build()

        workManager.enqueueUniquePeriodicWork(
            WEEKLY_DIGEST_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request,
        )
    }

    fun triggerImmediateCheck(context: Context) {
        val request = OneTimeWorkRequestBuilder<PaymentReminderWorker>()
            .setInputData(workDataOf(KEY_IGNORE_QUIET_HOURS to true))
            .build()
        WorkManager.getInstance(context).enqueue(request)
    }

    fun scheduleDeferredPaymentCheck(context: Context, delayMillis: Long) {
        val safeDelay = delayMillis.coerceIn(60_000L, TimeUnit.HOURS.toMillis(24))
        val request = OneTimeWorkRequestBuilder<PaymentReminderWorker>()
            .setInitialDelay(safeDelay, TimeUnit.MILLISECONDS)
            .setInputData(workDataOf(KEY_IS_DEFERRED_RETRY to true))
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            DEFERRED_PAYMENT_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }

    fun scheduleDeferredWeeklyDigest(context: Context, delayMillis: Long) {
        val safeDelay = delayMillis.coerceIn(60_000L, TimeUnit.HOURS.toMillis(24))
        val request = OneTimeWorkRequestBuilder<WeeklyDigestWorker>()
            .setInitialDelay(safeDelay, TimeUnit.MILLISECONDS)
            .setInputData(workDataOf(KEY_IS_DEFERRED_RETRY to true))
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            DEFERRED_WEEKLY_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }

    fun cancelAllWork(context: Context) {
        val wm = WorkManager.getInstance(context)
        wm.cancelUniqueWork(PERIODIC_WORK_NAME)
        wm.cancelUniqueWork(WEEKLY_DIGEST_WORK_NAME)
        wm.cancelUniqueWork(DEFERRED_PAYMENT_WORK_NAME)
        wm.cancelUniqueWork(DEFERRED_WEEKLY_WORK_NAME)
    }

    private fun computeDelayUntilNextOccurrence(hour: Int, minute: Int): Long {
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (!target.after(now)) {
            target.add(Calendar.DAY_OF_YEAR, 1)
        }
        return (target.timeInMillis - now.timeInMillis).coerceAtLeast(60_000L)
    }

    private fun computeDelayUntilNextSundayEvening(): Long {
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_WEEK, Calendar.SUNDAY)
            set(Calendar.HOUR_OF_DAY, 20)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (!target.after(now)) {
            target.add(Calendar.WEEK_OF_YEAR, 1)
        }
        return (target.timeInMillis - now.timeInMillis).coerceAtLeast(60_000L)
    }
}
