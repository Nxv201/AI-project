package com.nxv.fundmate.core.notifications

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.nxv.fundmate.R
import com.nxv.fundmate.core.designsystem.VndFormatter
import com.nxv.fundmate.core.domain.BudgetAlert
import com.nxv.fundmate.core.domain.BudgetNotifier
import com.nxv.fundmate.core.model.BudgetPeriodKind
import com.nxv.fundmate.feature.ledger.labelRes
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Locale
import javax.inject.Inject

/** Posts one notification per limit gone over, on the "Ngân sách" channel; quiet without the permission. */
class AndroidBudgetNotifier @Inject constructor(@ApplicationContext private val context: Context) : BudgetNotifier {
    override fun notify(alerts: List<BudgetAlert>) {
        if (!canNotify) return
        val manager = NotificationManagerCompat.from(context)
        manager.createNotificationChannel(
            NotificationChannelCompat.Builder(CHANNEL_ID, NotificationManagerCompat.IMPORTANCE_DEFAULT)
                .setName(context.getString(R.string.budget_alert_channel))
                .build()
        )
        val open = context.packageManager.getLaunchIntentForPackage(context.packageName)?.let {
            PendingIntent.getActivity(context, 0, it, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        }
        alerts.forEach { alert ->
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_budget)
                .setContentTitle(context.getString(R.string.budget_alert_title, label(alert)))
                .setContentText(
                    context.getString(
                        R.string.budget_alert_text,
                        VndFormatter.format(alert.spent),
                        VndFormatter.format(alert.limit),
                        VndFormatter.format(alert.spent - alert.limit)
                    )
                )
                .setContentIntent(open)
                .setAutoCancel(true)
                .build()
            @Suppress("MissingPermission") // canNotify checked POST_NOTIFICATIONS above.
            manager.notify(alert.key.hashCode(), notification)
        }
    }

    override val canNotify: Boolean
        get() {
            val granted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
            return granted && NotificationManagerCompat.from(context).areNotificationsEnabled()
        }

    private fun label(alert: BudgetAlert): String {
        val name = alert.category?.let { category ->
            category.default?.let { context.getString(it.labelRes) } ?: category.customName ?: category.id
        } ?: context.getString(R.string.budget_all)
        // A weekly, quarterly or yearly limit says so: "Ăn uống · tuần này".
        val period = context.resources.getStringArray(R.array.budget_this_periods)[alert.kind.ordinal]
            .lowercase(Locale.forLanguageTag("vi"))
            .takeIf { alert.kind != BudgetPeriodKind.MONTH }
        return listOfNotNull(name, period, alert.walletName).joinToString(" · ")
    }

    private companion object {
        const val CHANNEL_ID = "budget_alerts"
    }
}
