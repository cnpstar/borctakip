package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import com.example.data.local.VadePlanDatabase
import com.example.widget.VadePlanWidgetProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class PaymentActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val installmentId = intent.getLongExtra(EXTRA_INSTALLMENT_ID, -1L)
        val notificationId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, -1)
        if (installmentId <= 0L) return

        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val dao = VadePlanDatabase.getInstance(appContext).vadePlanDao()
                when (action) {
                    ACTION_MARK_PAID -> {
                        val existing = dao.getInstallmentByIdOnce(installmentId)
                        if (existing != null && !existing.isAmountPending) {
                            dao.setInstallmentPaid(
                                installmentId = installmentId,
                                isPaid = true,
                                paidAtMillis = System.currentTimeMillis(),
                            )
                            if (notificationId > 0) {
                                NotificationManagerCompat.from(appContext).cancel(notificationId)
                            }
                            VadePlanWidgetProvider.requestUpdate(appContext)
                        }
                    }
                    ACTION_SNOOZE_ONE_DAY -> {
                        val existing = dao.getInstallmentByIdOnce(installmentId)
                        if (existing != null && !existing.isPaid) {
                            dao.updateInstallmentDueDate(
                                installmentId = installmentId,
                                dueDateEpochDay = existing.dueDateEpochDay + 1L,
                            )
                            if (notificationId > 0) {
                                NotificationManagerCompat.from(appContext).cancel(notificationId)
                            }
                            VadePlanWidgetProvider.requestUpdate(appContext)
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Keep receiver resilient against transient DB/system failures
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_MARK_PAID = "com.example.notifications.ACTION_MARK_PAID"
        const val ACTION_SNOOZE_ONE_DAY = "com.example.notifications.ACTION_SNOOZE_ONE_DAY"
        const val EXTRA_INSTALLMENT_ID = "extra_installment_id"
        const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
    }
}
