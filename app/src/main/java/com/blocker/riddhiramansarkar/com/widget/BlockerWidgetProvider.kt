package com.blocker.riddhiramansarkar.com.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.RemoteViews
import com.blocker.riddhiramansarkar.com.MainActivity
import com.blocker.riddhiramansarkar.com.R
import com.blocker.riddhiramansarkar.com.model.database.AppDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

class BlockerWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        updateAllWidgets(context, appWidgetManager, appWidgetIds)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        updateAllWidgets(context, appWidgetManager, intArrayOf(appWidgetId), newOptions)
    }

    companion object {
        fun updateAllWidgets(
            context: Context,
            appWidgetManager: AppWidgetManager = AppWidgetManager.getInstance(context),
            appWidgetIds: IntArray = appWidgetManager.getAppWidgetIds(
                ComponentName(context, BlockerWidgetProvider::class.java)
            ),
            optionsOverride: Bundle? = null
        ) {
            if (appWidgetIds.isEmpty()) return

            CoroutineScope(Dispatchers.IO).launch {
                val db = AppDatabase.getInstance(context)
                val count = try {
                    db.blockedRequestDao()
                        .getTotalBlockedCount()
                        .firstOrNull() ?: 0
                } catch (_: Throwable) {
                    0
                }
                val opacity = try {
                    db.userSettingsDao().getSettingsDirect()?.widgetOpacity ?: 1.0f
                } catch (_: Throwable) {
                    1.0f
                }
                val alpha = (opacity.coerceIn(0.2f, 1.0f) * 255).toInt()
                val isDark = (context.resources.configuration.uiMode and
                    android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
                    android.content.res.Configuration.UI_MODE_NIGHT_YES

                val bgColor = if (isDark) {
                    android.graphics.Color.argb(alpha, 0x12, 0x1A, 0x18)
                } else {
                    android.graphics.Color.argb(alpha, 0xE4, 0xEC, 0xE9)
                }
                val titleColor = if (isDark) 0xFF4DD9C6.toInt() else 0xFF00574E.toInt()
                val countColor = if (isDark) 0xFFE0E5E3.toInt() else 0xFF151918.toInt()
                val subtitleColor = if (isDark) 0xFFB2C0BC.toInt() else 0xFF384240.toInt()

                val openAppIntent = PendingIntent.getActivity(
                    context,
                    0,
                    Intent(context, MainActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )

                for (widgetId in appWidgetIds) {
                    val widgetOptions = if (appWidgetIds.size == 1 && optionsOverride != null) {
                        optionsOverride
                    } else {
                        appWidgetManager.getAppWidgetOptions(widgetId)
                    }
                    val widgetHeight = widgetOptions
                        .getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)
                    val isCompact = widgetHeight < 88
                    val layoutId = if (isCompact) {
                        R.layout.widget_blocker_compact
                    } else {
                        R.layout.widget_blocker
                    }
                    val views = RemoteViews(context.packageName, layoutId)
                    if (isCompact) {
                        views.setTextViewText(R.id.widget_compact_count, count.toString())
                        views.setContentDescription(
                            R.id.widget_compact_count,
                            "URLs blocked: $count"
                        )
                        views.setTextColor(R.id.widget_compact_count, countColor)
                    } else {
                        views.setTextViewText(R.id.widget_blocked_count, count.toString())
                        views.setTextColor(R.id.widget_title, titleColor)
                        views.setTextColor(R.id.widget_blocked_count, countColor)
                        views.setTextColor(R.id.widget_subtitle, subtitleColor)
                    }
                    views.setInt(R.id.widget_root, "setBackgroundColor", bgColor)
                    views.setOnClickPendingIntent(R.id.widget_root, openAppIntent)
                    appWidgetManager.updateAppWidget(widgetId, views)
                }
            }
        }
    }
}
