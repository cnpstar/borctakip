package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.DateUtils
import com.example.data.model.AnnualExpenseEntity
import com.example.data.model.InstallmentWithDebt
import com.example.data.model.RenewalAlertItem

object ReminderNotificationHelper {
    const val CHANNEL_ID = "vadeplan_payment_reminders"
    private const val SUMMARY_NOTIFICATION_ID = 4101
    private const val TEST_NOTIFICATION_ID = 4102
    private const val WEEKLY_DIGEST_NOTIFICATION_ID = 4103

    fun ensureChannelCreated(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val existing = manager.getNotificationChannel(CHANNEL_ID)
            if (existing == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.notif_channel_name),
                    NotificationManager.IMPORTANCE_HIGH,
                ).apply {
                    description = context.getString(R.string.notif_channel_desc)
                    enableVibration(true)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    fun showPaymentReminderSummary(
        context: Context,
        overdue: List<InstallmentWithDebt>,
        dueToday: List<InstallmentWithDebt>,
        upcoming: List<InstallmentWithDebt>,
        renewalAlerts: List<RenewalAlertItem> = emptyList(),
    ): Boolean {
        if (!hasNotificationPermission(context)) return false
        ensureChannelCreated(context)

        val totalCount = overdue.size + dueToday.size + upcoming.size + renewalAlerts.size
        if (totalCount == 0) return false

        val primaryItem = overdue.firstOrNull()
            ?: dueToday.firstOrNull()
            ?: upcoming.firstOrNull()

        val overdueRenewals = renewalAlerts.count { it.isOverdue || it.isDueToday }
        val title = when {
            overdue.isNotEmpty() -> "${overdue.size} geciken ödeme dikkat bekliyor!"
            dueToday.isNotEmpty() -> "Bugün ${dueToday.size} ödemenin son günü!"
            overdueRenewals > 0 -> "$overdueRenewals poliçe yenileme süresi doldu!"
            upcoming.isNotEmpty() -> "Yaklaşan ${upcoming.size} ödemeniz var"
            else -> "${renewalAlerts.size} poliçe için yenileme dönemi açıldı!"
        }

        val lines = buildList {
            overdue.take(3).forEach { item ->
                add("GECİKTİ • ${formatLine(item)}")
            }
            dueToday.take(3).forEach { item ->
                add("BUGÜN • ${formatLine(item)}")
            }
            renewalAlerts.take(3).forEach { alert ->
                val statusLabel = when {
                    alert.isOverdue -> "SÜRESİ GEÇTİ (${-alert.daysRemaining}g)"
                    alert.isDueToday -> "BUGÜN SON GÜN"
                    else -> "YENİLEME AÇILDI (${alert.daysRemaining}g)"
                }
                add("$statusLabel • ${alert.title} (${alert.category.shortTitleTr})")
            }
            upcoming.take(3).forEach { item ->
                val days = DateUtils.daysUntil(item.installment.dueDateEpochDay)
                add("$days GÜN KALDI • ${formatLine(item)}")
            }
            if (totalCount > 6) {
                add("ve ${totalCount - 6} diğer kayıt...")
            }
        }

        val shortText = lines.firstOrNull().orEmpty()
        val bigText = lines.joinToString("\n")

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(shortText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(createMainPendingIntent(context))

        primaryItem?.let { item ->
            attachInstallmentActions(
                context = context,
                builder = builder,
                installmentId = item.installment.id,
                notificationId = SUMMARY_NOTIFICATION_ID,
            )
        }

        return try {
            NotificationManagerCompat.from(context).notify(SUMMARY_NOTIFICATION_ID, builder.build())
            true
        } catch (_: SecurityException) {
            false
        }
    }

    fun showTestNotification(
        context: Context,
        nextPayment: InstallmentWithDebt?,
    ): Boolean {
        if (!hasNotificationPermission(context)) return false
        ensureChannelCreated(context)

        val title = if (nextPayment != null) {
            "Hatırlatma Önizleme: ${nextPayment.debt.title}"
        } else {
            "VadePlan Bildirimleri Hazır"
        }

        val body = if (nextPayment != null) {
            val rel = DateUtils.formatRelativeDue(
                dueEpochDay = nextPayment.installment.dueDateEpochDay,
                isPaid = false,
            )
            "${DateUtils.formatCurrency(nextPayment.installment.amount)} • $rel (${DateUtils.formatDateShort(nextPayment.installment.dueDateEpochDay)})"
        } else {
            "Ödeme planlarınız eklendiğinde son ödeme gününden önce bu şekilde bildirim alacaksınız."
        }

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(createMainPendingIntent(context))

        nextPayment?.let { item ->
            attachInstallmentActions(
                context = context,
                builder = builder,
                installmentId = item.installment.id,
                notificationId = TEST_NOTIFICATION_ID,
            )
        }

        return try {
            NotificationManagerCompat.from(context).notify(TEST_NOTIFICATION_ID, builder.build())
            true
        } catch (_: SecurityException) {
            false
        }
    }

    fun showWeeklyDigestNotification(
        context: Context,
        upcomingInstallments: List<InstallmentWithDebt>,
        upcomingAnnual: List<AnnualExpenseEntity>,
        dueLedgerCount: Int,
    ): Boolean {
        if (!hasNotificationPermission(context)) return false
        ensureChannelCreated(context)

        val totalCount = upcomingInstallments.size + upcomingAnnual.size
        val totalTry = upcomingInstallments.sumOf { it.installment.amount } +
            upcomingAnnual.sumOf { it.amount }

        val title = if (totalCount > 0) {
            "Haftalık Özet: $totalCount ödeme (${DateUtils.formatCurrency(totalTry, false)})"
        } else if (dueLedgerCount > 0) {
            "Haftalık Özet: $dueLedgerCount kişi borç/alacak vadesi"
        } else {
            "Haftalık Özet: Önümüzdeki hafta rahat!"
        }

        val lines = buildList {
            upcomingInstallments.take(4).forEach { item ->
                val amtText = if (item.installment.isAmountPending && !item.installment.isPaid) {
                    "Ekstre bekleniyor"
                } else {
                    DateUtils.formatCurrency(item.installment.amount, false)
                }
                add("• ${DateUtils.formatDateDayMonth(item.installment.dueDateEpochDay)} — ${item.debt.title}: $amtText")
            }
            upcomingAnnual.take(2).forEach { exp ->
                add("• ${DateUtils.formatDateDayMonth(exp.nextDueDateEpochDay)} — ${exp.title} (Yıllık): ${DateUtils.formatCurrency(exp.amount, false)}")
            }
            if (dueLedgerCount > 0) {
                add("• Kişi borç/alacak defterinde $dueLedgerCount vadesi gelen kayıt var.")
            }
            if (isEmpty()) {
                add("Önümüzdeki 7 gün içinde planlanmış bekleyen ödemeniz görünmüyor.")
            }
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(lines.first())
            .setStyle(NotificationCompat.BigTextStyle().bigText(lines.joinToString("\n")))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(createMainPendingIntent(context))
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(WEEKLY_DIGEST_NOTIFICATION_ID, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    private fun attachInstallmentActions(
        context: Context,
        builder: NotificationCompat.Builder,
        installmentId: Long,
        notificationId: Int,
    ) {
        val paidIntent = Intent(context, PaymentActionReceiver::class.java).apply {
            action = PaymentActionReceiver.ACTION_MARK_PAID
            putExtra(PaymentActionReceiver.EXTRA_INSTALLMENT_ID, installmentId)
            putExtra(PaymentActionReceiver.EXTRA_NOTIFICATION_ID, notificationId)
        }
        val paidPending = PendingIntent.getBroadcast(
            context,
            (installmentId.toInt() * 31) + 1,
            paidIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val snoozeIntent = Intent(context, PaymentActionReceiver::class.java).apply {
            action = PaymentActionReceiver.ACTION_SNOOZE_ONE_DAY
            putExtra(PaymentActionReceiver.EXTRA_INSTALLMENT_ID, installmentId)
            putExtra(PaymentActionReceiver.EXTRA_NOTIFICATION_ID, notificationId)
        }
        val snoozePending = PendingIntent.getBroadcast(
            context,
            (installmentId.toInt() * 31) + 2,
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        builder.addAction(0, "Ödendi İşaretle", paidPending)
        builder.addAction(0, "1 Gün Ertele", snoozePending)
    }

    private fun formatLine(item: InstallmentWithDebt): String {
        val displayTotal = item.debt.displayTotalInstallments(item.installment)
        val part = if (displayTotal > 1) {
            " (${item.debt.displayInstallmentNumber(item.installment)}/$displayTotal)"
        } else {
            ""
        }
        return if (item.installment.isAmountPending && !item.installment.isPaid) {
            "${item.debt.title}$part — Ekstre tutarı henüz girilmedi"
        } else {
            "${item.debt.title}$part — ${DateUtils.formatCurrency(item.installment.amount)}"
        }
    }

    private fun createMainPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
