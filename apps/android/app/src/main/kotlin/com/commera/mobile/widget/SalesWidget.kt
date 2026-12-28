package com.commera.mobile.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.text.format.DateUtils
import android.view.View
import android.widget.RemoteViews
import com.commera.mobile.MainActivity
import com.commera.mobile.R
import com.commera.mobile.core.metrics.HomeMetricsPayload
import com.commera.mobile.core.support.CurrencyFormatter
import com.commera.mobile.ui.state.AppSessionController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

class SalesWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, widgetIds: IntArray) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.Main).launch {
            withTimeoutOrNull(REFRESH_TIMEOUT_MS) { AppSessionController(context.applicationContext).loadMetrics() }
            pending.finish()
        }
    }

    private companion object {
        const val REFRESH_TIMEOUT_MS = 8_000L
    }
}

fun Context.showInSalesWidget(metrics: HomeMetricsPayload?) {
    val salesToday = metrics?.salesToday
    val views = RemoteViews(packageName, R.layout.widget_sales)
    views.setOnClickPendingIntent(android.R.id.background, openApp())
    if (salesToday != null) {
        val toShip = metrics.attention.ordersToShip
        val updatedAt = DateUtils.formatDateTime(
            this,
            System.currentTimeMillis(),
            DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_MONTH or DateUtils.FORMAT_NO_YEAR,
        )
        views.setViewVisibility(R.id.widget_empty, View.GONE)
        views.setViewVisibility(R.id.widget_numbers, View.VISIBLE)
        views.setTextViewText(R.id.widget_sales, CurrencyFormatter.format(salesToday, metrics.currency))
        views.setTextViewText(R.id.widget_to_ship, resources.getQuantityString(R.plurals.widget_to_ship, toShip, toShip))
        views.setTextViewText(R.id.widget_updated, getString(R.string.widget_updated, updatedAt))
        views.setOnClickPendingIntent(R.id.widget_to_ship, openApp(shortcut = "to_ship"))
    }
    AppWidgetManager.getInstance(this)?.updateAppWidget(ComponentName(this, SalesWidget::class.java), views)
}

private fun Context.openApp(shortcut: String? = null): PendingIntent {
    val intent = Intent(this, MainActivity::class.java)
    if (shortcut != null) {
        intent.putExtra("shortcut", shortcut).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    }
    return PendingIntent.getActivity(this, shortcut.hashCode(), intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
}
