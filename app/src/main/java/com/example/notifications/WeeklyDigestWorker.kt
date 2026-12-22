package com.example.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.VadePlanApplication
import com.example.data.DateUtils
import com.example.data.model.InstallmentWithDebt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import java.util.Calendar

class WeeklyDigestWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            val container = VadePlanApplication.container(applicationContext)
            val prefs = container.reminderPreferences
            val extended = prefs.getExtendedPrefsOnce()
            val settings = prefs.getSettingsOnce()
            val personalization = prefs.getPersonalizationOnce()
            val channels = personalization.notificationChannels
            if (!extended.weeklyDigestEnabled || !channels.weeklyDigestEnabled || !settings.enabled) {
                return Result.success()
            }

            val securityPrefs = prefs.securityPrefsFlow.first()
            val isDeferredRetry = inputData.getBoolean(ReminderScheduler.KEY_IS_DEFERRED_RETRY, false)
            if (personalization.quietHours.enabled) {
                val nowCal = Calendar.getInstance()
                val currentHour = nowCal.get(Calendar.HOUR_OF_DAY)
                if (personalization.quietHours.isInQuietHours(currentHour)) {
                    if (!isDeferredRetry) {
                        val delayMs = personalization.quietHours.computeDelayUntilQuietEndMillis(
                            nowMillis = nowCal.timeInMillis,
                            bufferMinutes = 5,
                        )
                        ReminderScheduler.scheduleDeferredWeeklyDigest(applicationContext, delayMs)
                    }
                    return Result.success()
                }
            }

            val dao = container.database.vadePlanDao()
            val today = DateUtils.todayEpochDay()
            val weekEnd = today + 6L

            val upcomingInstallments = dao.getAllDebtsWithInstallmentsOnce()
                .flatMap { dwi ->
                    dwi.installments
                        .filter { inst ->
                            if (inst.isPaid || inst.dueDateEpochDay !in today..weekEnd) return@filter false
                            if (inst.isAmountPending) channels.pendingStatements else channels.upcomingDue
                        }
                        .map { InstallmentWithDebt(it, dwi.debt) }
                }
                .sortedBy { it.installment.dueDateEpochDay }

            val upcomingAnnual = if (personalization.moduleVisibility.showAnnualExpenses && channels.policyRenewals) {
                dao.getAllAnnualExpensesOnce().filter { it.nextDueDateEpochDay in today..weekEnd }
            } else {
                emptyList()
            }

            val dueLedgerCount = if (personalization.moduleVisibility.showPersonalLedger && channels.upcomingDue) {
                dao.getAllPersonalLedgerOnce()
                    .count { !it.isSettled && it.dueDateEpochDay != null && it.dueDateEpochDay in today..weekEnd }
            } else {
                0
            }

            if (upcomingInstallments.isEmpty() && upcomingAnnual.isEmpty() && dueLedgerCount == 0) {
                return Result.success()
            }

            ReminderNotificationHelper.showWeeklyDigestNotification(
                context = applicationContext,
                upcomingInstallments = upcomingInstallments,
                upcomingAnnual = upcomingAnnual,
                dueLedgerCount = dueLedgerCount,
                privacyModeEnabled = securityPrefs.privacyModeEnabled,
                biometricLockEnabled = securityPrefs.biometricLockEnabled,
                appName = personalization.effectiveAppName,
            )
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Result.retry()
        }
    }
}
