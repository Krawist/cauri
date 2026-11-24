package com.cauri.feature.insights.budgets.alert

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.cauri.core.data.model.BudgetProgress
import com.cauri.core.design.R as DesignR
import com.cauri.core.design.format.formatFcfa
import com.cauri.feature.insights.R
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** Default implementation for [BudgetAlertNotifier]. */
@Singleton
internal class BudgetAlertNotifierImpl @Inject constructor(@ApplicationContext private val context: Context) :
    BudgetAlertNotifier {
    override fun show(progress: BudgetProgress): Boolean {
        val manager = NotificationManagerCompat.from(context)
        val allowed = manager.areNotificationsEnabled() &&
            (
                Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                    PackageManager.PERMISSION_GRANTED
                )
        if (!allowed) return false
        manager.createNotificationChannel(
            NotificationChannelCompat.Builder(CHANNEL_ID, NotificationManagerCompat.IMPORTANCE_DEFAULT)
                .setName(context.getString(R.string.budget_alert_channel))
                .setDescription(context.getString(R.string.budget_alert_channel_description))
                .build(),
        )
        val text = context.getString(
            R.string.budget_alert_text,
            formatFcfa(progress.spent),
            formatFcfa(progress.available),
            formatFcfa((progress.available - progress.spent).coerceAtLeast(0)),
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(DesignR.drawable.logo_coin_silhouette)
            .setColor(ContextCompat.getColor(context, DesignR.color.notification_accent))
            .setContentTitle(context.getString(R.string.budget_alert_title, progress.budget.name))
            .setContentText(text)
            .setContentIntent(openBudgets())
            .setAutoCancel(true)
            .build()
        // The permission is checked just before.
        @Suppress("MissingPermission")
        manager.notify((NOTIFICATION_BASE + progress.budget.id % NOTIFICATION_SPAN).toInt(), notification)
        return true
    }

    // Opens the app on « Budgets ».
    private fun openBudgets(): PendingIntent {
        val intent = checkNotNull(context.packageManager.getLaunchIntentForPackage(context.packageName)) {
            "Cauri has a launcher activity"
        }.setAction(BudgetAlerts.ACTION_OPEN_BUDGETS)
        return PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    private companion object {
        const val CHANNEL_ID = "budget_alerts"

        // One notification per budget, apart from the reminders' (10 000 and on).
        const val NOTIFICATION_BASE = 200_000L
        const val NOTIFICATION_SPAN = 100_000L
    }
}
