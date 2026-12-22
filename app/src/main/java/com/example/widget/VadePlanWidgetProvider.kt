package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.VadePlanApplication
import com.example.data.DateUtils
import com.example.data.DebtPayoffSimulator
import com.example.data.model.InstallmentWithDebt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class VadePlanWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                updateAllWidgets(context, appWidgetManager, appWidgetIds)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Avoid crashing launcher process on transient DB/widget failures
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, VadePlanWidgetProvider::class.java))
            if (ids.isNotEmpty()) {
                onUpdate(context, manager, ids)
            }
        }
    }

    companion object {
        private const val ACTION_REFRESH = "com.example.widget.ACTION_REFRESH_VADEPLAN"

        fun requestUpdate(context: Context) {
            val appContext = context.applicationContext
            val manager = AppWidgetManager.getInstance(appContext)
            val ids = manager.getAppWidgetIds(ComponentName(appContext, VadePlanWidgetProvider::class.java))
            if (ids.isEmpty()) return

            val explicitIntent = Intent(appContext, VadePlanWidgetProvider::class.java).apply {
                action = ACTION_REFRESH
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
            }
            appContext.sendBroadcast(explicitIntent)
        }

        private suspend fun updateAllWidgets(
            context: Context,
            manager: AppWidgetManager,
            appWidgetIds: IntArray,
        ) {
            val container = VadePlanApplication.container(context)
            val dao = container.database.vadePlanDao()
            val prefs = container.reminderPreferences
            val securityPrefs = prefs.securityPrefsFlow.first()
            val personalization = prefs.personalizationFlow.first()
            val hideSensitive = securityPrefs.privacyModeEnabled || securityPrefs.biometricLockEnabled
            val debts = dao.getAllDebtsWithInstallmentsOnce()

            val today = DateUtils.todayEpochDay()
            val currentYm = DateUtils.currentYearMonth()

            val unpaidAll = debts.flatMap { dwi ->
                dwi.installments.filter { !it.isPaid }.map { inst -> InstallmentWithDebt(inst, dwi.debt) }
            }.sortedBy { it.installment.dueDateEpochDay }

            val monthRemaining = unpaidAll
                .filter {
                    DateUtils.yearMonthOf(it.installment.dueDateEpochDay) == currentYm &&
                        !it.installment.isAmountPending
                }
                .sumOf { it.installment.amount }

            val overdueCount = unpaidAll.count { it.installment.dueDateEpochDay < today }
            val debtFreeEpochDay = DebtPayoffSimulator.computeDebtFreeDate(debts)
            val debtFreeBadge = if (hideSensitive) {
                "Korumalı"
            } else if (debtFreeEpochDay != null) {
                val ym = DateUtils.yearMonthOf(debtFreeEpochDay)
                "Borçsuz: ${DateUtils.formatMonthShort(ym)} ${ym.year}"
            } else {
                "Borçsuz"
            }

            val monthRemainingText = if (hideSensitive) {
                "•••• ₺"
            } else {
                DateUtils.formatCurrency(monthRemaining, showDecimals = false)
            }

            val statusSummary = when {
                hideSensitive -> if (securityPrefs.biometricLockEnabled) "Kilitli" else "Gizli mod"
                overdueCount > 0 -> "$overdueCount geciken!"
                unpaidAll.isNotEmpty() -> "${unpaidAll.size} bekleyen"
                else -> "Hepsi tamam"
            }

            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val launchPending = PendingIntent.getActivity(
                context,
                100,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

            val refreshIntent = Intent(context, VadePlanWidgetProvider::class.java).apply {
                action = ACTION_REFRESH
            }
            val refreshPending = PendingIntent.getBroadcast(
                context,
                101,
                refreshIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

            val topThree = unpaidAll.take(3)
            val rowIds = listOf(
                Triple(R.id.widget_row_1, R.id.widget_row_1_title, R.id.widget_row_1_meta),
                Triple(R.id.widget_row_2, R.id.widget_row_2_title, R.id.widget_row_2_meta),
                Triple(R.id.widget_row_3, R.id.widget_row_3_title, R.id.widget_row_3_meta),
            )

            appWidgetIds.forEach { widgetId ->
                val views = RemoteViews(context.packageName, R.layout.widget_vadeplan)
                views.setTextViewText(R.id.widget_app_title, personalization.effectiveAppName)
                views.setOnClickPendingIntent(R.id.widget_root, launchPending)
                views.setOnClickPendingIntent(R.id.widget_refresh_btn, refreshPending)
                views.setTextViewText(R.id.widget_month_remaining, monthRemainingText)
                views.setTextViewText(R.id.widget_debt_free_badge, debtFreeBadge)
                views.setTextViewText(R.id.widget_status_summary, statusSummary)

                if (topThree.isEmpty()) {
                    views.setViewVisibility(R.id.widget_empty_text, View.VISIBLE)
                    rowIds.forEach { (containerId, _, _) ->
                        views.setViewVisibility(containerId, View.GONE)
                    }
                } else {
                    views.setViewVisibility(R.id.widget_empty_text, View.GONE)
                    rowIds.forEachIndexed { idx, (containerId, titleId, metaId) ->
                        val item = topThree.getOrNull(idx)
                        if (item == null) {
                            views.setViewVisibility(containerId, View.GONE)
                        } else {
                            views.setViewVisibility(containerId, View.VISIBLE)
                            if (hideSensitive) {
                                views.setTextViewText(titleId, "Korumalı ödeme ${idx + 1}")
                                views.setTextViewText(metaId, "•••• ₺ · Detay için açın")
                            } else {
                                val prefix = if (item.debt.isAutoPay) "↻ " else ""
                                views.setTextViewText(titleId, "$prefix${item.debt.title}")
                                val amtText = if (item.installment.isAmountPending) {
                                    "Ekstre bekleniyor"
                                } else {
                                    DateUtils.formatCurrency(item.installment.amount, showDecimals = false)
                                }
                                val rel = DateUtils.formatRelativeDue(item.installment.dueDateEpochDay, false, today)
                                views.setTextViewText(metaId, "$amtText · $rel")
                            }
                        }
                    }
                }

                manager.updateAppWidget(widgetId, views)
            }
        }
    }
}
