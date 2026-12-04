package com.focusforge.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.focusforge.app.MainActivity
import com.focusforge.app.R
import com.focusforge.app.util.ReminderMessageFormatter
import com.focusforge.app.util.TimeUtils

object KoorVaalWidgetUpdater {
    private const val PREFS = "koorvaal_widget_cache"
    private const val KEY_TODAY_DEEP_MIN = "today_deep_min"
    private const val KEY_ACTIVE_BLOCK_LABEL = "active_block_label"

    fun cacheAndRefresh(context: Context, todayDeepMinutes: Int, activeOrNextLabel: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_TODAY_DEEP_MIN, todayDeepMinutes)
            .putString(KEY_ACTIVE_BLOCK_LABEL, activeOrNextLabel)
            .apply()
        refreshAll(context)
    }

    fun refreshAll(context: Context) {
        val mgr = AppWidgetManager.getInstance(context)
        val showcaseIds = mgr.getAppWidgetIds(ComponentName(context, KoorVaalShowcaseWidgetProvider::class.java))
        if (showcaseIds.isNotEmpty()) {
            KoorVaalShowcaseWidgetProvider.updateWidgets(context, mgr, showcaseIds)
        }
        val quickIds = mgr.getAppWidgetIds(ComponentName(context, KoorVaalQuickLogWidgetProvider::class.java))
        if (quickIds.isNotEmpty()) {
            KoorVaalQuickLogWidgetProvider.updateWidgets(context, mgr, quickIds)
        }
    }

    internal fun loadTodayDeepMinutes(context: Context): Int =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(KEY_TODAY_DEEP_MIN, 0)

    internal fun loadActiveBlockLabel(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_ACTIVE_BLOCK_LABEL, null)
            ?: "Tap to plan or start Deep Work"

    internal fun navPendingIntent(context: Context, destination: String, reqCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(MainActivity.EXTRA_NAV_DESTINATION, destination)
        }
        return PendingIntent.getActivity(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}

class KoorVaalShowcaseWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        updateWidgets(context, appWidgetManager, appWidgetIds)
    }

    companion object {
        fun updateWidgets(context: Context, manager: AppWidgetManager, ids: IntArray) {
            val streak = ReminderMessageFormatter.getSavedStreakDays(context)
            val deepMin = KoorVaalWidgetUpdater.loadTodayDeepMinutes(context)
            val blockLabel = KoorVaalWidgetUpdater.loadActiveBlockLabel(context)
            val deepFormatted = TimeUtils.formatMinutesToDuration(deepMin)

            for (id in ids) {
                val views = RemoteViews(context.packageName, R.layout.widget_koorvaal_showcase).apply {
                    setTextViewText(R.id.widget_streak_badge, "${streak}d Streak")
                    setTextViewText(R.id.widget_focus_stat, "$deepFormatted Deep Focus Today")
                    setTextViewText(R.id.widget_active_block, blockLabel)
                    setOnClickPendingIntent(R.id.widget_showcase_root, KoorVaalWidgetUpdater.navPendingIntent(context, "home", 8101))
                    setOnClickPendingIntent(R.id.btn_widget_block, KoorVaalWidgetUpdater.navPendingIntent(context, "schedule", 8102))
                    setOnClickPendingIntent(R.id.btn_widget_timer, KoorVaalWidgetUpdater.navPendingIntent(context, "timer", 8103))
                }
                manager.updateAppWidget(id, views)
            }
        }
    }
}

class KoorVaalQuickLogWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        updateWidgets(context, appWidgetManager, appWidgetIds)
    }

    companion object {
        fun updateWidgets(context: Context, manager: AppWidgetManager, ids: IntArray) {
            for (id in ids) {
                val views = RemoteViews(context.packageName, R.layout.widget_koorvaal_quicklog).apply {
                    setOnClickPendingIntent(R.id.btn_quick_activity, KoorVaalWidgetUpdater.navPendingIntent(context, "schedule", 8201))
                    setOnClickPendingIntent(R.id.btn_quick_task, KoorVaalWidgetUpdater.navPendingIntent(context, "schedule", 8202))
                    setOnClickPendingIntent(R.id.btn_quick_block, KoorVaalWidgetUpdater.navPendingIntent(context, "schedule", 8203))
                    setOnClickPendingIntent(R.id.btn_quick_schedule, KoorVaalWidgetUpdater.navPendingIntent(context, "schedule", 8204))
                }
                manager.updateAppWidget(id, views)
            }
        }
    }
}
