package com.example.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.VadePlanApplication
import com.example.data.DateUtils
import com.example.data.model.AnnualExpenseCategory
import com.example.data.model.InstallmentWithDebt
import com.example.data.model.NotificationChannelPrefs
import com.example.data.model.RenewalAlertItem
import com.example.data.model.RenewalAlertSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import java.util.Calendar
import kotlin.math.max

data class FilteredReminderPayload(
    val overdue: List<InstallmentWithDebt>,
    val dueToday: List<InstallmentWithDebt>,
    val upcoming: List<InstallmentWithDebt>,
    val renewalAlerts: List<RenewalAlertItem>,
) {
    val isEmpty: Boolean
        get() = overdue.isEmpty() && dueToday.isEmpty() && upcoming.isEmpty() && renewalAlerts.isEmpty()
}

object NotificationChannelFilter {
    fun filterPayload(
        overdue: List<InstallmentWithDebt>,
        dueToday: List<InstallmentWithDebt>,
        upcoming: List<InstallmentWithDebt>,
        renewalAlerts: List<RenewalAlertItem>,
        channels: NotificationChannelPrefs,
    ): FilteredReminderPayload {
        fun allowItem(item: InstallmentWithDebt, isOverdue: Boolean): Boolean {
            if (item.installment.isAmountPending && !channels.pendingStatements) {
                return false
            }
            return if (isOverdue) channels.overdue else channels.upcomingDue
        }
        return FilteredReminderPayload(
            overdue = overdue.filter { allowItem(it, isOverdue = true) },
            dueToday = dueToday.filter { allowItem(it, isOverdue = false) },
            upcoming = upcoming.filter { allowItem(it, isOverdue = false) },
            renewalAlerts = if (channels.policyRenewals) renewalAlerts else emptyList(),
        )
    }
}

class PaymentReminderWorker(
    appContext: Context,
    workerParams: WorkerParameters,
) : CoroutineWorker(appContext, params = workerParams) {

    override suspend fun doWork(): Result {
        return try {
            val container = VadePlanApplication.container(applicationContext)
            val prefs = container.reminderPreferences
            val settings = prefs.getSettingsOnce()
            if (!settings.enabled) return Result.success()

            val personalization = prefs.getPersonalizationOnce()
            val securityPrefs = prefs.securityPrefsFlow.first()
            val ignoreQuiet = inputData.getBoolean(ReminderScheduler.KEY_IGNORE_QUIET_HOURS, false)
            val isDeferredRetry = inputData.getBoolean(ReminderScheduler.KEY_IS_DEFERRED_RETRY, false)

            if (!ignoreQuiet && personalization.quietHours.enabled) {
                val nowCal = Calendar.getInstance()
                val currentHour = nowCal.get(Calendar.HOUR_OF_DAY)
                if (personalization.quietHours.isInQuietHours(currentHour)) {
                    if (!isDeferredRetry) {
                        val delayMs = personalization.quietHours.computeDelayUntilQuietEndMillis(
                            nowMillis = nowCal.timeInMillis,
                            bufferMinutes = 5,
                        )
                        ReminderScheduler.scheduleDeferredPaymentCheck(applicationContext, delayMs)
                    }
                    return Result.success()
                }
            }

            val dao = container.database.vadePlanDao()
            val allDebts = dao.getAllDebtsWithInstallmentsOnce()
            val allAnnual = if (personalization.moduleVisibility.showAnnualExpenses) {
                dao.getAllAnnualExpensesOnce()
            } else {
                emptyList()
            }
            val today = DateUtils.todayEpochDay()

            val overdue = mutableListOf<InstallmentWithDebt>()
            val dueToday = mutableListOf<InstallmentWithDebt>()
            val upcoming = mutableListOf<InstallmentWithDebt>()
            val renewalAlerts = mutableListOf<RenewalAlertItem>()

            allDebts.forEach { dwi ->
                val windowDays = max(dwi.debt.reminderDaysBefore, settings.defaultDaysBefore)
                dwi.installments.filter { !it.isPaid }.forEach { inst ->
                    val diff = DateUtils.daysUntil(inst.dueDateEpochDay, today)
                    val pair = InstallmentWithDebt(inst, dwi.debt)
                    when {
                        diff < 0 -> overdue.add(pair)
                        diff == 0L -> dueToday.add(pair)
                        diff in 1..windowDays.toLong() -> upcoming.add(pair)
                    }
                }

                val renewalDate = dwi.debt.renewalDateEpochDay
                if (renewalDate != null && dwi.debt.isRenewalWindowActive(today)) {
                    renewalAlerts.add(
                        RenewalAlertItem(
                            source = RenewalAlertSource.DEBT_POLICY,
                            sourceId = dwi.debt.id,
                            title = dwi.debt.title,
                            category = dwi.debt.renewalCategoryEnum ?: AnnualExpenseCategory.OTHER,
                            dueDateEpochDay = renewalDate,
                            warningDaysBefore = dwi.debt.effectiveRenewalWarningDays,
                            daysRemaining = renewalDate - today,
                            amount = null,
                        )
                    )
                }
            }

            allAnnual.forEach { exp ->
                if (exp.isInRenewalWindow(today)) {
                    renewalAlerts.add(
                        RenewalAlertItem(
                            source = RenewalAlertSource.ANNUAL_EXPENSE,
                            sourceId = exp.id,
                            title = exp.title,
                            category = exp.category,
                            dueDateEpochDay = exp.nextDueDateEpochDay,
                            warningDaysBefore = exp.effectiveWarningDays,
                            daysRemaining = exp.nextDueDateEpochDay - today,
                            amount = exp.amount,
                        )
                    )
                }
            }

            overdue.sortBy { it.installment.dueDateEpochDay }
            dueToday.sortBy { it.installment.amount }
            upcoming.sortBy { it.installment.dueDateEpochDay }
            renewalAlerts.sortBy { it.daysRemaining }

            val filtered = NotificationChannelFilter.filterPayload(
                overdue = overdue,
                dueToday = dueToday,
                upcoming = upcoming,
                renewalAlerts = renewalAlerts,
                channels = personalization.notificationChannels,
            )

            if (!filtered.isEmpty) {
                ReminderNotificationHelper.showPaymentReminderSummary(
                    context = applicationContext,
                    overdue = filtered.overdue,
                    dueToday = filtered.dueToday,
                    upcoming = filtered.upcoming,
                    renewalAlerts = filtered.renewalAlerts,
                    privacyModeEnabled = securityPrefs.privacyModeEnabled,
                    biometricLockEnabled = securityPrefs.biometricLockEnabled,
                    appName = personalization.effectiveAppName,
                )
            }

            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Result.retry()
        }
    }
}
